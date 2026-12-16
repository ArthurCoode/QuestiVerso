package com.questiverso.quest;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.questiverso.media.MediaUrls;
import com.questiverso.user.AuthorResponse;

record QuestPageResponse(List<Item> items, UUID nextCursor) {

	record Item(UUID id, String title, String image, QuestType type, List<AreaResponse> areas, AuthorResponse author,
			Instant createdAt, Instant editedAt) {

		static Item from(Quest quest) {
			return new Item(quest.getId(), quest.getTitle(), MediaUrls.of(quest.getImageId()), quest.getType(),
					AreaResponse.from(quest.getAreas()),
					AuthorResponse.from(quest.getAuthor()), quest.getCreatedAt(), quest.getEditedAt());
		}

	}

}
