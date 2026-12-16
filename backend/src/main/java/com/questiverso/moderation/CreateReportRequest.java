package com.questiverso.moderation;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record CreateReportRequest(@NotNull(message = "Diga o que está denunciando") ReportTarget targetType,
		@NotNull(message = "Diga o que está denunciando") UUID targetId,
		@NotNull(message = "Escolha um motivo") ReportReason reason,
		@Size(max = 1000, message = "Use no máximo 1.000 caracteres") @Pattern(regexp = "[^\\x00]*",
				message = "O texto contém caracteres inválidos") String details) {

	String cleanDetails() {
		return details == null || details.isBlank() ? null : details.strip();
	}

}
