package com.questiverso.privacy;

import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ContentPurge {

	public static final String PURGED_QUEST_TITLE = "Quest apagada";

	public static final String PURGED_ANSWER = "Resposta apagada";

	private static final Logger log = LoggerFactory.getLogger(ContentPurge.class);

	private final JdbcClient jdbc;

	private final int days;

	ContentPurge(JdbcClient jdbc, @Value("${questiverso.privacy.purge-after-days:30}") int days) {
		this.jdbc = jdbc;
		this.days = days;
	}

	@Scheduled(cron = "${questiverso.privacy.purge-cron:0 30 4 * * *}", zone = "America/Sao_Paulo")
	@Transactional
	public void run() {
		String oldQuests = "deleted_at < now() - make_interval(days => :days) AND purged_at IS NULL";
		List<UUID> images = jdbc.sql("SELECT image_id FROM quests WHERE image_id IS NOT NULL AND " + oldQuests)
			.param("days", days)
			.query(UUID.class)
			.list();
		List<UUID> purgedVideos = jdbc.sql("SELECT video_id FROM quests WHERE video_id IS NOT NULL AND " + oldQuests)
			.param("days", days)
			.query(UUID.class)
			.list();
		int quests = jdbc.sql("""
				UPDATE quests SET title = :title, context = NULL, image_id = NULL, image_alt = NULL, video_id = NULL, purged_at = now()
				WHERE %s
				""".formatted(oldQuests)).param("days", days).param("title", PURGED_QUEST_TITLE).update();
		if (!images.isEmpty()) {
			jdbc.sql("DELETE FROM media WHERE id IN (:images)").param("images", images).update();
		}
		if (!purgedVideos.isEmpty()) {
			jdbc.sql("DELETE FROM videos WHERE id IN (:videos)").param("videos", purgedVideos).update();
		}
		jdbc.sql("""
				DELETE FROM sources WHERE contribution_id IN (
				    SELECT id FROM contributions WHERE deleted_at < now() - make_interval(days => :days) AND purged_at IS NULL)
				""").param("days", days).update();
		int answers = jdbc.sql("""
				UPDATE contributions SET body = :body, purged_at = now()
				WHERE deleted_at < now() - make_interval(days => :days) AND purged_at IS NULL
				""").param("days", days).param("body", PURGED_ANSWER).update();
		int events = jdbc.sql("""
				DELETE FROM lab_events WHERE lab_id IN (
				    SELECT l.id FROM labs l JOIN users u ON u.id = l.host_id
				    WHERE u.deleted_at < now() - make_interval(days => :days))
				""").param("days", days).update();
		if (quests + answers + events > 0) {
			log.info("Purged deleted content older than {} days: {} quests, {} images, {} answers, {} lab edits", days,
					quests, images.size(), answers, events);
		}
	}

}
