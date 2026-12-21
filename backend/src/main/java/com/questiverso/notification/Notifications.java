package com.questiverso.notification;

import java.util.Collection;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class Notifications {

	private static final String INSERT = """
			INSERT INTO notifications (user_id, type, actor_id, target_type, target_id, detail)
			SELECT r.id, :type, CAST(:actor AS uuid), :targetType, :targetId, :detail
			FROM users r
			WHERE r.id IN (%s)
			  AND r.deleted_at IS NULL
			  AND NOT (:type = ANY (r.muted_notifications))
			  AND (CAST(:actor AS uuid) IS NULL OR (
			        r.id <> CAST(:actor AS uuid)
			    AND coalesce(qv_visible_to(CAST(:actor AS uuid), r.id), false)
			    AND NOT EXISTS (SELECT 1 FROM user_blocks b
			                    WHERE (b.blocker_id = r.id AND b.blocked_id = CAST(:actor AS uuid))
			                       OR (b.blocker_id = CAST(:actor AS uuid) AND b.blocked_id = r.id))
			    AND NOT EXISTS (SELECT 1 FROM notifications n
			                    WHERE n.user_id = r.id AND n.type = :type AND n.actor_id = CAST(:actor AS uuid)
			                      AND n.target_id IS NOT DISTINCT FROM CAST(:targetId AS uuid) AND n.read_at IS NULL)))
			ON CONFLICT (user_id, type, target_type, target_id)
			    WHERE read_at IS NULL AND type IN ('new_contribution', 'reaction')
			DO UPDATE SET actor_id = EXCLUDED.actor_id,
			              actor_count = notifications.actor_count + 1,
			              created_at = now()
			""";

	private final JdbcClient jdbc;

	Notifications(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public void newAnswer(UUID questAuthorId, UUID answererId, UUID questId) {
		insert(":recipient", questAuthorId, NotificationType.NEW_CONTRIBUTION, answererId, "quest", questId, null);
	}

	public void thoughtProvoking(UUID answerAuthorId, UUID readerId, UUID contributionId) {
		insert(":recipient", answerAuthorId, NotificationType.REACTION, readerId, "contribution", contributionId, null);
	}

	public void newFollower(UUID followedId, UUID followerId) {
		insert(":recipient", followedId, NotificationType.NEW_FOLLOWER, followerId, "user", followerId, null);
	}

	public void followRequest(UUID targetId, UUID requesterId) {
		insert(":recipient", targetId, NotificationType.FOLLOW_REQUEST, requesterId, "user", requesterId, null);
	}

	public void followAccepted(UUID requesterId, UUID targetId) {
		insert(":recipient", requesterId, NotificationType.FOLLOW_ACCEPTED, targetId, "user", targetId, null);
	}

	public void guardian(UUID recipientId, UUID actorId, UUID minorId, String detail) {
		insert(":recipient", recipientId, NotificationType.GUARDIAN, actorId, "user", minorId, detail);
	}

	public void newLink(UUID linkerId, Collection<UUID> questIds) {
		questIds.forEach(questId -> insert("(SELECT author_id FROM quests WHERE id = CAST(:targetId AS uuid))", null,
				NotificationType.NEW_LINK, linkerId, "quest", questId, null));
	}

	public void labScheduled(UUID hostId, UUID labId) {
		insert("SELECT follower_id FROM follows WHERE followed_id = CAST(:actor AS uuid)", null,
				NotificationType.LAB_SCHEDULED, hostId, "lab", labId, null);
	}

	public void labStarted(UUID hostId, UUID labId) {
		insert("""
				SELECT follower_id FROM follows WHERE followed_id = CAST(:actor AS uuid)
				UNION SELECT user_id FROM lab_reminders WHERE lab_id = CAST(:targetId AS uuid)""", null,
				NotificationType.LAB_STARTING, hostId, "lab", labId, null);
	}

	public void labTimeToStart(UUID hostId, UUID labId) {
		insert(":recipient", hostId, NotificationType.LAB_STARTING, null, "lab", labId, "host");
	}

	public void weeklyAnswer(UUID authorId, UUID contributionId) {
		insert(":recipient", authorId, NotificationType.WEEKLY_ANSWER, null, "contribution", contributionId, null);
	}

	public void moderation(UUID userId, String targetType, UUID targetId, String decision) {
		insert(":recipient", userId, NotificationType.MODERATION, null, targetType, targetId, decision);
	}

	private void insert(String recipientSql, UUID recipient, NotificationType type, UUID actorId, String targetType,
			UUID targetId, String detail) {
		JdbcClient.StatementSpec statement = jdbc.sql(INSERT.formatted(recipientSql))
			.param("type", type.value())
			.param("actor", actorId, java.sql.Types.OTHER)
			.param("targetType", targetType)
			.param("targetId", targetId)
			.param("detail", detail);
		if (recipient != null) {
			statement = statement.param("recipient", recipient);
		}
		statement.update();
	}

}
