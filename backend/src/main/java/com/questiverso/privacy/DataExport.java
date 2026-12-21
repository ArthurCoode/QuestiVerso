package com.questiverso.privacy;

import java.sql.Array;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataExport {

	static final int PER_HOUR = 5;

	private final JdbcClient jdbc;

	DataExport(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Transactional(readOnly = true)
	public Map<String, Object> of(UUID userId) {
		Map<String, Object> account = rows("""
				SELECT id, username, email, display_name, bio, birth_date, role, created_at, updated_at,
				       suspended_until, terms_version, terms_accepted_at, private_profile,
				       CASE WHEN avatar_id IS NULL THEN NULL ELSE '/api/media/' || avatar_id END AS avatar
				FROM users WHERE id = :user
				""", userId).getFirst();

		Map<String, Object> data = new LinkedHashMap<>();
		data.put("about", "Cópia dos dados que o QuestiVerso guarda sobre você, gerada a pedido seu (LGPD, art. 18).");
		data.put("generatedAt", Instant.now().toString());
		data.put("username", account.get("username"));
		data.put("account", account);
		data.put("quests", rows("""
				SELECT q.id, q.title, q.context, q.type, q.status_badge, q.image_alt,
				       CASE WHEN q.image_id IS NULL THEN NULL ELSE '/api/media/' || q.image_id END AS image,
				       (SELECT array_agg(a.area_slug ORDER BY a.area_slug) FROM quest_areas a WHERE a.quest_id = q.id) AS areas,
				       q.created_at, q.edited_at, q.deleted_at, q.hidden_at
				FROM quests q WHERE q.author_id = :user ORDER BY q.created_at
				""", userId));
		data.put("answers", rows("""
				SELECT c.id, c.quest_id, q.title AS quest_title, c.depth_level, c.angle, c.body, c.think_count,
				       (SELECT array_agg(s.url ORDER BY s.created_at) FROM sources s WHERE s.contribution_id = c.id) AS sources,
				       c.created_at, c.edited_at, c.deleted_at, c.hidden_at
				FROM contributions c JOIN quests q ON q.id = c.quest_id
				WHERE c.author_id = :user ORDER BY c.created_at
				""", userId));
		data.put("madeMeThink", rows("""
				SELECT r.contribution_id, r.created_at FROM reactions r WHERE r.user_id = :user ORDER BY r.created_at
				""", userId));
		data.put("following", rows("""
				SELECT u.username, f.created_at FROM follows f JOIN users u ON u.id = f.followed_id
				WHERE f.follower_id = :user ORDER BY f.created_at
				""", userId));
		data.put("followers", rows("""
				SELECT u.username, f.created_at FROM follows f JOIN users u ON u.id = f.follower_id
				WHERE f.followed_id = :user ORDER BY f.created_at
				""", userId));
		data.put("followRequestsSent", rows("""
				SELECT u.username, r.created_at FROM follow_requests r JOIN users u ON u.id = r.target_id
				WHERE r.requester_id = :user ORDER BY r.created_at
				""", userId));
		data.put("followRequestsReceived", rows("""
				SELECT u.username, r.created_at FROM follow_requests r JOIN users u ON u.id = r.requester_id
				WHERE r.target_id = :user ORDER BY r.created_at
				""", userId));
		data.put("videos", rows("""
				SELECT id, status, duration_ms, width, height, size_bytes, captions IS NOT NULL AS captioned, created_at,
				       CASE WHEN status = 'ready' THEN '/api/videos/' || id || '/stream' END AS video
				FROM videos WHERE owner_id = :user ORDER BY created_at
				""", userId));
		data.put("guardianConsent", rows("""
				SELECT guardian_name, guardian_email, consented_at, revoked_at, created_at FROM guardian_consents WHERE user_id = :user
				""", userId));
		data.put("guardian", rows("""
				SELECT g.username AS guardian, l.linked_at, l.daily_minutes, l.rest_from, l.rest_until, l.approve_followers,
				       l.suspended_at
				FROM guardian_links l JOIN users g ON g.id = l.guardian_id WHERE l.minor_id = :user
				""", userId));
		data.put("guardianOf", rows("""
				SELECT m.username AS minor, l.linked_at FROM guardian_links l JOIN users m ON m.id = l.minor_id
				WHERE l.guardian_id = :user ORDER BY l.linked_at
				""", userId));
		data.put("consentHistory", rows("""
				SELECT e.kind, e.detail::text AS detail, a.username AS actor, e.created_at
				FROM consent_events e LEFT JOIN users a ON a.id = e.actor_id WHERE e.minor_id = :user ORDER BY e.created_at, e.id
				""", userId));
		data.put("ageChecks", rows("""
				SELECT provider, status, adult, created_at, decided_at FROM age_checks WHERE user_id = :user ORDER BY created_at
				""", userId));
		data.put("usage", rows("""
				SELECT day, seconds / 60 AS minutes FROM usage_days WHERE user_id = :user ORDER BY day
				""", userId));
		data.put("blocked", rows("""
				SELECT u.username, b.created_at FROM user_blocks b JOIN users u ON u.id = b.blocked_id
				WHERE b.blocker_id = :user ORDER BY b.created_at
				""", userId));
		data.put("wormholes", rows("""
				SELECT from_quest_id, to_quest_id, relation, created_at FROM quest_links WHERE created_by = :user ORDER BY created_at
				""", userId));
		data.put("labsHosted", rows("""
				SELECT id, quest_id, title, type, status, started_at, ended_at, hidden_at, created_at
				FROM labs WHERE host_id = :user ORDER BY created_at
				""", userId));
		data.put("labsJoined", rows("""
				SELECT lab_id, role, joined_at, removed_at FROM lab_participants WHERE user_id = :user ORDER BY joined_at
				""", userId));
		data.put("labEditsWritten", jdbc.sql("SELECT count(*) FROM lab_events WHERE author_id = :user")
			.param("user", userId)
			.query(Long.class)
			.single());
		data.put("images", rows("""
				SELECT '/api/media/' || id AS url, purpose, width, height, created_at FROM media WHERE owner_id = :user ORDER BY created_at
				""", userId));
		data.put("reportsMade", rows("""
				SELECT target_type, target_id, reason, details, status, created_at, resolved_at
				FROM reports WHERE reporter_id = :user ORDER BY created_at
				""", userId));
		data.put("notifications", rows("""
				SELECT type, target_type, target_id, read_at, created_at FROM notifications WHERE user_id = :user ORDER BY created_at
				""", userId));
		return data;
	}

	private List<Map<String, Object>> rows(String sql, UUID userId) {
		return jdbc.sql(sql).param("user", userId).query().listOfRows().stream().map(DataExport::readable).toList();
	}

	private static Map<String, Object> readable(Map<String, Object> row) {
		Map<String, Object> out = new LinkedHashMap<>();
		row.forEach((column, value) -> out.put(camel(column), plain(value)));
		return out;
	}

	private static Object plain(Object value) {
		try {
			return switch (value) {
				case null -> null;
				case Timestamp time -> time.toInstant().toString();
				case OffsetDateTime time -> time.toInstant().toString();
				case Date date -> date.toLocalDate().toString();
				case UUID id -> id.toString();
				case Array array -> List.of((Object[]) array.getArray()).stream().map(DataExport::plain).toList();
				default -> value;
			};
		}
		catch (SQLException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static String camel(String column) {
		StringBuilder name = new StringBuilder();
		boolean upper = false;
		for (char letter : column.toCharArray()) {
			if (letter == '_') {
				upper = true;
			}
			else {
				name.append(upper ? Character.toUpperCase(letter) : letter);
				upper = false;
			}
		}
		return name.toString();
	}

}
