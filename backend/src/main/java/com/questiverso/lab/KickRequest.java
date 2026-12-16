package com.questiverso.lab;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

record KickRequest(@NotNull(message = "Escolha quem remover") UUID userId) {
}
