package com.questiverso.moderation;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record ModerationActionRequest(@NotNull(message = "Escolha a ação") ModerationAction action,
		@NotNull(message = "Escolha o alvo") ReportTarget targetType,
		@NotNull(message = "Escolha o alvo") UUID targetId,
		@Size(max = 1000, message = "Use no máximo 1.000 caracteres") @Pattern(regexp = "[^\\x00]*",
				message = "O texto contém caracteres inválidos") String note,
		Integer days) {

	String cleanNote() {
		return note == null || note.isBlank() ? null : note.strip();
	}

}
