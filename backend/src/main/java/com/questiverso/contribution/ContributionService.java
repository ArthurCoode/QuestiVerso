package com.questiverso.contribution;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.block.Blocks;
import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.notification.Notifications;
import com.questiverso.quest.DepthLevel;
import com.questiverso.quest.Quest;
import com.questiverso.quest.QuestRepository;
import com.questiverso.user.Audience;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

import jakarta.persistence.criteria.Predicate;

@Service
class ContributionService {

	private static final int PAGE_SIZE = 20;

	private static final Sort BEST_FIRST = Sort.by(Sort.Direction.DESC, "thinkCount", "id");

	private final ContributionRepository contributions;

	private final ReactionRepository reactions;

	private final QuestRepository quests;

	private final UserRepository users;

	private final Blocks blocks;

	private final Audience audience;

	private final Clock clock;

	private final Notifications notifications;

	ContributionService(ContributionRepository contributions, ReactionRepository reactions, QuestRepository quests,
			UserRepository users, Blocks blocks, Audience audience, Clock clock, Notifications notifications) {
		this.audience = audience;
		this.notifications = notifications;
		this.contributions = contributions;
		this.reactions = reactions;
		this.quests = quests;
		this.users = users;
		this.blocks = blocks;
		this.clock = clock;
	}

	static final int MIN_BODY = 20;

	private static void requireLongEnough(String body) {
		if (body.strip().codePointCount(0, body.strip().length()) < MIN_BODY) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "body",
					"Escreva pelo menos " + MIN_BODY + " caracteres");
		}
	}

	@Transactional
	ContributionResponse create(UUID authorId, UUID questId, CreateContributionRequest request) {
		Quest quest = findQuest(questId, authorId);
		User author = users.findById(authorId)
			.orElseThrow(() -> new InsufficientAuthenticationException("Account no longer exists"));
		requireLongEnough(request.body());
		if (request.depthLevel().isSourceRequired() && request.sources().isEmpty()) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "sources",
					"Este nível exige pelo menos uma fonte");
		}

		Contribution contribution = new Contribution(quest, author, request.depthLevel(), request.angle(),
				request.body(), now());
		request.sources().forEach(source -> contribution.addSource(source.url(), source.title()));
		ContributionResponse created = ContributionResponse.from(contributions.save(contribution), false);
		notifications.newAnswer(quest.getAuthor().getId(), authorId, questId);
		return created;
	}

	@Transactional
	ContributionResponse edit(UUID userId, UUID id, UpdateContributionRequest request) {
		Contribution contribution = findOwn(userId, id, "Só quem escreveu a resposta pode editá-la");
		requireLongEnough(request.body());
		if (contribution.getDepthLevel().isSourceRequired() && request.sources().isEmpty()) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "sources",
					"Este nível exige pelo menos uma fonte");
		}
		contribution.edit(request.angle(), request.body(), request.sourceDrafts(), now());
		return ContributionResponse.from(contribution, false);
	}

	@Transactional
	void delete(UUID userId, UUID id) {
		findOwn(userId, id, "Só quem escreveu a resposta pode apagá-la").delete(now());
	}

	@Transactional(readOnly = true)
	ContributionPageResponse list(UUID questId, DepthLevel level, ContributionCursor cursor, UUID readerId) {
		Quest quest = findQuest(questId, readerId);
		List<Contribution> found = contributions.findBy(visible(quest, level, cursor, blocks.hiddenFor(readerId), readerId),
				query -> query.sortBy(BEST_FIRST).limit(PAGE_SIZE + 1).all());

		boolean hasMore = found.size() > PAGE_SIZE;
		List<Contribution> page = hasMore ? found.subList(0, PAGE_SIZE) : found;
		Set<UUID> reacted = reactions.findReacted(readerId, page.stream().map(Contribution::getId).toList());
		return new ContributionPageResponse(
				page.stream()
					.map(contribution -> ContributionResponse.from(contribution,
							reacted.contains(contribution.getId())))
					.toList(),
				hasMore ? ContributionCursor.after(page.getLast()) : null);
	}

	private Contribution findOwn(UUID userId, UUID id, String refusal) {
		Contribution contribution = contributions.findVisible(id)
			.orElseThrow(() -> new NotFoundException("Resposta não encontrada"));
		if (!contribution.isWrittenBy(userId)) {
			throw new ForbiddenException(refusal);
		}
		return contribution;
	}

	private Instant now() {
		return clock.instant().truncatedTo(ChronoUnit.MICROS);
	}

	private Quest findQuest(UUID id, UUID readerId) {
		Quest quest = quests.findVisible(id)
			.filter(found -> !blocks.between(readerId, found.getAuthor().getId()))
			.orElseThrow(() -> new NotFoundException("Quest não encontrada"));
		if (!audience.canSee(readerId, quest.getAuthor().getId())) {
			throw new ForbiddenException(Audience.PRIVATE);
		}
		return quest;
	}

	private static Specification<Contribution> visible(Quest quest, DepthLevel level, ContributionCursor cursor,
			Set<UUID> hiddenAuthors, UUID readerId) {
		return (contribution, query, criteria) -> {
			List<Predicate> conditions = new ArrayList<>();
			conditions.add(criteria.isTrue(criteria.coalesce(criteria.function("qv_visible_to", Boolean.class,
					contribution.get("author").get("id"),
					readerId == null ? criteria.nullLiteral(UUID.class) : criteria.literal(readerId)), false)));
			conditions.add(criteria.equal(contribution.get("quest"), quest));
			conditions.add(criteria.equal(contribution.get("depthLevel"), level));
			conditions.add(criteria.isNull(contribution.get("hiddenAt")));
			conditions.add(criteria.isNull(contribution.get("deletedAt")));
			if (!hiddenAuthors.isEmpty()) {
				conditions.add(criteria.not(contribution.get("author").get("id").in(hiddenAuthors)));
			}
			if (cursor != null) {
				conditions.add(criteria.or(
						criteria.lessThan(contribution.<Integer>get("thinkCount"), cursor.thinkCount()),
						criteria.and(criteria.equal(contribution.get("thinkCount"), cursor.thinkCount()),
								criteria.lessThan(contribution.<UUID>get("id"), cursor.id()))));
			}
			return criteria.and(conditions.toArray(Predicate[]::new));
		};
	}

}
