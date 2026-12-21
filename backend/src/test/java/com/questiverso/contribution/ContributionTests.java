package com.questiverso.contribution;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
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
class ContributionTests {

	private static final String SOURCE = "{\"url\":\"https://example.com/artigo\",\"title\":\"Um artigo\"}";

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	private ApiClient visitor;

	private ApiClient author;

	private ApiClient reader;

	private String questId;

	@BeforeEach
	void setUp() {
		visitor = new ApiClient(port);
		author = ApiClient.loggedIn(port, newUsername());
		reader = ApiClient.loggedIn(port, newUsername());
		questId = idOf(author.post("/api/quests", """
				{"title":"Como a matéria surge do nada?","type":"paradox","areas":["materia"]}"""));
	}

	@Test
	void anyoneReadsAContributionWithItsSourcesInOrder() {
		String second = "{\"url\":\"http://example.com/outro\"}";
		HttpResponse<String> created = contribute("abyss", "Texto com é e\\nquebra de linha", SOURCE + "," + second);
		assertThat(created.statusCode()).isEqualTo(201);

		HttpResponse<String> listed = list(visitor, "abyss");

		assertThat(listed.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<Map<String, Object>>read(listed.body(), "$.items[0]"))
			.isEqualTo(JsonPath.<Map<String, Object>>read(created.body(), "$"));
		assertThat(JsonPath.<List<String>>read(listed.body(), "$.items[0].sources[*].url"))
			.containsExactly("https://example.com/artigo", "http://example.com/outro");
		assertThat(JsonPath.<String>read(listed.body(), "$.items[0].body")).isEqualTo("Texto com é e\nquebra de linha");
		assertThat(listed.body()).doesNotContain("@example.com");
	}

	@ParameterizedTest
	@CsvSource({ "surface, 201", "orbit, 201", "deep_dive, 400", "abyss, 400" })
	void onlyTheDeepLevelsRequireASource(String level, int statusWithoutSource) {
		HttpResponse<String> withoutSource = contribute(level, "Texto com mais de vinte letras", "");

		assertThat(withoutSource.statusCode()).isEqualTo(statusWithoutSource);
		if (statusWithoutSource == 400) {
			assertThat(JsonPath.<String>read(withoutSource.body(), "$.errors.sources")).isNotBlank();
		}
		assertThat(contribute(level, "Texto com mais de vinte letras", SOURCE).statusCode()).isEqualTo(201);
	}

