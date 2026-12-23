package com.questiverso.quest;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.block.Blocks;
import com.questiverso.config.ForbiddenException;
import com.questiverso.config.GoneException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.SearchText;
import com.questiverso.config.NotFoundException;
import com.questiverso.media.MediaPurpose;
import com.questiverso.media.MediaService;
import com.questiverso.user.Audience;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;
import com.questiverso.video.Video;
import com.questiverso.video.VideoService;

import jakarta.persistence.criteria.Predicate;

@Service
class QuestService {

	private static final int PAGE_SIZE = 20;

	private static final int MAX_SEARCH = 100;

	private final QuestRepository quests;

	private final AreaRepository areas;

	private final UserRepository users;

	private final Blocks blocks;

	private final MediaService media;

	private final VideoService videos;

	private final Audience audience;

	private final Clock clock;

	QuestService(QuestRepository quests, AreaRepository areas, UserRepository users, Blocks blocks, MediaService media,
			VideoService videos, Audience audience, Clock clock) {
		this.videos = videos;
		this.audience = audience;
		this.quests = quests;
		this.areas = areas;
		this.users = users;
		this.blocks = blocks;
		this.media = media;
		this.clock = clock;
	}

	@Transactional
	QuestResponse create(UUID authorId, CreateQuestRequest request) {
		User author = users.findById(authorId)
			.orElseThrow(() -> new InsufficientAuthenticationException("Account no longer exists"));
		requireOneMedia(request);
		media.requireUsable(request.imageId(), authorId, MediaPurpose.QUEST, "imageId");
		Video video = videos.requireUsable(request.videoId(), authorId, "videoId");
		Quest quest = new Quest(author, request.title(), request.context(), request.type(),
				findAreas("areas", request.areas()), request.imageId(), request.imageAlt(), video, now());
		return QuestResponse.from(quests.save(quest), List.of());
	}

	@Transactional(readOnly = true)
	QuestResponse get(UUID id, UUID readerId) {
		Quest quest = quests.findVisible(id).orElseThrow(() -> missing(id, readerId));
		if (blocks.between(readerId, quest.getAuthor().getId())) {
			throw new NotFoundException("Quest não encontrada");
		}
		if (!audience.canSee(readerId, quest.getAuthor().getId())) {
			throw new ForbiddenException(Audience.PRIVATE);
		}
		return QuestResponse.from(quest, quests.countContributionsByLevel(id));
	}

	private RuntimeException missing(UUID id, UUID readerId) {
		boolean removed = readerId != null && quests.findById(id)
			.filter(quest -> quest.isRemovedByModeration() && quest.isWrittenBy(readerId))
			.isPresent();
		return removed ? new GoneException("Esta quest foi removida pela moderação")
				: new NotFoundException("Quest não encontrada");
	}

	@Transactional
	QuestResponse edit(UUID userId, UUID id, CreateQuestRequest request) {
		Quest quest = findOwn(userId, id, "Só quem criou a quest pode editá-la");
		requireOneMedia(request);
		if (!Objects.equals(quest.getImageId(), request.imageId())) {
			media.requireUsable(request.imageId(), userId, MediaPurpose.QUEST, "imageId");
		}
		Video video = Objects.equals(quest.getVideoId(), request.videoId()) ? quest.getVideo()
				: videos.requireUsable(request.videoId(), userId, "videoId");
		quest.edit(request.title(), request.context(), request.type(), findAreas("areas", request.areas()),
				request.imageId(), request.imageAlt(), video, now());
		return QuestResponse.from(quest, quests.countContributionsByLevel(id));
	}

