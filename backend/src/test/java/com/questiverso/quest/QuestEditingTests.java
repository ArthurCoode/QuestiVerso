package com.questiverso.quest;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
class QuestEditingTests {

	private static final String ORIGINAL = """
			{"title":"Como a matéria surge do nada?","context":"Antes","type":"paradox","areas":["materia"]}""";

	private static final String EDITED = """
			{"title":"De onde vem a matéria do universo?","context":"Depois","type":"frontier",
			 "areas":["universo","tempo"]}""";

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	private ApiClient visitor;

	private ApiClient author;

	private ApiClient other;

	private String questId;

	@BeforeEach
	void setUp() {
		visitor = new ApiClient(port);
		author = ApiClient.loggedIn(port, newUsername());
		other = ApiClient.loggedIn(port, newUsername());
		questId = JsonPath.read(author.post("/api/quests", ORIGINAL).body(), "$.id");
	}

	@Test
	void theAuthorEditsEverythingAndTheQuestShowsItWasEdited() {
		assertThat(JsonPath.<Object>read(visitor.get(path()).body(), "$.editedAt")).isNull();

		HttpResponse<String> edited = author.put(path(), EDITED);

		assertThat(edited.statusCode()).isEqualTo(200);
		String opened = visitor.get(path()).body();
		assertThat(opened).isEqualTo(edited.body());
		assertThat(JsonPath.<String>read(opened, "$.title")).isEqualTo("De onde vem a matéria do universo?");
		assertThat(JsonPath.<String>read(opened, "$.context")).isEqualTo("Depois");
		assertThat(JsonPath.<String>read(opened, "$.type")).isEqualTo("frontier");
		assertThat(JsonPath.<List<String>>read(opened, "$.areas[*].slug")).containsExactly("tempo", "universo");
		assertThat(JsonPath.<String>read(opened, "$.editedAt")).isNotNull();
		assertThat(JsonPath.<List<Object>>read(visitor.get("/api/quests").body(),
				"$.items[?(@.id == '%s')].editedAt".formatted(questId))).hasSize(1).doesNotContainNull();
	}

	@Test
	void savingWithoutChangesDoesNotMarkTheQuestAsEdited() {
		assertThat(author.put(path(), ORIGINAL).statusCode()).isEqualTo(200);

		assertThat(JsonPath.<Object>read(visitor.get(path()).body(), "$.editedAt")).isNull();
	}

	@Test
	void onlyTheAuthorEditsOrDeletes() {
		HttpResponse<String> editing = other.put(path(), EDITED);
		HttpResponse<String> deleting = other.delete(path());

		assertThat(editing.statusCode()).isEqualTo(403);
		assertThat(JsonPath.<String>read(editing.body(), "$.detail")).isEqualTo("Só quem criou a quest pode editá-la");
		assertThat(deleting.statusCode()).isEqualTo(403);
		assertThat(JsonPath.<String>read(deleting.body(), "$.detail")).isEqualTo("Só quem criou a quest pode apagá-la");
		ApiClient anonymous = new ApiClient(port).fetchCsrf();
		assertThat(anonymous.put(path(), EDITED).statusCode()).isEqualTo(401);
		assertThat(anonymous.delete(path()).statusCode()).isEqualTo(401);
		assertThat(JsonPath.<String>read(visitor.get(path()).body(), "$.title")).isEqualTo("Como a matéria surge do nada?");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			title | {"title":"Curta?","type":"paradox","areas":["materia"]}
			type  | {"title":"Como a matéria surge do nada?","areas":["materia"]}
			areas | {"title":"Como a matéria surge do nada?","type":"paradox","areas":[]}
			areas | {"title":"Como a matéria surge do nada?","type":"paradox","areas":["inexistente"]}
			""")
	void editingFollowsTheCreationRules(String field, String json) {
		HttpResponse<String> response = author.put(path(), json);

		assertThat(response.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<Object>read(response.body(), "$.errors." + field)).isNotNull();
	}

	@Test
	void aDeletedQuestDisappearsWithItsAnswersButStaysInTheDatabase() {
		String contributions = path() + "/contributions";
		String answer = JsonPath.read(other.post(contributions, """
				{"depthLevel":"surface","angle":"analogy","body":"Uma resposta com vinte letras"}""").body(), "$.id");

		assertThat(author.delete(path()).statusCode()).isEqualTo(204);

		assertThat(visitor.get(path()).statusCode()).isEqualTo(404);
		assertThat(visitor.get("/api/quests").body()).doesNotContain(questId);
		assertThat(visitor.get(contributions + "?level=surface").statusCode()).isEqualTo(404);
		assertThat(other.post(contributions, """
				{"depthLevel":"surface","angle":"analogy","body":"Outra resposta com vinte letras"}""").statusCode()).isEqualTo(404);
		assertThat(author.put("/api/contributions/" + answer + "/reaction").statusCode()).isEqualTo(404);
		assertThat(author.put(path(), EDITED).statusCode()).isEqualTo(404);
		assertThat(author.delete(path()).statusCode()).isEqualTo(404);
		assertThat(jdbc.sql("SELECT deleted_at IS NOT NULL AND hidden_at IS NULL FROM quests WHERE id = ?")
			.param(UUID.fromString(questId))
			.query(Boolean.class)
			.single()).isTrue();
	}

	@Test
	void aQuestHiddenByModerationCannotBeEditedOrDeleted() {
		jdbc.sql("UPDATE quests SET hidden_at = now() WHERE id = ?").param(UUID.fromString(questId)).update();

		assertThat(author.put(path(), EDITED).statusCode()).isEqualTo(404);
		assertThat(author.delete(path()).statusCode()).isEqualTo(404);
	}

	private String path() {
		return "/api/quests/" + questId;
	}

	private static String newUsername() {
		return "e_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

}
