package com.questiverso.contribution;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;
import com.questiverso.block.Blocks;
import com.questiverso.config.NotFoundException;
import com.questiverso.quest.Quest;
import com.questiverso.quest.QuestType;
import com.questiverso.user.Audience;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;

@RestController
class AuthorContributionController {

	private static final int PAGE_SIZE = 20;

	private final ContributionRepository contributions;

	private final ReactionRepository reactions;

	private final UserRepository users;

	private final Blocks blocks;

	private final Audience audience;

	AuthorContributionController(ContributionRepository contributions, ReactionRepository reactions,
			UserRepository users, Blocks blocks, Audience audience) {
		this.audience = audience;
		this.contributions = contributions;
		this.reactions = reactions;
		this.users = users;
		this.blocks = blocks;
	}

	@GetMapping("/api/users/{username}/contributions")
	@Transactional(readOnly = true)
	Page list(@AuthenticationPrincipal AuthenticatedUser reader, @PathVariable String username,
			@RequestParam(required = false) UUID cursor) {
		User author = users.findByUsername(username)
			.orElseThrow(() -> new NotFoundException("Pessoa não encontrada"));
		UUID readerId = reader == null ? null : reader.getId();
		if (blocks.between(readerId, author.getId()) || !audience.canSee(readerId, author.getId())) {
			return new Page(List.of(), null);
		}
		Set<UUID> hiddenAuthors = blocks.hiddenFor(readerId);
		List<Contribution> found = contributions.findBy(
				visibleBy(author.getId(), cursor, hiddenAuthors, readerId, audience.privateFollowedBy(readerId)),
				query -> query.sortBy(Sort.by(Sort.Direction.DESC, "id")).limit(PAGE_SIZE + 1).all());
		boolean hasMore = found.size() > PAGE_SIZE;
		List<Contribution> page = hasMore ? found.subList(0, PAGE_SIZE) : found;
		Set<UUID> reacted = reactions.findReacted(readerId,
				page.stream().map(Contribution::getId).toList());
		return new Page(page.stream()
			.map(contribution -> new Item(ContributionResponse.from(contribution, reacted.contains(contribution.getId())),
					QuestRef.from(contribution.getQuest())))
			.toList(), hasMore ? page.getLast().getId() : null);
	}

	private static Specification<Contribution> visibleBy(UUID authorId, UUID cursor, Set<UUID> hiddenAuthors, UUID readerId,
			Set<UUID> privateFollowed) {
		return (contribution, query, criteria) -> {
			Join<Contribution, Quest> quest = contribution.join("quest");
			List<Predicate> conditions = new ArrayList<>();
			conditions.add(criteria.equal(contribution.get("author").get("id"), authorId));
			conditions.add(criteria.isNull(contribution.get("hiddenAt")));
			conditions.add(criteria.isNull(contribution.get("deletedAt")));
			conditions.add(criteria.isNull(quest.get("hiddenAt")));
			conditions.add(criteria.isNull(quest.get("deletedAt")));
			if (!hiddenAuthors.isEmpty()) {
				conditions.add(criteria.not(quest.get("author").get("id").in(hiddenAuthors)));
			}
			if (cursor != null) {
				conditions.add(criteria.lessThan(contribution.<UUID>get("id"), cursor));
			}
			List<Predicate> audiences = new ArrayList<>();
			audiences.add(criteria.isFalse(quest.get("author").get("privateProfile")));
			if (readerId != null) {
				audiences.add(criteria.equal(quest.get("author").get("id"), readerId));
			}
			if (!privateFollowed.isEmpty()) {
				audiences.add(quest.get("author").get("id").in(privateFollowed));
			}
			conditions.add(criteria.or(audiences.toArray(Predicate[]::new)));
			return criteria.and(conditions.toArray(Predicate[]::new));
		};
	}

	record Page(List<Item> items, UUID nextCursor) {
	}

	record Item(ContributionResponse contribution, QuestRef quest) {
	}

	record QuestRef(UUID id, String title, QuestType type) {

		static QuestRef from(Quest quest) {
			return new QuestRef(quest.getId(), quest.getTitle(), quest.getType());
		}

	}

}
