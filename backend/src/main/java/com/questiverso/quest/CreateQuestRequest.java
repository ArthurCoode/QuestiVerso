package com.questiverso.quest;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record CreateQuestRequest(
		@NotNull(message = "Informe o título") @Size(min = 10, max = 200,
				message = "Use de 10 a 200 caracteres") @Pattern(regexp = "\\P{Cntrl}*",
						message = "O título contém caracteres inválidos") String title,

		@Size(max = 5000, message = "Use no máximo 5000 caracteres") @Pattern(regexp = "[^\\x00]*",
				message = "O contexto contém caracteres inválidos") String context,

		@NotNull(message = "Informe o tipo") QuestType type,

		@NotEmpty(message = "Escolha pelo menos uma área") @Size(max = 3,
				message = "Escolha no máximo 3 áreas") Set<String> areas,

		UUID imageId,

		UUID videoId,

		@Size(max = 300, message = "Use no máximo 300 caracteres") @Pattern(regexp = "\\P{Cntrl}*",
				message = "A descrição contém caracteres inválidos") String imageAlt) {

	CreateQuestRequest {
		title = title == null ? null : title.strip();
		context = context == null || context.isBlank() ? null : context.strip();
		imageAlt = imageAlt == null || imageAlt.isBlank() ? null : imageAlt.strip();
	}

}
