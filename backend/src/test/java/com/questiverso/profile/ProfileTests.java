package com.questiverso.profile;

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
class ProfileTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	private ApiClient visitor;

	private String anaName;

	private ApiClient ana;

	private String biaName;

	private ApiClient bia;

	@BeforeEach
	void setUp() {
		visitor = new ApiClient(port);
		anaName = newUsername();
		ana = ApiClient.loggedIn(port, anaName);
		biaName = newUsername();
		bia = ApiClient.loggedIn(port, biaName);
	}

	@Test
	void aProfileShowsWhoThePersonIsAndWhatTheyWrote() {
		String quest = quest(ana, "Como 0 pode ser nada?");
		String other = quest(bia, "O que é o nada na física?");
		answer(ana, other, "Uma resposta da Ana com vinte letras");
		String hidden = quest(ana, "Uma quest que a moderação escondeu");
		jdbc.sql("UPDATE quests SET hidden_at = now() WHERE id = ?").param(UUID.fromString(hidden)).update();

		String profile = visitor.get(user(anaName.toUpperCase())).body();

		assertThat(JsonPath.<String>read(profile, "$.username")).isEqualTo(anaName);
		assertThat(JsonPath.<Object>read(profile, "$.bio")).isNull();
		assertThat(JsonPath.<Integer>read(profile, "$.counts.quests")).isEqualTo(1);
		assertThat(JsonPath.<Integer>read(profile, "$.counts.answers")).isEqualTo(1);
		assertThat(JsonPath.<Boolean>read(profile, "$.followedByMe")).isFalse();
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/quests?author=" + anaName).body(), "$.items[*].id"))
			.containsExactly(quest);
		String biaQuests = visitor.get("/api/quests?author=" + biaName).body();
		assertThat(JsonPath.<Integer>read(biaQuests, "$.items[0].contributionCounts.surface")).isEqualTo(1);
		assertThat(JsonPath.<Integer>read(biaQuests, "$.items[0].contributionCounts.abyss")).isZero();
		String answers = visitor.get(user(anaName) + "/contributions").body();
		assertThat(JsonPath.<List<String>>read(answers, "$.items[*].contribution.body"))
			.containsExactly("Uma resposta da Ana com vinte letras");
		assertThat(JsonPath.<String>read(answers, "$.items[0].quest.title")).isEqualTo("O que é o nada na física?");
		assertThat(visitor.get(user("ninguem_" + UUID.randomUUID().toString().substring(0, 6))).statusCode())
			.isEqualTo(404);
		assertThat(visitor.get("/api/quests?author=ninguem_x1").statusCode()).isEqualTo(404);
	}

	@Test
	void answersOnDeletedQuestsLeaveTheProfile() {
		String other = quest(bia, "Uma quest que vai ser apagada");
		answer(ana, other, "Resposta que some junto");

		bia.delete("/api/quests/" + other);

		assertThat(JsonPath.<List<Object>>read(visitor.get(user(anaName) + "/contributions").body(), "$.items"))
			.isEmpty();
		assertThat(JsonPath.<Integer>read(visitor.get(user(anaName)).body(), "$.counts.answers")).isZero();
	}

	@Test
	void peopleEditTheirOwnNameAndBio() {
		HttpResponse<String> edited = ana.put("/api/me/profile", """
				{"displayName":"  Ana Lúcia  ","bio":"Curiosa sobre o nada.\\nE sobre o zero."}""");

		assertThat(edited.statusCode()).isEqualTo(200);
		String profile = visitor.get(user(anaName)).body();
		assertThat(JsonPath.<String>read(profile, "$.displayName")).isEqualTo("Ana Lúcia");
		assertThat(JsonPath.<String>read(profile, "$.bio")).isEqualTo("Curiosa sobre o nada.\nE sobre o zero.");

		ana.put("/api/me/profile", "{\"displayName\":\"Ana\",\"bio\":\"   \"}");
		assertThat(JsonPath.<Object>read(visitor.get(user(anaName)).body(), "$.bio")).isNull();

		HttpResponse<String> invalid = ana.put("/api/me/profile",
				"{\"displayName\":\"\",\"bio\":\"%s\"}".formatted("a".repeat(301)));
		assertThat(invalid.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<Object>read(invalid.body(), "$.errors.displayName")).isNotNull();
		assertThat(JsonPath.<Object>read(invalid.body(), "$.errors.bio")).isNotNull();
		assertThat(new ApiClient(port).fetchCsrf().put("/api/me/profile", "{\"displayName\":\"X\"}").statusCode())
			.isEqualTo(401);
	}

	@Test
	void followingIsRepeatableAndShowsUpOnBothSides() {
		HttpResponse<String> followed = bia.put(user(anaName) + "/follow");
		bia.put(user(anaName) + "/follow");

		assertThat(followed.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<Integer>read(followed.body(), "$.followers")).isEqualTo(1);
		assertThat(JsonPath.<Boolean>read(followed.body(), "$.followedByMe")).isTrue();
		assertThat(JsonPath.<Boolean>read(bia.get(user(anaName)).body(), "$.followedByMe")).isTrue();
		assertThat(JsonPath.<Integer>read(visitor.get(user(anaName)).body(), "$.counts.followers")).isEqualTo(1);
		assertThat(JsonPath.<Integer>read(visitor.get(user(biaName)).body(), "$.counts.following")).isEqualTo(1);
		assertThat(JsonPath.<List<String>>read(visitor.get(user(anaName) + "/followers").body(),
				"$.items[*].username")).containsExactly(biaName);
		assertThat(JsonPath.<List<String>>read(visitor.get(user(biaName) + "/following").body(),
				"$.items[*].username")).containsExactly(anaName);
		assertThat(JsonPath.<List<Boolean>>read(bia.get(user(biaName) + "/following").body(),
				"$.items[*].followedByMe")).containsExactly(true);

		HttpResponse<String> unfollowed = bia.delete(user(anaName) + "/follow");
		assertThat(JsonPath.<Integer>read(unfollowed.body(), "$.followers")).isZero();
		assertThat(bia.delete(user(anaName) + "/follow").statusCode()).isEqualTo(200);
		assertThat(JsonPath.<List<Object>>read(visitor.get(user(anaName) + "/followers").body(), "$.items"))
			.isEmpty();
	}

	@Test
	void nobodyFollowsThemselvesAndVisitorsMustLogIn() {
		HttpResponse<String> self = ana.put(user(anaName) + "/follow");

		assertThat(self.statusCode()).isEqualTo(403);
		assertThat(JsonPath.<String>read(self.body(), "$.detail")).isEqualTo("Você não pode seguir a si mesmo");
		assertThat(new ApiClient(port).fetchCsrf().put(user(anaName) + "/follow").statusCode()).isEqualTo(401);
		assertThat(bia.put(user("ninguem_x1") + "/follow").statusCode()).isEqualTo(404);
	}

	@Test
	void longListsOfFollowersArePagedWithoutRepeating() {
		for (int i = 0; i < 31; i++) {
			ApiClient.loggedIn(port, newUsername()).put(user(anaName) + "/follow");
		}

		String first = visitor.get(user(anaName) + "/followers").body();
		String cursor = JsonPath.read(first, "$.nextCursor");
		String second = visitor.get(user(anaName) + "/followers?cursor=" + cursor).body();

		assertThat(JsonPath.<List<String>>read(first, "$.items")).hasSize(30);
		assertThat(JsonPath.<List<String>>read(second, "$.items[*].id")).hasSize(1)
			.doesNotContainAnyElementsOf(JsonPath.<List<String>>read(first, "$.items[*].id"));
		assertThat(JsonPath.<Object>read(second, "$.nextCursor")).isNull();
		assertThat(visitor.get(user(anaName) + "/followers?cursor=lixo").statusCode()).isEqualTo(400);
	}

	@Test
	void peopleAreFoundByUsernameOrNameAndBlocksHideThem() {
		String marker = UUID.randomUUID().toString().substring(0, 8);
		bia.put("/api/me/profile", "{\"displayName\":\"Beatriz %s\",\"bio\":\"Gosto de estrelas.\"}".formatted(marker));
		String exact = "s" + marker;
		String longer = exact + "_2";
		ApiClient.loggedIn(port, longer);
		ApiClient.loggedIn(port, exact);

		assertThat(JsonPath.<List<String>>read(visitor.get("/api/users?q=" + anaName.substring(0, 8).toUpperCase()).body(),
				"$.items[*].username")).contains(anaName);
		String byName = visitor.get("/api/users?q=beatriz%20" + marker).body();
		assertThat(JsonPath.<List<String>>read(byName, "$.items[*].username")).containsExactly(biaName);
		assertThat(JsonPath.<List<String>>read(byName, "$.items[*].bio")).containsExactly("Gosto de estrelas.");
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/users?q=%40" + exact).body(), "$.items[*].username"))
			.containsExactly(exact, longer);
		assertThat(JsonPath.<List<Object>>read(visitor.get("/api/users?q=100%25_").body(), "$.items")).isEmpty();
		assertThat(JsonPath.<List<Object>>read(visitor.get("/api/users?q=%20").body(), "$.items")).isEmpty();
		assertThat(visitor.get("/api/users?q=" + "a".repeat(61)).statusCode()).isEqualTo(400);

		ana.put(user(biaName) + "/follow");
		assertThat(JsonPath.<List<Boolean>>read(ana.get("/api/users?q=" + biaName).body(), "$.items[*].followedByMe"))
			.containsExactly(true);
		ana.put(user(biaName) + "/block");
		assertThat(JsonPath.<List<Object>>read(ana.get("/api/users?q=" + biaName).body(), "$.items")).isEmpty();
		assertThat(JsonPath.<List<Object>>read(bia.get("/api/users?q=" + anaName).body(), "$.items")).isEmpty();
	}

	private String quest(ApiClient client, String title) {
		return JsonPath.read(client.post("/api/quests", """
				{"title":"%s","type":"how_why","areas":["materia"]}""".formatted(title)).body(), "$.id");
	}

	private static void answer(ApiClient client, String questId, String body) {
		client.post("/api/quests/" + questId + "/contributions", """
				{"depthLevel":"surface","angle":"analogy","body":"%s"}""".formatted(body));
	}

	private static String user(String username) {
		return "/api/users/" + username;
	}

	private static String newUsername() {
		return "p_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

}
