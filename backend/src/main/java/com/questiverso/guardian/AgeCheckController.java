package com.questiverso.guardian;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@RestController
class AgeCheckController {

	private final AgeChecks checks;

	AgeCheckController(AgeChecks checks) {
		this.checks = checks;
	}

	@GetMapping("/api/me/age-check")
	AgeChecks.Status status(@AuthenticationPrincipal AuthenticatedUser user) {
		return checks.status(user.getId());
	}

	@PostMapping("/api/me/age-check")
	Started start(@AuthenticationPrincipal AuthenticatedUser user, @RequestBody StartRequest request) {
		return new Started(checks.start(user.getId(), request.returnTo()).toString());
	}

	@PostMapping("/api/me/age-check/{id}/test")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void decideForTests(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id,
			@Valid @RequestBody TestDecision decision) {
		checks.decideForTests(user.getId(), id, decision.adult());
	}

	@PostMapping("/api/age-checks/callback")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void callback(@RequestHeader Map<String, String> headers, @RequestBody(required = false) String body) {
		checks.callback(Collections.unmodifiableMap(headers), body == null ? "" : body);
	}

	record StartRequest(String returnTo) {
	}

	record Started(String redirect) {
	}

	record TestDecision(@NotNull(message = "Escolha o resultado") Boolean adult) {
	}

}
