package com.questiverso.notification;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.questiverso.user.AuthorResponse;

@Repository
class NotificationRepository {

	private static final int EXCERPT = 140;

	private static final String VISIBLE = """
			FROM notifications n
			LEFT JOIN users a ON a.id = n.actor_id AND a.deleted_at IS NULL
			LEFT JOIN contributions c ON n.target_type = 'contribution' AND c.id = n.target_id
			LEFT JOIN labs l ON n.target_type = 'lab' AND l.id = n.target_id
			LEFT JOIN quests q ON q.id = CASE WHEN n.target_type = 'quest' THEN n.target_id
			                                  WHEN n.target_type = 'contribution' THEN c.quest_id
			                                  WHEN n.target_type = 'lab' THEN l.quest_id END
			WHERE n.user_id = :user
			  AND (n.actor_id IS NULL OR a.id IS NOT NULL)
			  AND NOT EXISTS (SELECT 1 FROM user_blocks b
			                  WHERE (b.blocker_id = n.user_id AND b.blocked_id = n.actor_id)
			                     OR (b.blocker_id = n.actor_id AND b.blocked_id = n.user_id))
			  AND (l.id IS NULL OR l.hidden_at IS NULL)
			  AND (n.type IN ('moderation', 'new_follower', 'follow_request', 'follow_accepted', 'guardian') OR (
			        q.id IS NOT NULL AND q.hidden_at IS NULL AND q.deleted_at IS NULL
			    AND (c.id IS NULL OR (c.hidden_at IS NULL AND c.deleted_at IS NULL))))
			""";

	private final JdbcClient jdbc;

	NotificationRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	List<NotificationResponse> page(UUID userId, Instant beforeAt, UUID beforeId, int limit) {
		String after = beforeAt == null ? "" : "AND (n.created_at, n.id) < (:at, :id)";
		JdbcClient.StatementSpec statement = jdbc.sql("""
				SELECT n.id, n.type, a.id, a.username, a.display_name, a.avatar_id, n.actor_count, n.detail, n.target_type,
				       n.target_id, q.id, q.title, coalesce(c.body, l.title), n.read_at IS NOT NULL, n.created_at
				%s %s
				ORDER BY n.created_at DESC, n.id DESC LIMIT :limit
				""".formatted(VISIBLE, after)).param("user", userId).param("limit", limit);
		if (beforeAt != null) {
			statement = statement.param("at", OffsetDateTime.ofInstant(beforeAt, ZoneOffset.UTC)).param("id", beforeId);
		}
		return statement.query((row, number) -> toResponse(row)).list();
	}

	long countUnread(UUID userId) {
		return jdbc.sql("SELECT count(*) %s AND n.read_at IS NULL".formatted(VISIBLE))
			.param("user", userId)
			.query(Long.class)
			.single();
	}

	void markRead(UUID userId, List<UUID> ids) {
		if (ids == null) {
			jdbc.sql("UPDATE notifications SET read_at = now() WHERE user_id = :user AND read_at IS NULL")
				.param("user", userId)
				.update();
			return;
		}
		if (ids.isEmpty()) {
			return;
		}
		jdbc.sql("UPDATE notifications SET read_at = now() WHERE user_id = :user AND read_at IS NULL AND id IN (:ids)")
			.param("user", userId)
			.param("ids", ids)
			.update();
	}

	List<String> muted(UUID userId) {
		return jdbc.sql("SELECT muted_notifications FROM users WHERE id = :user")
			.param("user", userId)
			.query((row, number) -> strings(row.getArray(1)))
			.single();
	}

	void mute(UUID userId, List<String> types) {
		jdbc.sql("UPDATE users SET muted_notifications = CAST(:types AS text[]) WHERE id = :user")
			.param("types", "{" + String.join(",", types) + "}")
			.param("user", userId)
			.update();
	}

	int forgetOlderThanDays(int days) {
		return jdbc.sql("DELETE FROM notifications WHERE created_at < now() - make_interval(days => :days)")
			.param("days", days)
			.update();
	}

	private static NotificationResponse toResponse(ResultSet row) throws SQLException {
		String type = row.getString(2);
		UUID actorId = row.getObject(3, UUID.class);
		AuthorResponse actor = actorId == null ? null
				: AuthorResponse.of(actorId, row.getString(4), row.getString(5), row.getObject(6, UUID.class));
		String targetType = row.getString(9);
		UUID targetId = row.getObject(10, UUID.class);
		UUID questId = row.getObject(11, UUID.class);
		String link = switch (type) {
			case "new_follower", "follow_accepted" -> actor == null ? null : "/u/" + actor.username();
			case "follow_request" -> "/pedidos";
			case "guardian" -> row.getString(8) != null && row.getString(8).endsWith("guardian") ? "/responsavel"
					: "/configuracoes#responsavel";
			default -> switch (targetType == null ? "" : targetType) {
				case "lab" -> "/lab/" + targetId;
				case "quest", "contribution" -> questId == null ? null : "/quest/" + questId;
				default -> null;
			};
		};
		return new NotificationResponse(row.getObject(1, UUID.class), type, actor, row.getInt(7), row.getString(8),
				targetType, row.getString(12), excerpt(row.getString(13)), link, row.getBoolean(14),
				row.getObject(15, OffsetDateTime.class).toInstant());
	}

	private static String excerpt(String text) {
		if (text == null) {
			return null;
		}
		String flat = text.replaceAll("\\s+", " ").strip();
		return flat.length() <= EXCERPT ? flat : flat.substring(0, EXCERPT).strip() + "…";
	}

	private static List<String> strings(Array array) throws SQLException {
		return array == null ? List.of() : Arrays.asList((String[]) array.getArray());
	}

}
