package com.questiverso.profile;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.questiverso.block.Blocks;
import com.questiverso.config.SearchText;

@Repository
class ProfileRepository {

	private final JdbcClient jdbc;

	ProfileRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	ProfileResponse.Counts countsOf(UUID userId) {
		return jdbc.sql("""
				SELECT
				  (SELECT count(*) FROM quests WHERE author_id = :id AND hidden_at IS NULL AND deleted_at IS NULL),
				  (SELECT count(*) FROM contributions c JOIN quests q ON q.id = c.quest_id
				   WHERE c.author_id = :id AND c.hidden_at IS NULL AND c.deleted_at IS NULL
				   AND q.hidden_at IS NULL AND q.deleted_at IS NULL),
				  (SELECT count(*) FROM follows WHERE followed_id = :id),
				  (SELECT count(*) FROM follows WHERE follower_id = :id)
				""")
			.param("id", userId)
			.query((row, number) -> new ProfileResponse.Counts(row.getLong(1), row.getLong(2), row.getLong(3),
					row.getLong(4)))
			.single();
	}

	boolean follows(UUID followerId, UUID followedId) {
		return followerId != null && jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM follows WHERE follower_id = :follower AND followed_id = :followed)
				""").param("follower", followerId).param("followed", followedId).query(Boolean.class).single();
	}

	Set<UUID> followedAmong(UUID followerId, List<UUID> userIds) {
		if (followerId == null || userIds.isEmpty()) {
			return Set.of();
		}
		return jdbc.sql("SELECT followed_id FROM follows WHERE follower_id = :follower AND followed_id IN (:ids)")
			.param("follower", followerId)
			.param("ids", userIds)
			.query(UUID.class)
			.set();
	}

	boolean follow(UUID followerId, UUID followedId) {
		return jdbc.sql("""
				INSERT INTO follows (follower_id, followed_id) VALUES (:follower, :followed) ON CONFLICT DO NOTHING
				""").param("follower", followerId).param("followed", followedId).update() > 0;
	}

	void unfollow(UUID followerId, UUID followedId) {
		jdbc.sql("DELETE FROM follows WHERE follower_id = :follower AND followed_id = :followed")
			.param("follower", followerId)
			.param("followed", followedId)
			.update();
	}

	boolean request(UUID requesterId, UUID targetId) {
		return jdbc.sql("""
				INSERT INTO follow_requests (requester_id, target_id) VALUES (:requester, :target) ON CONFLICT DO NOTHING
				""").param("requester", requesterId).param("target", targetId).update() > 0;
	}

	boolean forgetRequest(UUID requesterId, UUID targetId) {
		return jdbc.sql("DELETE FROM follow_requests WHERE requester_id = :requester AND target_id = :target")
			.param("requester", requesterId)
			.param("target", targetId)
			.update() > 0;
	}

	boolean requested(UUID requesterId, UUID targetId) {
		return requesterId != null && jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM follow_requests WHERE requester_id = :requester AND target_id = :target)
				""").param("requester", requesterId).param("target", targetId).query(Boolean.class).single();
	}

	long countRequests(UUID targetId) {
		return jdbc.sql("SELECT count(*) FROM follow_requests WHERE target_id = :target")
			.param("target", targetId)
			.query(Long.class)
			.single();
	}

	List<Row> findRequests(UUID targetId, int limit) {
		return jdbc.sql("""
				SELECT u.id, u.username, u.display_name, u.avatar_id, u.bio, r.created_at FROM follow_requests r
				JOIN users u ON u.id = r.requester_id
				WHERE r.target_id = :target AND u.deleted_at IS NULL
				ORDER BY r.created_at DESC LIMIT :limit
				""")
			.param("target", targetId)
			.param("limit", limit)
			.query((row, number) -> new Row(row.getObject("id", UUID.class), row.getString("username"),
					row.getString("display_name"), row.getObject("avatar_id", UUID.class), row.getString("bio"),
					row.getObject("created_at", OffsetDateTime.class).toInstant()))
			.list();
	}

	List<UUID> acceptAll(UUID targetId) {
		List<UUID> requesters = jdbc.sql("DELETE FROM follow_requests WHERE target_id = :target RETURNING requester_id")
			.param("target", targetId)
			.query(UUID.class)
			.list();
		requesters.forEach(requester -> follow(requester, targetId));
		return requesters;
	}

	long countFollowers(UUID userId) {
		return jdbc.sql("SELECT count(*) FROM follows WHERE followed_id = :id")
			.param("id", userId)
			.query(Long.class)
			.single();
	}

	List<Row> findPeople(UUID userId, boolean followers, Cursor cursor, UUID viewerId, int limit) {
		String self = followers ? "followed_id" : "follower_id";
		String other = followers ? "follower_id" : "followed_id";
		String after = cursor == null ? "" : "AND (f.created_at, u.id) < (:at, :after)";
		JdbcClient.StatementSpec statement = jdbc.sql("""
				SELECT u.id, u.username, u.display_name, u.avatar_id, u.bio, f.created_at FROM follows f
				JOIN users u ON u.id = f.%s
				WHERE f.%s = :id %s AND %s
				  AND (f.%s = CAST(:viewer AS uuid) OR coalesce(qv_visible_to(u.id, CAST(:viewer AS uuid)), false))
				ORDER BY f.created_at DESC, u.id DESC LIMIT :limit
				""".formatted(other, self, after, Blocks.notBlocked("u.id"), self))
			.param("id", userId)
			.param("viewer", viewerId)
			.param("limit", limit);
		if (cursor != null) {
			statement = statement.param("at", OffsetDateTime.ofInstant(cursor.at(), ZoneOffset.UTC))
				.param("after", cursor.id());
		}
		return statement.query((row, number) -> new Row(row.getObject("id", UUID.class), row.getString("username"),
				row.getString("display_name"), row.getObject("avatar_id", UUID.class), row.getString("bio"),
				row.getObject("created_at", OffsetDateTime.class).toInstant()))
			.list();
	}

	boolean visibleTo(UUID personId, UUID viewerId) {
		return jdbc.sql("SELECT coalesce(qv_visible_to(:person, CAST(:viewer AS uuid)), false)")
			.param("person", personId)
			.param("viewer", viewerId, java.sql.Types.OTHER)
			.query(Boolean.class)
			.single();
	}

	List<Row> search(String term, UUID viewerId, int limit) {
		String contains = SearchText.containing(term);
		String prefix = contains.substring(1);
		return jdbc.sql("""
				SELECT u.id, u.username, u.display_name, u.avatar_id, u.bio, u.created_at FROM users u
				WHERE u.deleted_at IS NULL AND (qv_fold(u.username) LIKE :contains OR qv_fold(u.display_name) LIKE :contains) AND %s
				  AND coalesce(qv_visible_to(u.id, CAST(:viewer AS uuid)), false)
				ORDER BY CASE
				    WHEN qv_fold(u.username) = :exact THEN 0
				    WHEN qv_fold(u.username) LIKE :prefix THEN 1
				    WHEN qv_fold(u.display_name) LIKE :prefix THEN 2
				    ELSE 3 END,
				  (SELECT count(*) FROM follows f WHERE f.followed_id = u.id) DESC,
				  u.username
				LIMIT :limit
				""".formatted(Blocks.notBlocked("u.id")))
			.param("contains", contains)
			.param("prefix", prefix)
			.param("exact", SearchText.fold(term))
			.param("viewer", viewerId)
			.param("limit", limit)
			.query((row, number) -> new Row(row.getObject("id", UUID.class), row.getString("username"),
					row.getString("display_name"), row.getObject("avatar_id", UUID.class), row.getString("bio"),
					row.getObject("created_at", OffsetDateTime.class).toInstant()))
			.list();
	}

	record Row(UUID id, String username, String displayName, UUID avatarId, String bio, Instant followedAt) {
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
