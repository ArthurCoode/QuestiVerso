package com.questiverso.guardian;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.jayway.jsonpath.JsonPath;
import com.questiverso.TestcontainersConfiguration;
import com.questiverso.auth.ApiClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class MinorSafetyTests {

	private static final String QUEST = """
			{"title":"Por que sonhamos quando dormimos?","type":"how_why","areas":["materia"]%s}""";

	private static final String ANSWER = """
			{"depthLevel":"surface","angle":"physics","body":"Uma resposta com mais de vinte letras"}""";

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void strangersDoNotFindTeenagersOrTheirAnswers() {
		String teenName = name();
		ApiClient teen = teen(teenName);
		teen.put("/api/me/profile", "{\"displayName\":\"Ana\",\"bio\":\"Gosto de astronomia\"}");
		String strangerName = name();
		ApiClient stranger = ApiClient.loggedIn(port, strangerName);
		String friendName = name();
		ApiClient friend = ApiClient.loggedIn(port, friendName);
		teen.put("/api/users/" + friendName + "/follow");

		assertThat(JsonPath.<List<String>>read(stranger.get("/api/users?q=" + teenName).body(), "$.items[*].username"))
			.isEmpty();
		assertThat(JsonPath.<List<String>>read(friend.get("/api/users?q=" + teenName).body(), "$.items[*].username"))
			.containsExactly(teenName);
		String profile = stranger.get("/api/users/" + teenName).body();
		assertThat(JsonPath.<String>read(profile, "$.bio")).isNull();
		assertThat(JsonPath.<String>read(friend.get("/api/users/" + teenName).body(), "$.bio")).isEqualTo("Gosto de astronomia");
		assertThat(JsonPath.<List<String>>read(stranger.get("/api/users/" + friendName + "/followers").body(),
				"$.items[*].username")).isEmpty();
		assertThat(JsonPath.<List<String>>read(friend.get("/api/users/" + friendName + "/followers").body(),
				"$.items[*].username")).containsExactly(teenName);

		String quest = JsonPath.read(stranger.post("/api/quests", QUEST.formatted("")).body(), "$.id");
		assertThat(teen.post("/api/quests/" + quest + "/contributions", ANSWER).statusCode()).isEqualTo(201);
		assertThat(JsonPath.<List<String>>read(stranger.get("/api/quests/" + quest + "/contributions?level=surface").body(),
				"$.items[*].author.username")).isEmpty();
		assertThat(JsonPath.<List<String>>read(friend.get("/api/quests/" + quest + "/contributions?level=surface").body(),
				"$.items[*].author.username")).containsExactly(teenName);
		assertThat(JsonPath.<List<String>>read(stranger.get("/api/me/notifications").body(), "$.items[*].type"))
			.doesNotContain("contribution");
	}

	@Test
	void teenagerMediaWaitsForModerationAndBlockedFilesNeverComeBack() {
		ApiClient teen = teen(name());
		ApiClient stranger = ApiClient.loggedIn(port, name());
		ApiClient moderator = moderator();
		byte[] photo = image(new Color(200, 40, 90));
		HttpResponse<String> upload = teen.upload("/api/media?purpose=quest", "image/jpeg", photo);
		String imageId = JsonPath.read(upload.body(), "$.id");
		String url = JsonPath.read(upload.body(), "$.url");
		String quest = JsonPath.read(teen.post("/api/quests",
				QUEST.formatted(",\"imageId\":\"%s\",\"imageAlt\":\"Um céu estrelado\"".formatted(imageId))).body(), "$.id");

		assertThat(JsonPath.<Boolean>read(teen.get("/api/quests/" + quest).body(), "$.imageReviewing")).isTrue();
		assertThat(teen.getBytes(url).statusCode()).isEqualTo(200);
		assertThat(stranger.getBytes(url).statusCode()).isEqualTo(404);
		assertThat(stranger.get("/api/mod/media").statusCode()).isEqualTo(403);
		assertThat(JsonPath.<List<String>>read(moderator.get("/api/mod/media").body(), "$[*].id")).contains(imageId);
		assertThat(moderator.post("/api/mod/media/image/" + imageId, "{\"decision\":\"approve\"}").statusCode())
			.isEqualTo(204);
		assertThat(stranger.getBytes(url).statusCode()).isEqualTo(200);
		assertThat(JsonPath.<Boolean>read(stranger.get("/api/quests/" + quest).body(), "$.imageReviewing")).isFalse();

		byte[] other = image(new Color(10, 200, 30));
		String second = JsonPath.read(teen.upload("/api/media?purpose=quest", "image/jpeg", other).body(), "$.id");
		assertThat(moderator.post("/api/mod/media/image/" + second, "{\"decision\":\"block\",\"reason\":\"minor_safety\"}")
			.statusCode()).isEqualTo(204);
		HttpResponse<String> again = ApiClient.loggedIn(port, name()).upload("/api/media?purpose=quest", "image/jpeg", other);
		assertThat(again.statusCode()).isEqualTo(422);
		assertThat(again.body()).contains("não pode ser enviado");
		assertThat(JsonPath.<List<String>>read(moderator.get("/api/mod/actions").body(), "$[*].action"))
			.contains("approve_media", "block_file", "reject_media");
	}

	@Test
	void reportsAboutTeenagersJumpTheQueueAndShowUpInTheTransparencyReport() {
		ApiClient adult = ApiClient.loggedIn(port, name());
		ApiClient teen = teen(name());
		ApiClient moderator = moderator();
		String adultQuest = JsonPath.read(adult.post("/api/quests", QUEST.formatted("")).body(), "$.id");
		String teenQuest = JsonPath.read(teen.post("/api/quests", QUEST.formatted("")).body(), "$.id");
		ApiClient reporter = ApiClient.loggedIn(port, name());
		reporter.post("/api/reports", report(adultQuest, "spam"));
		reporter.post("/api/reports", report(teenQuest, "spam"));

		String queue = moderator.get("/api/mod/reports").body();
		List<String> ids = JsonPath.read(queue, "$[*].targetId");
		List<Boolean> priorities = JsonPath.read(queue, "$[*].priority");
		assertThat(ids.indexOf(teenQuest)).isLessThan(ids.indexOf(adultQuest));
		assertThat(priorities.get(ids.indexOf(teenQuest))).isTrue();
		assertThat(priorities.get(ids.indexOf(adultQuest))).isFalse();

		String report = moderator.get("/api/mod/transparency").body();
		assertThat(JsonPath.<List<String>>read(report, "$.rows[*].item")).contains("spam", "denúncias prioritárias");
		HttpResponse<String> csv = moderator.get("/api/mod/transparency.csv?from=2026-01-01&to=2026-12-31");
		assertThat(csv.headers().firstValue("Content-Type").orElse("")).startsWith("text/csv");
		assertThat(csv.body()).contains("secao,item,valor");
		assertThat(moderator.get("/api/mod/transparency?from=2026-05-01&to=2026-01-01").statusCode()).isEqualTo(400);
		assertThat(adult.get("/api/mod/transparency").statusCode()).isEqualTo(403);
	}

	private ApiClient teen(String name) {
		ApiClient client = ApiClient.loggedIn(port, name);
		ApiClient guardian = ApiClient.loggedIn(port, name());
		UUID teenId = idOf(name);
		jdbc.sql("UPDATE users SET birth_date = ? WHERE id = ?").param(LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusYears(16)).param(teenId).update();
		jdbc.sql("""
				INSERT INTO guardian_links (minor_id, guardian_id, rest_from, rest_until, approve_followers)
				SELECT ?, id, NULL, NULL, false FROM users WHERE username = ?
				""").param(teenId).param(JsonPath.<String>read(guardian.get("/api/me").body(), "$.username")).update();
		return client;
	}

	private ApiClient moderator() {
		String name = name();
		ApiClient client = ApiClient.loggedIn(port, name);
		jdbc.sql("UPDATE users SET role = 'moderator' WHERE username = ?").param(name).update();
		return client;
	}

	private UUID idOf(String username) {
		return jdbc.sql("SELECT id FROM users WHERE username = ?").param(username).query(UUID.class).single();
	}

	private static String report(String quest, String reason) {
		return "{\"targetType\":\"quest\",\"targetId\":\"%s\",\"reason\":\"%s\",\"details\":null}".formatted(quest, reason);
	}

	private static byte[] image(Color color) {
		BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(color);
		graphics.fillRect(0, 0, 200, 300);
		graphics.dispose();
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try {
			ImageIO.write(image, "jpg", bytes);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return bytes.toByteArray();
	}

	private static String name() {
		return "s" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

}
