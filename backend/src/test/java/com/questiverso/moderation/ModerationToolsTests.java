package com.questiverso.moderation;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.http.HttpResponse;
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
class ModerationToolsTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void moderatorsSeeTheReportedImageAndCanRemoveOnlyTheImage() {
		String anaName = unique();
		ApiClient ana = ApiClient.loggedIn(port, anaName);
		ApiClient bia = ApiClient.loggedIn(port, unique());
		String modName = unique();
		ApiClient mod = ApiClient.loggedIn(port, modName);
		role(modName, "moderator");

		String image = JsonPath.read(ana.upload("/api/media?purpose=quest", "image/png", png()).body(), "$.id");
		String quest = JsonPath.read(ana.post("/api/quests", """
				{"title":"O que vemos quando olhamos o céu?","type":"how_why","areas":["universo"],"imageId":"%s",
				 "imageAlt":"Um céu azul"}""".formatted(image)).body(), "$.id");
		assertThat(bia.post("/api/reports", """
				{"targetType":"quest","targetId":"%s","reason":"spam"}""".formatted(quest)).statusCode()).isEqualTo(204);

		HttpResponse<String> queue = mod.get("/api/mod/reports");
		List<String> images = JsonPath.read(queue.body(), "$[?(@.targetId == '%s')].preview.image".formatted(quest));
		assertThat(images).containsExactly("/api/media/" + image);
		assertThat(JsonPath.<List<String>>read(queue.body(), "$[?(@.targetId == '%s')].preview.imageAlt".formatted(quest)))
			.containsExactly("Um céu azul");
		assertThat(mod.getBytes("/api/media/" + image).statusCode()).isEqualTo(200);

		assertThat(mod.post("/api/mod/actions", """
				{"action":"remove_image","targetType":"quest","targetId":"%s"}""".formatted(quest)).statusCode()).isEqualTo(204);
		assertThat(JsonPath.<Object>read(ana.get("/api/quests/" + quest).body(), "$.image")).isNull();
		assertThat(ana.get("/api/quests/" + quest).statusCode()).as("the quest stays up").isEqualTo(200);
		assertThat(jdbc.sql("SELECT count(*) FROM media WHERE id = ?").param(UUID.fromString(image)).query(Long.class).single())
			.isZero();
		assertThat(JsonPath.<List<String>>read(ana.get("/api/me/notifications").body(), "$.items[*].detail"))
			.containsExactly("remove_image");
		assertThat(JsonPath.<List<String>>read(mod.get("/api/mod/actions").body(), "$[*].action")).contains("remove_image");

		HttpResponse<String> again = mod.post("/api/mod/actions", """
				{"action":"remove_image","targetType":"quest","targetId":"%s"}""".formatted(quest));
		assertThat(again.statusCode()).isEqualTo(400);
	}

	@Test
	void onlyAdminsChangeWhoIsOnTheTeam() {
		String adminName = unique();
		ApiClient admin = ApiClient.loggedIn(port, adminName);
		role(adminName, "admin");
		String modName = unique();
		ApiClient mod = ApiClient.loggedIn(port, modName);
		role(modName, "moderator");
		String biaName = unique();
		ApiClient bia = ApiClient.loggedIn(port, biaName);

		assertThat(mod.get("/api/mod/team").statusCode()).isEqualTo(403);
		assertThat(mod.put("/api/mod/team/" + biaName, "{\"role\":\"moderator\"}").statusCode()).isEqualTo(403);
		assertThat(admin.put("/api/mod/team/" + biaName, "{\"role\":\"admin\"}").statusCode()).isEqualTo(400);
		assertThat(admin.put("/api/mod/team/" + adminName, "{\"role\":\"user\"}").statusCode()).isEqualTo(403);

		HttpResponse<String> promoted = admin.put("/api/mod/team/" + biaName, "{\"role\":\"moderator\"}");
		assertThat(promoted.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<String>read(bia.get("/api/me").body(), "$.role")).isEqualTo("moderator");
		assertThat(bia.get("/api/mod/reports").statusCode()).isEqualTo(200);
		List<String> team = JsonPath.read(admin.get("/api/mod/team").body(), "$[*].person.username");
		assertThat(team).contains(adminName, modName, biaName);

		assertThat(admin.put("/api/mod/team/" + biaName, "{\"role\":\"user\"}").statusCode()).isEqualTo(200);
		assertThat(bia.get("/api/mod/reports").statusCode()).isEqualTo(403);
		List<String> notes = JsonPath.read(admin.get("/api/mod/actions").body(),
				"$[?(@.action == 'change_role')].note");
		assertThat(notes).contains("Entrou na moderação", "Saiu da moderação");
	}

	private void role(String username, String role) {
		jdbc.sql("UPDATE users SET role = ? WHERE username = ?").param(role).param(username).update();
	}

	private static String unique() {
		return "t" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

	private static byte[] png() {
		BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(new Color(40, 120, 200));
		graphics.fillRect(0, 0, 200, 300);
		graphics.dispose();
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try {
			ImageIO.write(image, "png", bytes);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return bytes.toByteArray();
	}

}
