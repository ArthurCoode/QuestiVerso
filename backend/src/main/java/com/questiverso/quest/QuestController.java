package com.questiverso.quest;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/quests")
class QuestController {

	private final QuestService quests;

	QuestController(QuestService quests) {
		this.quests = quests;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	QuestResponse create(@AuthenticationPrincipal AuthenticatedUser author,
			@Valid @RequestBody CreateQuestRequest request) {
		return quests.create(author.getId(), request);
	}

	@GetMapping
	QuestPageResponse list(@AuthenticationPrincipal AuthenticatedUser reader,
			@RequestParam(required = false) String area, @RequestParam(required = false) QuestType type,
			@RequestParam(required = false) UUID cursor, @RequestParam(required = false) String q,
			@RequestParam(required = false) String author) {
		return quests.list(area, type, cursor, q, author, reader == null ? null : reader.getId());
	}

	@GetMapping("/{id}")
	QuestResponse get(@AuthenticationPrincipal AuthenticatedUser reader, @PathVariable UUID id) {
		return quests.get(id, reader == null ? null : reader.getId());
	}

	@PutMapping("/{id}")
	QuestResponse edit(@AuthenticationPrincipal AuthenticatedUser author, @PathVariable UUID id,
			@Valid @RequestBody CreateQuestRequest request) {
		return quests.edit(author.getId(), id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal AuthenticatedUser author, @PathVariable UUID id) {
		quests.delete(author.getId(), id);
	}

}
