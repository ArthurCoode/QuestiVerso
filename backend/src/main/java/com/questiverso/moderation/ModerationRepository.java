package com.questiverso.moderation;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.questiverso.media.MediaUrls;
import com.questiverso.user.AuthorResponse;

@Repository
class ModerationRepository {

	private static final int EXCERPT = 280;

	private final JdbcClient jdbc;

	ModerationRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	Optional<UUID> findOwnerOfVisible(ReportTarget target, UUID id) {
		String sql = switch (target) {
			case USER -> "SELECT id FROM users WHERE id = :id";
			case QUEST -> "SELECT author_id FROM quests WHERE id = :id AND hidden_at IS NULL AND deleted_at IS NULL";
			case CONTRIBUTION -> """
					SELECT c.author_id FROM contributions c JOIN quests q ON q.id = c.quest_id
					WHERE c.id = :id AND c.hidden_at IS NULL AND c.deleted_at IS NULL
					AND q.hidden_at IS NULL AND q.deleted_at IS NULL
					""";
			case LAB -> "SELECT host_id FROM labs WHERE id = :id AND hidden_at IS NULL";
		};
		return jdbc.sql(sql).param("id", id).query(UUID.class).optional();
	}

	Optional<UUID> findOwner(ReportTarget target, UUID id) {
		String sql = switch (target) {
			case USER -> "SELECT id FROM users WHERE id = :id";
			case QUEST -> "SELECT author_id FROM quests WHERE id = :id";
			case CONTRIBUTION -> "SELECT author_id FROM contributions WHERE id = :id";
			case LAB -> "SELECT host_id FROM labs WHERE id = :id";
		};
		return jdbc.sql(sql).param("id", id).query(UUID.class).optional();
	}

	long countReportsSince(UUID reporterId, Instant since) {
		return jdbc.sql("SELECT count(*) FROM reports WHERE reporter_id = :reporter AND created_at > :since")
			.param("reporter", reporterId)
			.param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
			.query(Long.class)
			.single();
	}

	void addReport(UUID reporterId, ReportTarget target, UUID targetId, ReportReason reason, String details) {
		jdbc.sql("""
				INSERT INTO reports (reporter_id, target_type, target_id, reason, details)
				VALUES (:reporter, :targetType, :targetId, :reason, :details)
				ON CONFLICT (reporter_id, target_type, target_id) WHERE status IN ('open', 'reviewing') DO NOTHING
				""")
			.param("reporter", reporterId)
			.param("targetType", target.value())
			.param("targetId", targetId)
			.param("reason", reason.value())
			.param("details", details)
			.update();
	}

	long countOpenReporters(ReportTarget target, UUID targetId) {
		return jdbc.sql("""
				SELECT count(DISTINCT reporter_id) FROM reports
				WHERE target_type = :targetType AND target_id = :targetId AND status IN ('open', 'reviewing')
				""").param("targetType", target.value()).param("targetId", targetId).query(Long.class).single();
	}

	boolean hide(ReportTarget target, UUID id) {
		return jdbc.sql("UPDATE %s SET hidden_at = now() WHERE id = :id AND hidden_at IS NULL".formatted(table(target)))
			.param("id", id)
			.update() > 0;
	}

	boolean restore(ReportTarget target, UUID id) {
		return jdbc.sql("UPDATE %s SET hidden_at = NULL WHERE id = :id AND hidden_at IS NOT NULL".formatted(table(target)))
			.param("id", id)
			.update() > 0;
	}

	void closeReports(ReportTarget target, UUID targetId, String status, UUID moderatorId) {
		jdbc.sql("""
				UPDATE reports SET status = :status, resolved_by = :moderator, resolved_at = now()
				WHERE target_type = :targetType AND target_id = :targetId AND status IN ('open', 'reviewing')
				""")
			.param("status", status)
			.param("moderator", moderatorId)
			.param("targetType", target.value())
			.param("targetId", targetId)
			.update();
	}

	List<OpenReport> findOpenReports(int limit) {
		return jdbc.sql("""
				SELECT r.target_type, r.target_id, r.reason, r.details, r.created_at, u.username, %1$s
				FROM reports r JOIN users u ON u.id = r.reporter_id
				WHERE r.status IN ('open', 'reviewing') ORDER BY %1$s DESC, r.created_at LIMIT :limit
				""".formatted(SafetyQueue.PRIORITY))
			.param("limit", limit)
			.query((row, number) -> new OpenReport(ReportTarget.fromValue(row.getString(1)), row.getObject(2, UUID.class),
					row.getString(3), row.getString(4), instant(row, 5), row.getString(6), row.getBoolean(7)))
			.list();
	}

