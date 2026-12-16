package com.questiverso.moderation;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ModerationLog {

	private final JdbcClient jdbc;

	ModerationLog(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public void record(UUID moderatorId, String action, String targetType, UUID targetId, String note) {
		jdbc.sql("""
				INSERT INTO moderation_actions (moderator_id, action, target_type, target_id, note)
				VALUES (:moderator, :action, :targetType, :targetId, :note)
				""")
			.param("moderator", moderatorId)
			.param("action", action)
			.param("targetType", targetType)
			.param("targetId", targetId)
			.param("note", note)
			.update();
	}

}
