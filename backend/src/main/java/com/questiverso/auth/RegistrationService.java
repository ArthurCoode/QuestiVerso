package com.questiverso.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.questiverso.config.InvalidFieldException;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
class RegistrationService {

	private static final int MINIMUM_AGE = 18;

	private static final ZoneId BRAZIL = ZoneId.of("America/Sao_Paulo");

	private static final int MAX_PASSWORD_BYTES = 72;

	private final UserRepository users;

	private final PasswordEncoder passwordEncoder;

	private final Clock clock;

	RegistrationService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	User register(RegisterRequest request) {
		requireMinimumAge(request.birthDate());
		requireSupportedLength(request.password());

		User user = new User(request.username(), request.email().toLowerCase(Locale.ROOT),
				passwordEncoder.encode(request.password()), request.displayName().strip(), request.birthDate());
		try {
			return users.saveAndFlush(user);
		}
		catch (DataIntegrityViolationException ex) {
			throw translateDuplicate(ex);
		}
	}

	private void requireMinimumAge(LocalDate birthDate) {
		LocalDate latestAllowed = LocalDate.now(clock.withZone(BRAZIL)).minusYears(MINIMUM_AGE);
		if (birthDate.isAfter(latestAllowed)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "birthDate",
					"É preciso ter pelo menos " + MINIMUM_AGE + " anos");
		}
	}

	private void requireSupportedLength(String password) {
		if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "password", "A senha é muito longa");
		}
	}

	private RuntimeException translateDuplicate(DataIntegrityViolationException ex) {
		if (ex.getCause() instanceof ConstraintViolationException violation && violation.getConstraintName() != null) {
			switch (violation.getConstraintName()) {
				case "ux_users_username":
					return new InvalidFieldException(HttpStatus.CONFLICT, "username", "Este username já está em uso");
				case "ux_users_email":
					return new InvalidFieldException(HttpStatus.CONFLICT, "email", "Este e-mail já está em uso");
				default:
					break;
			}
		}
		return ex;
	}

}
