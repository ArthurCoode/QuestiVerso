package com.questiverso.ritual;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.LocalDate;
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
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "questiverso.rituals.draw=true")
class RitualTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private Clock clock;

	@Test
	void moderatorsPickTheQuestionOfTheDayAndTheDrawFillsTheRest() {
		String modName = name();
		ApiClient moderator = ApiClient.loggedIn(port, modName);
		jdbc.sql("UPDATE users SET role = 'moderator' WHERE username = ?").param(modName).update();
		ApiClient ana = ApiClient.loggedIn(port, name());
		String quest = quest(ana, "Por que existe algo em vez de nada?");
		quest(ana, "O que veio antes do primeiro instante?");
		LocalDate today = RitualService.today(clock);

		assertThat(ana.put("/api/mod/daily/" + today, "{\"questId\":\"%s\"}".formatted(quest)).statusCode()).isEqualTo(403);
		assertThat(moderator.put("/api/mod/daily/" + today.minusDays(1), "{\"questId\":\"%s\"}".formatted(quest)).statusCode())
			.isEqualTo(400);
		HttpResponse<String> chosen = moderator.put("/api/mod/daily/" + today, "{\"questId\":\"%s\"}".formatted(quest));
		assertThat(chosen.statusCode()).isEqualTo(200);

		HttpResponse<String> todayPage = new ApiClient(port).get("/api/rituals/today");
		assertThat(todayPage.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<String>read(todayPage.body(), "$.daily.quest.id")).isEqualTo(quest);
		assertThat(JsonPath.<Boolean>read(todayPage.body(), "$.daily.chosen")).isTrue();
		assertThat(JsonPath.<String>read(todayPage.body(), "$.daily.day")).isEqualTo(today.toString());

		HttpResponse<String> plan = moderator.get("/api/mod/daily");
		assertThat(JsonPath.<List<Object>>read(plan.body(), "$")).hasSize(RitualService.PLAN_DAYS);
		assertThat(JsonPath.<String>read(plan.body(), "$[0].quest.id")).isEqualTo(quest);
		assertThat(JsonPath.<Object>read(plan.body(), "$[1].quest")).isNull();
		assertThat(jdbc.sql("SELECT count(*) FROM moderation_actions WHERE action = 'pick_daily' AND target_id = ?")
			.param(UUID.fromString(quest)).query(Integer.class).single()).isEqualTo(1);

		ana.delete("/api/quests/" + quest);
		HttpResponse<String> replaced = new ApiClient(port).get("/api/rituals/today");
		assertThat(JsonPath.<String>read(replaced.body(), "$.daily.quest.id")).as("a deleted quest gives way to a draw").isNotEqualTo(quest);
		assertThat(JsonPath.<Boolean>read(replaced.body(), "$.daily.chosen")).isFalse();
		String drawn = JsonPath.read(replaced.body(), "$.daily.quest.id");
		assertThat(JsonPath.<String>read(new ApiClient(port).get("/api/rituals/today").body(), "$.daily.quest.id"))
			.as("the draw does not change during the day")
			.isEqualTo(drawn);

		LocalDate tomorrow = today.plusDays(1);
		String other = quest(ana, "O infinito cabe dentro de um número?");
		assertThat(moderator.put("/api/mod/daily/" + tomorrow, "{\"questId\":\"%s\"}".formatted(other)).statusCode()).isEqualTo(200);
		assertThat(moderator.delete("/api/mod/daily/" + tomorrow).statusCode()).isEqualTo(204);
		assertThat(moderator.delete("/api/mod/daily/" + tomorrow).statusCode()).isEqualTo(404);

		jdbc.sql("UPDATE daily_questions SET day = day - 1 WHERE day = ?").param(today).update();
		new ApiClient(port).get("/api/rituals/today");
		HttpResponse<String> archive = new ApiClient(port).get("/api/rituals/daily");
		assertThat(JsonPath.<List<String>>read(archive.body(), "$[*].day")).contains(today.minusDays(1).toString())
			.doesNotContain(today.toString());
	}

	@Test
	void theMostThoughtAnswerOfLastWeekIsCelebratedOnce() {
		ApiClient ana = ApiClient.loggedIn(port, name());
		String quest = quest(ana, "A matemática foi inventada ou descoberta?");
		String biaName = name();
		ApiClient bia = ApiClient.loggedIn(port, biaName);
		HttpResponse<String> created = bia.post("/api/quests/" + quest + "/contributions", """
				{"depthLevel":"orbit","angle":"philosophy","body":"Descoberta: as mesmas contas aparecem em culturas que nunca se falaram."}""");
		String answer = JsonPath.read(created.body(), "$.id");
		for (int i = 0; i < 3; i++) {
			assertThat(ApiClient.loggedIn(port, name()).put("/api/contributions/" + answer + "/reaction").statusCode()).isEqualTo(200);
		}
		LocalDate week = RitualService.lastWeek(clock);
		jdbc.sql("UPDATE reactions SET created_at = CAST(? AS date) + interval '2 days 12 hours' WHERE contribution_id = ?")
			.params(week, UUID.fromString(answer))
			.update();

		HttpResponse<String> today = new ApiClient(port).get("/api/rituals/today");
		assertThat(JsonPath.<String>read(today.body(), "$.weekly.contributionId")).isEqualTo(answer);
		assertThat(JsonPath.<Integer>read(today.body(), "$.weekly.reactions")).isEqualTo(3);
		assertThat(JsonPath.<String>read(today.body(), "$.weekly.author.username")).isEqualTo(biaName);
		assertThat(JsonPath.<String>read(today.body(), "$.weekly.week")).isEqualTo(week.toString());
		assertThat(JsonPath.<String>read(today.body(), "$.weekly.questTitle")).isEqualTo("A matemática foi inventada ou descoberta?");

		new ApiClient(port).get("/api/rituals/today");
		List<String> notices = JsonPath.read(bia.get("/api/me/notifications").body(), "$.items[*].type");
		assertThat(notices.stream().filter("weekly_answer"::equals)).hasSize(1);
		assertThat(JsonPath.<List<String>>read(new ApiClient(port).get("/api/rituals/weekly").body(), "$[*].contributionId"))
			.contains(answer);
	}

	private static String quest(ApiClient author, String title) {
		HttpResponse<String> created = author.post("/api/quests", """
				{"title":"%s","type":"how_why","areas":["tempo"]}""".formatted(title));
		assertThat(created.statusCode()).isEqualTo(201);
		return JsonPath.read(created.body(), "$.id");
	}

	private static String name() {
		return "r" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

}
