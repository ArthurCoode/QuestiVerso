package com.questiverso.storage;

import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class StorageJobs {

	static final int BATCH = 20;

	private static final Logger log = LoggerFactory.getLogger(StorageJobs.class);

	private final BlobStore store;

	private final JdbcClient jdbc;

	private final boolean migrateImages;

	StorageJobs(BlobStore store, JdbcClient jdbc, @Value("${questiverso.storage.migrate-images:true}") boolean migrateImages) {
		this.store = store;
		this.jdbc = jdbc;
		this.migrateImages = migrateImages;
	}

	public static String imageKey(UUID id) {
		return "images/" + id + ".jpg";
	}

	@Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1M")
	public int moveImages() {
		if (!store.remote() || !migrateImages) {
			return 0;
		}
		List<UUID> ids = jdbc.sql("SELECT id FROM media WHERE storage_key IS NULL ORDER BY created_at LIMIT :batch")
			.param("batch", BATCH)
			.query(UUID.class)
			.list();
		int moved = 0;
		for (UUID id : ids) {
			byte[] bytes = jdbc.sql("SELECT bytes FROM media WHERE id = :id AND storage_key IS NULL")
				.param("id", id)
				.query((row, number) -> row.getBytes(1))
				.optional()
				.orElse(null);
			if (bytes == null) {
				continue;
			}
			String key = imageKey(id);
			try {
				store.put(key, bytes, "image/jpeg");
			}
			catch (RuntimeException ex) {
				log.warn("Could not copy image {} to storage", id, ex);
				return moved;
			}
			moved += jdbc.sql("UPDATE media SET storage_key = :key, bytes = NULL WHERE id = :id AND storage_key IS NULL")
				.param("key", key)
				.param("id", id)
				.update();
		}
		if (moved > 0) {
			log.info("Moved {} images to file storage", moved);
		}
		return moved;
	}

	@Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT10M")
	public int emptyTrash() {
		if (!store.available()) {
			return 0;
		}
		List<String> keys = jdbc.sql("SELECT storage_key FROM media_trash ORDER BY deleted_at LIMIT 100")
			.query(String.class)
			.list();
		int deleted = 0;
		for (String key : keys) {
			try {
				store.delete(key);
			}
			catch (RuntimeException ex) {
				log.warn("Could not delete {} from storage", key, ex);
				continue;
			}
			deleted += jdbc.sql("DELETE FROM media_trash WHERE storage_key = :key").param("key", key).update();
		}
		return deleted;
	}

}
