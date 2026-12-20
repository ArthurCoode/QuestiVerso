package com.questiverso.notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.InvalidFieldException;

@Service
class NotificationService {

	static final int PAGE_SIZE = 20;

	static final int KEEP_DAYS = 90;

	private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

	private final NotificationRepository notifications;

	NotificationService(NotificationRepository notifications) {
		this.notifications = notifications;
	}

	@Transactional(readOnly = true)
	NotificationPageResponse page(UUID userId, String cursor) {
		Instant at = null;
		UUID id = null;
		if (cursor != null && !cursor.isBlank()) {
			try {
				String[] parts = cursor.split("~", 2);
				at = Instant.parse(parts[0]);
				id = UUID.fromString(parts[1]);
			}
			catch (RuntimeException ex) {
				throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "cursor", "Página inválida");
			}
		}
		List<NotificationResponse> found = notifications.page(userId, at, id, PAGE_SIZE + 1);
		String next = null;
		if (found.size() > PAGE_SIZE) {
			found = found.subList(0, PAGE_SIZE);
			NotificationResponse last = found.getLast();
			next = last.createdAt() + "~" + last.id();
		}
		return new NotificationPageResponse(found, next, notifications.countUnread(userId));
	}

	@Transactional(readOnly = true)
	long unread(UUID userId) {
		return notifications.countUnread(userId);
	}

	@Transactional
	void markRead(UUID userId, List<UUID> ids) {
		notifications.markRead(userId, ids);
	}

	@Transactional(readOnly = true)
	NotificationSettings settings(UUID userId) {
		return new NotificationSettings(notifications.muted(userId));
	}

	@Transactional
	NotificationSettings mute(UUID userId, NotificationSettings settings) {
		List<String> types = settings.muted().stream().distinct().toList();
		for (String type : types) {
			if (NotificationType.of(type).filter(NotificationType::isMutable).isEmpty()) {
				throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "muted", "Este aviso não pode ser desligado");
			}
		}
		notifications.mute(userId, types);
		return new NotificationSettings(types);
	}

	@Scheduled(initialDelayString = "PT10M", fixedDelayString = "PT12H")
	void forgetOld() {
		int removed = notifications.forgetOlderThanDays(KEEP_DAYS);
		if (removed > 0) {
			log.info("Removed {} notifications older than {} days", removed, KEEP_DAYS);
		}
	}

}