	@ParameterizedTest
	@EnumSource(Angle.class)
	void acceptsEveryAngleAllowedByTheDatabase(Angle angle) {
		assertThat(author.post(contributionsPath(), """
				{"depthLevel":"surface","angle":"%s","body":"Texto com mais de vinte letras"}""".formatted(angle.value())).statusCode())
			.isEqualTo(201);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			body           | {"depthLevel":"surface","angle":"math","body":"   "}
			body           | {"depthLevel":"surface","angle":"math","body":"a\\u0000b"}
			depthLevel     | {"angle":"math","body":"Texto com mais de vinte letras"}
			angle          | {"depthLevel":"surface","body":"Texto com mais de vinte letras"}
			sources[0].url | {"depthLevel":"surface","angle":"math","body":"Texto com mais de vinte letras","sources":[{"url":"javascript:alert(1)"}]}
			sources[0].url | {"depthLevel":"surface","angle":"math","body":"Texto com mais de vinte letras","sources":[{"url":"https://a b"}]}
			sources[0].url | {"depthLevel":"surface","angle":"math","body":"Texto com mais de vinte letras","sources":[{"title":"Sem link"}]}
			sources[0]     | {"depthLevel":"surface","angle":"math","body":"Texto com mais de vinte letras","sources":[null]}
			""")
	void rejectsInvalidFields(String field, String json) {
		HttpResponse<String> response = author.post(contributionsPath(), json);

		assertThat(response.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<Map<String, String>>read(response.body(), "$.errors")).containsKey(field);
	}

	@Test
	void answersNeedAtLeastTwentyCharacters() {
		HttpResponse<String> tooShort = contribute("surface", "oi" + " ".repeat(30), "");

		assertThat(tooShort.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<String>read(tooShort.body(), "$.errors.body")).isEqualTo("Escreva pelo menos 20 caracteres");
		assertThat(contribute("surface", "a".repeat(20), "").statusCode()).isEqualTo(201);
	}

	@Test
	void invalidIdsAnswerInPortuguese() {
		HttpResponse<String> path = visitor.get("/api/quests/abc");
		HttpResponse<String> query = visitor.get(contributionsPath() + "?level=abc");

		assertThat(path.statusCode()).isEqualTo(404);
		assertThat(JsonPath.<String>read(path.body(), "$.detail")).isEqualTo("Não encontramos o que você pediu");
		assertThat(query.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<String>read(query.body(), "$.detail")).doesNotContain("Failed");
	}

	@Test
	void enforcesTheMaximumLengths() {
		assertThat(contribute("surface", "a".repeat(20000), "").statusCode()).isEqualTo(201);
		assertThat(contribute("surface", "a".repeat(20001), "").statusCode()).isEqualTo(400);
		assertThat(contribute("surface", "Texto com mais de vinte letras", String.join(",", Collections.nCopies(10, SOURCE))).statusCode())
			.isEqualTo(201);
		assertThat(contribute("surface", "Texto com mais de vinte letras", String.join(",", Collections.nCopies(11, SOURCE))).statusCode())
			.isEqualTo(400);
	}

	@Test
	void writingRequiresLogin() {
		String id = idOf(contribute("surface", "Texto com mais de vinte letras", ""));
		ApiClient anonymous = new ApiClient(port).fetchCsrf();

		assertThat(anonymous.post(contributionsPath(), "{}").statusCode()).isEqualTo(401);
		assertThat(anonymous.put(reactionPath(id)).statusCode()).isEqualTo(401);
		assertThat(anonymous.delete(reactionPath(id)).statusCode()).isEqualTo(401);
	}

	@Test
	void theQuestShowsHowManyContributionsEachLevelHas() {
		contribute("surface", "Texto com mais de vinte letras", "");
		contribute("surface", "Texto com mais de vinte letras", "");
		contribute("abyss", "Texto com mais de vinte letras", SOURCE);
		hide("contributions", idOf(contribute("orbit", "Texto com mais de vinte letras", "")));

		String quest = visitor.get("/api/quests/" + questId).body();

		assertThat(JsonPath.<Map<String, Integer>>read(quest, "$.contributionCounts"))
			.isEqualTo(Map.of("surface", 2, "orbit", 0, "deep_dive", 0, "abyss", 1));
	}

	@Test
	void reactingTwiceCountsOnceAndCanBeUndone() {
		String id = idOf(contribute("surface", "Texto com mais de vinte letras", ""));

		assertReaction(reader.put(reactionPath(id)), 1, true);
		assertReaction(reader.put(reactionPath(id)), 1, true);
		assertThat(JsonPath.<Boolean>read(list(reader, "surface").body(), "$.items[0].reactedByMe")).isTrue();
		assertThat(JsonPath.<Boolean>read(list(author, "surface").body(), "$.items[0].reactedByMe")).isFalse();
		assertThat(JsonPath.<Boolean>read(list(visitor, "surface").body(), "$.items[0].reactedByMe")).isFalse();

		assertReaction(reader.delete(reactionPath(id)), 0, false);
		assertReaction(reader.delete(reactionPath(id)), 0, false);
	}

	@Test
	void simultaneousReactionsFromOnePersonCountOnce() throws Exception {
		String id = idOf(contribute("surface", "Texto com mais de vinte letras", ""));
		List<Callable<HttpResponse<String>>> clicks = Collections.nCopies(8, () -> reader.put(reactionPath(id)));

		try (ExecutorService threads = Executors.newFixedThreadPool(8)) {
			for (Future<HttpResponse<String>> click : threads.invokeAll(clicks)) {
				assertThat(click.get().statusCode()).isEqualTo(200);
			}
		}

		assertThat(JsonPath.<Integer>read(list(visitor, "surface").body(), "$.items[0].thinkCount")).isEqualTo(1);
	}

	@Test
	void authorsCannotReactToTheirOwnContribution() {
		String id = idOf(contribute("surface", "Texto com mais de vinte letras", ""));

		assertThat(author.put(reactionPath(id)).statusCode()).isEqualTo(403);
		assertThat(JsonPath.<Integer>read(list(visitor, "surface").body(), "$.items[0].thinkCount")).isZero();
	}

	@Test
	void updatedAtChangesOnlyWithTheContent() {
		String id = idOf(contribute("surface", "Texto com mais de vinte letras", ""));
		String original = updatedAt(id);

		reader.put(reactionPath(id));
		assertThat(updatedAt(id)).isEqualTo(original);

		jdbc.sql("UPDATE contributions SET body = 'Outro texto' WHERE id = ?").param(UUID.fromString(id)).update();
		assertThat(updatedAt(id)).isNotEqualTo(original);
	}

	@Test
	void pagesFromMostToLeastThoughtProvokingWithinTheLevel() {
		List<String> created = new ArrayList<>();
		for (int i = 0; i < 25; i++) {
			created.add(idOf(contribute("surface", "Texto com mais de vinte letras " + i, "")));
		}
		contribute("orbit", "Outro nível com mais de vinte letras", "");
		setThinkCount(created.get(3), 10);
		setThinkCount(created.get(7), 5);
		List<String> expected = new ArrayList<>(created.reversed());
		expected.remove(created.get(3));
		expected.remove(created.get(7));
		expected.addFirst(created.get(7));
		expected.addFirst(created.get(3));

		String firstPage = list(visitor, "surface").body();
		assertThat(idsIn(firstPage)).isEqualTo(expected.subList(0, 20));

		String secondPage = visitor
			.get(contributionsPath() + "?level=surface&cursor=" + JsonPath.read(firstPage, "$.nextCursor"))
			.body();
		assertThat(idsIn(secondPage)).isEqualTo(expected.subList(20, 25));
		assertThat(JsonPath.<Object>read(secondPage, "$.nextCursor")).isNull();
	}

	@ParameterizedTest
	@CsvSource({ "''", "?level=inexistente", "?level=surface&cursor=abc", "?level=surface&cursor=1_abc" })
	void rejectsInvalidParameters(String query) {
		assertThat(visitor.get(contributionsPath() + query).statusCode()).isEqualTo(400);
	}

	@Test
	void hiddenContributionsDisappearAndCannotReceiveReactions() {
		String id = idOf(contribute("surface", "Texto com mais de vinte letras", ""));
		hide("contributions", id);

		assertThat(idsIn(list(visitor, "surface").body())).isEmpty();
		assertThat(reader.put(reactionPath(id)).statusCode()).isEqualTo(404);
	}

	@Test
	void aHiddenQuestClosesItsContributions() {
		String id = idOf(contribute("surface", "Texto com mais de vinte letras", ""));
		hide("quests", questId);

		assertThat(list(visitor, "surface").statusCode()).isEqualTo(404);
		assertThat(contribute("surface", "Texto com mais de vinte letras", "").statusCode()).isEqualTo(404);
		assertThat(reader.put(reactionPath(id)).statusCode()).isEqualTo(404);
	}

	private static String newUsername() {
		return "c_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

	private String contributionsPath() {
		return "/api/quests/" + questId + "/contributions";
	}

	private static String reactionPath(String contributionId) {
		return "/api/contributions/" + contributionId + "/reaction";
	}

	private HttpResponse<String> contribute(String level, String body, String sources) {
		return author.post(contributionsPath(), """
				{"depthLevel":"%s","angle":"physics","body":"%s","sources":[%s]}""".formatted(level, body, sources));
	}

	private HttpResponse<String> list(ApiClient client, String level) {
		return client.get(contributionsPath() + "?level=" + level);
	}

	private static void assertReaction(HttpResponse<String> response, int thinkCount, boolean reactedByMe) {
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<Integer>read(response.body(), "$.thinkCount")).isEqualTo(thinkCount);
		assertThat(JsonPath.<Boolean>read(response.body(), "$.reactedByMe")).isEqualTo(reactedByMe);
	}

	private void hide(String table, String id) {
		jdbc.sql("UPDATE " + table + " SET hidden_at = now() WHERE id = ?").param(UUID.fromString(id)).update();
	}

	private void setThinkCount(String id, int count) {
		jdbc.sql("UPDATE contributions SET think_count = ? WHERE id = ?")
			.param(count)
			.param(UUID.fromString(id))
			.update();
	}

	private String updatedAt(String id) {
		return jdbc.sql("SELECT updated_at::text FROM contributions WHERE id = ?")
			.param(UUID.fromString(id))
			.query(String.class)
			.single();
	}

	private static String idOf(HttpResponse<String> response) {
		return JsonPath.read(response.body(), "$.id");
	}

	private static List<String> idsIn(String page) {
		return JsonPath.read(page, "$.items[*].id");
	}

}
