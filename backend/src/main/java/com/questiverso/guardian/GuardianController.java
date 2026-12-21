package com.questiverso.guardian;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

@RestController
class GuardianController {

	private final GuardianService guardians;

	private final MinorAccess access;

	GuardianController(GuardianService guardians, MinorAccess access) {
		this.guardians = guardians;
		this.access = access;
	}

	@GetMapping("/api/guardian/minors")
	List<GuardianService.MinorSummary> panel(@AuthenticationPrincipal AuthenticatedUser user) {
		return guardians.panel(user.getId());
	}

	@GetMapping("/api/guardian/minors/{username}")
	GuardianService.MinorDetail detail(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username) {
		return guardians.detail(user.getId(), username);
	}

	@PutMapping("/api/guardian/minors/{username}/controls")
	GuardianService.MinorSummary controls(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username,
			@RequestBody GuardianLinks.Controls controls) {
		return guardians.controls(user.getId(), username, controls);
	}

	@PutMapping("/api/guardian/minors/{username}/suspension")
	GuardianService.MinorSummary suspend(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username) {
		return guardians.suspend(user.getId(), username, true);
	}

	@DeleteMapping("/api/guardian/minors/{username}/suspension")
	GuardianService.MinorSummary resume(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username) {
		return guardians.suspend(user.getId(), username, false);
	}

	@PostMapping("/api/guardian/minors/{username}/follow-requests/{requester}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void accept(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username,
			@PathVariable String requester) {
		guardians.answerRequest(user.getId(), username, requester, true);
	}

	@DeleteMapping("/api/guardian/minors/{username}/follow-requests/{requester}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void refuse(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username,
			@PathVariable String requester) {
		guardians.answerRequest(user.getId(), username, requester, false);
	}

	@DeleteMapping("/api/guardian/minors/{username}/followers/{follower}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void removeFollower(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username,
			@PathVariable String follower) {
		guardians.removeFollower(user.getId(), username, follower);
	}

	@GetMapping("/api/guardian/minors/{username}/export")
	Map<String, Object> export(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username) {
		return guardians.export(user.getId(), username);
	}

	@DeleteMapping("/api/guardian/minors/{username}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void erase(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String username) {
		guardians.erase(user.getId(), username);
	}

	@GetMapping("/api/me/guardian")
	GuardianService.MinorView mine(@AuthenticationPrincipal AuthenticatedUser user) {
		return guardians.forMinor(user.getId());
	}

	@PostMapping("/api/me/guardian/invite")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void reinvite(@AuthenticationPrincipal AuthenticatedUser user, @RequestBody Reinvite request) {
		guardians.reinvite(user.getId(), request.guardianName(), request.guardianEmail());
	}

	@GetMapping("/api/me/usage")
	MinorAccess.Usage usage(@AuthenticationPrincipal AuthenticatedUser user) {
		return access.usage(user.getId());
	}

	@PostMapping("/api/me/usage")
	MinorAccess.Usage beat(@AuthenticationPrincipal AuthenticatedUser user) {
		return access.beat(user.getId());
	}

	record Reinvite(String guardianName, String guardianEmail) {
	}

}
