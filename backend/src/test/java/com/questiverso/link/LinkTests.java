package com.questiverso.link;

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
class LinkTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	private ApiClient visitor;

	private ApiClient author;

	private ApiClient other;

	private String zero;

	private String nothing;

	@BeforeEach
	void setUp() {
		visitor = new ApiClient(port);
		author = ApiClient.loggedIn(port, newUsername());
		other = ApiClient.loggedIn(port, newUsername());
		zero = quest(author, "Como 0 pode ser nada?");
		nothing = quest(other, "O que é o nada na física?");
	}

	@Test
	void anyoneLoggedInOpensAWormholeAndEveryoneSeesBothSides() {
		HttpResponse<String> created = other.post(links(zero), link(nothing, "leads_to"));

		assertThat(created.statusCode()).isEqualTo(201);
		assertThat(JsonPath.<String>read(created.body(), "$.quest.id")).isEqualTo(nothing);
		assertThat(JsonPath.<Boolean>read(created.body(), "$.removable")).isTrue();

		String fromZero = visitor.get(links(zero)).body();
		assertThat(JsonPath.<List<String>>read(fromZero, "$.outgoing[*].quest.id")).containsExactly(nothing);
		assertThat(JsonPath.<String>read(fromZero, "$.outgoing[0].relation")).isEqualTo("leads_to");
		assertThat(JsonPath.<String>read(fromZero, "$.outgoing[0].quest.title")).isEqualTo("O que é o nada na física?");
		assertThat(JsonPath.<Boolean>read(fromZero, "$.outgoing[0].removable")).isFalse();
		assertThat(JsonPath.<List<Object>>read(fromZero, "$.incoming")).isEmpty();
		assertThat(JsonPath.<List<String>>read(visitor.get(links(nothing)).body(), "$.incoming[*].quest.id"))
			.containsExactly(zero);
	}

	@Test
	void theSamePairIsLinkedOnlyOnceInEitherDirection() {
		other.post(links(zero), link(nothing, "related"));

		HttpResponse<String> again = author.post(links(zero), link(nothing, "leads_to"));
		HttpResponse<String> reverse = author.post(links(nothing), link(zero, "related"));

		assertThat(again.statusCode()).isEqualTo(409);
		assertThat(JsonPath.<String>read(again.body(), "$.errors.to")).isEqualTo("Essas quests já estão ligadas");
		assertThat(reverse.statusCode()).isEqualTo(409);
	}

	@Test
	void aLinkNeedsAnotherVisibleQuestAndAKnownRelation() {
		assertThat(error(author.post(links(zero), link(zero, "related")), "to")).isEqualTo("Escolha outra quest");
		assertThat(error(author.post(links(zero), link(UUID.randomUUID().toString(), "related")), "to"))
			.isEqualTo("Quest de destino não encontrada");
		assertThat(error(author.post(links(zero), "{\"relation\":\"related\"}"), "to")).isNotBlank();
		assertThat(error(author.post(links(zero), "{\"to\":\"%s\"}".formatted(nothing)), "relation")).isNotBlank();
		assertThat(author.post(links(zero), link(nothing, "inventada")).statusCode()).isEqualTo(400);
		assertThat(author.post(links(UUID.randomUUID().toString()), link(nothing, "related")).statusCode())
			.isEqualTo(404);
		assertThat(new ApiClient(port).fetchCsrf().post(links(zero), link(nothing, "related")).statusCode())
			.isEqualTo(401);
	}

	@Test
	void theLinkCreatorOrTheQuestAuthorRemovesIt() {
		ApiClient stranger = ApiClient.loggedIn(port, newUsername());
		String third = quest(other, "O que é o vácuo quântico?");
		other.post(links(zero), link(nothing, "leads_to"));
		other.post(links(zero), link(third, "related"));

		HttpResponse<String> refused = stranger.delete(links(zero) + "/" + nothing);

		assertThat(refused.statusCode()).isEqualTo(403);
		assertThat(JsonPath.<String>read(refused.body(), "$.detail"))
			.isEqualTo("Só quem criou a ligação ou a quest pode removê-la");
		assertThat(JsonPath.<Boolean>read(author.get(links(zero)).body(), "$.outgoing[0].removable")).isTrue();
		assertThat(other.delete(links(zero) + "/" + nothing).statusCode()).isEqualTo(204);
		assertThat(author.delete(links(zero) + "/" + third).statusCode()).isEqualTo(204);
		assertThat(author.delete(links(zero) + "/" + third).statusCode()).isEqualTo(404);
		assertThat(JsonPath.<List<Object>>read(visitor.get(links(zero)).body(), "$.outgoing")).isEmpty();
	}

	@Test
	void deletedOrHiddenQuestsLeaveTheWormholes() {
		String hidden = quest(other, "Uma quest que a moderação escondeu");
		other.post(links(zero), link(nothing, "leads_to"));
		other.post(links(zero), link(hidden, "related"));

		other.delete("/api/quests/" + nothing);
		jdbc.sql("UPDATE quests SET hidden_at = now() WHERE id = ?").param(UUID.fromString(hidden)).update();

		assertThat(JsonPath.<List<Object>>read(visitor.get(links(zero)).body(), "$.outgoing")).isEmpty();
		assertThat(visitor.get(links(nothing)).statusCode()).isEqualTo(404);
		assertThat(error(author.post(links(zero), link(hidden, "related")), "to"))
			.isEqualTo("Quest de destino não encontrada");
		assertThat(JsonPath.<List<String>>read(visitor.get(map(zero, 2)).body(), "$.nodes[*].id"))
			.containsExactly(zero);
	}

	@Test
	void theMapWalksTheGraphInBothDirectionsUpToTheChosenDistance() {
		String vacuum = quest(other, "O que é o vácuo quântico?");
		String matter = quest(other, "Como a matéria surge do nada?");
		String far = quest(other, "Uma quest a três saltos");
		author.post(links(matter), link(vacuum, "leads_to"));
		author.post(links(vacuum), link(nothing, "leads_to"));
		author.post(links(nothing), link(zero, "prerequisite"));
		author.post(links(far), link(matter, "related"));

		String near = visitor.get(map(zero, 2)).body();

		assertThat(JsonPath.<List<String>>read(near, "$.nodes[*].id")).containsExactly(zero, nothing, vacuum);
		assertThat(JsonPath.<List<Integer>>read(near, "$.nodes[*].distance")).containsExactly(0, 1, 2);
		assertThat(JsonPath.<List<Map<String, String>>>read(near, "$.edges")).hasSize(2);
		assertThat(JsonPath.<List<String>>read(visitor.get(map(zero, 3)).body(), "$.nodes[*].id"))
			.containsExactly(zero, nothing, vacuum, matter);
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/quests/" + zero + "/map").body(), "$.nodes[*].id"))
			.hasSize(3);
		assertThat(error(visitor.get(map(zero, 4)), "depth")).isEqualTo("Use de 1 a 3 saltos");
		assertThat(visitor.get(map(UUID.randomUUID().toString(), 1)).statusCode()).isEqualTo(404);
	}

	@Test
	void questsAreFoundByAnyPartOfTheTitle() {
		String marker = UUID.randomUUID().toString().substring(0, 8);
		String found = quest(author, "Por que o Céu é azul %s?".formatted(marker));
		quest(author, "Outra pergunta %s?".formatted(marker));
		quest(author, "Cem por cento_%s?".formatted(marker));

		assertThat(JsonPath.<List<String>>read(visitor.get("/api/quests?q=c%C3%A9u+%C3%A9+AZUL+" + marker).body(),
				"$.items[*].id")).containsExactly(found);
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/quests?q=" + marker).body(), "$.items")).hasSize(3);
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/quests?q=%25" + marker).body(), "$.items")).isEmpty();
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/quests?q=_" + marker).body(), "$.items")).hasSize(1);
		assertThat(error(visitor.get("/api/quests?q=" + "a".repeat(101)), "q")).isNotBlank();
	}

	private String quest(ApiClient client, String title) {
		return JsonPath.read(client.post("/api/quests", """
				{"title":"%s","type":"how_why","areas":["materia"]}""".formatted(title)).body(), "$.id");
	}

	private static String links(String questId) {
		return "/api/quests/" + questId + "/links";
	}

	private static String map(String questId, int depth) {
		return "/api/quests/" + questId + "/map?depth=" + depth;
	}

	private static String link(String to, String relation) {
		return "{\"to\":\"%s\",\"relation\":\"%s\"}".formatted(to, relation);
	}

	private static String newUsername() {
		return "l_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

	private static String error(HttpResponse<String> response, String field) {
		assertThat(response.statusCode()).isEqualTo(400);
		return JsonPath.read(response.body(), "$.errors." + field);
	}

}
