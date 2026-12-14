package com.questiverso.contribution;

import java.util.List;

import com.questiverso.quest.DepthLevel;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record CreateContributionRequest(@NotNull(message = "Informe o nível") DepthLevel depthLevel,

		@NotNull(message = "Informe o ângulo") Angle angle,

		@NotBlank(message = "Escreva a resposta") @Size(max = 20000,
				message = "Use no máximo 20000 caracteres") @Pattern(regexp = "[^\\x00]*",
						message = "O texto contém caracteres inválidos") String body,

		@Size(max = 10, message = "Informe no máximo 10 fontes") List<@NotNull(
				message = "Informe a fonte") @Valid SourceRequest> sources) {

	CreateContributionRequest {
		body = body == null ? null : body.strip();
		sources = sources == null ? List.of() : sources;
	}

	record SourceRequest(
			@NotBlank(message = "Informe o link") @Size(max = 2048, message = "Link muito longo") @Pattern(
					regexp = "(?i)https?://[^\\s\\p{Cntrl}]+",
					message = "Use um link que comece com http:// ou https://") String url,

			@Size(max = 300, message = "Use no máximo 300 caracteres") @Pattern(regexp = "\\P{Cntrl}*",
					message = "O título contém caracteres inválidos") String title) {

		SourceRequest {
			url = url == null ? null : url.strip();
			title = title == null || title.isBlank() ? null : title.strip();
		}

	}

}
