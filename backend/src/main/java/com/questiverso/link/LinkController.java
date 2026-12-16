package com.questiverso.link;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/quests/{id}")
class LinkController {

	private final LinkService links;

	LinkController(LinkService links) {
		this.links = links;
	}

	@GetMapping("/links")
	LinksResponse list(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable UUID id) {
		return links.list(id, viewer == null ? null : viewer.getId());
	}

	@PostMapping("/links")
	@ResponseStatus(HttpStatus.CREATED)
	LinkResponse create(@AuthenticationPrincipal AuthenticatedUser author, @PathVariable UUID id,
			@Valid @RequestBody CreateLinkRequest request) {
		return links.create(author.getId(), id, request);
	}

	@DeleteMapping("/links/{to}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void remove(@AuthenticationPrincipal AuthenticatedUser author, @PathVariable UUID id, @PathVariable UUID to) {
		links.remove(author.getId(), id, to);
	}

	@GetMapping("/map")
	QuestMapResponse map(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable UUID id,
			@RequestParam(defaultValue = "2") int depth) {
		return links.map(id, depth, viewer == null ? null : viewer.getId());
	}

}
