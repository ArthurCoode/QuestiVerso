package com.questiverso.lab;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.questiverso.quest.QuestType;
import com.questiverso.user.AuthorResponse;

record LabResponse(UUID id, QuestRef quest, AuthorResponse host, LabType type, String title, LabStatus status,
		Instant scheduledFor, Instant startedAt, Instant endedAt, ForkRef forkedFrom, long eventCount,
		long reminders, boolean reminded, List<AuthorResponse> people, String format) {

	record QuestRef(UUID id, String title, QuestType type) {
	}

	record ForkRef(UUID id, long seq) {
	}

	LabResponse withPeople(List<AuthorResponse> people) {
		return new LabResponse(id, quest, host, type, title, status, scheduledFor, startedAt, endedAt, forkedFrom,
				eventCount, reminders, reminded, people, format);
	}

	LabResponse withReminded(boolean reminded) {
		return new LabResponse(id, quest, host, type, title, status, scheduledFor, startedAt, endedAt, forkedFrom,
				eventCount, reminders, reminded, people, format);
	}

}
