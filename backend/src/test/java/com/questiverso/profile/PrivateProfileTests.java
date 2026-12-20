package com.questiverso.profile;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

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
class PrivateProfileTests {

	@LocalServerPort
	private int port;

	@Test
	void privateProfilesShowTheirQuestsOnlyToAcceptedFollowers() {
		String anaName = name();
		String biaName = name();
		ApiClient ana = ApiClient.loggedIn(port, anaName);
		ApiClient bia = ApiClient.loggedIn(port, biaName);
		ApiClient visitor = new ApiClient(port);

		String title = "Um segredo pode ser contado sem palavras " + anaName + "?";
		String questId = JsonPath.read(ana.post("/api/quests", """
				{"title":"%s","type":"how_why","areas":["materia"]}""".formatted(title)).body(), "$.id");
		HttpResponse<String> turnedPrivate = ana.put("/api/me/privacy", "{\"privateProfile\":true}");
		assertThat(turnedPrivate.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<Boolean>read(turnedPrivate.body(), "$.privateProfile")).isTrue();
		assertThat(JsonPath.<Boolean>read(ana.get("/api/me").body(), "$.privateProfile")).isTrue();

		assertThat(bia.get("/api/quests/" + questId).statusCode()).isEqualTo(403);
		assertThat(visitor.get("/api/quests/" + questId).statusCode()).isEqualTo(403);
		assertThat(ana.get("/api/quests/" + questId).statusCode()).isEqualTo(200);
		assertThat(titles(bia.get("/api/quests?q=" + anaName).body())).isEmpty();
		assertThat(titles(bia.get("/api/feed?tab=for_you").body())).doesNotContain(title);
		assertThat(titles(ana.get("/api/quests?q=" + anaName).body())).containsExactly(title);
		assertThat(bia.get("/api/quests/" + questId + "/contributions?level=surface").statusCode()).isEqualTo(403);

		String profile = bia.get("/api/users/" + anaName).body();
		assertThat(JsonPath.<Boolean>read(profile, "$.privateProfile")).isTrue();
		assertThat(JsonPath.<Boolean>read(profile, "$.contentVisible")).isFalse();
		assertThat(JsonPath.<Object>read(profile, "$.pendingRequests")).isNull();

		HttpResponse<String> asked = bia.put("/api/users/" + anaName + "/follow");
		assertThat(JsonPath.<Boolean>read(asked.body(), "$.followedByMe")).isFalse();
		assertThat(JsonPath.<Boolean>read(asked.body(), "$.requestedByMe")).isTrue();
		assertThat(JsonPath.<Boolean>read(bia.get("/api/users/" + anaName).body(), "$.requestedByMe")).isTrue();
		assertThat(JsonPath.<Integer>read(ana.get("/api/users/" + anaName).body(), "$.pendingRequests")).isEqualTo(1);
		assertThat(JsonPath.<List<String>>read(ana.get("/api/me/follow-requests").body(), "$.items[*].username"))
			.containsExactly(biaName);
		assertThat(JsonPath.<List<String>>read(ana.get("/api/me/notifications").body(), "$.items[*].type")).contains("follow_request");
		assertThat(bia.get("/api/quests/" + questId).statusCode()).as("a request is not a follow").isEqualTo(403);

		assertThat(ana.post("/api/me/follow-requests/" + biaName, "{}").statusCode()).isEqualTo(204);
		assertThat(bia.get("/api/quests/" + questId).statusCode()).isEqualTo(200);
		assertThat(titles(bia.get("/api/feed?tab=following").body())).contains(title);
		assertThat(JsonPath.<List<String>>read(bia.get("/api/me/notifications").body(), "$.items[*].type")).contains("follow_accepted");
		assertThat(JsonPath.<Boolean>read(bia.get("/api/users/" + anaName).body(), "$.contentVisible")).isTrue();

		assertThat(ana.delete("/api/me/followers/" + biaName).statusCode()).isEqualTo(204);
		assertThat(bia.get("/api/quests/" + questId).statusCode()).isEqualTo(403);
	}

	@Test
	void refusingOrGoingPublicSettlesPendingRequests() {
		String anaName = name();
		String biaName = name();
		String caioName = name();
		ApiClient ana = ApiClient.loggedIn(port, anaName);
		ApiClient bia = ApiClient.loggedIn(port, biaName);
		ApiClient caio = ApiClient.loggedIn(port, caioName);
		ana.put("/api/me/privacy", "{\"privateProfile\":true}");

		bia.put("/api/users/" + anaName + "/follow");
		caio.put("/api/users/" + anaName + "/follow");
		assertThat(ana.delete("/api/me/follow-requests/" + biaName).statusCode()).isEqualTo(204);
		assertThat(ana.delete("/api/me/follow-requests/" + biaName).statusCode()).isEqualTo(404);
		assertThat(JsonPath.<Boolean>read(bia.get("/api/users/" + anaName).body(), "$.requestedByMe")).isFalse();

		bia.put("/api/users/" + anaName + "/follow");
		assertThat(bia.delete("/api/users/" + anaName + "/follow").statusCode()).isEqualTo(200);
		assertThat(JsonPath.<List<String>>read(ana.get("/api/me/follow-requests").body(), "$.items[*].username"))
			.containsExactly(caioName);

		ana.put("/api/me/privacy", "{\"privateProfile\":false}");
		assertThat(JsonPath.<Boolean>read(caio.get("/api/users/" + anaName).body(), "$.followedByMe")).isTrue();
		assertThat(JsonPath.<List<Object>>read(ana.get("/api/me/follow-requests").body(), "$.items")).isEmpty();
		assertThat(JsonPath.<Boolean>read(bia.put("/api/users/" + anaName + "/follow").body(), "$.followedByMe")).isTrue();
	}

	private static List<String> titles(String body) {
		return JsonPath.read(body, "$..title");
	}

	private static String name() {
		return "p" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

}
