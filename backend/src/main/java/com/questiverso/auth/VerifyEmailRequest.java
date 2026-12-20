package com.questiverso.auth;

import jakarta.validation.constraints.NotBlank;

record VerifyEmailRequest(@NotBlank(message = "Link incompleto") String token) {
}