	private static void requireOneMedia(CreateQuestRequest request) {
		if (request.imageId() != null && request.videoId() != null) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "videoId", "Escolha uma imagem ou um vídeo, não os dois");
		}
	}

	@Transactional
	void delete(UUID userId, UUID id) {
		findOwn(userId, id, "Só quem criou a quest pode apagá-la").delete(now());
	}

	private Quest findVisible(UUID id) {
		return quests.findVisible(id).orElseThrow(() -> new NotFoundException("Quest não encontrada"));
	}

	private Quest findOwn(UUID userId, UUID id, String refusal) {
		Quest quest = findVisible(id);
		if (!quest.isWrittenBy(userId)) {
			throw new ForbiddenException(refusal);
		}
		return quest;
	}

	private Instant now() {
		return clock.instant().truncatedTo(ChronoUnit.MICROS);
	}

	@Transactional(readOnly = true)
	QuestPageResponse list(String areaSlug, QuestType type, UUID cursor, String search, String authorUsername,
			UUID readerId) {
		Area area = areaSlug == null ? null : findAreas("area", Set.of(areaSlug)).iterator().next();
		UUID authorId = authorUsername == null ? null
				: users.findByUsername(authorUsername)
					.orElseThrow(() -> new NotFoundException("Pessoa não encontrada"))
					.getId();
		List<Quest> found = quests.findBy(
				visible(area, type, cursor, termOf(search), authorId, blocks.hiddenFor(readerId), readerId,
						audience.privateFollowedBy(readerId)),
				query -> query.sortBy(Sort.by(Sort.Direction.DESC, "id")).limit(PAGE_SIZE + 1).all());

		boolean hasMore = found.size() > PAGE_SIZE;
		List<Quest> page = hasMore ? found.subList(0, PAGE_SIZE) : found;
		Map<UUID, List<QuestRepository.QuestLevelCount>> counts = page.isEmpty() ? Map.of()
				: quests.countContributionsByQuestAndLevel(page.stream().map(Quest::getId).toList())
					.stream()
					.collect(Collectors.groupingBy(QuestRepository.QuestLevelCount::getQuestId));
		return new QuestPageResponse(
				page.stream().map(quest -> QuestPageResponse.Item.from(quest, counts.getOrDefault(quest.getId(), List.of()))).toList(),
				hasMore ? page.getLast().getId() : null);
	}

	private Set<Area> findAreas(String field, Set<String> slugs) {
		Set<Area> found = new HashSet<>();
		for (Area area : areas.findAll()) {
			if (slugs.contains(area.getSlug())) {
				found.add(area);
			}
		}
		if (found.size() != slugs.size()) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, field, "Área desconhecida");
		}
		return found;
	}

	private static String termOf(String search) {
		if (search == null || search.isBlank()) {
			return null;
		}
		String term = search.strip().toLowerCase(Locale.ROOT);
		if (term.length() > MAX_SEARCH) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "q", "Use no máximo " + MAX_SEARCH + " caracteres");
		}
		return SearchText.containing(term);
	}

	private static Specification<Quest> visible(Area area, QuestType type, UUID cursor, String pattern,
			UUID authorId, Set<UUID> hiddenAuthors, UUID readerId, Set<UUID> privateFollowed) {
		return (quest, query, criteria) -> {
			List<Predicate> conditions = new ArrayList<>();
			conditions.add(criteria.isNull(quest.get("hiddenAt")));
			conditions.add(criteria.isNull(quest.get("deletedAt")));
			if (area != null) {
				conditions.add(criteria.isMember(area, quest.<Set<Area>>get("areas")));
			}
			if (type != null) {
				conditions.add(criteria.equal(quest.get("type"), type));
			}
			if (authorId != null) {
				conditions.add(criteria.equal(quest.get("author").get("id"), authorId));
			}
			if (pattern != null) {
				conditions.add(criteria.or(
						criteria.like(criteria.function("qv_fold", String.class, quest.get("title")), pattern, '\\'),
						criteria.like(criteria.function("qv_fold", String.class, quest.get("context")), pattern, '\\')));
			}
			if (cursor != null) {
				conditions.add(criteria.lessThan(quest.<UUID>get("id"), cursor));
			}
			if (!hiddenAuthors.isEmpty()) {
				conditions.add(criteria.not(quest.get("author").get("id").in(hiddenAuthors)));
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

}
