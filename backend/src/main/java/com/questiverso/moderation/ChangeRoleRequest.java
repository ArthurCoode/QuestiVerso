package com.questiverso.moderation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

record ChangeRoleRequest(@NotNull(message = "Escolha o papel") @Pattern(regexp = "user|moderator",
		message = "Escolha entre pessoa comum e moderação") String role) {
}
