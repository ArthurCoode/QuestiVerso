package com.questiverso.feed;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.questiverso.block.Blocks;
import com.questiverso.user.Audience;
import com.questiverso.quest.DepthLevel;
import com.questiverso.user.AuthorResponse;

@Repository
class FeedRepository {

	private final JdbcClient jdbc;

	FeedRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	List<Entry> findRecent(UUID viewerId, UUID cursor, int limit) {
		String after = cursor == null ? "" : "AND id < :after";
		JdbcClient.StatementSpec statement = jdbc.sql("""
				SELECT id, created_at FROM quests WHERE hidden_at IS NULL AND deleted_at IS NULL %s AND %s
				ORDER BY id DESC LIMIT :limit
				""".formatted(after, Blocks.notBlocked("author_id") + " AND " + Audience.canSee("author_id")))
			.param("limit", limit)
			.param("viewer", viewerId, java.sql.Types.OTHER);
		if (cursor != null) {
			statement = statement.param("after", cursor);
		}
		return statement.query((row, number) -> new Entry(row.getObject("id", UUID.class),
				row.getObject("created_at", OffsetDateTime.class).toInstant(), null))
			.list();
	}

	List<Entry> findFollowing(UUID userId, Cursor cursor, int limit) {
		String after = cursor == null ? "" : "WHERE (at, quest_id) < (:at, :after)";
		JdbcClient.StatementSpec statement = jdbc.sql("""
				WITH activity AS (
				    SELECT q.id AS quest_id, q.created_at AS at, q.author_id AS actor_id,
				           CAST(NULL AS VARCHAR) AS depth_level, 'created' AS kind
				    FROM quests q JOIN follows f ON f.followed_id = q.author_id AND f.follower_id = :user
				    WHERE q.hidden_at IS NULL AND q.deleted_at IS NULL
				    UNION ALL
				    SELECT c.quest_id, c.created_at, c.author_id, c.depth_level, 'answered'
				    FROM contributions c JOIN follows f ON f.followed_id = c.author_id AND f.follower_id = :user
				    JOIN quests q ON q.id = c.quest_id AND q.hidden_at IS NULL AND q.deleted_at IS NULL
				    WHERE c.hidden_at IS NULL AND c.deleted_at IS NULL AND %1$s
				), latest AS (
				    SELECT DISTINCT ON (quest_id) quest_id, at, actor_id, depth_level, kind FROM activity
				    ORDER BY quest_id, at DESC
				)
				SELECT l.quest_id, l.at, l.depth_level, l.kind, u.id AS actor_id, u.username, u.display_name, u.avatar_id
				FROM (SELECT * FROM latest %2$s) l JOIN users u ON u.id = l.actor_id
				ORDER BY l.at DESC, l.quest_id DESC LIMIT :limit
				""".formatted(Blocks.notBlocked("q.author_id") + " AND " + Audience.canSee("q.author_id"), after))
			.param("user", userId)
			.param("viewer", userId)
			.param("limit", limit);
		if (cursor != null) {
			statement = statement.param("at", OffsetDateTime.ofInstant(cursor.at(), ZoneOffset.UTC))
				.param("after", cursor.id());
		}
		return statement.query((row, number) -> {
			String level = row.getString("depth_level");
			return new Entry(row.getObject("quest_id", UUID.class),
					row.getObject("at", OffsetDateTime.class).toInstant(),
					new FeedResponse.Reason(row.getString("kind"),
							AuthorResponse.of(row.getObject("actor_id", UUID.class), row.getString("username"),
									row.getString("display_name"), row.getObject("avatar_id", UUID.class)),
							level == null ? null : DepthLevel.fromValue(level)));
		}).list();
	}

	record Entry(UUID questId, Instant at, FeedResponse.Reason reason) {
	}

	record Cursor(Instant at, UUID id) {

		private static final String SEPARATOR = "_";

		static Cursor parse(String value) {
			String[] parts = value.split(SEPARATOR, -1);
			if (parts.length != 2) {
				throw new IllegalArgumentException("Invalid cursor");
			}
			return new Cursor(Instant.parse(parts[0]), UUID.fromString(parts[1]));
		}

		String value() {
			return at + SEPARATOR + id;
		}

	}

}
