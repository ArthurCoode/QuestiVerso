package com.questiverso.quest;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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
class QuestTests {

	private static final String TITLE = "Como a matéria surge do nada?";

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	private ApiClient visitor;

	private ApiClient author;

	private String username;

	@BeforeEach
	void setUp() {
		jdbc.sql("DELETE FROM quests").update();
		visitor = new ApiClient(port);
		username = "q_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
		author = logIn(username);
	}

	@Test
	void aLoggedInUserCreatesAQuestThatAnyoneCanRead() {
		HttpResponse<String> created = create(author, TITLE, "paradox", "\"universo\", \"materia\"");
		assertThat(created.statusCode()).isEqualTo(201);

		HttpResponse<String> opened = visitor.get("/api/quests/" + idOf(created));

		assertThat(opened.statusCode()).isEqualTo(200);
		assertThat(opened.body()).isEqualTo(created.body()).doesNotContain("@example.com");
		assertThat(JsonPath.<String>read(opened.body(), "$.title")).isEqualTo(TITLE);
		assertThat(JsonPath.<String>read(opened.body(), "$.type")).isEqualTo("paradox");
		assertThat(JsonPath.<String>read(opened.body(), "$.author.username")).isEqualTo(username);
		assertThat(JsonPath.<List<String>>read(opened.body(), "$.areas[*].slug")).containsExactly("materia", "universo");
		assertThat(visitor.sessionCookie()).as("reading does not open a session").isNull();
	}

	@Test
	void creatingRequiresLogin() {
		assertThat(create(new ApiClient(port).fetchCsrf(), TITLE, "paradox", "\"universo\"").statusCode())
			.isEqualTo(401);
	}

	@Test
	void ignoresAuthorAndBadgeSentByTheClient() {
		HttpResponse<String> created = author.post("/api/quests", """
				{"title":"%s","type":"frontier","areas":["tempo"],"statusBadge":"consensus","authorId":"%s"}
				""".formatted(TITLE, UUID.randomUUID()));

		assertThat(created.statusCode()).isEqualTo(201);
		assertThat(JsonPath.<String>read(created.body(), "$.author.username")).isEqualTo(username);
		assertThat(jdbc.sql("SELECT count(*) FROM quests WHERE status_badge IS NULL").query(Long.class).single())
			.isEqualTo(1);
	}

