package com.questiverso.video;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.questiverso.user.Audience;

@Repository
class VideoRepository {

	private static final String READABLE = """
			(v.owner_id = CAST(:viewer AS uuid) OR (v.status = 'ready' AND (
			    (v.review_status = 'approved' AND EXISTS (
			        SELECT 1 FROM quests q WHERE q.video_id = v.id AND q.hidden_at IS NULL AND q.deleted_at IS NULL AND %s))
			    OR EXISTS (SELECT 1 FROM guardian_links g WHERE g.minor_id = v.owner_id AND g.guardian_id = CAST(:viewer AS uuid))
			    OR EXISTS (SELECT 1 FROM users x WHERE x.id = CAST(:viewer AS uuid) AND x.role IN ('moderator', 'admin')))))
			""".formatted(Audience.canSee("q.author_id"));

	private final JdbcClient jdbc;

	VideoRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	UUID create(UUID ownerId, String contentType, long size, boolean needsReview) {
		UUID id = jdbc.sql("SELECT uuidv7()").query(UUID.class).single();
		jdbc.sql("""
				INSERT INTO videos (id, owner_id, content_type, declared_bytes, original_key, review_status)
				VALUES (:id, :owner, :type, :size, :key, :review)
				""")
			.param("review", needsReview ? "pending" : "approved")
			.param("id", id)
			.param("owner", ownerId)
			.param("type", contentType)
			.param("size", size)
			.param("key", originalKey(id))
			.update();
		return id;
	}

	long countSince(UUID ownerId, Instant since) {
		return jdbc.sql("SELECT count(*) FROM videos WHERE owner_id = :owner AND created_at >= :since")
			.param("owner", ownerId)
			.param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
			.query(Long.class)
			.single();
	}

	Optional<Row> find(UUID id) {
		return jdbc.sql("""
				SELECT id, owner_id, status, content_type, declared_bytes, original_key, video_key, poster_key, duration_ms,
				       width, height, captions IS NOT NULL, error, review_status = 'pending'
				FROM videos WHERE id = :id
				""").param("id", id).query((row, number) -> new Row(row.getObject(1, UUID.class), row.getObject(2, UUID.class),
				row.getString(3), row.getString(4), row.getLong(5), row.getString(6), row.getString(7), row.getString(8),
				(Integer) row.getObject(9), (Integer) row.getObject(10), (Integer) row.getObject(11), row.getBoolean(12),
				row.getString(13), row.getBoolean(14))).optional();
	}

	Optional<Row> findReadable(UUID id, UUID viewerId) {
		return jdbc.sql("SELECT v.id FROM videos v WHERE v.id = :id AND " + READABLE)
			.param("id", id)
			.param("viewer", viewerId, java.sql.Types.OTHER)
			.query(UUID.class)
			.optional()
			.flatMap(this::find);
	}

	Optional<String> captions(UUID id, UUID viewerId) {
		return jdbc.sql("SELECT v.captions FROM videos v WHERE v.id = :id AND v.captions IS NOT NULL AND " + READABLE)
			.param("id", id)
			.param("viewer", viewerId, java.sql.Types.OTHER)
			.query(String.class)
			.optional();
	}

	boolean isPublic(UUID id) {
		return jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM quests q JOIN videos v ON v.id = q.video_id WHERE q.video_id = :id
				AND q.hidden_at IS NULL AND q.deleted_at IS NULL AND v.review_status = 'approved' AND %s)
				""".formatted(Audience.isOpen("q.author_id"))).param("id", id).query(Boolean.class).single();
	}

	boolean startProcessing(UUID id) {
		return jdbc.sql("UPDATE videos SET status = 'processing', error = NULL WHERE id = :id AND status = 'uploading'")
			.param("id", id)
			.update() > 0;
	}

	void ready(UUID id, String videoKey, String posterKey, long size, VideoProcessor.Probe probe) {
		jdbc.sql("""
				UPDATE videos SET status = 'ready', video_key = :video, poster_key = :poster, size_bytes = :size,
				       duration_ms = :duration, width = :width, height = :height, original_key = NULL, ready_at = now()
				WHERE id = :id
				""")
			.param("id", id)
			.param("video", videoKey)
			.param("poster", posterKey)
			.param("size", size)
			.param("duration", probe.durationMs())
			.param("width", probe.width())
			.param("height", probe.height())
			.update();
	}

	void fingerprint(UUID id, String sha256) {
		jdbc.sql("UPDATE videos SET original_sha256 = :sha WHERE id = :id").param("id", id).param("sha", sha256).update();
	}

	void fail(UUID id, String error) {
		jdbc.sql("UPDATE videos SET status = 'failed', error = :error WHERE id = :id")
			.param("id", id)
			.param("error", error.length() > 200 ? error.substring(0, 200) : error)
			.update();
	}

	void setCaptions(UUID id, String captions) {
		jdbc.sql("UPDATE videos SET captions = :captions WHERE id = :id").param("id", id).param("captions", captions).update();
	}

	List<UUID> processing() {
		return jdbc.sql("SELECT id FROM videos WHERE status = 'processing' ORDER BY created_at").query(UUID.class).list();
	}

	int deleteUnusedBefore(Instant before) {
		return jdbc.sql("""
				DELETE FROM videos v WHERE v.created_at < :before
				AND NOT EXISTS (SELECT 1 FROM quests q WHERE q.video_id = v.id)
				""")
			.param("before", OffsetDateTime.ofInstant(before, ZoneOffset.UTC))
			.update();
	}

	boolean isUsable(UUID id, UUID ownerId) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM videos WHERE id = :id AND owner_id = :owner AND status = 'ready')")
			.param("id", id)
			.param("owner", ownerId)
			.query(Boolean.class)
			.single();
	}

	static String originalKey(UUID id) {
		return "videos/" + id + "/original";
	}

	static String videoKey(UUID id) {
		return "videos/" + id + "/video.mp4";
	}

	static String posterKey(UUID id) {
		return "videos/" + id + "/poster.jpg";
	}

	record Row(UUID id, UUID ownerId, String status, String contentType, long declaredBytes, String originalKey,
			String videoKey, String posterKey, Integer durationMs, Integer width, Integer height, boolean captioned,
			String error, boolean reviewing) {

		VideoResponse response() {
			if ("ready".equals(status)) {
				return VideoResponse.ready(id, captioned, durationMs, width, height, reviewing);
			}
			return new VideoResponse(id, status, error, null, null, null, durationMs, width, height, reviewing);
		}

	}

}
