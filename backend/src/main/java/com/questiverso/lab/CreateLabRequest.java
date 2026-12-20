package com.questiverso.lab;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

record CreateLabRequest(@NotNull(message = "Escolha a quest") UUID questId,
		@NotNull(message = "Escolha o tipo de laboratório") LabType type,
		@Size(max = 120, message = "Use até 120 caracteres") String title, @Valid Fork from, String seed,
		Instant scheduledFor) {

	record Fork(@NotNull UUID lab, @NotNull @Positive Long seq) {
	}

	String cleanTitle() {
		if (title == null || title.isBlank()) {
			return null;
		}
		return title.strip();
	}

}
