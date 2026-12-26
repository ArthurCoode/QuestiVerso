package com.questiverso.guardian;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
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
import com.questiverso.RecordingMailer;
import com.questiverso.TestcontainersConfiguration;
import com.questiverso.auth.ApiClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = { "questiverso.minors.enabled=true", "questiverso.minors.minimum-age=16",
				"questiverso.site-url=https://questiverso.test" })
class GuardianTests {

	private static final String QUEST = """
			{"title":"Por que o céu é azul de dia?","type":"how_why","areas":["materia"]}""";

	@LocalServerPort
	private int port;

	@Autowired
	private RecordingMailer mailer;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private GuardianService guardians;

	@Test
	void teenagersNeedAVerifiedAdultLinkedAsGuardian() {
		ApiClient visitor = new ApiClient(port).fetchCsrf();
		String rules = visitor.get("/api/auth/registration-rules").body();
		assertThat(JsonPath.<Integer>read(rules, "$.minimumAge")).isEqualTo(16);
		assertThat(JsonPath.<Boolean>read(rules, "$.ageVerification")).isTrue();

		String name = name();
		String birth = LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusYears(17).toString();
		HttpResponse<String> noGuardian = visitor.post("/api/auth/register", register(name, birth, null, null));
		assertThat(JsonPath.<String>read(noGuardian.body(), "$.errors.guardianName")).contains("responsável");
		HttpResponse<String> tooYoung = visitor.post("/api/auth/register",
				register(name, LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusYears(15).toString(), "Rita", "rita@example.com"));
		assertThat(JsonPath.<String>read(tooYoung.body(), "$.errors.birthDate")).contains("16 anos");

		String guardianEmail = name + "-mae@example.com";
		HttpResponse<String> created = visitor.post("/api/auth/register", register(name, birth, "Rita", guardianEmail));
		assertThat(created.statusCode()).isEqualTo(201);
		assertThat(JsonPath.<Boolean>read(created.body(), "$.guardianPending")).isTrue();
		assertThat(JsonPath.<Boolean>read(created.body(), "$.minor")).isTrue();
		assertThat(JsonPath.<Boolean>read(created.body(), "$.privateProfile")).isTrue();

		ApiClient teen = login(name);
		HttpResponse<String> blocked = teen.post("/api/quests", QUEST);
		assertThat(blocked.statusCode()).isEqualTo(403);
		assertThat(blocked.body()).contains("autorização do seu responsável");
		assertThat(teen.put("/api/me/privacy", "{\"privateProfile\":false}").statusCode()).isEqualTo(403);
		String waiting = teen.get("/api/me/guardian").body();
		assertThat(JsonPath.<String>read(waiting, "$.invite.guardianName")).isEqualTo("Rita");
		assertThat(JsonPath.<String>read(waiting, "$.invite.guardianEmail")).doesNotContain(name + "-mae@");

		var mail = mailer.last(guardianEmail).orElseThrow();
		assertThat(mail.text()).contains("Olá, Rita!").contains("https://questiverso.test/autorizar?codigo=");
		String token = mail.text().replaceAll("(?s).*autorizar\\?codigo=([A-Za-z0-9_-]+).*", "$1");
		assertThat(JsonPath.<String>read(visitor.get("/api/auth/guardian?token=" + token).body(), "$.childName")).isEqualTo("Ana");

		HttpResponse<String> anonymous = visitor.post("/api/auth/guardian", decision(token, true));
		assertThat(anonymous.statusCode()).isEqualTo(403);
		assertThat(anonymous.body()).contains("Entre na sua conta");

		String rita = name();
		ApiClient mother = ApiClient.loggedIn(port, rita);
		HttpResponse<String> unverified = mother.post("/api/auth/guardian", decision(token, true));
		assertThat(unverified.statusCode()).isEqualTo(403);
		assertThat(unverified.body()).contains("verifique a sua idade");

		HttpResponse<String> started = mother.post("/api/me/age-check", "{\"returnTo\":\"/autorizar?codigo=" + token + "\"}");
		String redirect = JsonPath.read(started.body(), "$.redirect");
		assertThat(redirect).startsWith("/verificar-idade/teste?sessao=");
		String session = redirect.replaceAll(".*sessao=([0-9a-f-]+).*", "$1");
		assertThat(teen.post("/api/me/age-check/" + session + "/test", "{\"adult\":true}").statusCode()).isEqualTo(404);
		assertThat(mother.post("/api/me/age-check/" + session + "/test", "{\"adult\":true}").statusCode()).isEqualTo(204);
		assertThat(JsonPath.<Boolean>read(mother.get("/api/me/age-check").body(), "$.verified")).isTrue();
		assertThat(JsonPath.<Boolean>read(mother.get("/api/me").body(), "$.ageVerified")).isTrue();

		assertThat(teen.post("/api/auth/guardian", decision(token, true)).statusCode()).isEqualTo(403);
		assertThat(mother.post("/api/auth/guardian", decision(token, true)).statusCode()).isEqualTo(204);
		assertThat(mother.post("/api/auth/guardian", decision(token, true)).statusCode()).isEqualTo(400);

		assertThat(JsonPath.<Boolean>read(teen.get("/api/me").body(), "$.guardianPending")).isFalse();
		assertThat(JsonPath.<Boolean>read(mother.get("/api/me").body(), "$.guardian")).isTrue();
		assertThat(JsonPath.<String>read(teen.get("/api/me/guardian").body(), "$.guardian.username")).isEqualTo(rita);
		assertThat(JsonPath.<Integer>read(teen.get("/api/me/guardian").body(), "$.controls.restFrom")).isEqualTo(22);
		mother.put("/api/guardian/minors/" + name + "/controls",
				"{\"dailyMinutes\":null,\"restFrom\":null,\"restUntil\":null,\"approveFollowers\":true}");
		assertThat(teen.post("/api/quests", QUEST).statusCode()).isEqualTo(201);
		assertThat(JsonPath.<List<String>>read(teen.get("/api/me/notifications").body(), "$.items[*].type"))
			.contains("guardian");

		String panel = mother.get("/api/guardian/minors").body();
		assertThat(JsonPath.<String>read(panel, "$[0].username")).isEqualTo(name);
		assertThat(JsonPath.<Integer>read(panel, "$[0].age")).isEqualTo(17);
		assertThat(JsonPath.<Integer>read(panel, "$[0].questsThisWeek")).isEqualTo(1);
		assertThat(ApiClient.loggedIn(port, name()).get("/api/guardian/minors/" + name).statusCode()).isEqualTo(404);
		List<String> history = JsonPath.read(mother.get("/api/guardian/minors/" + name).body(), "$.history[*].kind");
		assertThat(history).containsSubsequence("requested", "linked");
	}

