package com.questiverso.contribution;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/contributions/{id}")
class ContributionEditController {

	private final ContributionService contributions;

	ContributionEditController(ContributionService contributions) {
		this.contributions = contributions;
	}

	@PutMapping
	ContributionResponse edit(@AuthenticationPrincipal AuthenticatedUser author, @PathVariable UUID id,
			@Valid @RequestBody UpdateContributionRequest request) {
		return contributions.edit(author.getId(), id, request);
	}

	@DeleteMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal AuthenticatedUser author, @PathVariable UUID id) {
		contributions.delete(author.getId(), id);
	}

}
