package com.questiverso.moderation;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

@RestController
class SafetyController {

	private final MediaReview review;

	private final TransparencyReport transparency;

	SafetyController(MediaReview review, TransparencyReport transparency) {
		this.review = review;
		this.transparency = transparency;
	}

	@GetMapping("/api/mod/media")
	List<MediaReview.Item> pending(@AuthenticationPrincipal AuthenticatedUser moderator) {
		return review.pending(moderator.getId());
	}

	@PostMapping("/api/mod/media/{kind}/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void decide(@AuthenticationPrincipal AuthenticatedUser moderator, @PathVariable String kind, @PathVariable UUID id,
			@RequestBody MediaReview.Decision request) {
		review.decide(moderator.getId(), kind, id, request);
	}

	@GetMapping("/api/mod/transparency")
	TransparencyReport.Report report(@AuthenticationPrincipal AuthenticatedUser moderator,
			@RequestParam(required = false) String from, @RequestParam(required = false) String to) {
		return transparency.build(moderator.getId(), from, to);
	}

	@GetMapping("/api/mod/transparency.csv")
	ResponseEntity<String> csv(@AuthenticationPrincipal AuthenticatedUser moderator,
			@RequestParam(required = false) String from, @RequestParam(required = false) String to) {
		TransparencyReport.Report report = transparency.build(moderator.getId(), from, to);
		return ResponseEntity.ok()
			.contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
			.header(HttpHeaders.CONTENT_DISPOSITION,
					"attachment; filename=\"transparencia-" + report.from() + "-a-" + report.to() + ".csv\"")
			.body("\uFEFF" + TransparencyReport.csv(report));
	}

}
