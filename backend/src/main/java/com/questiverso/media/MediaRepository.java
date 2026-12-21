package com.questiverso.media;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.questiverso.user.Audience;

@Repository
class MediaRepository {

	private final JdbcClient jdbc;

	MediaRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	UUID newId() {
		return jdbc.sql("SELECT uuidv7()").query(UUID.class).single();
	}

	void insert(UUID id, UUID ownerId, MediaPurpose purpose, ImageProcessor.Processed image, String storageKey,
			String sha256, boolean needsReview) {
		jdbc.sql("""
				INSERT INTO media (id, owner_id, purpose, content_type, width, height, bytes, storage_key, size_bytes,
				                   original_sha256, review_status)
				VALUES (:id, :owner, :purpose, 'image/jpeg', :width, :height, :bytes, :key, :size, :sha, :review)
				""")
			.param("sha", sha256)
			.param("review", needsReview ? "pending" : "approved")
			.param("id", id)
			.param("owner", ownerId)
			.param("purpose", purpose.value())
			.param("width", image.width())
			.param("height", image.height())
			.param("bytes", storageKey == null ? image.bytes() : null)
			.param("key", storageKey)
			.param("size", image.bytes().length)
			.update();
	}

	long countSince(UUID ownerId, Instant since) {
		return jdbc.sql("SELECT count(*) FROM media WHERE owner_id = :owner AND created_at >= :since")
			.param("owner", ownerId)
			.param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
			.query(Long.class)
			.single();
	}

	Optional<Stored> findReadable(UUID id, UUID viewerId) {
		return jdbc.sql("""
				SELECT m.bytes, m.storage_key, m.owner_id,
				       m.review_status = 'approved' AND (
				           EXISTS (SELECT 1 FROM users u WHERE u.avatar_id = m.id AND NOT qv_is_minor(u.birth_date))
				           OR EXISTS (SELECT 1 FROM quests q WHERE q.image_id = m.id
				                      AND q.hidden_at IS NULL AND q.deleted_at IS NULL AND %s)) AS public,
				       (m.review_status = 'approved' AND (
				           EXISTS (SELECT 1 FROM users u WHERE u.avatar_id = m.id
				                   AND coalesce(qv_visible_to(u.id, CAST(:viewer AS uuid)), false))
				           OR EXISTS (SELECT 1 FROM quests q WHERE q.image_id = m.id
				                      AND q.hidden_at IS NULL AND q.deleted_at IS NULL AND %s)))
				       OR EXISTS (SELECT 1 FROM guardian_links g WHERE g.minor_id = m.owner_id
				                  AND g.guardian_id = CAST(:viewer AS uuid))
				       OR EXISTS (SELECT 1 FROM users x WHERE x.id = CAST(:viewer AS uuid) AND x.role IN ('moderator', 'admin'))
				       AS shared
				FROM media m WHERE m.id = :id
				""".formatted(Audience.isOpen("q.author_id"), Audience.canSee("q.author_id")))
			.param("id", id)
			.param("viewer", viewerId, java.sql.Types.OTHER)
			.query((row, number) -> new Stored(row.getBytes("bytes"), row.getString("storage_key"), row.getBoolean("public"),
					viewerId != null && viewerId.equals(row.getObject("owner_id", UUID.class)) || row.getBoolean("shared")))
			.optional()
			.filter(stored -> stored.isPublic() || stored.ownedByViewer());
	}

	boolean isUsable(UUID id, UUID ownerId, MediaPurpose purpose) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM media WHERE id = :id AND owner_id = :owner AND purpose = :purpose)")
			.param("id", id)
			.param("owner", ownerId)
			.param("purpose", purpose.value())
			.query(Boolean.class)
			.single();
	}

	int deleteUnusedBefore(Instant before) {
		return jdbc.sql("""
				DELETE FROM media m WHERE m.created_at < :before
				AND NOT EXISTS (SELECT 1 FROM quests q WHERE q.image_id = m.id)
				AND NOT EXISTS (SELECT 1 FROM users u WHERE u.avatar_id = m.id)
				""")
			.param("before", OffsetDateTime.ofInstant(before, ZoneOffset.UTC))
			.update();
	}

	record Stored(byte[] bytes, String storageKey, boolean isPublic, boolean ownedByViewer) {

		Stored withBytes(byte[] content) {
			return new Stored(content, storageKey, isPublic, ownedByViewer);
		}

	}

}
