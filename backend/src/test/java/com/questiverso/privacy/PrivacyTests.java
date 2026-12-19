package com.questiverso.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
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
class PrivacyTests {

	private static final String PASSWORD = "uma senha bem longa";

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void anAccountNeedsTheTermsAcceptedAndRecordsWhichVersion() {
		String name = unique();
		ApiClient client = new ApiClient(port).fetchCsrf();
		HttpResponse<String> refused = client.post("/api/auth/register", """
				{"username":"%s","email":"%s@example.com","password":"%s","displayName":"Ana","birthDate":"1990-05-20"}
				""".formatted(name, name, PASSWORD));
		assertThat(refused.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<String>read(refused.body(), "$.errors.acceptedTerms")).contains("Termos de Uso");

		ApiClient ana = ApiClient.loggedIn(port, name);
		assertThat(JsonPath.<Boolean>read(ana.get("/api/me").body(), "$.termsAccepted")).isTrue();
		Map<String, Object> stored = jdbc.sql("SELECT terms_version, terms_accepted_at FROM users WHERE username = ?")
			.param(name)
			.query()
			.singleRow();
		assertThat(stored.get("terms_version")).isEqualTo(Terms.CURRENT_VERSION);
		assertThat(stored.get("terms_accepted_at")).isNotNull();

		jdbc.sql("UPDATE users SET terms_version = NULL, terms_accepted_at = NULL WHERE username = ?").param(name).update();
		assertThat(JsonPath.<Boolean>read(ana.get("/api/me").body(), "$.termsAccepted")).isFalse();
		assertThat(ana.put("/api/me/terms", "{\"version\":\"2020-01-01\"}").statusCode()).isEqualTo(409);
		HttpResponse<String> accepted = ana.put("/api/me/terms", "{\"version\":\"%s\"}".formatted(Terms.CURRENT_VERSION));
		assertThat(accepted.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<Boolean>read(accepted.body(), "$.termsAccepted")).isTrue();
		assertThat(new ApiClient(port).fetchCsrf().put("/api/me/terms", "{\"version\":\"x\"}").statusCode()).isEqualTo(401);
	}

