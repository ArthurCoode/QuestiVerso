package com.questiverso.lab;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.questiverso.quest.QuestType;
import com.questiverso.user.AuthorResponse;

record LabResponse(UUID id, QuestRef quest, AuthorResponse host, LabType type, String title, LabStatus status,
		Instant startedAt, Instant endedAt, ForkRef forkedFrom, long eventCount, List<AuthorResponse> people) {

	record QuestRef(UUID id, String title, QuestType type) {
	}

	record ForkRef(UUID id, long seq) {
	}

	LabResponse withPeople(List<AuthorResponse> people) {
		return new LabResponse(id, quest, host, type, title, status, startedAt, endedAt, forkedFrom, eventCount,
				people);
	}

}
