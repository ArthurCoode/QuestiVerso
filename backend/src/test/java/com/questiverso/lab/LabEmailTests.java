package com.questiverso.lab;

import static org.assertj.core.api.Assertions.assertThat;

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
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = { "questiverso.email.verification-required=true", "questiverso.site-url=https://questiverso.test" })
class LabEmailTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void peopleWithoutAConfirmedEmailOnlyWatch() throws Exception {
		ApiClient ana = ApiClient.loggedIn(port, name());
		jdbc.sql("UPDATE users SET email_verified_at = now() WHERE id = ?")
			.param(UUID.fromString(JsonPath.read(ana.get("/api/me").body(), "$.id")))
			.update();
		String quest = JsonPath.read(ana.post("/api/quests", """
				{"title":"Por que a água ferve mais rápido no alto?","type":"how_why","areas":["materia"]}""").body(), "$.id");
		String lab = JsonPath.read(ana.post("/api/labs", """
				{"questId":"%s","type":"explore"}""".formatted(quest)).body(), "$.id");
		ApiClient bia = ApiClient.loggedIn(port, name());

		try (LabSocketClient socket = LabSocketClient.connect(port, lab, bia.sessionCookie())) {
			String ready = socket.nextText("ready");
			assertThat(JsonPath.<String>read(ready, "$.role")).isEqualTo("viewer");
			assertThat(JsonPath.<String>read(ready, "$.reason")).isEqualTo("email");
			socket.send(LabRooms.UPDATE, LabTests.say("sem e-mail"));
			socket.nextText("error");
		}
		assertThat(JsonPath.<Integer>read(ana.get("/api/labs/" + lab).body(), "$.eventCount")).isZero();
	}

	private static String name() {
		return "e_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

}
