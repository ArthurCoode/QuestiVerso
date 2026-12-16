package com.questiverso.profile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record UpdateProfileRequest(
		@NotBlank(message = "Informe o nome de exibição") @Size(max = 60,
				message = "Use no máximo 60 caracteres") @Pattern(regexp = "\\P{Cntrl}*",
						message = "O nome contém caracteres inválidos") String displayName,

		@Size(max = 300, message = "Use no máximo 300 caracteres") @Pattern(regexp = "[^\\x00]*",
				message = "A bio contém caracteres inválidos") String bio) {

	UpdateProfileRequest {
		displayName = displayName == null ? null : displayName.strip();
		bio = bio == null || bio.isBlank() ? null : bio.strip();
	}

}