	@Test
	void guardiansSetLimitsPauseTheAccountAndApproveFollowers() {
		Family family = family();
		UUID teenId = idOf(family.teenName());

		HttpResponse<String> invalid = family.guardian().put("/api/guardian/minors/" + family.teenName() + "/controls",
				"{\"dailyMinutes\":5,\"restFrom\":null,\"restUntil\":null,\"approveFollowers\":true}");
		assertThat(JsonPath.<String>read(invalid.body(), "$.errors.dailyMinutes")).contains("15 minutos");
		assertThat(family.guardian().put("/api/guardian/minors/" + family.teenName() + "/controls",
				"{\"dailyMinutes\":15,\"restFrom\":null,\"restUntil\":null,\"approveFollowers\":true}").statusCode())
			.isEqualTo(200);
		assertThat(JsonPath.<Boolean>read(family.teen().post("/api/me/usage", "{}").body(), "$.tracked")).isTrue();
		jdbc.sql("UPDATE usage_days SET seconds = 900 WHERE user_id = ?").param(teenId).update();
		HttpResponse<String> limited = family.teen().post("/api/quests", QUEST);
		assertThat(limited.statusCode()).isEqualTo(403);
		assertThat(limited.body()).contains("tempo de hoje acabou");
		assertThat(JsonPath.<String>read(family.teen().get("/api/me/usage").body(), "$.reason")).contains("tempo de hoje");
		assertThat(JsonPath.<Boolean>read(family.teen().get("/api/me/usage").body(), "$.timeUp")).isTrue();

		int hour = ZonedDateTime.now(ZoneId.of("America/Sao_Paulo")).getHour();
		family.guardian().put("/api/guardian/minors/" + family.teenName() + "/controls",
				"{\"dailyMinutes\":null,\"restFrom\":%d,\"restUntil\":%d,\"approveFollowers\":true}".formatted(hour,
						(hour + 1) % 24));
		assertThat(family.teen().post("/api/quests", QUEST).body()).contains("hora de descansar");
		family.guardian().put("/api/guardian/minors/" + family.teenName() + "/controls",
				"{\"dailyMinutes\":null,\"restFrom\":null,\"restUntil\":null,\"approveFollowers\":true}");
		assertThat(family.teen().post("/api/quests", QUEST).statusCode()).isEqualTo(201);

		assertThat(family.guardian().put("/api/guardian/minors/" + family.teenName() + "/suspension").statusCode())
			.isEqualTo(200);
		assertThat(family.teen().post("/api/quests", QUEST).body()).contains("pausou esta conta");
		family.guardian().delete("/api/guardian/minors/" + family.teenName() + "/suspension");
		assertThat(family.teen().post("/api/quests", QUEST).statusCode()).isEqualTo(201);

		String strangerName = name();
		ApiClient stranger = ApiClient.loggedIn(port, strangerName);
		assertThat(JsonPath.<Boolean>read(stranger.put("/api/users/" + family.teenName() + "/follow").body(),
				"$.requestedByMe")).isTrue();
		assertThat(JsonPath.<List<String>>read(family.guardian().get("/api/me/notifications").body(), "$.items[*].link"))
			.contains("/responsavel");
		assertThat(family.teen().post("/api/me/follow-requests/" + strangerName, "{}").statusCode()).isEqualTo(403);
		String detail = family.guardian().get("/api/guardian/minors/" + family.teenName()).body();
		assertThat(JsonPath.<List<String>>read(detail, "$.requests[*].username")).containsExactly(strangerName);
		assertThat(family.guardian().post("/api/guardian/minors/" + family.teenName() + "/follow-requests/" + strangerName,
				"{}").statusCode()).isEqualTo(204);
		assertThat(JsonPath.<List<String>>read(family.guardian().get("/api/guardian/minors/" + family.teenName()).body(),
				"$.followers[*].username")).containsExactly(strangerName);

		Map<String, Object> export = JsonPath.read(family.guardian().get("/api/guardian/minors/" + family.teenName() + "/export").body(), "$");
		assertThat(export).containsKeys("consentHistory", "guardian", "usage");
		List<String> kinds = JsonPath.read(family.guardian().get("/api/guardian/minors/" + family.teenName()).body(),
				"$.history[*].kind");
		assertThat(kinds).contains("controls", "suspended", "resumed");
	}

