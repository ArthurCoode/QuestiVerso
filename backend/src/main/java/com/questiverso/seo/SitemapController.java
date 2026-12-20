package com.questiverso.seo;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SitemapController {

	static final int LIMIT = 45_000;

	private final JdbcClient jdbc;

	SitemapController(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@GetMapping("/api/sitemap")
	@Transactional(readOnly = true)
	ResponseEntity<SitemapResponse> sitemap() {
		List<SitemapResponse.QuestEntry> quests = jdbc.sql("""
				SELECT q.id, greatest(q.created_at, q.edited_at,
				       (SELECT max(c.created_at) FROM contributions c
				        WHERE c.quest_id = q.id AND c.hidden_at IS NULL AND c.deleted_at IS NULL)) AS updated_at
				FROM quests q
				JOIN users u ON u.id = q.author_id
				WHERE q.hidden_at IS NULL AND q.deleted_at IS NULL AND NOT u.private_profile
				  AND (u.suspended_until IS NULL OR u.suspended_until < now())
				ORDER BY updated_at DESC
				LIMIT :limit
				""")
			.param("limit", LIMIT)
			.query((row, index) -> new SitemapResponse.QuestEntry(row.getObject("id", UUID.class),
					row.getObject("updated_at", java.time.OffsetDateTime.class).toInstant()))
			.list();
		List<SitemapResponse.PersonEntry> people = jdbc.sql("""
				SELECT u.username, max(activity.at) AS updated_at
				FROM users u
				JOIN (SELECT author_id AS user_id, coalesce(edited_at, created_at) AS at FROM quests
				      WHERE hidden_at IS NULL AND deleted_at IS NULL
				      UNION ALL
				      SELECT author_id, created_at FROM contributions
				      WHERE hidden_at IS NULL AND deleted_at IS NULL) activity ON activity.user_id = u.id
				WHERE (u.suspended_until IS NULL OR u.suspended_until < now()) AND NOT u.private_profile
				GROUP BY u.username
				ORDER BY updated_at DESC
				LIMIT :limit
				""")
			.param("limit", LIMIT)
			.query((row, index) -> new SitemapResponse.PersonEntry(row.getString("username"),
					row.getObject("updated_at", java.time.OffsetDateTime.class).toInstant()))
			.list();
		return ResponseEntity.ok()
			.cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
			.body(new SitemapResponse(quests, people));
	}

	record SitemapResponse(List<QuestEntry> quests, List<PersonEntry> people) {

		record QuestEntry(UUID id, Instant updatedAt) {
		}

		record PersonEntry(String username, Instant updatedAt) {
		}

	}

}
