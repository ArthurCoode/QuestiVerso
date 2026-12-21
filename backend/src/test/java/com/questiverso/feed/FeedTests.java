package com.questiverso.feed;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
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
class FeedTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	private ApiClient reader;

	private String anaName;

	private ApiClient ana;

	private ApiClient stranger;

	@BeforeEach
	void setUp() {
		reader = ApiClient.loggedIn(port, newUsername());
		anaName = newUsername();
		ana = ApiClient.loggedIn(port, anaName);
		stranger = ApiClient.loggedIn(port, newUsername());
	}

	@Test
	void forYouBringsEachQuestWithItsBestAnswerPerLevel() {
		String quest = quest(stranger, "Uma quest com respostas no feed");
		String weak = answer(ana, quest, "surface", "Resposta fraca com vinte letras", "");
		String strong = answer(stranger, quest, "surface", "Resposta forte com vinte letras", "");
		answer(ana, quest, "abyss", "No abismo com mais de vinte letras", "{\"url\":\"https://example.com\"}");
		reader.put("/api/contributions/" + strong + "/reaction");

		String item = itemOf(reader.get("/api/feed").body(), quest);

		assertThat(JsonPath.<String>read(item, "$.quest.title")).isEqualTo("Uma quest com respostas no feed");
		assertThat(JsonPath.<Integer>read(item, "$.quest.contributionCounts.surface")).isEqualTo(2);
		assertThat(JsonPath.<String>read(item, "$.top.surface.id")).isEqualTo(strong).isNotEqualTo(weak);
		assertThat(JsonPath.<Boolean>read(item, "$.top.surface.reactedByMe")).isTrue();
		assertThat(JsonPath.<Object>read(item, "$.top.orbit")).isNull();
		assertThat(JsonPath.<List<String>>read(item, "$.top.abyss.sources[*].url"))
			.containsExactly("https://example.com");
		assertThat(JsonPath.<Object>read(item, "$.reason")).isNull();
	}

	@Test
	void forYouIsOpenToVisitorsAndPagesWithoutRepeating() {
		for (int i = 0; i < 11; i++) {
			quest(stranger, "Quest do feed número " + i);
		}
		ApiClient visitor = new ApiClient(port);

		String first = visitor.get("/api/feed?tab=for_you").body();
		String second = visitor.get("/api/feed?cursor=" + JsonPath.read(first, "$.nextCursor")).body();

		List<String> firstIds = JsonPath.read(first, "$.items[*].quest.id");
		assertThat(firstIds).hasSize(10);
		assertThat(JsonPath.<List<String>>read(second, "$.items[*].quest.id")).doesNotContainAnyElementsOf(firstIds);
		assertThat(visitor.get("/api/feed?tab=following").statusCode()).isEqualTo(401);
		assertThat(visitor.get("/api/feed?tab=inventada").statusCode()).isEqualTo(400);
		assertThat(visitor.get("/api/feed?cursor=lixo").statusCode()).isEqualTo(400);
	}

	@Test
	void followingShowsWhatFollowedPeopleCreatedOrAnsweredMostRecentFirst() {
		String created = quest(ana, "A Ana criou esta");
		String answered = quest(stranger, "A Ana respondeu esta");
		String ignored = quest(stranger, "Ninguém que eu sigo mexeu aqui");
		reader.put("/api/users/" + anaName + "/follow");
		answer(ana, answered, "abyss", "Resposta da Ana com vinte letras", "{\"url\":\"https://example.com\"}");

		String feed = reader.get("/api/feed?tab=following").body();

		assertThat(JsonPath.<List<String>>read(feed, "$.items[*].quest.id")).containsExactly(answered, created)
			.doesNotContain(ignored);
		assertThat(JsonPath.<String>read(feed, "$.items[0].reason.kind")).isEqualTo("answered");
		assertThat(JsonPath.<String>read(feed, "$.items[0].reason.level")).isEqualTo("abyss");
		assertThat(JsonPath.<String>read(feed, "$.items[0].reason.actor.username")).isEqualTo(anaName);
		assertThat(JsonPath.<String>read(feed, "$.items[1].reason.kind")).isEqualTo("created");
		assertThat(JsonPath.<Object>read(feed, "$.items[1].reason.level")).isNull();
	}

	@Test
	void hiddenOrDeletedContentLeavesTheFeeds() {
		String deleted = quest(ana, "A Ana apagou esta");
		String hidden = quest(ana, "A moderação escondeu esta");
		String answered = quest(stranger, "Só a resposta escondida é da Ana");
		String answer = answer(ana, answered, "surface", "Resposta escondida com vinte letras", "");
		reader.put("/api/users/" + anaName + "/follow");

		ana.delete("/api/quests/" + deleted);
		jdbc.sql("UPDATE quests SET hidden_at = now() WHERE id = ?").param(UUID.fromString(hidden)).update();
		jdbc.sql("UPDATE contributions SET hidden_at = now() WHERE id = ?").param(UUID.fromString(answer)).update();

		assertThat(JsonPath.<List<Object>>read(reader.get("/api/feed?tab=following").body(), "$.items")).isEmpty();
		String forYou = reader.get("/api/feed").body();
		assertThat(forYou).doesNotContain(deleted).doesNotContain(hidden);
		assertThat(JsonPath.<Object>read(itemOf(forYou, answered), "$.top.surface")).isNull();
	}

	private static String itemOf(String feed, String questId) {
		List<Map<String, Object>> items = JsonPath.read(feed, "$.items[?(@.quest.id == '%s')]".formatted(questId));
		assertThat(items).hasSize(1);
		return JsonPath.parse(items.getFirst()).jsonString();
	}

	private String quest(ApiClient client, String title) {
		return JsonPath.read(client.post("/api/quests", """
				{"title":"%s","type":"how_why","areas":["materia"]}""".formatted(title)).body(), "$.id");
	}

	private static String answer(ApiClient client, String questId, String level, String body, String sources) {
		return JsonPath.read(client.post("/api/quests/" + questId + "/contributions", """
				{"depthLevel":"%s","angle":"analogy","body":"%s","sources":[%s]}""".formatted(level, body, sources))
			.body(), "$.id");
	}

	private static String newUsername() {
		return "f_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

}
