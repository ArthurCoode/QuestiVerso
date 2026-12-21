package com.questiverso.quest;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.questiverso.media.MediaUrls;
import com.questiverso.quest.QuestRepository.LevelCount;
import com.questiverso.user.AuthorResponse;
import com.questiverso.video.VideoResponse;

record QuestPageResponse(List<Item> items, UUID nextCursor) {

	record Item(UUID id, String title, String image, String imageAlt, boolean imageReviewing, VideoResponse video, QuestType type, List<AreaResponse> areas, AuthorResponse author,
			Map<String, Long> contributionCounts, Instant createdAt, Instant editedAt) {

		static Item from(Quest quest, List<? extends LevelCount> counts) {
			return new Item(quest.getId(), quest.getTitle(), MediaUrls.of(quest.getImageId()), quest.getImageAlt(),
					quest.isImageReviewing(),
					VideoResponse.of(quest.getVideo()), quest.getType(),
					AreaResponse.from(quest.getAreas()), AuthorResponse.from(quest.getAuthor()),
					QuestResponse.countsOf(counts), quest.getCreatedAt(), quest.getEditedAt());
		}

	}

}
