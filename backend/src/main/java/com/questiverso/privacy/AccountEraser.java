package com.questiverso.privacy;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.auth.AccountStatuses;
import com.questiverso.lab.LabModeration;

@Component
public class AccountEraser {

	public static final String ERASED_NAME = "Conta excluída";

	private final JdbcClient jdbc;

	private final LabModeration labs;

	private final AccountStatuses statuses;

	AccountEraser(JdbcClient jdbc, LabModeration labs, AccountStatuses statuses) {
		this.statuses = statuses;
		this.jdbc = jdbc;
		this.labs = labs;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void erase(UUID userId, String unusablePasswordHash, Instant now) {
		OffsetDateTime at = OffsetDateTime.ofInstant(now, ZoneOffset.UTC);
		List<UUID> hostedLabs = jdbc.sql("SELECT id FROM labs WHERE host_id = :user AND hidden_at IS NULL")
			.param("user", userId)
			.query(UUID.class)
			.list();

		update("UPDATE quests SET deleted_at = :at WHERE author_id = :user AND deleted_at IS NULL", userId, at);
		update("UPDATE quests SET image_id = NULL, image_alt = NULL, video_id = NULL WHERE author_id = :user", userId, null);
		update("UPDATE contributions SET deleted_at = :at WHERE author_id = :user AND deleted_at IS NULL", userId, at);
		update("""
				UPDATE contributions c SET think_count = c.think_count - 1
				FROM reactions r WHERE r.contribution_id = c.id AND r.user_id = :user AND c.think_count > 0
				""", userId, null);
		update("DELETE FROM reactions WHERE user_id = :user", userId, null);
		update("DELETE FROM follows WHERE follower_id = :user OR followed_id = :user", userId, null);
		update("DELETE FROM follow_requests WHERE requester_id = :user OR target_id = :user", userId, null);
		update("DELETE FROM user_blocks WHERE blocker_id = :user OR blocked_id = :user", userId, null);
		update("DELETE FROM lab_participants WHERE user_id = :user", userId, null);
		update("DELETE FROM lab_reminders WHERE user_id = :user", userId, null);
		update("UPDATE lab_events SET author_id = NULL WHERE author_id = :user", userId, null);
		update("DELETE FROM notifications WHERE user_id = :user", userId, null);
		update("DELETE FROM notifications WHERE actor_id = :user", userId, null);
		update("DELETE FROM guardian_consents WHERE user_id = :user", userId, null);
		update("UPDATE guardian_consents SET guardian_id = NULL WHERE guardian_id = :user", userId, null);
		update("DELETE FROM guardian_links WHERE minor_id = :user OR guardian_id = :user", userId, null);
		update("DELETE FROM usage_days WHERE user_id = :user", userId, null);
		update("DELETE FROM age_checks WHERE user_id = :user", userId, null);
		update("DELETE FROM email_tokens WHERE user_id = :user", userId, null);
		update("UPDATE users SET avatar_id = NULL WHERE id = :user", userId, null);
		update("DELETE FROM media WHERE owner_id = :user", userId, null);
		update("DELETE FROM videos WHERE owner_id = :user", userId, null);

		jdbc.sql("""
				UPDATE users SET
				  username = :username, email = :email, password_hash = :password, display_name = :name,
				  bio = NULL, birth_date = DATE '1900-01-01', expertise_area = NULL, is_verified_expert = FALSE,
				  role = 'user', deleted_at = :at
				WHERE id = :user
				""")
			.param("username", "excluida_" + userId.toString().replace("-", "").substring(20))
			.param("email", userId + "@conta-excluida.invalid")
			.param("password", unusablePasswordHash)
			.param("name", ERASED_NAME)
			.param("at", at)
			.param("user", userId)
			.update();

		statuses.forget(userId);
		hostedLabs.forEach(labs::hide);
		labs.disconnect(userId);
	}

	private void update(String sql, UUID userId, OffsetDateTime at) {
		var statement = jdbc.sql(sql).param("user", userId);
		if (at != null) {
			statement = statement.param("at", at);
		}
		statement.update();
	}

}
