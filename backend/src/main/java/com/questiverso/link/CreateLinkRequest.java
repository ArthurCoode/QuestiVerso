package com.questiverso.link;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

record CreateLinkRequest(@NotNull(message = "Escolha a quest de destino") UUID to,
		@NotNull(message = "Escolha o tipo da ligação") LinkRelation relation) {
}
