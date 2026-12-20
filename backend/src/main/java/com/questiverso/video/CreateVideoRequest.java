package com.questiverso.video;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

record CreateVideoRequest(@NotBlank(message = "Escolha um vídeo") String contentType,
		@NotNull(message = "Escolha um vídeo") @Positive(message = "Escolha um vídeo") Long size) {
}
