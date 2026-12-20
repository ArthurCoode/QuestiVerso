package com.questiverso.notification;

import java.time.Instant;
import java.util.UUID;

import com.questiverso.user.AuthorResponse;

record NotificationResponse(UUID id, String type, AuthorResponse actor, int count, String detail, String targetType,
		String questTitle, String excerpt, String link, boolean read, Instant createdAt) {
}
