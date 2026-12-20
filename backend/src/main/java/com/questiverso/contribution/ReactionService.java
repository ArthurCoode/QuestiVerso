package com.questiverso.contribution;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.ForbiddenException;
import com.questiverso.config.NotFoundException;
import com.questiverso.notification.Notifications;

@Service
class ReactionService {

	private final ContributionRepository contributions;

	private final ReactionRepository reactions;

	private final Notifications notifications;

	ReactionService(ContributionRepository contributions, ReactionRepository reactions, Notifications notifications) {
		this.contributions = contributions;
		this.reactions = reactions;
		this.notifications = notifications;
	}

	@Transactional
	ReactionResponse add(UUID userId, UUID contributionId) {
		Contribution contribution = findVisible(contributionId);
		if (contribution.isWrittenBy(userId)) {
			throw new ForbiddenException("Você não pode reagir à sua própria resposta");
		}
		int difference = reactions.add(userId, contributionId) ? 1 : 0;
		if (difference > 0) {
			notifications.thoughtProvoking(contribution.getAuthor().getId(), userId, contributionId);
		}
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
