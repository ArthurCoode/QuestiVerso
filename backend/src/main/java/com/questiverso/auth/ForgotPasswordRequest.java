package com.questiverso.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record ForgotPasswordRequest(@NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") @Size(max = 255,
		message = "E-mail muito longo") String email) {
}
