package com.questiverso.auth;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class AccountStatuses {

	static final Duration FRESH = Duration.ofSeconds(30);

	private final JdbcClient jdbc;

	private final Clock clock;

	private final Map<UUID, Entry> entries = new ConcurrentHashMap<>();

	AccountStatuses(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	Status of(UUID userId) {
		Instant now = clock.instant();
		Entry entry = entries.get(userId);
		if (entry != null && entry.loadedAt().plus(FRESH).isAfter(now)) {
			return entry.status();
		}
		Status status = jdbc.sql("SELECT deleted_at IS NULL AS active, suspended_until FROM users WHERE id = :id")
			.param("id", userId)
			.query((row, number) -> new Status(row.getBoolean("active"), instantOf(row.getTimestamp("suspended_until"))))
			.optional()
			.orElse(Status.GONE);
		entries.put(userId, new Entry(status, now));
		return status;
	}

	public void forget(UUID userId) {
		entries.remove(userId);
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(int outcome) {
					entries.remove(userId);
				}
			});
		}
	}

	public void forgetAll() {
		entries.clear();
	}

	@Scheduled(initialDelayString = "PT5M", fixedDelayString = "PT5M")
	void dropStale() {
		Instant limit = clock.instant().minus(FRESH);
		entries.values().removeIf(entry -> entry.loadedAt().isBefore(limit));
	}

	private static Instant instantOf(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}

	record Status(boolean exists, Instant suspendedUntil) {

		static final Status GONE = new Status(false, null);

		boolean suspendedAt(Instant moment) {
			return suspendedUntil != null && suspendedUntil.isAfter(moment);
		}

	}

	private record Entry(Status status, Instant loadedAt) {
	}

}
