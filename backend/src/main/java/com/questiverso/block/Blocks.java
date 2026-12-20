package com.questiverso.block;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.questiverso.user.AuthorResponse;

@Repository
public class Blocks {

	private final JdbcClient jdbc;

	Blocks(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public static String notBlocked(String column) {
		return """
				NOT EXISTS (SELECT 1 FROM user_blocks ub WHERE (ub.blocker_id = CAST(:viewer AS uuid) AND ub.blocked_id = %1$s)
				OR (ub.blocker_id = %1$s AND ub.blocked_id = CAST(:viewer AS uuid)))
				""".formatted(column);
	}

	public Set<UUID> hiddenFor(UUID viewerId) {
		if (viewerId == null) {
			return Set.of();
		}
		return jdbc.sql("""
				SELECT blocked_id FROM user_blocks WHERE blocker_id = :viewer
				UNION SELECT blocker_id FROM user_blocks WHERE blocked_id = :viewer
				""").param("viewer", viewerId).query(UUID.class).set();
	}

	public boolean between(UUID one, UUID other) {
		return one != null && other != null && jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM user_blocks WHERE (blocker_id = :one AND blocked_id = :other)
				OR (blocker_id = :other AND blocked_id = :one))
				""").param("one", one).param("other", other).query(Boolean.class).single();
	}

	public boolean blocks(UUID blockerId, UUID blockedId) {
		return blockerId != null && blockedId != null && jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM user_blocks WHERE blocker_id = :blocker AND blocked_id = :blocked)
				""").param("blocker", blockerId).param("blocked", blockedId).query(Boolean.class).single();
	}

	void add(UUID blockerId, UUID blockedId) {
		jdbc.sql("""
				INSERT INTO user_blocks (blocker_id, blocked_id) VALUES (:blocker, :blocked) ON CONFLICT DO NOTHING
				""").param("blocker", blockerId).param("blocked", blockedId).update();
		jdbc.sql("""
				DELETE FROM follows WHERE (follower_id = :blocker AND followed_id = :blocked)
				OR (follower_id = :blocked AND followed_id = :blocker)
				""").param("blocker", blockerId).param("blocked", blockedId).update();
		jdbc.sql("""
				DELETE FROM follow_requests WHERE (requester_id = :blocker AND target_id = :blocked)
				OR (requester_id = :blocked AND target_id = :blocker)
				""").param("blocker", blockerId).param("blocked", blockedId).update();
	}

	void remove(UUID blockerId, UUID blockedId) {
		jdbc.sql("DELETE FROM user_blocks WHERE blocker_id = :blocker AND blocked_id = :blocked")
			.param("blocker", blockerId)
			.param("blocked", blockedId)
			.update();
	}

	List<AuthorResponse> blockedBy(UUID blockerId) {
		return jdbc.sql("""
				SELECT u.id, u.username, u.display_name, u.avatar_id FROM user_blocks b JOIN users u ON u.id = b.blocked_id
				WHERE b.blocker_id = :blocker ORDER BY b.created_at DESC
				""")
			.param("blocker", blockerId)
			.query((row, number) -> AuthorResponse.of(row.getObject(1, UUID.class), row.getString(2), row.getString(3),
					row.getObject(4, UUID.class)))
			.list();
	}

}
