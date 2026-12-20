package com.questiverso.ritual;

import java.time.LocalDate;
import java.util.UUID;

import com.questiverso.user.AuthorResponse;

record WeeklyAnswer(LocalDate week, UUID contributionId, String excerpt, String depthLevel, String angle,
		AuthorResponse author, UUID questId, String questTitle, int reactions) {
}
