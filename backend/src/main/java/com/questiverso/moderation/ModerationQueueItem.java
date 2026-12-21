package com.questiverso.moderation;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.questiverso.user.AuthorResponse;

record ModerationQueueItem(ReportTarget targetType, UUID targetId, boolean priority, Preview preview, long reports,
		Map<String, Long> reasons, List<Report> latest, Instant firstAt, Instant lastAt) {

	record Preview(String title, String text, AuthorResponse author, String link, boolean hidden,
			Instant suspendedUntil, String image, String imageAlt, String video) {
	}

	record Report(String reason, String details, String reporter, Instant at) {
	}

}
