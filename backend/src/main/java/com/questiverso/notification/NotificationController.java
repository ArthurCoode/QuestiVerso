package com.questiverso.notification;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
class NotificationController {

	private final NotificationService notifications;

	NotificationController(NotificationService notifications) {
		this.notifications = notifications;
	}

	@GetMapping("/api/me/notifications")
	NotificationPageResponse page(@AuthenticationPrincipal AuthenticatedUser user,
			@RequestParam(required = false) String cursor) {
		return notifications.page(user.getId(), cursor);
	}

	@GetMapping("/api/me/notifications/unread")
	Map<String, Long> unread(@AuthenticationPrincipal AuthenticatedUser user) {
		return Map.of("count", notifications.unread(user.getId()));
	}

	@PostMapping("/api/me/notifications/read")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void markRead(@AuthenticationPrincipal AuthenticatedUser user,
			@Valid @RequestBody(required = false) MarkReadRequest request) {
		notifications.markRead(user.getId(), request == null ? null : request.ids());
	}

	@GetMapping("/api/me/notifications/settings")
	NotificationSettings settings(@AuthenticationPrincipal AuthenticatedUser user) {
		return notifications.settings(user.getId());
	}

	@PutMapping("/api/me/notifications/settings")
	NotificationSettings mute(@AuthenticationPrincipal AuthenticatedUser user,
			@Valid @RequestBody NotificationSettings settings) {
		return notifications.mute(user.getId(), settings);
	}

}
