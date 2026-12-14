package com.questiverso.quest;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

record QuestResponse(UUID id, String title, String context, QuestType type, List<AreaResponse> areas,
		AuthorResponse author, Instant createdAt) {

	static QuestResponse from(Quest quest) {
		return new QuestResponse(quest.getId(), quest.getTitle(), quest.getContext(), quest.getType(),
				AreaResponse.from(quest.getAreas()), AuthorResponse.from(quest.getAuthor()), quest.getCreatedAt());
	}

}
