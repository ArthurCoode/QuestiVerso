package com.questiverso.quest;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.questiverso.media.MediaUrls;
import com.questiverso.quest.QuestRepository.LevelCount;
import com.questiverso.user.AuthorResponse;
import com.questiverso.video.VideoResponse;

public record QuestResponse(UUID id, String title, String context, String image, String imageAlt,
		boolean imageReviewing, VideoResponse video,
		QuestType type,
		List<AreaResponse> areas,
		AuthorResponse author, Map<String, Long> contributionCounts, Instant createdAt, Instant editedAt) {

	public static QuestResponse from(Quest quest, List<? extends LevelCount> counts) {
		return new QuestResponse(quest.getId(), quest.getTitle(), quest.getContext(),
				MediaUrls.of(quest.getImageId()), quest.getImageAlt(), quest.isImageReviewing(), VideoResponse.of(quest.getVideo()),
				quest.getType(),
				AreaResponse.from(quest.getAreas()), AuthorResponse.from(quest.getAuthor()), countsOf(counts),
				quest.getCreatedAt(), quest.getEditedAt());
	}

	static Map<String, Long> countsOf(List<? extends LevelCount> counts) {
		Map<String, Long> contributionCounts = new LinkedHashMap<>();
		for (DepthLevel level : DepthLevel.values()) {
			contributionCounts.put(level.value(), 0L);
		}
		counts.forEach(count -> contributionCounts.put(count.getLevel().value(), count.getTotal()));
		return contributionCounts;
	}

}
