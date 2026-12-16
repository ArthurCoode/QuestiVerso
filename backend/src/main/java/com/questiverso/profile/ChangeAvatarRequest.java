package com.questiverso.profile;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

record ChangeAvatarRequest(@NotNull(message = "Escolha uma foto") UUID imageId) {
}
