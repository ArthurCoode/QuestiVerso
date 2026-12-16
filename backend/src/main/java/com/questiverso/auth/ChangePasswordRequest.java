package com.questiverso.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record ChangePasswordRequest(@NotBlank(message = "Informe a senha atual") String currentPassword,
		@NotNull(message = "Informe a nova senha") @Size(min = 10,
				message = "A senha precisa ter pelo menos 10 caracteres") String newPassword) {
}
