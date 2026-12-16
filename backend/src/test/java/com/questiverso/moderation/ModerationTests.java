package com.questiverso.moderation;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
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
class ModerationTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	private ApiClient visitor;

	private String anaName;

	private ApiClient ana;

	private String anaId;

	private ApiClient bia;

	private String quest;

	@BeforeEach
	void setUp() {
		visitor = new ApiClient(port).fetchCsrf();
		anaName = newUsername();
		ana = ApiClient.loggedIn(port, anaName);
		anaId = JsonPath.read(ana.get("/api/me").body(), "$.id");
		bia = ApiClient.loggedIn(port, newUsername());
		quest = JsonPath.read(ana.post("/api/quests", """
				{"title":"Por que o céu é azul?","type":"how_why","areas":["materia"]}""").body(), "$.id");
	}

	@Test
	void peopleReportWhatOthersWrote() {
		HttpResponse<String> reported = bia.post("/api/reports", report("quest", quest, "spam", "  propaganda  "));
		bia.post("/api/reports", report("quest", quest, "harassment", null));

		assertThat(reported.statusCode()).isEqualTo(204);
		assertThat(jdbc.sql("SELECT details FROM reports WHERE target_id = ?").param(UUID.fromString(quest))
			.query(String.class).list()).containsExactly("propaganda");
		assertThat(ana.post("/api/reports", report("quest", quest, "spam", null)).statusCode()).isEqualTo(403);
		assertThat(ana.post("/api/reports", report("user", anaId, "spam", null)).statusCode()).isEqualTo(403);
		assertThat(bia.post("/api/reports", report("user", anaId, "other", null)).statusCode()).isEqualTo(204);
		assertThat(visitor.post("/api/reports", report("quest", quest, "spam", null)).statusCode()).isEqualTo(401);
		assertThat(bia.post("/api/reports", report("quest", UUID.randomUUID().toString(), "spam", null)).statusCode())
			.isEqualTo(404);
		assertThat(bia.post("/api/reports", report("quest", quest, "boring", null)).statusCode()).isEqualTo(400);
		assertThat(bia.post("/api/reports", report("galaxy", quest, "spam", null)).statusCode()).isEqualTo(400);
		assertThat(bia.post("/api/reports", report("quest", quest, "other", "x".repeat(1001))).statusCode())
			.isEqualTo(400);
	}

	@Test
	void reportsHaveADailyLimit() {
		String biaId = JsonPath.read(bia.get("/api/me").body(), "$.id");
		for (int i = 0; i < ModerationService.DAILY_REPORTS; i++) {
			jdbc.sql("""
					INSERT INTO reports (reporter_id, target_type, target_id, reason, status)
					VALUES (?, 'quest', gen_random_uuid(), 'spam', 'dismissed')
					""").param(UUID.fromString(biaId)).update();
		}

		HttpResponse<String> refused = bia.post("/api/reports", report("quest", quest, "spam", null));

		assertThat(refused.statusCode()).isEqualTo(429);
		assertThat(refused.headers().firstValue("Retry-After")).isPresent();
	}

	@Test
	void threeReportsTakeContentDownUntilReview() {
		String answer = JsonPath.read(ana.post("/api/quests/" + quest + "/contributions", """
				{"depthLevel":"surface","angle":"physics","body":"Espalhamento de Rayleigh","sources":[]}""").body(),
				"$.id");

		bia.post("/api/reports", report("contribution", answer, "misinformation", null));
		ApiClient.loggedIn(port, newUsername()).post("/api/reports", report("contribution", answer, "spam", null));
		assertThat(bodies()).containsExactly("Espalhamento de Rayleigh");
		ApiClient.loggedIn(port, newUsername()).post("/api/reports", report("contribution", answer, "spam", null));

		assertThat(bodies()).isEmpty();
		assertThat(jdbc.sql("SELECT action FROM moderation_actions WHERE target_id = ?").param(UUID.fromString(answer))
			.query(String.class).list()).containsExactly("auto_hide");
		assertThat(jdbc.sql("SELECT count(*) FROM notifications WHERE user_id = ? AND type = 'moderation'")
			.param(UUID.fromString(anaId)).query(Long.class).single()).isEqualTo(1);
		assertThat(jdbc.sql("SELECT count(*) FROM reports WHERE target_id = ? AND status = 'open'")
			.param(UUID.fromString(answer)).query(Long.class).single()).isEqualTo(3);
	}

	@Test
	void moderatorsReviewTheQueueAndHideOrRestore() {
		ApiClient carla = moderator();
		bia.post("/api/reports", report("quest", quest, "spam", "Só link de loja"));

		assertThat(bia.get("/api/mod/reports").statusCode()).isEqualTo(403);
		assertThat(bia.post("/api/mod/actions", action("hide_content", "quest", quest, null)).statusCode())
			.isEqualTo(403);
		String queue = carla.get("/api/mod/reports").body();
		String item = "$[?(@.targetId == '%s')]".formatted(quest);
		assertThat(JsonPath.<List<String>>read(queue, item + ".preview.title")).containsExactly("Por que o céu é azul?");
		assertThat(JsonPath.<List<String>>read(queue, item + ".preview.author.username")).containsExactly(anaName);
		assertThat(JsonPath.<List<Integer>>read(queue, item + ".reasons.spam")).containsExactly(1);
		assertThat(JsonPath.<List<String>>read(queue, item + ".latest[0].details")).containsExactly("Só link de loja");

		assertThat(carla.post("/api/mod/actions", action("hide_content", "quest", quest, "Propaganda")).statusCode())
			.isEqualTo(204);

		assertThat(visitor.get("/api/quests/" + quest).statusCode()).isEqualTo(404);
		HttpResponse<String> forAuthor = ana.get("/api/quests/" + quest);
		assertThat(forAuthor.statusCode()).isEqualTo(410);
		assertThat(JsonPath.<String>read(forAuthor.body(), "$.detail")).contains("moderação");
		assertThat(JsonPath.<List<String>>read(carla.get("/api/mod/reports").body(), item + ".targetId")).isEmpty();

		carla.post("/api/mod/actions", action("restore_content", "quest", quest, null));
		assertThat(visitor.get("/api/quests/" + quest).statusCode()).isEqualTo(200);
		assertThat(JsonPath.<List<String>>read(carla.get("/api/mod/actions").body(),
				"$[?(@.targetId == '%s')].action".formatted(quest))).containsExactly("restore_content", "hide_content");
		assertThat(carla.post("/api/mod/actions", action("hide_content", "user", anaId, null)).statusCode())
			.isEqualTo(400);
	}

	@Test
	void moderatorsSuspendAndBringPeopleBack() {
		ApiClient carla = moderator();

		assertThat(carla.post("/api/mod/actions", suspend(anaId, 3)).statusCode()).isEqualTo(400);
		assertThat(carla.post("/api/mod/actions", suspend(anaId, 7)).statusCode()).isEqualTo(204);

		HttpResponse<String> blocked = ana.get("/api/me");
		assertThat(blocked.statusCode()).isEqualTo(403);
		assertThat(JsonPath.<String>read(blocked.body(), "$.detail")).isEqualTo("Esta conta está suspensa");
		assertThat(jdbc.sql("SELECT note FROM moderation_actions WHERE target_id = ? AND action = 'suspend_user'")
			.param(UUID.fromString(anaId)).query(String.class).single()).isEqualTo("7 dias");

		carla.post("/api/mod/actions", action("unsuspend_user", "user", anaId, null));
		assertThat(login(anaName).statusCode()).isEqualTo(200);

		carla.post("/api/mod/actions", action("suspend_user", "user", anaId, null));
		assertThat(jdbc.sql("SELECT extract(year FROM suspended_until) FROM users WHERE id = ?")
			.param(UUID.fromString(anaId)).query(Integer.class).single()).isEqualTo(9999);
	}

	@Test
	void moderationHasLimitsToo() {
		ApiClient carla = moderator();
		String carlaId = JsonPath.read(carla.get("/api/me").body(), "$.id");
		ApiClient dani = moderator();
		String daniId = JsonPath.read(dani.get("/api/me").body(), "$.id");

		assertThat(carla.post("/api/mod/actions", suspend(carlaId, 1)).statusCode()).isEqualTo(403);
		assertThat(carla.post("/api/mod/actions", suspend(daniId, 1)).statusCode()).isEqualTo(403);
		assertThat(carla.post("/api/mod/actions", action("warn_user", "user", anaId, "Cuidado com o tom")).statusCode())
			.isEqualTo(204);
		assertThat(carla.post("/api/mod/actions", action("end_lab", "quest", quest, null)).statusCode()).isEqualTo(400);
		assertThat(carla.post("/api/mod/actions", action("hide_content", "quest", UUID.randomUUID().toString(), null))
			.statusCode()).isEqualTo(404);
		assertThat(JsonPath.<String>read(carla.get("/api/me").body(), "$.role")).isEqualTo("moderator");
		assertThat(JsonPath.<String>read(ana.get("/api/me").body(), "$.role")).isEqualTo("user");
	}

	private List<String> bodies() {
		return JsonPath.read(visitor.get("/api/quests/" + quest + "/contributions?level=surface").body(),
				"$.items[*].body");
	}

	private ApiClient moderator() {
		String name = newUsername();
		ApiClient client = ApiClient.loggedIn(port, name);
		jdbc.sql("UPDATE users SET role = 'moderator' WHERE username = ?").param(name).update();
		return client;
	}

	private HttpResponse<String> login(String username) {
		return new ApiClient(port).fetchCsrf().post("/api/auth/login", """
				{"email":"%s@example.com","password":"uma senha bem longa"}""".formatted(username));
	}

	private static String report(String type, String id, String reason, String details) {
		return """
				{"targetType":"%s","targetId":"%s","reason":"%s","details":%s}"""
			.formatted(type, id, reason, details == null ? "null" : "\"" + details + "\"");
	}

	private static String action(String action, String type, String id, String note) {
		return """
				{"action":"%s","targetType":"%s","targetId":"%s","note":%s}"""
			.formatted(action, type, id, note == null ? "null" : "\"" + note + "\"");
	}

	private static String suspend(String userId, int days) {
		return """
				{"action":"suspend_user","targetType":"user","targetId":"%s","days":%d}""".formatted(userId, days);
	}

	private static String newUsername() {
		return "o_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

}
