package com.questiverso.moderation;

import java.time.Instant;
import java.util.UUID;

record ModerationActionResponse(UUID id, String action, String targetType, UUID targetId, String moderator,
		String note, Instant at) {
}
