package com.questiverso.auth;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.RateLimiter;
import com.questiverso.mail.Emails;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
class EmailVerificationService {

	static final Duration VALIDITY = Duration.ofHours(24);

	static final int RESENDS_PER_HOUR = 3;

	static final String EXPIRED = "Este link expirou ou já foi usado. Peça um novo em Configurações";

	private final EmailTokens tokens;

	private final Emails emails;

	private final UserRepository users;

	private final RateLimiter limiter;

	private final Clock clock;

	EmailVerificationService(EmailTokens tokens, Emails emails, UserRepository users, RateLimiter limiter, Clock clock) {
		this.tokens = tokens;
		this.emails = emails;
		this.users = users;
		this.limiter = limiter;
		this.clock = clock;
	}

	void sendFor(User user) {
		String token = tokens.issue(user.getId(), EmailTokens.VERIFY_EMAIL, VALIDITY);
		emails.confirmEmail(user.getEmail(), user.getDisplayName(), token);
	}

	@Transactional
	void verify(String token) {
		User user = tokens.consume(token, EmailTokens.VERIFY_EMAIL)
			.flatMap(users::findById)
			.filter(found -> !found.isDeleted())
			.orElseThrow(() -> new InvalidFieldException(HttpStatus.BAD_REQUEST, "token", EXPIRED));
		user.verifyEmail(clock.instant());
	}

	@Transactional
	void resend(UUID userId) {
		User user = users.findById(userId)
			.orElseThrow(() -> new InsufficientAuthenticationException("Account no longer exists"));
		if (user.isEmailVerified()) {
			return;
		}
		limiter.record("verify-mail:" + userId, RESENDS_PER_HOUR, Duration.ofHours(1),
				"Você já pediu vários e-mails. Confira a caixa de spam ou tente de novo mais tarde");
		sendFor(user);
	}

}