	@Test
	void peopleDownloadEverythingStoredAboutThem() {
		String anaName = unique();
		String biaName = unique();
		ApiClient ana = ApiClient.loggedIn(port, anaName);
		ApiClient bia = ApiClient.loggedIn(port, biaName);
		String quest = quest(ana, "Por que o céu fica laranja no pôr do sol?");
		answer(ana, quest, "Porque a luz atravessa mais ar e o azul se espalha antes de chegar.");
		bia.put("/api/users/" + anaName + "/follow");
		ana.put("/api/users/" + biaName + "/follow");

		HttpResponse<String> export = ana.get("/api/me/export");

		assertThat(export.statusCode()).isEqualTo(200);
		assertThat(export.headers().firstValue("Content-Disposition").orElse(""))
			.contains("attachment").contains("questiverso-dados-" + anaName);
		assertThat(export.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
		String body = export.body();
		assertThat(JsonPath.<String>read(body, "$.account.email")).isEqualTo(anaName + "@example.com");
		assertThat(JsonPath.<String>read(body, "$.account.birthDate")).isEqualTo("1990-05-20");
		assertThat(JsonPath.<String>read(body, "$.account.termsVersion")).isEqualTo(Terms.CURRENT_VERSION);
		assertThat(JsonPath.<String>read(body, "$.quests[0].title")).isEqualTo("Por que o céu fica laranja no pôr do sol?");
		assertThat(JsonPath.<List<String>>read(body, "$.quests[0].areas")).containsExactly("universo");
		assertThat(JsonPath.<String>read(body, "$.answers[0].body")).startsWith("Porque a luz");
		assertThat(JsonPath.<List<String>>read(body, "$.followers[*].username")).containsExactly(biaName);
		assertThat(JsonPath.<List<String>>read(body, "$.following[*].username")).containsExactly(biaName);
		assertThat(body).doesNotContain("password").doesNotContain("bcrypt");
		assertThat(new ApiClient(port).get("/api/me/export").statusCode()).isEqualTo(401);
	}

	@Test
	void deletingAnAccountErasesThePersonAndHidesWhatTheyWrote() {
		String anaName = unique();
		String biaName = unique();
		ApiClient ana = ApiClient.loggedIn(port, anaName);
		ApiClient bia = ApiClient.loggedIn(port, biaName);
		String anasQuest = quest(ana, "O que existe dentro de um buraco negro?");
		String biasQuest = quest(bia, "Por que bocejar é contagioso?");
		String biasAnswer = answer(bia, biasQuest, "Talvez por empatia: o cérebro imita o que vê.");
		String anasAnswer = answer(ana, biasQuest, "Pode ser um jeito de sincronizar o grupo.");
		ana.put("/api/contributions/" + biasAnswer + "/reaction");
		ana.put("/api/users/" + biaName + "/follow");
		bia.put("/api/users/" + anaName + "/follow");
		UUID anaId = UUID.fromString(JsonPath.read(ana.get("/api/me").body(), "$.id"));

		assertThat(ana.delete("/api/me", "{\"password\":\"senha errada demais\"}").statusCode()).isEqualTo(400);
		assertThat(ana.get("/api/me").statusCode()).isEqualTo(200);

		HttpResponse<String> deleted = ana.delete("/api/me", "{\"password\":\"%s\"}".formatted(PASSWORD));

		assertThat(deleted.statusCode()).isEqualTo(204);
		assertThat(ana.get("/api/me").statusCode()).isEqualTo(401);
		HttpResponse<String> login = new ApiClient(port).fetchCsrf().post("/api/auth/login", """
				{"email":"%s@example.com","password":"%s"}""".formatted(anaName, PASSWORD));
		assertThat(login.statusCode()).isEqualTo(401);
		assertThat(bia.get("/api/users/" + anaName).statusCode()).isEqualTo(404);
		assertThat(bia.get("/api/quests/" + anasQuest).statusCode()).isNotEqualTo(200);
		assertThat(JsonPath.<List<String>>read(bia.get("/api/quests/" + biasQuest + "/contributions?level=surface").body(),
				"$.items[*].id")).containsExactly(biasAnswer).doesNotContain(anasAnswer);
		assertThat(JsonPath.<Integer>read(bia.get("/api/quests/" + biasQuest + "/contributions?level=surface").body(),
				"$.items[0].thinkCount")).isZero();
		assertThat(JsonPath.<Integer>read(bia.get("/api/users/" + biaName).body(), "$.counts.followers")).isZero();
		assertThat(JsonPath.<Integer>read(bia.get("/api/users/" + biaName).body(), "$.counts.following")).isZero();
		assertThat(JsonPath.<List<String>>read(bia.get("/api/users?q=" + anaName).body(), "$.items[*].username")).isEmpty();

		Map<String, Object> row = jdbc.sql("""
				SELECT username, email, display_name, bio, birth_date::text AS birth, deleted_at FROM users WHERE id = ?
				""").param(anaId).query().singleRow();
		assertThat(row.get("email")).isEqualTo(anaId + "@conta-excluida.invalid");
		assertThat(row.get("username").toString()).startsWith("excluida_");
		assertThat(row.get("display_name")).isEqualTo("Conta excluída");
		assertThat(row.get("bio")).isNull();
		assertThat(row.get("birth")).isEqualTo("1900-01-01");
		assertThat(row.get("deleted_at")).isNotNull();
		assertThat(jdbc.sql("SELECT count(*) FROM users WHERE lower(username) = lower(?) OR lower(email) = lower(?)")
			.param(anaName)
			.param(anaName + "@example.com")
			.query(Long.class)
			.single()).isZero();

		ApiClient again = ApiClient.loggedIn(port, anaName);
		assertThat(JsonPath.<String>read(again.get("/api/me").body(), "$.username")).isEqualTo(anaName);
	}

	private static String unique() {
		return "p" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

	private static String quest(ApiClient client, String title) {
		return JsonPath.read(client.post("/api/quests", """
				{"title":"%s","type":"how_why","areas":["universo"]}""".formatted(title)).body(), "$.id");
	}

	private static String answer(ApiClient client, String quest, String body) {
		return JsonPath.read(client.post("/api/quests/" + quest + "/contributions", """
				{"depthLevel":"surface","angle":"physics","body":"%s","sources":[]}""".formatted(body)).body(), "$.id");
	}

}
