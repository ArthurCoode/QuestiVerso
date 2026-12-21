package com.questiverso.block;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.jayway.jsonpath.JsonPath;
import com.questiverso.TestcontainersConfiguration;
import com.questiverso.auth.ApiClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class BlockTests {

	@LocalServerPort
	private int port;

	private ApiClient visitor;

	private String anaName;

	private ApiClient ana;

	private String biaName;

	private ApiClient bia;

	private String anaQuest;

	private String biaQuest;

	@BeforeEach
	void setUp() {
		visitor = new ApiClient(port).fetchCsrf();
		anaName = newUsername();
		ana = ApiClient.loggedIn(port, anaName);
		biaName = newUsername();
		bia = ApiClient.loggedIn(port, biaName);
		anaQuest = quest(ana, "Quest da Ana sobre o vácuo");
		biaQuest = quest(bia, "Quest da Bia sobre o tempo");
		answer(bia, anaQuest, "Resposta da Bia com vinte letras");
		answer(ana, biaQuest, "Resposta da Ana com vinte letras");
		ana.put("/api/users/" + biaName + "/follow");
		bia.put("/api/users/" + anaName + "/follow");
	}

	@Test
	void blockingHidesBothPeopleFromEachOther() {
		assertThat(JsonPath.<Boolean>read(ana.put("/api/users/" + biaName + "/block").body(), "$.blockedByMe"))
			.isTrue();

		assertThat(JsonPath.<Integer>read(visitor.get("/api/users/" + anaName).body(), "$.counts.followers")).isZero();
		assertThat(JsonPath.<Integer>read(visitor.get("/api/users/" + anaName).body(), "$.counts.following")).isZero();
		assertThat(bia.get("/api/users/" + anaName).statusCode()).isEqualTo(404);
		assertThat(JsonPath.<Boolean>read(ana.get("/api/users/" + biaName).body(), "$.blockedByMe")).isTrue();
		assertThat(JsonPath.<Boolean>read(visitor.get("/api/users/" + biaName).body(), "$.blockedByMe")).isFalse();

		assertThat(ana.get("/api/quests/" + biaQuest).statusCode()).isEqualTo(404);
		assertThat(bia.get("/api/quests/" + anaQuest).statusCode()).isEqualTo(404);
		assertThat(visitor.get("/api/quests/" + anaQuest).statusCode()).isEqualTo(200);
		assertThat(feedIds(ana)).contains(anaQuest).doesNotContain(biaQuest);
		assertThat(feedIds(bia)).contains(biaQuest).doesNotContain(anaQuest);
		assertThat(JsonPath.<List<String>>read(ana.get("/api/quests").body(), "$.items[*].id")).doesNotContain(biaQuest);
		assertThat(JsonPath.<List<String>>read(ana.get("/api/quests?author=" + biaName).body(), "$.items")).isEmpty();
		assertThat(JsonPath.<List<String>>read(ana.get("/api/quests/" + anaQuest + "/contributions?level=surface").body(),
				"$.items[*].body")).isEmpty();
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/quests/" + anaQuest + "/contributions?level=surface")
			.body(), "$.items[*].body")).containsExactly("Resposta da Bia com vinte letras");
		assertThat(JsonPath.<List<Object>>read(ana.get("/api/users/" + biaName + "/contributions").body(), "$.items"))
			.isEmpty();
		assertThat(JsonPath.<List<Object>>read(ana.get("/api/feed").body(),
				"$.items[?(@.quest.id == '%s')].top.surface".formatted(anaQuest))).containsExactly((Object) null);

		assertThat(bia.put("/api/users/" + anaName + "/follow").statusCode()).isEqualTo(403);
		assertThat(bia.post("/api/quests/" + anaQuest + "/contributions", """
				{"depthLevel":"surface","angle":"physics","body":"Outra resposta com vinte letras"}""").statusCode()).isEqualTo(404);
		assertThat(JsonPath.<List<String>>read(ana.get("/api/me/blocks").body(), "$[*].username"))
			.containsExactly(biaName);
	}

	@Test
	void unblockingBringsThingsBackButNotTheFollows() {
		ana.put("/api/users/" + biaName + "/block");

		assertThat(JsonPath.<Boolean>read(ana.delete("/api/users/" + biaName + "/block").body(), "$.blockedByMe"))
			.isFalse();

		assertThat(bia.get("/api/users/" + anaName).statusCode()).isEqualTo(200);
		assertThat(feedIds(ana)).contains(biaQuest);
		assertThat(JsonPath.<Boolean>read(bia.get("/api/users/" + anaName).body(), "$.followedByMe")).isFalse();
		assertThat(JsonPath.<List<Object>>read(ana.get("/api/me/blocks").body(), "$")).isEmpty();
	}

	@Test
	void nobodyBlocksThemselvesAndVisitorsCannotBlock() {
		assertThat(ana.put("/api/users/" + anaName + "/block").statusCode()).isEqualTo(403);
		assertThat(visitor.put("/api/users/" + anaName + "/block").statusCode()).isEqualTo(401);
		assertThat(ana.put("/api/users/ninguem_" + UUID.randomUUID().toString().substring(0, 6) + "/block")
			.statusCode()).isEqualTo(404);
	}

	private List<String> feedIds(ApiClient reader) {
		return JsonPath.read(reader.get("/api/feed").body(), "$.items[*].quest.id");
	}

	private static String quest(ApiClient author, String title) {
		return JsonPath.read(author.post("/api/quests", """
				{"title":"%s","type":"how_why","areas":["tempo"]}""".formatted(title)).body(), "$.id");
	}

	private static void answer(ApiClient author, String questId, String body) {
		author.post("/api/quests/" + questId + "/contributions", """
				{"depthLevel":"surface","angle":"physics","body":"%s"}""".formatted(body));
	}

	private static String newUsername() {
		return "b_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

}
