package com.questiverso.profile;

import jakarta.validation.constraints.NotNull;

record PrivacyRequest(@NotNull(message = "Escolha se o perfil é privado") Boolean privateProfile) {
}
