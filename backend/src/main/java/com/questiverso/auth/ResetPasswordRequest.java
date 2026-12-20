package com.questiverso.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record ResetPasswordRequest(@NotBlank(message = "Link incompleto") String token,
		@NotNull(message = "Informe a nova senha") @Size(min = 10,
				message = "A senha precisa ter pelo menos 10 caracteres") String newPassword) {
}
