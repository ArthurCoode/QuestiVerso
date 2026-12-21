package com.questiverso.contribution;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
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
class ContributionEditingTests {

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
		questId = JsonPath.read(author.post("/api/quests", """
				{"title":"Como a matéria surge do nada?","type":"paradox","areas":["materia"]}""").body(), "$.id");
	}

	@Test
	void theAuthorEditsTheTextAngleAndSourcesAndKeepsTheReactions() {
		String id = contribute("abyss", SOURCE);
		reader.put(reactionPath(id));

		HttpResponse<String> edited = author.put(path(id), """
				{"angle":"math","body":"Texto novo com mais de vinte letras","sources":[{"url":"https://example.org/novo"}]}""");

		assertThat(edited.statusCode()).isEqualTo(200);
		String listed = visitor.get(listPath("abyss")).body();
		assertThat(JsonPath.<String>read(listed, "$.items[0].body")).isEqualTo("Texto novo com mais de vinte letras");
		assertThat(JsonPath.<String>read(listed, "$.items[0].angle")).isEqualTo("math");
		assertThat(JsonPath.<List<String>>read(listed, "$.items[0].sources[*].url"))
			.containsExactly("https://example.org/novo");
		assertThat(JsonPath.<Integer>read(listed, "$.items[0].thinkCount")).isEqualTo(1);
		assertThat(JsonPath.<String>read(listed, "$.items[0].editedAt")).isNotNull();
		assertThat(jdbc.sql("SELECT count(*) FROM sources WHERE contribution_id = ?")
			.param(UUID.fromString(id))
			.query(Long.class)
			.single()).isEqualTo(1);
	}

	@Test
	void theLevelNeverChanges() {
		String id = contribute("surface", "");

		author.put(path(id), """
				{"depthLevel":"orbit","angle":"math","body":"Texto novo com mais de vinte letras"}""");

		assertThat(JsonPath.<List<String>>read(visitor.get(listPath("surface")).body(), "$.items[*].id"))
			.containsExactly(id);
		assertThat(JsonPath.<List<String>>read(visitor.get(listPath("orbit")).body(), "$.items")).isEmpty();
	}

	@Test
	void savingWithoutChangesDoesNotMarkTheAnswerAsEdited() {
		String id = contribute("deep_dive", SOURCE);

		assertThat(author.put(path(id), """
				{"angle":"physics","body":"Texto com mais de vinte letras","sources":[%s]}""".formatted(SOURCE)).statusCode()).isEqualTo(200);

		assertThat(JsonPath.<Object>read(visitor.get(listPath("deep_dive")).body(), "$.items[0].editedAt")).isNull();
	}

	@Test
	void deepLevelsStillNeedASourceAndTheTextIsValidated() {
		String deep = contribute("deep_dive", SOURCE);
		String surface = contribute("surface", "");

		HttpResponse<String> withoutSource = author.put(path(deep), """
				{"angle":"physics","body":"Texto com mais de vinte letras"}""");
		HttpResponse<String> blank = author.put(path(surface), """
				{"angle":"physics","body":"   "}""");

		assertThat(withoutSource.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<Map<String, String>>read(withoutSource.body(), "$.errors")).containsKey("sources");
		assertThat(blank.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<Map<String, String>>read(blank.body(), "$.errors")).containsKey("body");
	}

	@Test
	void onlyTheAuthorEditsOrDeletes() {
		String id = contribute("surface", "");

		HttpResponse<String> editing = reader.put(path(id), """
				{"angle":"math","body":"Invasão de uma resposta alheia"}""");
		HttpResponse<String> deleting = reader.delete(path(id));

		assertThat(editing.statusCode()).isEqualTo(403);
		assertThat(JsonPath.<String>read(editing.body(), "$.detail"))
			.isEqualTo("Só quem escreveu a resposta pode editá-la");
		assertThat(deleting.statusCode()).isEqualTo(403);
		assertThat(JsonPath.<String>read(deleting.body(), "$.detail"))
			.isEqualTo("Só quem escreveu a resposta pode apagá-la");
		ApiClient anonymous = new ApiClient(port).fetchCsrf();
		assertThat(anonymous.put(path(id), "{}").statusCode()).isEqualTo(401);
		assertThat(anonymous.delete(path(id)).statusCode()).isEqualTo(401);
		assertThat(JsonPath.<String>read(visitor.get(listPath("surface")).body(), "$.items[0].body")).isEqualTo("Texto com mais de vinte letras");
	}

	@Test
	void authorsAreToldWhyTheyCannotReactToTheirOwnAnswer() {
		HttpResponse<String> response = author.put(reactionPath(contribute("surface", "")));

		assertThat(response.statusCode()).isEqualTo(403);
		assertThat(JsonPath.<String>read(response.body(), "$.detail"))
			.isEqualTo("Você não pode reagir à sua própria resposta");
	}

	@Test
	void aDeletedAnswerLeavesTheListsAndCountsButStaysInTheDatabase() {
		String id = contribute("surface", "");
		contribute("surface", "");

		assertThat(author.delete(path(id)).statusCode()).isEqualTo(204);

		assertThat(JsonPath.<List<String>>read(visitor.get(listPath("surface")).body(), "$.items[*].id"))
			.doesNotContain(id)
			.hasSize(1);
		assertThat(JsonPath.<Integer>read(visitor.get("/api/quests/" + questId).body(), "$.contributionCounts.surface"))
			.isEqualTo(1);
		assertThat(reader.put(reactionPath(id)).statusCode()).isEqualTo(404);
		assertThat(author.put(path(id), "{\"angle\":\"math\",\"body\":\"Volta\"}").statusCode()).isEqualTo(404);
		assertThat(author.delete(path(id)).statusCode()).isEqualTo(404);
		assertThat(jdbc.sql("SELECT deleted_at IS NOT NULL FROM contributions WHERE id = ?")
			.param(UUID.fromString(id))
			.query(Boolean.class)
			.single()).isTrue();
	}

	private String contribute(String level, String sources) {
		return JsonPath.read(author.post("/api/quests/" + questId + "/contributions", """
				{"depthLevel":"%s","angle":"physics","body":"Texto com mais de vinte letras","sources":[%s]}""".formatted(level, sources))
			.body(), "$.id");
	}

	private String listPath(String level) {
		return "/api/quests/" + questId + "/contributions?level=" + level;
	}

	private static String path(String id) {
		return "/api/contributions/" + id;
	}

	private static String reactionPath(String id) {
		return "/api/contributions/" + id + "/reaction";
	}

	private static String newUsername() {
		return "d_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

}
