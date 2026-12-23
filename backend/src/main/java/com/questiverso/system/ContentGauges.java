package com.questiverso.system;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;

import com.questiverso.moderation.SafetyQueue;

@Component
class ContentGauges {

	private static final Logger log = LoggerFactory.getLogger(ContentGauges.class);

	private static final Map<String, String> QUERIES = Map.ofEntries(
			Map.entry("people", "SELECT count(*) FROM users WHERE deleted_at IS NULL"),
			Map.entry("people_last_day", "SELECT count(*) FROM users WHERE deleted_at IS NULL AND created_at > now() - interval '1 day'"),
			Map.entry("quests", "SELECT count(*) FROM quests WHERE deleted_at IS NULL AND hidden_at IS NULL"),
			Map.entry("answers", "SELECT count(*) FROM contributions WHERE deleted_at IS NULL AND hidden_at IS NULL"),
			Map.entry("open_reports", "SELECT count(DISTINCT (target_type, target_id)) FROM reports WHERE status IN ('open', 'reviewing')"),
			Map.entry("live_labs", "SELECT count(*) FROM labs WHERE status = 'live' AND hidden_at IS NULL"),
			Map.entry("images_bytes", "SELECT coalesce(sum(size_bytes), 0) FROM media"),
			Map.entry("videos_bytes", "SELECT coalesce(sum(coalesce(size_bytes, declared_bytes)), 0) FROM videos"),
			Map.entry("videos_processing", "SELECT count(*) FROM videos WHERE status IN ('uploading', 'processing')"),
			Map.entry("videos_failed_last_day", "SELECT count(*) FROM videos WHERE status = 'failed' AND created_at > now() - interval '1 day'"),
			Map.entry("priority_report_minutes", SafetyQueue.OLDEST_PRIORITY_MINUTES),
			Map.entry("media_in_review", SafetyQueue.MEDIA_IN_REVIEW),
			Map.entry("blocked_files", "SELECT count(*) FROM blocked_files"));

	private final JdbcClient jdbc;

	private final Map<String, AtomicLong> values = new ConcurrentHashMap<>();

	ContentGauges(JdbcClient jdbc, MeterRegistry registry) {
		this.jdbc = jdbc;
		QUERIES.keySet().forEach(name -> {
			AtomicLong value = values.computeIfAbsent(name, ignored -> new AtomicLong());
			Gauge.builder("questiverso.content", value, AtomicLong::get)
				.description("Totais do banco, atualizados a cada 5 minutos")
				.tag("kind", name)
				.register(registry);
		});
	}

	@Scheduled(initialDelayString = "PT10S", fixedDelayString = "PT5M")
	void refresh() {
		QUERIES.forEach((name, sql) -> {
			try {
				values.get(name).set(jdbc.sql(sql).query(Long.class).single());
			}
			catch (RuntimeException ex) {
				log.warn("Could not refresh the {} gauge", name, ex);
			}
		});
	}

}
