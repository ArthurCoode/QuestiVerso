package com.questiverso.contribution;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

@RestController
@RequestMapping("/api/contributions/{id}/reaction")
class ReactionController {

	private final ReactionService reactions;

	ReactionController(ReactionService reactions) {
		this.reactions = reactions;
	}

	@PutMapping
	ReactionResponse add(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
		return reactions.add(user.getId(), id);
	}

	@DeleteMapping
	ReactionResponse remove(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
		return reactions.remove(user.getId(), id);
	}

}
