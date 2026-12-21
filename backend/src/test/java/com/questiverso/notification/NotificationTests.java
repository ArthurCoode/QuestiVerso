package com.questiverso.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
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
class NotificationTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private NotificationService service;

	@Test
	void peopleHearAboutAnswersReactionsFollowersAndWormholes() {
		Person ana = person("Ana");
		Person bia = person("Bia");
		Person caio = person("Caio");
		String quest = quest(ana, "Por que o céu é azul durante o dia?");
		String other = quest(caio, "O que é a cor de verdade?");

		String answer = answer(bia, quest);
		answer(caio, quest);
		answer(ana, quest);
		assertThat(ana.client.put("/api/contributions/" + answer + "/reaction").statusCode()).isEqualTo(200);
		assertThat(caio.client.put("/api/contributions/" + answer + "/reaction").statusCode()).isEqualTo(200);
		assertThat(bia.client.put("/api/users/" + ana.name + "/follow").statusCode()).isEqualTo(200);
		bia.client.delete("/api/users/" + ana.name + "/follow");
		bia.client.put("/api/users/" + ana.name + "/follow");
		assertThat(caio.client.post("/api/quests/" + other + "/links", "{\"to\":\"%s\",\"relation\":\"related\"}".formatted(quest))
			.statusCode()).isEqualTo(201);

		HttpResponse<String> anaPage = ana.client.get("/api/me/notifications");
		assertThat(anaPage.statusCode()).isEqualTo(200);
		List<String> anaTypes = JsonPath.read(anaPage.body(), "$.items[*].type");
		assertThat(anaTypes).containsExactly("new_link", "new_follower", "new_contribution");
		assertThat(JsonPath.<Integer>read(anaPage.body(), "$.unread")).isEqualTo(3);
		assertThat(JsonPath.<Integer>read(anaPage.body(), "$.items[2].count")).as("answers from Bia and Caio join").isEqualTo(2);
		assertThat(JsonPath.<String>read(anaPage.body(), "$.items[2].actor.username")).isEqualTo(caio.name);
		assertThat(JsonPath.<String>read(anaPage.body(), "$.items[2].questTitle")).isEqualTo("Por que o céu é azul durante o dia?");
		assertThat(JsonPath.<String>read(anaPage.body(), "$.items[2].link")).isEqualTo("/quest/" + quest);
		assertThat(JsonPath.<String>read(anaPage.body(), "$.items[1].link")).isEqualTo("/u/" + bia.name);
		assertThat(JsonPath.<Integer>read(anaPage.body(), "$.items[1].count"))
			.as("following again does not repeat the notice")
			.isEqualTo(1);

		HttpResponse<String> biaPage = bia.client.get("/api/me/notifications");
		assertThat(JsonPath.<List<String>>read(biaPage.body(), "$.items[*].type")).containsExactly("reaction");
		assertThat(JsonPath.<Integer>read(biaPage.body(), "$.items[0].count")).isEqualTo(2);
		assertThat(JsonPath.<String>read(biaPage.body(), "$.items[0].excerpt")).isEqualTo("Uma resposta pensada por Bia");

		assertThat(JsonPath.<List<String>>read(caio.client.get("/api/me/notifications").body(), "$.items[*].type"))
			.as("nobody is told about their own actions")
			.isEmpty();

		String firstId = JsonPath.read(anaPage.body(), "$.items[0].id");
		assertThat(ana.client.post("/api/me/notifications/read", "{\"ids\":[\"%s\"]}".formatted(firstId)).statusCode()).isEqualTo(204);
		assertThat(JsonPath.<Integer>read(ana.client.get("/api/me/notifications/unread").body(), "$.count")).isEqualTo(2);
		assertThat(bia.client.post("/api/me/notifications/read", "{}").statusCode()).isEqualTo(204);
		assertThat(JsonPath.<Integer>read(ana.client.get("/api/me/notifications/unread").body(), "$.count"))
			.as("marking all only touches your own")
			.isEqualTo(2);
		assertThat(ana.client.post("/api/me/notifications/read", "{}").statusCode()).isEqualTo(204);
		assertThat(JsonPath.<Integer>read(ana.client.get("/api/me/notifications/unread").body(), "$.count")).isZero();

		answer(bia, quest);
		HttpResponse<String> after = ana.client.get("/api/me/notifications");
		assertThat(JsonPath.<Integer>read(after.body(), "$.items[0].count")).as("a read notice starts a new group").isEqualTo(1);
		assertThat(JsonPath.<Boolean>read(after.body(), "$.items[0].read")).isFalse();

		assertThat(new ApiClient(port).get("/api/me/notifications").statusCode()).isEqualTo(401);
	}

	@Test
	void blocksMutedTypesAndDeletedContentKeepNoticesAway() {
		Person ana = person("Ana");
		Person bia = person("Bia");
		Person caio = person("Caio");
		String quest = quest(ana, "Existe um número maior que todos os outros?");

		assertThat(ana.client.get("/api/me/notifications/settings").body()).contains("\"muted\":[]");
		HttpResponse<String> refused = ana.client.put("/api/me/notifications/settings", "{\"muted\":[\"moderation\"]}");
		assertThat(refused.statusCode()).isEqualTo(400);
		assertThat(ana.client.put("/api/me/notifications/settings", "{\"muted\":[\"new_follower\"]}").statusCode()).isEqualTo(200);
		caio.client.put("/api/users/" + ana.name + "/follow");
		assertThat(ana.client.get("/api/me/notifications").body()).doesNotContain("new_follower");

		answer(bia, quest);
		assertThat(ana.client.put("/api/users/" + bia.name + "/block").statusCode()).isEqualTo(200);
		assertThat(JsonPath.<List<String>>read(ana.client.get("/api/me/notifications").body(), "$.items[*].type"))
			.as("notices from someone blocked disappear")
			.isEmpty();

		String answer = answer(caio, quest);
		assertThat(JsonPath.<List<String>>read(ana.client.get("/api/me/notifications").body(), "$.items[*].type"))
			.containsExactly("new_contribution");
		caio.client.delete("/api/contributions/" + answer);
		ana.client.delete("/api/quests/" + quest);
		assertThat(JsonPath.<Integer>read(ana.client.get("/api/me/notifications/unread").body(), "$.count"))
			.as("notices about deleted quests disappear")
			.isZero();
	}

	@Test
	void theListIsPagedAndOldNoticesAreForgotten() {
		Person ana = person("Ana");
		for (int i = 0; i < NotificationService.PAGE_SIZE + 3; i++) {
			person("Seguidor").client.put("/api/users/" + ana.name + "/follow");
		}
		HttpResponse<String> first = ana.client.get("/api/me/notifications");
		assertThat(JsonPath.<List<Object>>read(first.body(), "$.items")).hasSize(NotificationService.PAGE_SIZE);
		String cursor = JsonPath.read(first.body(), "$.nextCursor");
		HttpResponse<String> second = ana.client.get("/api/me/notifications?cursor=" + java.net.URLEncoder.encode(cursor,
				java.nio.charset.StandardCharsets.UTF_8));
		assertThat(JsonPath.<List<Object>>read(second.body(), "$.items")).hasSize(3);
		assertThat(JsonPath.<Object>read(second.body(), "$.nextCursor")).isNull();
		assertThat(ana.client.get("/api/me/notifications?cursor=quebrado").statusCode()).isEqualTo(400);

		jdbc.sql("""
				UPDATE notifications SET created_at = now() - interval '91 days'
				WHERE user_id = (SELECT id FROM users WHERE username = ?)
				""").param(ana.name).update();
		service.forgetOld();
		assertThat(JsonPath.<List<Object>>read(ana.client.get("/api/me/notifications").body(), "$.items")).isEmpty();
	}

	private Person person(String displayName) {
		String name = "n" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		ApiClient client = ApiClient.loggedIn(port, name);
		jdbc.sql("UPDATE users SET display_name = ? WHERE username = ?").param(displayName).param(name).update();
		return new Person(name, client);
	}

	private static String quest(Person author, String title) {
		HttpResponse<String> created = author.client.post("/api/quests", """
				{"title":"%s","type":"how_why","areas":["tempo"]}""".formatted(title));
		assertThat(created.statusCode()).isEqualTo(201);
		return JsonPath.read(created.body(), "$.id");
	}

	private String answer(Person author, String quest) {
		String body = "Uma resposta pensada por " + jdbc.sql("SELECT display_name FROM users WHERE username = ?")
			.param(author.name)
			.query(String.class)
			.single();
		HttpResponse<String> created = author.client.post("/api/quests/" + quest + "/contributions", """
				{"depthLevel":"surface","angle":"physics","body":"%s"}""".formatted(body));
		assertThat(created.statusCode()).isEqualTo(201);
		return JsonPath.read(created.body(), "$.id");
	}

	private record Person(String name, ApiClient client) {
	}

}
