package com.questiverso.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.RateLimiter;
import com.questiverso.config.TooManyRequestsException;
import com.questiverso.mail.Emails;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
class PasswordResetService {

	static final Duration VALIDITY = Duration.ofHours(1);

	static final int PER_EMAIL = 3;

	private static final Duration WINDOW = Duration.ofHours(1);

	private static final String EXPIRED = "Este link expirou ou já foi usado. Peça um novo";

	private final EmailTokens tokens;

	private final Emails emails;

	private final UserRepository users;

	private final PasswordEncoder passwordEncoder;

	private final FindByIndexNameSessionRepository<? extends Session> sessions;

	private final LoginAttempts attempts;

	private final RateLimiter limiter;

	private final Clock clock;

	private final int perIp;

	PasswordResetService(EmailTokens tokens, Emails emails, UserRepository users, PasswordEncoder passwordEncoder,
			FindByIndexNameSessionRepository<? extends Session> sessions, LoginAttempts attempts, RateLimiter limiter,
			Clock clock, @Value("${questiverso.limits.password-resets-per-ip:10}") int perIp) {
		this.tokens = tokens;
		this.emails = emails;
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.sessions = sessions;
		this.attempts = attempts;
		this.limiter = limiter;
		this.clock = clock;
		this.perIp = perIp;
	}

	@Transactional
	void requestLink(String email, String ip) {
		limiter.record("reset-ip:" + ip, perIp, WINDOW, "Muitos pedidos desta conexão. Tente de novo mais tarde");
		String address = email.strip().toLowerCase(Locale.ROOT);
		try {
			limiter.record("reset-mail:" + address, PER_EMAIL, WINDOW, "");
		}
		catch (TooManyRequestsException ex) {
			return;
		}
		users.findByEmail(address).filter(user -> !user.isDeleted()).ifPresent(user -> {
			String token = tokens.issue(user.getId(), EmailTokens.RESET_PASSWORD, VALIDITY);
			emails.resetPassword(user.getEmail(), user.getDisplayName(), token);
		});
	}

	@Transactional
	void reset(ResetPasswordRequest request) {
		if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > AccountService.MAX_PASSWORD_BYTES) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "newPassword", "A senha é muito longa");
		}
		User user = tokens.consume(request.token(), EmailTokens.RESET_PASSWORD)
			.flatMap(users::findById)
			.filter(found -> !found.isDeleted())
			.orElseThrow(() -> new InvalidFieldException(HttpStatus.BAD_REQUEST, "token", EXPIRED));
		user.changePassword(passwordEncoder.encode(request.newPassword()));
		user.verifyEmail(clock.instant());
		sessions.findByPrincipalName(user.getId().toString()).keySet().forEach(sessions::deleteById);
		attempts.succeeded("login:" + user.getEmail());
		attempts.succeeded("password:" + user.getId());
		emails.passwordChanged(user.getEmail(), user.getDisplayName());
	}

}
