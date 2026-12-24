package com.questiverso.lab;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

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
class LabScheduleTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private LabService service;

	@Test
	void followersHearAboutAScheduledLabAndPeopleWhoAskedAreToldWhenItStarts() {
		String ana = name();
		ApiClient host = ApiClient.loggedIn(port, ana);
		ApiClient follower = ApiClient.loggedIn(port, name());
		String biaName = name();
		ApiClient bia = ApiClient.loggedIn(port, biaName);
		follower.put("/api/users/" + ana + "/follow");
		String quest = quest(host);

		HttpResponse<String> tooSoon = host.post("/api/labs", schedule(quest, Instant.now().plus(1, ChronoUnit.MINUTES)));
		assertThat(tooSoon.statusCode()).isEqualTo(400);
		assertThat(tooSoon.body()).contains("pelo menos 5 minutos");

		Instant at = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
		HttpResponse<String> created = host.post("/api/labs", schedule(quest, at));
		assertThat(created.statusCode()).isEqualTo(201);
		String lab = JsonPath.read(created.body(), "$.id");
		assertThat(JsonPath.<String>read(created.body(), "$.status")).isEqualTo("scheduled");
		assertThat(Instant.parse(JsonPath.read(created.body(), "$.scheduledFor"))).isEqualTo(at);
		assertThat(JsonPath.<String>read(created.body(), "$.startedAt")).isNull();

		assertThat(JsonPath.<List<String>>read(follower.get("/api/me/notifications").body(), "$.items[*].type"))
			.containsExactly("lab_scheduled");
		assertThat(JsonPath.<String>read(follower.get("/api/me/notifications").body(), "$.items[0].link")).isEqualTo("/lab/" + lab);
		assertThat(JsonPath.<List<String>>read(new ApiClient(port).get("/api/labs/upcoming").body(), "$[*].id")).contains(lab);
		assertThat(JsonPath.<List<String>>read(new ApiClient(port).get("/api/quests/" + quest + "/labs").body(), "$[*].id"))
			.contains(lab);

		HttpResponse<String> reminded = bia.put("/api/labs/" + lab + "/reminder");
		assertThat(reminded.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<Boolean>read(reminded.body(), "$.reminded")).isTrue();
		assertThat(JsonPath.<Integer>read(reminded.body(), "$.reminders")).isEqualTo(1);
		assertThat(JsonPath.<Boolean>read(bia.get("/api/labs/" + lab).body(), "$.reminded")).isTrue();
		assertThat(host.put("/api/labs/" + lab + "/reminder").statusCode()).isEqualTo(400);
		assertThat(bia.post("/api/labs/" + lab + "/start", "{}").statusCode()).isEqualTo(403);

		HttpResponse<String> started = host.post("/api/labs/" + lab + "/start", "{}");
		assertThat(started.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<String>read(started.body(), "$.status")).isEqualTo("live");
		assertThat(JsonPath.<List<String>>read(bia.get("/api/me/notifications").body(), "$.items[*].type"))
			.containsExactly("lab_starting");
		assertThat(JsonPath.<List<String>>read(follower.get("/api/me/notifications").body(), "$.items[*].type"))
			.containsExactly("lab_starting", "lab_scheduled");
		assertThat(host.post("/api/labs/" + lab + "/start", "{}").statusCode()).isEqualTo(409);
		assertThat(bia.delete("/api/labs/" + lab + "/reminder").statusCode()).isEqualTo(409);
	}

	@Test
	void theHostIsRemindedAtTheTimeAndForgottenLabsAreCanceled() {
		String ana = name();
		ApiClient host = ApiClient.loggedIn(port, ana);
		String quest = quest(host);
		String soon = JsonPath.read(host.post("/api/labs", schedule(quest, Instant.now().plus(1, ChronoUnit.HOURS))).body(), "$.id");
		String later = JsonPath.read(host.post("/api/labs", schedule(quest, Instant.now().plus(3, ChronoUnit.HOURS))).body(), "$.id");
		String canceled = JsonPath.read(host.post("/api/labs", schedule(quest, Instant.now().plus(4, ChronoUnit.HOURS))).body(), "$.id");

		assertThat(host.post("/api/labs/" + canceled + "/cancel", "{}").statusCode()).isEqualTo(200);
		assertThat(JsonPath.<String>read(host.get("/api/labs/" + canceled).body(), "$.status")).isEqualTo("canceled");

		jdbc.sql("UPDATE labs SET scheduled_for = now() - interval '1 minute' WHERE id = ?").param(UUID.fromString(soon)).update();
		jdbc.sql("UPDATE labs SET scheduled_for = now() - interval '3 hours' WHERE id = ?").param(UUID.fromString(later)).update();
		service.followSchedule();
		service.followSchedule();

		HttpResponse<String> notices = host.get("/api/me/notifications");
		assertThat(JsonPath.<List<String>>read(notices.body(), "$.items[*].type")).containsExactly("lab_starting", "lab_starting");
		assertThat(JsonPath.<List<String>>read(notices.body(), "$.items[*].detail")).containsOnly("host");
		assertThat(JsonPath.<String>read(host.get("/api/labs/" + soon).body(), "$.status")).isEqualTo("scheduled");
		assertThat(JsonPath.<String>read(host.get("/api/labs/" + later).body(), "$.status")).isEqualTo("canceled");

		for (int i = 0; i < 4; i++) {
			host.post("/api/labs", schedule(quest, Instant.now().plus(i + 2, ChronoUnit.DAYS)));
		}
		HttpResponse<String> tooMany = host.post("/api/labs", schedule(quest, Instant.now().plus(9, ChronoUnit.DAYS)));
		assertThat(tooMany.statusCode()).isEqualTo(409);
	}

	@Test
	void endedLabsWithEnoughMessagesShowUpAsReplays() {
		ApiClient host = ApiClient.loggedIn(port, name());
		String quest = quest(host);
		String lab = JsonPath.read(host.post("/api/labs", """
				{"questId":"%s","type":"explore"}""".formatted(quest)).body(), "$.id");
		UUID id = UUID.fromString(lab);
		for (int seq = 1; seq <= LabService.REPLAY_MIN_EVENTS; seq++) {
			jdbc.sql("INSERT INTO lab_events (lab_id, seq, payload) VALUES (?, ?, ?)").params(id, seq, new byte[] { 1 }).update();
		}
		assertThat(JsonPath.<List<String>>read(new ApiClient(port).get("/api/labs/replays").body(), "$[*].id")).doesNotContain(lab);
		host.post("/api/labs/" + lab + "/end", "{}");
		assertThat(JsonPath.<List<String>>read(new ApiClient(port).get("/api/labs/replays").body(), "$[*].id")).contains(lab);
	}

	@Test
	void labsFromTheOldBoardStayOutOfTheReplaysAndCannotBeContinued() {
		ApiClient host = ApiClient.loggedIn(port, name());
		String quest = quest(host);
		String lab = JsonPath.read(host.post("/api/labs", """
				{"questId":"%s","type":"explore"}""".formatted(quest)).body(), "$.id");
		UUID id = UUID.fromString(lab);
		for (int seq = 1; seq <= LabService.REPLAY_MIN_EVENTS; seq++) {
			jdbc.sql("INSERT INTO lab_events (lab_id, seq, payload) VALUES (?, ?, ?)").params(id, seq, new byte[] { 1 }).update();
		}
		host.post("/api/labs/" + lab + "/end", "{}");
		jdbc.sql("UPDATE labs SET format = 'board' WHERE id = ?").param(id).update();

		assertThat(JsonPath.<List<String>>read(new ApiClient(port).get("/api/labs/replays").body(), "$[*].id")).doesNotContain(lab);
		HttpResponse<String> fork = host.post("/api/labs", """
				{"questId":"%s","type":"explore","from":{"lab":"%s","seq":1},"seed":"AQ=="}""".formatted(quest, lab));
		assertThat(fork.statusCode()).isEqualTo(409);
	}

	private static String schedule(String quest, Instant at) {
		return """
				{"questId":"%s","type":"debate","title":"Debate marcado","scheduledFor":"%s"}""".formatted(quest, at);
	}

	private static String quest(ApiClient author) {
		HttpResponse<String> created = author.post("/api/quests", """
				{"title":"O livre-arbítrio existe de verdade?","type":"how_why","areas":["tempo"]}""");
		assertThat(created.statusCode()).isEqualTo(201);
		return JsonPath.read(created.body(), "$.id");
	}

	private static String name() {
		return "l" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

}
