package com.questiverso.auth;

import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record RegisterRequest(
		@NotNull(message = "Informe o username") @Pattern(regexp = "[A-Za-z0-9_]{3,30}",
				message = "Use de 3 a 30 letras, números ou _") String username,

		@NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") @Size(max = 255,
				message = "E-mail muito longo") String email,

		@NotNull(message = "Informe a senha") @Size(min = 10,
				message = "A senha precisa ter pelo menos 10 caracteres") String password,

		@NotBlank(message = "Informe o nome de exibição") @Size(max = 60,
				message = "Use no máximo 60 caracteres") @Pattern(regexp = "\\P{Cntrl}*",
						message = "O nome contém caracteres inválidos") String displayName,

		@NotNull(message = "Informe a data de nascimento") LocalDate birthDate,

		@NotNull(message = TERMS) @AssertTrue(message = TERMS) Boolean acceptedTerms,

		@Size(max = 120, message = "Use no máximo 120 caracteres") @Pattern(regexp = "\\P{Cntrl}*",
				message = "O nome contém caracteres inválidos") String guardianName,

		@Email(message = "E-mail inválido") @Size(max = 255, message = "E-mail muito longo") String guardianEmail) {

	static final String TERMS = "Aceite os Termos de Uso e a Política de Privacidade para criar a conta";
}