	Optional<ModerationQueueItem.Preview> preview(ReportTarget target, UUID id) {
		return switch (target) {
			case USER -> jdbc.sql("""
					SELECT id, username, display_name, bio, suspended_until, avatar_id FROM users WHERE id = :id
					""").param("id", id).query((row, number) -> {
				AuthorResponse person = person(row, 1);
				return new ModerationQueueItem.Preview("@" + person.username(), row.getString(4), person,
						"/u/" + person.username(), false, nullableInstant(row, 5),
						MediaUrls.of(row.getObject(6, UUID.class)), "Foto de perfil de @" + person.username(), null);
			}).optional();
			case QUEST -> jdbc.sql("""
					SELECT u.id, u.username, u.display_name, q.title, q.context, q.hidden_at IS NOT NULL, q.id, q.image_id,
					       q.image_alt, q.video_id
					FROM quests q JOIN users u ON u.id = q.author_id WHERE q.id = :id AND q.deleted_at IS NULL
					""").param("id", id).query((row, number) -> new ModerationQueueItem.Preview(row.getString(4),
					excerpt(row.getString(5)), person(row, 1), "/quest/" + row.getObject(7, UUID.class),
					row.getBoolean(6), null, MediaUrls.of(row.getObject(8, UUID.class)), row.getString(9),
					row.getObject(10, UUID.class) == null ? null : "/api/videos/" + row.getObject(10, UUID.class) + "/stream")).optional();
			case CONTRIBUTION -> jdbc.sql("""
					SELECT u.id, u.username, u.display_name, q.title, c.body, c.hidden_at IS NOT NULL, q.id
					FROM contributions c JOIN quests q ON q.id = c.quest_id JOIN users u ON u.id = c.author_id
					WHERE c.id = :id AND c.deleted_at IS NULL
					""").param("id", id).query((row, number) -> new ModerationQueueItem.Preview(row.getString(4),
					excerpt(row.getString(5)), person(row, 1), "/quest/" + row.getObject(7, UUID.class),
					row.getBoolean(6), null, null, null, null)).optional();
			case LAB -> jdbc.sql("""
					SELECT u.id, u.username, u.display_name, coalesce(l.title, q.title), l.status, l.hidden_at IS NOT NULL, l.id
					FROM labs l JOIN quests q ON q.id = l.quest_id JOIN users u ON u.id = l.host_id WHERE l.id = :id
					""").param("id", id).query((row, number) -> new ModerationQueueItem.Preview(row.getString(4),
					row.getString(5).equals("live") ? "Ao vivo agora" : "Encerrado", person(row, 1),
					"/lab/" + row.getObject(7, UUID.class), row.getBoolean(6), null, null, null, null)).optional();
		};
	}

	boolean removeImage(ReportTarget target, UUID id) {
		String column = switch (target) {
			case QUEST -> "image_id";
			case USER -> "avatar_id";
			default -> throw new IllegalArgumentException("Only quests and people have images");
		};
		String table = target == ReportTarget.QUEST ? "quests" : "users";
		String alt = target == ReportTarget.QUEST ? ", image_alt = NULL" : "";
		UUID image = jdbc.sql("SELECT %s FROM %s WHERE id = :id".formatted(column, table))
			.param("id", id)
			.query(UUID.class)
			.optional()
			.orElse(null);
		if (image == null) {
			return false;
		}
		jdbc.sql("UPDATE %s SET %s = NULL%s WHERE id = :id".formatted(table, column, alt)).param("id", id).update();
		jdbc.sql("DELETE FROM media WHERE id = :image").param("image", image).update();
		return true;
	}

	boolean removeVideo(UUID questId) {
		UUID video = jdbc.sql("SELECT video_id FROM quests WHERE id = :id").param("id", questId).query(UUID.class).optional().orElse(null);
		if (video == null) {
			return false;
		}
		jdbc.sql("UPDATE quests SET video_id = NULL WHERE id = :id").param("id", questId).update();
		jdbc.sql("DELETE FROM videos WHERE id = :video").param("video", video).update();
		return true;
	}

	List<ModerationActionResponse> findRecentActions(int limit) {
		return jdbc.sql("""
				SELECT a.id, a.action, a.target_type, a.target_id, u.username, a.note, a.created_at
				FROM moderation_actions a LEFT JOIN users u ON u.id = a.moderator_id
				ORDER BY a.created_at DESC, a.id DESC LIMIT :limit
				""")
			.param("limit", limit)
			.query((row, number) -> new ModerationActionResponse(row.getObject(1, UUID.class), row.getString(2),
					row.getString(3), row.getObject(4, UUID.class), row.getString(5), row.getString(6), instant(row, 7)))
			.list();
	}

	private static String table(ReportTarget target) {
		return switch (target) {
			case QUEST -> "quests";
			case CONTRIBUTION -> "contributions";
			case LAB -> "labs";
			case USER -> throw new IllegalArgumentException("People are suspended, not hidden");
		};
	}

	private static AuthorResponse person(ResultSet row, int first) throws SQLException {
		return new AuthorResponse(row.getObject(first, UUID.class), row.getString(first + 1), row.getString(first + 2));
	}

	private static String excerpt(String text) {
		if (text == null || text.length() <= EXCERPT) {
			return text;
		}
		return text.substring(0, EXCERPT).strip() + "…";
	}

	private static Instant instant(ResultSet row, int column) throws SQLException {
		return row.getObject(column, OffsetDateTime.class).toInstant();
	}

	private static Instant nullableInstant(ResultSet row, int column) throws SQLException {
		OffsetDateTime value = row.getObject(column, OffsetDateTime.class);
		return value == null ? null : value.toInstant();
	}

	record OpenReport(ReportTarget target, UUID targetId, String reason, String details, Instant at,
			String reporter, boolean priority) {
	}

}
