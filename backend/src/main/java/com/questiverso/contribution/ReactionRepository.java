package com.questiverso.contribution;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ReactionRepository {

	private final JdbcClient jdbc;

	ReactionRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	boolean add(UUID userId, UUID contributionId) {
		return jdbc.sql("""
				INSERT INTO reactions (user_id, contribution_id) VALUES (:user, :contribution)
				ON CONFLICT DO NOTHING
				""").param("user", userId).param("contribution", contributionId).update() == 1;
	}

	boolean remove(UUID userId, UUID contributionId) {
		return jdbc.sql("DELETE FROM reactions WHERE user_id = :user AND contribution_id = :contribution")
			.param("user", userId)
			.param("contribution", contributionId)
			.update() == 1;
	}

	int changeCount(UUID contributionId, int difference) {
		return jdbc.sql("""
				UPDATE contributions SET think_count = think_count + :difference WHERE id = :contribution
				RETURNING think_count
				""")
			.param("difference", difference)
			.param("contribution", contributionId)
			.query(Integer.class)
			.single();
	}

	public Set<UUID> findReacted(UUID userId, Collection<UUID> contributionIds) {
		if (userId == null || contributionIds.isEmpty()) {
			return Set.of();
		}
		return jdbc.sql("""
				SELECT contribution_id FROM reactions WHERE user_id = :user AND contribution_id IN (:contributions)
				""").param("user", userId).param("contributions", contributionIds).query(UUID.class).set();
	}

}
