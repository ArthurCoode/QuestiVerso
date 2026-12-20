package com.questiverso.lab;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
class LabController {

	private final LabService labs;

	LabController(LabService labs) {
		this.labs = labs;
	}

	@PostMapping("/api/labs")
	@ResponseStatus(HttpStatus.CREATED)
	LabResponse create(@AuthenticationPrincipal AuthenticatedUser host, @Valid @RequestBody CreateLabRequest request) {
		return labs.create(host.getId(), request);
	}

	@GetMapping("/api/labs")
	List<LabResponse> live(@AuthenticationPrincipal AuthenticatedUser viewer) {
		return labs.live(idOf(viewer));
	}

	@GetMapping("/api/labs/upcoming")
	List<LabResponse> upcoming(@AuthenticationPrincipal AuthenticatedUser viewer) {
		return labs.upcoming(idOf(viewer));
	}

	@GetMapping("/api/labs/replays")
	List<LabResponse> replays(@AuthenticationPrincipal AuthenticatedUser viewer) {
		return labs.replays(idOf(viewer));
	}

	@PostMapping("/api/labs/{id}/start")
	LabResponse start(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
		return labs.start(user.getId(), id);
	}

	@PostMapping("/api/labs/{id}/cancel")
	LabResponse cancel(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
		return labs.cancel(user.getId(), id);
	}

	@PutMapping("/api/labs/{id}/reminder")
	LabResponse remind(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
		return labs.remind(user.getId(), id, true);
	}

	@DeleteMapping("/api/labs/{id}/reminder")
	LabResponse forget(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
		return labs.remind(user.getId(), id, false);
	}

	@GetMapping("/api/labs/{id}")
	LabResponse get(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable UUID id) {
		return labs.get(id, idOf(viewer));
	}

	@PostMapping("/api/labs/{id}/kick")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void kick(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id,
			@Valid @RequestBody KickRequest request) {
		labs.kick(user.getId(), id, request.userId());
	}

	@PostMapping("/api/labs/{id}/revert")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void revert(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id,
			@Valid @RequestBody RevertLabRequest request) {
		labs.revert(user.getId(), id, request);
	}

	@PostMapping("/api/labs/{id}/end")
	LabResponse end(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
		return labs.end(user.getId(), id);
	}

	@GetMapping("/api/labs/{id}/events")
	ResponseEntity<byte[]> events(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable UUID id,
			@RequestParam(defaultValue = "0") long after) {
		LabService.Events events = labs.events(id, after, idOf(viewer));
		return ResponseEntity.ok()
			.contentType(MediaType.APPLICATION_OCTET_STREAM)
			.header("X-More-Events", Boolean.toString(events.more()))
			.body(events.body());
	}

	@GetMapping("/api/quests/{id}/labs")
	List<LabResponse> ofQuest(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable UUID id) {
		return labs.ofQuest(id, idOf(viewer));
	}

	private static UUID idOf(AuthenticatedUser user) {
		return user == null ? null : user.getId();
	}

}
