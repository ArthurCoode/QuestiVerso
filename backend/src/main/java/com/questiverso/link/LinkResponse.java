package com.questiverso.link;

import java.time.Instant;
import java.util.UUID;

import com.questiverso.user.AuthorResponse;

record LinkResponse(QuestRef quest, LinkRelation relation, AuthorResponse createdBy, Instant createdAt,
		boolean removable) {

	record QuestRef(UUID id, String title, String type) {
	}

}
