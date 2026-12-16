package com.questiverso.moderation;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
class ModerationController {

	private final ModerationService moderation;

	ModerationController(ModerationService moderation) {
		this.moderation = moderation;
	}

	@PostMapping("/api/reports")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void report(@AuthenticationPrincipal AuthenticatedUser reporter, @Valid @RequestBody CreateReportRequest request) {
		moderation.report(reporter.getId(), request);
	}

	@GetMapping("/api/mod/reports")
	List<ModerationQueueItem> queue(@AuthenticationPrincipal AuthenticatedUser moderator) {
		return moderation.queue(moderator.getId());
	}

	@GetMapping("/api/mod/actions")
	List<ModerationActionResponse> history(@AuthenticationPrincipal AuthenticatedUser moderator) {
		return moderation.history(moderator.getId());
	}

	@PostMapping("/api/mod/actions")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void act(@AuthenticationPrincipal AuthenticatedUser moderator, @Valid @RequestBody ModerationActionRequest request) {
		moderation.act(moderator.getId(), request);
	}

}
