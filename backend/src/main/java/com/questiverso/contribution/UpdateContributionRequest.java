package com.questiverso.contribution;

import java.util.List;

import com.questiverso.contribution.CreateContributionRequest.SourceRequest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record UpdateContributionRequest(@NotNull(message = "Informe o ângulo") Angle angle,

		@NotBlank(message = "Escreva a resposta") @Size(max = 20000,
				message = "Use no máximo 20000 caracteres") @Pattern(regexp = "[^\\x00]*",
						message = "O texto contém caracteres inválidos") String body,

		@Size(max = 10, message = "Informe no máximo 10 fontes") List<@NotNull(
				message = "Informe a fonte") @Valid SourceRequest> sources) {

	UpdateContributionRequest {
		body = body == null ? null : body.strip();
		sources = sources == null ? List.of() : sources;
	}

	List<Source.Draft> sourceDrafts() {
		return sources.stream().map(source -> new Source.Draft(source.url(), source.title())).toList();
	}

}
