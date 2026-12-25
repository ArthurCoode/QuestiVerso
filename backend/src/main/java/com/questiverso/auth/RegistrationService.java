package com.questiverso.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.RateLimiter;
import com.questiverso.config.ForbiddenException;
import com.questiverso.guardian.GuardianService;
import com.questiverso.privacy.Terms;
import com.questiverso.settings.Setting;
import com.questiverso.settings.SiteSettings;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
class RegistrationService {

	private static final ZoneId BRAZIL = ZoneId.of("America/Sao_Paulo");


	private static final int MAX_PASSWORD_BYTES = 72;

	private final UserRepository users;

	private final PasswordEncoder passwordEncoder;

	private static final Duration PER_IP_WINDOW = Duration.ofHours(1);

	private static final String TOO_MANY = "Muitas contas criadas desta conexão. Tente de novo mais tarde";

	private final Clock clock;

	private final RateLimiter limiter;

	private final int registrationsPerIp;

	private final EmailVerificationService verification;

	private final MinorsPolicy minors;

	private final GuardianService guardians;

	private final SiteSettings settings;

	RegistrationService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock, RateLimiter limiter,
			EmailVerificationService verification, MinorsPolicy minors, GuardianService guardians, SiteSettings settings,
			@Value("${questiverso.limits.registrations-per-ip:5}") int registrationsPerIp) {
		this.settings = settings;
		this.minors = minors;
		this.guardians = guardians;
		this.verification = verification;
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
		this.limiter = limiter;
		this.registrationsPerIp = registrationsPerIp;
	}

	User register(RegisterRequest request, String ip) {
		if (!settings.on(Setting.REGISTRATION)) {
			throw new ForbiddenException(SiteSettings.REGISTRATION_OFF);
		}
		String key = "register-ip:" + ip;
		limiter.check(key, registrationsPerIp, PER_IP_WINDOW, TOO_MANY);
		User created = register(request);
		limiter.add(key, registrationsPerIp, PER_IP_WINDOW);
		verification.sendFor(created);
		if (minors.isMinor(request.birthDate())) {
			guardians.invite(created.getId(), created.getDisplayName(), request.guardianName().strip(),
					request.guardianEmail().toLowerCase(Locale.ROOT));
			return users.findById(created.getId()).orElse(created);
		}
		return created;
	}

	private User register(RegisterRequest request) {
		requireMinimumAge(request.birthDate());
		boolean minor = minors.isMinor(request.birthDate());
		if (minor) {
			requireGuardian(request);
		}
		requireSupportedLength(request.password());

		User user = new User(request.username(), request.email().toLowerCase(Locale.ROOT),
				passwordEncoder.encode(request.password()), request.displayName().strip(), request.birthDate());
		user.makePrivate(minor);
		user.acceptTerms(Terms.CURRENT_VERSION, clock.instant());
		try {
			return users.saveAndFlush(user);
		}
		catch (DataIntegrityViolationException ex) {
			throw translateDuplicate(ex);
		}
	}

	private void requireMinimumAge(LocalDate birthDate) {
		LocalDate latestAllowed = LocalDate.now(clock.withZone(BRAZIL)).minusYears(minors.minimumAge());
		if (birthDate.isAfter(latestAllowed)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "birthDate",
					"É preciso ter pelo menos " + minors.minimumAge() + " anos");
		}
	}

	private static void requireGuardian(RegisterRequest request) {
		if (request.guardianName() == null || request.guardianName().isBlank()) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "guardianName", "Informe o nome do seu responsável");
		}
		if (request.guardianEmail() == null || request.guardianEmail().isBlank()) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "guardianEmail", "Informe o e-mail do seu responsável");
		}
		if (request.guardianEmail().equalsIgnoreCase(request.email())) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "guardianEmail",
					"Use o e-mail do responsável, diferente do seu");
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
