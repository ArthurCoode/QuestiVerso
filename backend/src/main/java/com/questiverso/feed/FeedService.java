package com.questiverso.feed;

import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.InvalidFieldException;
import com.questiverso.contribution.Contribution;
import com.questiverso.contribution.ContributionRepository;
import com.questiverso.contribution.ContributionResponse;
import com.questiverso.contribution.ReactionRepository;
import com.questiverso.quest.DepthLevel;
import com.questiverso.quest.Quest;
import com.questiverso.quest.QuestRepository;
import com.questiverso.quest.QuestRepository.LevelCount;
import com.questiverso.quest.QuestRepository.QuestLevelCount;
import com.questiverso.quest.QuestResponse;

@Service
class FeedService {

	private static final int PAGE_SIZE = 10;

	private final FeedRepository feed;

	private final QuestRepository quests;

	private final ContributionRepository contributions;

	private final ReactionRepository reactions;

	FeedService(FeedRepository feed, QuestRepository quests, ContributionRepository contributions,
			ReactionRepository reactions) {
		this.feed = feed;
		this.quests = quests;
		this.contributions = contributions;
		this.reactions = reactions;
	}

	@Transactional(readOnly = true)
	FeedResponse read(FeedTab tab, String cursor, UUID readerId) {
		List<FeedRepository.Entry> found;
		if (tab == FeedTab.FOLLOWING) {
			if (readerId == null) {
				throw new InsufficientAuthenticationException("Following feed needs an account");
			}
			found = feed.findFollowing(readerId, parse(cursor, FeedRepository.Cursor::parse), PAGE_SIZE + 1);
		}
		else {
			found = feed.findRecent(readerId, parse(cursor, UUID::fromString), PAGE_SIZE + 1);
		}
		boolean hasMore = found.size() > PAGE_SIZE;
		List<FeedRepository.Entry> page = hasMore ? found.subList(0, PAGE_SIZE) : found;
		FeedRepository.Entry last = hasMore ? page.getLast() : null;
		String next = last == null ? null
				: tab == FeedTab.FOLLOWING ? new FeedRepository.Cursor(last.at(), last.questId()).value()
						: last.questId().toString();
		return new FeedResponse(assemble(page, readerId), next);
	}

	private List<FeedResponse.Item> assemble(List<FeedRepository.Entry> page, UUID readerId) {
		List<UUID> ids = page.stream().map(FeedRepository.Entry::questId).toList();
		if (ids.isEmpty()) {
			return List.of();
		}
		Map<UUID, Quest> byId = quests.findByIdIn(ids)
			.stream()
			.collect(Collectors.toMap(Quest::getId, Function.identity()));
		Map<UUID, List<LevelCount>> counts = quests.countContributionsByQuestAndLevel(ids)
			.stream()
			.collect(Collectors.groupingBy(QuestLevelCount::getQuestId, Collectors.toList()));
		List<Contribution> best = contributions.findByIdIn(contributions.findBestIdsPerLevel(ids, readerId));
		Set<UUID> reacted = reactions.findReacted(readerId, best.stream().map(Contribution::getId).toList());
		Map<UUID, Map<DepthLevel, Contribution>> tops = new HashMap<>();
		best.forEach(contribution -> tops.computeIfAbsent(contribution.getQuest().getId(), id -> new HashMap<>())
			.put(contribution.getDepthLevel(), contribution));

		return page.stream().filter(entry -> byId.containsKey(entry.questId())).map(entry -> {
			Map<String, ContributionResponse> top = new LinkedHashMap<>();
			Map<DepthLevel, Contribution> levels = tops.getOrDefault(entry.questId(), Map.of());
			for (DepthLevel level : DepthLevel.values()) {
				Contribution contribution = levels.get(level);
				top.put(level.value(), contribution == null ? null
						: ContributionResponse.from(contribution, reacted.contains(contribution.getId())));
			}
			return new FeedResponse.Item(
					QuestResponse.from(byId.get(entry.questId()), counts.getOrDefault(entry.questId(), List.of())),
					top, entry.reason());
		}).toList();
	}

	private static <T> T parse(String cursor, Function<String, T> parser) {
		if (cursor == null) {
			return null;
		}
		try {
			return parser.apply(cursor);
		}
		catch (IllegalArgumentException | DateTimeParseException ex) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "cursor", "Cursor inválido");
		}
	}

}
