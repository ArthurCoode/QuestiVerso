package com.questiverso.storage;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.S3Object;

public class BackupWatch {

	private static final Logger log = LoggerFactory.getLogger(BackupWatch.class);

	private final S3Client client;

	private final String bucket;

	private final String prefix;

	private final AtomicLong ageMinutes = new AtomicLong(-1);

	BackupWatch(S3Client client, String bucket, String prefix, MeterRegistry registry) {
		this.client = client;
		this.bucket = bucket;
		this.prefix = prefix;
		if (client != null) {
			Gauge.builder("questiverso.backup.age.hours", ageMinutes, minutes -> minutes.get() < 0 ? -1 : minutes.get() / 60.0)
				.description("Horas desde o backup mais recente do banco; -1 quando não há nenhum")
				.register(registry);
		}
	}

	public boolean configured() {
		return client != null;
	}

	public Optional<Instant> latest() {
		if (client == null) {
			return Optional.empty();
		}
		return client.listObjectsV2Paginator(ListObjectsV2Request.builder().bucket(bucket).prefix(prefix).build())
			.contents()
			.stream()
			.map(S3Object::lastModified)
			.max(Instant::compareTo);
	}

	@Scheduled(initialDelayString = "PT30S", fixedDelayString = "PT1H")
	public void refresh() {
		refresh(Clock.systemUTC());
	}

	void refresh(Clock clock) {
		if (client == null) {
			return;
		}
		try {
			ageMinutes.set(latest().map(last -> Duration.between(last, clock.instant()).toMinutes()).orElse(-1L));
		}
		catch (RuntimeException ex) {
			log.warn("Could not read the backup bucket", ex);
		}
	}

	long ageMinutes() {
		return ageMinutes.get();
	}

}
