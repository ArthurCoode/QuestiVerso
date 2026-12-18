package com.questiverso.seo;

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
class SitemapTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void theSitemapListsOnlyWhatVisitorsCanOpen() {
		String anaName = "s" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
		String quietName = "s" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
		ApiClient ana = ApiClient.loggedIn(port, anaName);
		ApiClient.loggedIn(port, quietName);
		String shown = quest(ana, "Por que o gelo boia na água?");
		String hidden = quest(ana, "Uma quest escondida pela moderação");
		String deleted = quest(ana, "Uma quest que a Ana apagou depois");
		jdbc.sql("UPDATE quests SET hidden_at = now() WHERE id = ?").param(UUID.fromString(hidden)).update();
		ana.delete("/api/quests/" + deleted);

		var response = new ApiClient(port).get("/api/sitemap");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("public");
		List<String> quests = JsonPath.read(response.body(), "$.quests[*].id");
		assertThat(quests).contains(shown).doesNotContain(hidden, deleted);
		assertThat(JsonPath.<List<String>>read(response.body(), "$.quests[?(@.id == '%s')].updatedAt".formatted(shown)))
			.hasSize(1);
		List<String> people = JsonPath.read(response.body(), "$.people[*].username");
		assertThat(people).contains(anaName).doesNotContain(quietName);
	}

	private static String quest(ApiClient client, String title) {
		return JsonPath.read(client.post("/api/quests", """
				{"title":"%s","type":"how_why","areas":["materia"]}""".formatted(title)).body(), "$.id");
	}

}
