package com.questiverso.privacy;

import static org.assertj.core.api.Assertions.assertThat;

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
class ContentPurgeTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private ContentPurge purge;

	@Test
	void textDeletedMoreThanThirtyDaysAgoIsErasedForGood() {
		ApiClient ana = ApiClient.loggedIn(port, unique());
		ApiClient bia = ApiClient.loggedIn(port, unique());
		String old = quest(ana, "Uma pergunta apagada há muito tempo");
		String recent = quest(ana, "Uma pergunta apagada ontem mesmo");
		String kept = quest(ana, "Uma pergunta que continua no ar");
		String answer = JsonPath.read(bia.post("/api/quests/" + kept + "/contributions", """
				{"depthLevel":"deep_dive","angle":"physics","body":"Um texto que a Bia apagou","sources":[{"url":"https://example.com","title":"Fonte"}]}""")
			.body(), "$.id");
		ana.delete("/api/quests/" + old);
		ana.delete("/api/quests/" + recent);
		bia.delete("/api/contributions/" + answer);
		jdbc.sql("UPDATE quests SET deleted_at = now() - interval '31 days' WHERE id = ?").param(UUID.fromString(old)).update();
		jdbc.sql("UPDATE contributions SET deleted_at = now() - interval '31 days' WHERE id = ?")
			.param(UUID.fromString(answer))
			.update();

		purge.run();

		Map<String, Object> purgedQuest = jdbc.sql("SELECT title, context, purged_at FROM quests WHERE id = ?")
			.param(UUID.fromString(old))
			.query()
			.singleRow();
		assertThat(purgedQuest.get("title")).isEqualTo(ContentPurge.PURGED_QUEST_TITLE);
		assertThat(purgedQuest.get("context")).isNull();
		assertThat(purgedQuest.get("purged_at")).isNotNull();
		assertThat(jdbc.sql("SELECT title FROM quests WHERE id = ?").param(UUID.fromString(recent)).query(String.class).single())
			.isEqualTo("Uma pergunta apagada ontem mesmo");
		assertThat(jdbc.sql("SELECT body FROM contributions WHERE id = ?").param(UUID.fromString(answer)).query(String.class).single())
			.isEqualTo(ContentPurge.PURGED_ANSWER);
		assertThat(jdbc.sql("SELECT count(*) FROM sources WHERE contribution_id = ?")
			.param(UUID.fromString(answer))
			.query(Long.class)
			.single()).isZero();
		assertThat(jdbc.sql("SELECT title FROM quests WHERE id = ?").param(UUID.fromString(kept)).query(String.class).single())
			.isEqualTo("Uma pergunta que continua no ar");
	}

	private static String quest(ApiClient author, String title) {
		return JsonPath.read(author.post("/api/quests", """
				{"title":"%s","type":"how_why","areas":["tempo"]}""".formatted(title)).body(), "$.id");
	}

	private static String unique() {
		return "p" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

}
