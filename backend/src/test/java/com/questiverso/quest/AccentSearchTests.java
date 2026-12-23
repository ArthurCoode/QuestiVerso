package com.questiverso.quest;

import static org.assertj.core.api.Assertions.assertThat;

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
class AccentSearchTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void searchIgnoresAccentsAndCase() {
		String marker = UUID.randomUUID().toString().substring(0, 6);
		String name = "s" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		ApiClient ana = ApiClient.loggedIn(port, name);
		jdbc.sql("UPDATE users SET display_name = ? WHERE username = ?").param("Joaquim Ávila " + marker).param(name).update();
		String title = "Física quântica explica a ação à distância " + marker + "?";
		ana.post("/api/quests", """
				{"title":"%s","type":"how_why","areas":["materia"]}""".formatted(title));

		assertThat(titles("fisica quantica")).contains(title);
		assertThat(titles("ACAO A DISTANCIA " + marker)).containsExactly(title);
		assertThat(titles("Física")).contains(title);
		assertThat(titles("física_" + marker)).isEmpty();

		String asked = "Por que o gelo boia na água " + marker + "?";
		ana.post("/api/quests", """
				{"title":"%s","context":"Pensei que toda matéria sólida afundasse no próprio líquido.","type":"how_why","areas":["materia"]}"""
			.formatted(asked));
		assertThat(titles("materia solida afundasse")).contains(asked);
		assertThat(JsonPath.<List<String>>read(new ApiClient(port).get("/api/users?q=avila%20" + marker).body(),
				"$.items[*].username")).containsExactly(name);
	}

	private List<String> titles(String search) {
		String query = java.net.URLEncoder.encode(search, java.nio.charset.StandardCharsets.UTF_8);
		return JsonPath.read(new ApiClient(port).get("/api/quests?q=" + query).body(), "$.items[*].title");
	}

}
