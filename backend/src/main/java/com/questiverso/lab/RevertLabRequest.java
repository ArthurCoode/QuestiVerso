package com.questiverso.lab;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

record RevertLabRequest(@NotNull(message = "Escolha o ponto do replay") @PositiveOrZero Long seq,
		@NotNull(message = "Falta o estado da conversa") String update) {
}