	@ParameterizedTest
	@EnumSource(QuestType.class)
	void acceptsEveryTypeAllowedByTheDatabase(QuestType type) {
		assertThat(create(author, TITLE, type.value(), "\"mente\"").statusCode()).isEqualTo(201);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			title   | {"title":"   Curto     ","type":"paradox","areas":["tempo"]}
			title   | {"title":"Um título com\\u0000 nulo","type":"paradox","areas":["tempo"]}
			title   | {"type":"paradox","areas":["tempo"]}
			context | {"title":"Um título válido","context":"a\\u0000b","type":"paradox","areas":["tempo"]}
			type    | {"title":"Um título válido","areas":["tempo"]}
			areas   | {"title":"Um título válido","type":"paradox"}
			areas   | {"title":"Um título válido","type":"paradox","areas":[]}
			areas   | {"title":"Um título válido","type":"paradox","areas":["inexistente"]}
			areas   | {"title":"Um título válido","type":"paradox","areas":[null]}
			areas   | {"title":"Um título válido","type":"paradox","areas":["tempo","mente","materia","universo"]}
			""")
	void rejectsInvalidFields(String field, String json) {
		HttpResponse<String> response = author.post("/api/quests", json);

		assertThat(response.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<String>read(response.body(), "$.errors." + field)).isNotBlank();
	}

	@Test
	void enforcesTheMaximumLengths() {
		assertThat(create(author, "a".repeat(200), "paradox", "\"tempo\"").statusCode()).isEqualTo(201);
		assertThat(create(author, "a".repeat(201), "paradox", "\"tempo\"").statusCode()).isEqualTo(400);
		assertThat(createWithContext("linha 1\\nlinha 2" + "b".repeat(4985)).statusCode()).isEqualTo(201);
		assertThat(createWithContext("b".repeat(5001)).statusCode()).isEqualTo(400);
	}

	@Test
	void rejectsAnUnknownType() {
		assertThat(create(author, TITLE, "inexistente", "\"tempo\"").statusCode()).isEqualTo(400);
	}

	@Test
	void pagesFromNewestToOldestWithoutRepeatingWhenAQuestIsPublishedMeanwhile() {
		List<String> newestFirst = new ArrayList<>();
		for (int i = 0; i < 25; i++) {
			newestFirst.addFirst(idOf(create(author, TITLE + " " + i, "paradox", "\"tempo\"")));
		}

		String firstPage = visitor.get("/api/quests").body();
		assertThat(idsIn(firstPage)).isEqualTo(newestFirst.subList(0, 20));

		create(author, "Publicada durante a leitura", "paradox", "\"tempo\"");
		String secondPage = visitor.get("/api/quests?cursor=" + JsonPath.read(firstPage, "$.nextCursor")).body();
		assertThat(idsIn(secondPage)).isEqualTo(newestFirst.subList(20, 25));
		assertThat(JsonPath.<Object>read(secondPage, "$.nextCursor")).isNull();
	}

	@Test
	void aFullLastPageHasNoNextCursor() {
		for (int i = 0; i < 20; i++) {
			create(author, TITLE + " " + i, "paradox", "\"tempo\"");
		}

		String page = visitor.get("/api/quests").body();

		assertThat(idsIn(page)).hasSize(20);
		assertThat(JsonPath.<Object>read(page, "$.nextCursor")).isNull();
	}

	@Test
	void filtersByAreaAndType() {
		String paradoxInTime = idOf(create(author, TITLE, "paradox", "\"tempo\", \"mente\""));
		String whatIfInTime = idOf(create(author, TITLE, "what_if", "\"tempo\""));
		String paradoxInMath = idOf(create(author, TITLE, "paradox", "\"matematica\""));

		assertThat(idsIn(visitor.get("/api/quests?area=tempo").body())).containsExactly(whatIfInTime, paradoxInTime);
		assertThat(idsIn(visitor.get("/api/quests?type=paradox").body())).containsExactly(paradoxInMath, paradoxInTime);
		assertThat(idsIn(visitor.get("/api/quests?area=tempo&type=paradox").body())).containsExactly(paradoxInTime);
	}

	@ParameterizedTest
	@CsvSource({ "area=inexistente", "area=%00", "type=inexistente", "cursor=inexistente" })
	void rejectsInvalidFilters(String filter) {
		assertThat(visitor.get("/api/quests?" + filter).statusCode()).isEqualTo(400);
	}

	@Test
	void hiddenQuestsDisappear() {
		String id = idOf(create(author, TITLE, "paradox", "\"tempo\""));
		jdbc.sql("UPDATE quests SET hidden_at = now()").update();

		assertThat(visitor.get("/api/quests/" + id).statusCode()).isEqualTo(404);
		assertThat(idsIn(visitor.get("/api/quests").body())).isEmpty();
	}

	@Test
	void unknownQuestIsNotFound() {
		assertThat(visitor.get("/api/quests/" + UUID.randomUUID()).statusCode()).isEqualTo(404);
	}

	@Test
	void listsTheAreas() {
		HttpResponse<String> response = visitor.get("/api/areas");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<List<String>>read(response.body(), "$[*].slug")).hasSize(6).contains("historia-ciencia");
	}

	private ApiClient logIn(String username) {
		ApiClient client = new ApiClient(port).fetchCsrf();
		client.post("/api/auth/register", """
				{"username":"%s","email":"%s@example.com","password":"uma senha bem longa","displayName":"Ana",
				 "birthDate":"1990-05-20"}""".formatted(username, username));
		assertThat(client.post("/api/auth/login", """
				{"email":"%s@example.com","password":"uma senha bem longa"}""".formatted(username)).statusCode())
			.isEqualTo(200);
		return client.fetchCsrf();
	}

	private static HttpResponse<String> create(ApiClient client, String title, String type, String areas) {
		return client.post("/api/quests", """
				{"title":"%s","type":"%s","areas":[%s]}""".formatted(title, type, areas));
	}

	private HttpResponse<String> createWithContext(String context) {
		return author.post("/api/quests", """
				{"title":"%s","context":"%s","type":"paradox","areas":["tempo"]}""".formatted(TITLE, context));
	}

	private static String idOf(HttpResponse<String> response) {
		return JsonPath.read(response.body(), "$.id");
	}

	private static List<String> idsIn(String page) {
		return JsonPath.read(page, "$.items[*].id");
	}

}
