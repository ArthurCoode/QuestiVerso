package com.questiverso.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.jayway.jsonpath.JsonPath;
import com.questiverso.RecordingMailer;
import com.questiverso.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = { "questiverso.minors.enabled=true", "questiverso.minors.minimum-age=16",
				"questiverso.site-url=https://questiverso.test" })
class MinorsTests {

	@LocalServerPort
	private int port;

	@Autowired
	private RecordingMailer mailer;

	@Test
	void teenagersWaitForTheirGuardianAndStayPrivate() {
		ApiClient visitor = new ApiClient(port).fetchCsrf();
		assertThat(JsonPath.<Integer>read(visitor.get("/api/auth/registration-rules").body(), "$.minimumAge")).isEqualTo(16);

		String name = name();
		String birth = LocalDate.now().minusYears(17).toString();
		HttpResponse<String> noGuardian = visitor.post("/api/auth/register", register(name, birth, null, null));
		assertThat(noGuardian.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<String>read(noGuardian.body(), "$.errors.guardianName")).contains("responsável");
		HttpResponse<String> tooYoung = visitor.post("/api/auth/register",
				register(name, LocalDate.now().minusYears(15).toString(), "Rita", "rita@example.com"));
		assertThat(JsonPath.<String>read(tooYoung.body(), "$.errors.birthDate")).contains("16 anos");

		String guardian = name + "-mae@example.com";
		HttpResponse<String> created = visitor.post("/api/auth/register", register(name, birth, "Rita", guardian));
		assertThat(created.statusCode()).isEqualTo(201);
		assertThat(JsonPath.<Boolean>read(created.body(), "$.guardianPending")).isTrue();
		assertThat(JsonPath.<Boolean>read(created.body(), "$.privateProfile")).isTrue();

		ApiClient teen = new ApiClient(port).fetchCsrf();
		teen.post("/api/auth/login", """
				{"email":"%s@example.com","password":"uma senha bem longa"}""".formatted(name));
		teen.fetchCsrf();
		HttpResponse<String> blocked = teen.post("/api/quests", """
				{"title":"Por que o céu é azul de dia?","type":"how_why","areas":["materia"]}""");
		assertThat(blocked.statusCode()).isEqualTo(403);
		assertThat(blocked.body()).contains("autorização do seu responsável");
		assertThat(teen.put("/api/me/privacy", "{\"privateProfile\":false}").statusCode()).isEqualTo(403);

		var mail = mailer.last(guardian).orElseThrow();
		assertThat(mail.text()).contains("Olá, Rita!").contains("https://questiverso.test/autorizar?codigo=");
		String token = mail.text().replaceAll("(?s).*autorizar\\?codigo=([A-Za-z0-9_-]+).*", "$1");
		assertThat(JsonPath.<String>read(visitor.get("/api/auth/guardian?token=" + token).body(), "$.childName")).isEqualTo("Ana");
		assertThat(visitor.post("/api/auth/guardian", "{\"token\":\"%s\",\"consent\":true}".formatted(token)).statusCode())
			.isEqualTo(204);
		assertThat(visitor.post("/api/auth/guardian", "{\"token\":\"%s\",\"consent\":true}".formatted(token)).statusCode())
			.isEqualTo(400);

		assertThat(JsonPath.<Boolean>read(teen.get("/api/me").body(), "$.guardianPending")).isFalse();
		assertThat(teen.post("/api/quests", """
				{"title":"Por que o céu é azul de dia?","type":"how_why","areas":["materia"]}""").statusCode()).isEqualTo(201);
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

}
