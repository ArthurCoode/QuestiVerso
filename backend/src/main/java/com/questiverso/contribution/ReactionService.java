package com.questiverso.contribution;

import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.NotFoundException;

@Service
class ReactionService {

	private final ContributionRepository contributions;

	private final ReactionRepository reactions;

	ReactionService(ContributionRepository contributions, ReactionRepository reactions) {
		this.contributions = contributions;
		this.reactions = reactions;
	}

	@Transactional
	ReactionResponse add(UUID userId, UUID contributionId) {
		Contribution contribution = findVisible(contributionId);
		if (contribution.isWrittenBy(userId)) {
			throw new AccessDeniedException("Authors cannot react to their own contribution");
		}
		int difference = reactions.add(userId, contributionId) ? 1 : 0;
		return new ReactionResponse(reactions.changeCount(contributionId, difference), true);
	}

	@Transactional
	ReactionResponse remove(UUID userId, UUID contributionId) {
		findVisible(contributionId);
		int difference = reactions.remove(userId, contributionId) ? -1 : 0;
		return new ReactionResponse(reactions.changeCount(contributionId, difference), false);
	}

	private Contribution findVisible(UUID id) {
		return contributions.findVisible(id).orElseThrow(() -> new NotFoundException("Resposta não encontrada"));
	}

}