	@Test
	void theLinkEndsAtEighteenAndGuardiansCanEraseTheAccount() {
		Family grown = family();
		jdbc.sql("UPDATE users SET birth_date = ? WHERE username = ?")
			.param(LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusYears(18).minusDays(1))
			.param(grown.teenName())
			.update();
		guardians.releaseAdults();
		assertThat(grown.guardian().get("/api/guardian/minors").body()).isEqualTo("[]");
		assertThat(JsonPath.<Boolean>read(grown.teen().get("/api/me").body(), "$.minor")).isFalse();
		assertThat(grown.teen().put("/api/me/privacy", "{\"privateProfile\":false}").statusCode()).isEqualTo(200);

		Family erased = family();
		UUID erasedId = idOf(erased.teenName());
		assertThat(erased.guardian().delete("/api/guardian/minors/" + erased.teenName()).statusCode()).isEqualTo(204);
		assertThat(jdbc.sql("SELECT deleted_at IS NOT NULL FROM users WHERE id = ?").param(erasedId).query(Boolean.class).single())
			.isTrue();
		assertThat(jdbc.sql("SELECT count(*) FROM consent_events WHERE minor_id = ? AND kind = 'erased'")
			.param(erasedId)
			.query(Long.class)
			.single()).isEqualTo(1);
		assertThat(erased.guardian().get("/api/guardian/minors").body()).isEqualTo("[]");
	}

	private Family family() {
		String teenName = name();
		ApiClient visitor = new ApiClient(port).fetchCsrf();
		String guardianEmail = teenName + "-pai@example.com";
		visitor.post("/api/auth/register",
				register(teenName, LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusYears(16).toString(), "Rui", guardianEmail));
		String token = mailer.last(guardianEmail)
			.orElseThrow()
			.text()
			.replaceAll("(?s).*autorizar\\?codigo=([A-Za-z0-9_-]+).*", "$1");
		ApiClient guardian = ApiClient.loggedIn(port, name());
		String redirect = JsonPath.read(guardian.post("/api/me/age-check", "{\"returnTo\":\"/responsavel\"}").body(),
				"$.redirect");
		guardian.post("/api/me/age-check/" + redirect.replaceAll(".*sessao=([0-9a-f-]+).*", "$1") + "/test",
				"{\"adult\":true}");
		assertThat(guardian.post("/api/auth/guardian", decision(token, true)).statusCode()).isEqualTo(204);
		return new Family(teenName, login(teenName), guardian);
	}

	private UUID idOf(String username) {
		return jdbc.sql("SELECT id FROM users WHERE username = ?").param(username).query(UUID.class).single();
	}

	private ApiClient login(String name) {
		ApiClient client = new ApiClient(port).fetchCsrf();
		client.post("/api/auth/login", """
				{"email":"%s@example.com","password":"uma senha bem longa"}""".formatted(name));
		return client.fetchCsrf();
	}

	private static String decision(String token, boolean consent) {
		return "{\"token\":\"%s\",\"consent\":%s}".formatted(token, consent);
	}

	private static String register(String name, String birth, String guardianName, String guardianEmail) {
		return """
				{"username":"%s","email":"%s@example.com","password":"uma senha bem longa","displayName":"Ana",
				 "birthDate":"%s","acceptedTerms":true,"guardianName":%s,"guardianEmail":%s}""".formatted(name, name, birth,
				guardianName == null ? "null" : "\"" + guardianName + "\"",
				guardianEmail == null ? "null" : "\"" + guardianEmail + "\"");
	}

	private static String name() {
		return "m" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

	private record Family(String teenName, ApiClient teen, ApiClient guardian) {
	}

}
