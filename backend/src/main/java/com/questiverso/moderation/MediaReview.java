package com.questiverso.moderation;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.media.MediaUrls;
import com.questiverso.notification.Notifications;
import com.questiverso.user.AuthorResponse;

@Service
class MediaReview {

	private static final int LIMIT = 60;

	private static final List<String> DECISIONS = List.of("approve", "reject", "block");

	private static final List<String> BLOCK_REASONS = List.of("minor_safety", "sexual_content", "other");

	private final JdbcClient jdbc;

	private final BlockedFiles blocked;

	private final ModerationLog log;

	private final Notifications notifications;

	MediaReview(JdbcClient jdbc, BlockedFiles blocked, ModerationLog log, Notifications notifications) {
		this.jdbc = jdbc;
		this.blocked = blocked;
		this.log = log;
		this.notifications = notifications;
	}

	@Transactional(readOnly = true)
	List<Item> pending(UUID moderatorId) {
		requireModerator(moderatorId);
		List<Item> items = new ArrayList<>();
		items.addAll(jdbc.sql("""
				SELECT m.id, m.created_at, m.purpose, u.id, u.username, u.display_name, u.avatar_id,
				       (SELECT q.id FROM quests q WHERE q.image_id = m.id AND q.deleted_at IS NULL LIMIT 1)
				FROM media m JOIN users u ON u.id = m.owner_id
				WHERE m.review_status = 'pending' ORDER BY m.created_at LIMIT :limit
				""").param("limit", LIMIT).query((row, number) -> {
			UUID id = row.getObject(1, UUID.class);
			UUID quest = row.getObject(8, UUID.class);
			return new Item("image", id, row.getObject(2, OffsetDateTime.class).toInstant(), row.getString(3),
					author(row, 4), MediaUrls.of(id), null, quest == null ? null : "/quest/" + quest);
		}).list());
		items.addAll(jdbc.sql("""
				SELECT v.id, v.created_at, u.id, u.username, u.display_name, u.avatar_id,
				       (SELECT q.id FROM quests q WHERE q.video_id = v.id AND q.deleted_at IS NULL LIMIT 1)
				FROM videos v JOIN users u ON u.id = v.owner_id
				WHERE v.review_status = 'pending' AND v.status = 'ready' ORDER BY v.created_at LIMIT :limit
				""").param("limit", LIMIT).query((row, number) -> {
			UUID id = row.getObject(1, UUID.class);
			UUID quest = row.getObject(7, UUID.class);
			return new Item("video", id, row.getObject(2, OffsetDateTime.class).toInstant(), "quest", author(row, 3),
					"/api/videos/" + id + "/poster", "/api/videos/" + id + "/stream", quest == null ? null : "/quest/" + quest);
		}).list());
		items.sort(Comparator.comparing(Item::createdAt));
		return items;
	}

	@Transactional
	void decide(UUID moderatorId, String kind, UUID id, Decision request) {
		requireModerator(moderatorId);
		boolean image = switch (kind) {
			case "image" -> true;
			case "video" -> false;
			default -> throw new NotFoundException("Arquivo não encontrado");
		};
		String decision = request == null ? null : request.decision();
		if (!DECISIONS.contains(decision)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "decision", "Escolha aprovar, recusar ou bloquear");
		}
		String table = image ? "media" : "videos";
		Map<String, Object> found = jdbc.sql("SELECT owner_id, original_sha256 FROM %s WHERE id = :id".formatted(table))
			.param("id", id)
			.query((row, number) -> {
				Map<String, Object> values = new java.util.HashMap<>();
				values.put("owner", row.getObject(1, UUID.class));
				values.put("sha", row.getString(2));
				return values;
			})
			.optional()
			.orElseThrow(() -> new NotFoundException("Arquivo não encontrado"));
		UUID owner = (UUID) found.get("owner");
		if ("approve".equals(decision)) {
			jdbc.sql("UPDATE %s SET review_status = 'approved' WHERE id = :id".formatted(table)).param("id", id).update();
			log.record(moderatorId, "approve_media", "user", owner, (image ? "Imagem " : "Vídeo ") + id);
			return;
		}
		if ("block".equals(decision)) {
			String reason = request.reason() == null ? "other" : request.reason();
			if (!BLOCK_REASONS.contains(reason)) {
				throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "reason", "Escolha um motivo válido");
			}
			String sha = (String) found.get("sha");
			if (sha == null) {
				throw new InvalidFieldException(HttpStatus.CONFLICT, "decision",
						"Este arquivo é antigo e não tem impressão digital. Recuse em vez de bloquear");
			}
			blocked.block(sha, image ? "image" : "video", reason, moderatorId);
			log.record(moderatorId, "block_file", "user", owner, (image ? "Imagem " : "Vídeo ") + id + " (" + reason + ")");
		}
		jdbc.sql("UPDATE %s SET review_status = 'rejected' WHERE id = :id".formatted(table)).param("id", id).update();
		if (image) {
			jdbc.sql("UPDATE quests SET image_id = NULL, image_alt = NULL WHERE image_id = :id").param("id", id).update();
			jdbc.sql("UPDATE users SET avatar_id = NULL WHERE avatar_id = :id").param("id", id).update();
		}
		else {
			jdbc.sql("UPDATE quests SET video_id = NULL WHERE video_id = :id").param("id", id).update();
		}
		log.record(moderatorId, "reject_media", "user", owner, (image ? "Imagem " : "Vídeo ") + id);
		notifications.moderation(owner, "user", owner, image ? "remove_image" : "remove_video");
	}

	private void requireModerator(UUID userId) {
		boolean moderator = jdbc.sql("SELECT EXISTS (SELECT 1 FROM users WHERE id = :id AND role IN ('moderator', 'admin'))")
			.param("id", userId)
			.query(Boolean.class)
			.single();
		if (!moderator) {
			throw new ForbiddenException("Só a moderação pode fazer isso");
		}
	}

	private static AuthorResponse author(java.sql.ResultSet row, int first) throws java.sql.SQLException {
		return AuthorResponse.of(row.getObject(first, UUID.class), row.getString(first + 1), row.getString(first + 2),
				row.getObject(first + 3, UUID.class));
	}

	record Item(String kind, UUID id, Instant createdAt, String purpose, AuthorResponse owner, String preview,
			String video, String usedIn) {
	}

	record Decision(String decision, String reason) {
	}

}
