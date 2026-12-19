package com.questiverso.auth;

import jakarta.validation.constraints.NotNull;

record DeleteAccountRequest(@NotNull(message = "Informe sua senha") String password) {
}
