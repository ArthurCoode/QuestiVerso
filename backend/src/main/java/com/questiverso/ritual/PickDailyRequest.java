package com.questiverso.ritual;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

record PickDailyRequest(@NotNull(message = "Escolha a quest") UUID questId) {
}
