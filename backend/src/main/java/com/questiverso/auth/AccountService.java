package com.questiverso.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.InvalidFieldException;
import com.questiverso.mail.Emails;
import com.questiverso.privacy.AccountEraser;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

import jakarta.servlet.http.HttpServletRequest;

@Service
class AccountService {

	static final int MAX_PASSWORD_BYTES = 72;

	private final UserRepository users;

	private final PasswordEncoder passwordEncoder;

	private final LoginAttempts attempts;

	private final FindByIndexNameSessionRepository<? extends Session> sessions;

	private final AccountEraser eraser;

	private final Clock clock;

	private final Emails emails;

	AccountService(UserRepository users, PasswordEncoder passwordEncoder, LoginAttempts attempts,
			FindByIndexNameSessionRepository<? extends Session> sessions, AccountEraser eraser, Clock clock,
			Emails emails) {
		this.emails = emails;
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.attempts = attempts;
		this.sessions = sessions;
		this.eraser = eraser;
		this.clock = clock;
	}

	@Transactional
	void deleteAccount(UUID userId, DeleteAccountRequest confirmation, HttpServletRequest request) {
		User user = users.findById(userId)
			.orElseThrow(() -> new InsufficientAuthenticationException("Account no longer exists"));
		String key = "password:" + userId;
		attempts.check(key);
		if (!passwordEncoder.matches(confirmation.password(), user.getPasswordHash())) {
			attempts.failed(key);
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "password", "A senha não confere");
		}
		attempts.succeeded(key);
		eraser.erase(userId, passwordEncoder.encode(UUID.randomUUID().toString() + UUID.randomUUID()), clock.instant());
		endOtherSessions(userId, "");
		request.getSession().invalidate();
		SecurityContextHolder.clearContext();
	}

	@Transactional
	void changePassword(UUID userId, ChangePasswordRequest change, HttpServletRequest request) {
		User user = users.findById(userId)
			.orElseThrow(() -> new InsufficientAuthenticationException("Account no longer exists"));
		String key = "password:" + userId;
		attempts.check(key);
		if (!passwordEncoder.matches(change.currentPassword(), user.getPasswordHash())) {
			attempts.failed(key);
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "currentPassword", "A senha atual não confere");
		}
		attempts.succeeded(key);
		if (change.newPassword().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "newPassword", "A senha é muito longa");
		}
		if (change.newPassword().equals(change.currentPassword())) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "newPassword", "Escolha uma senha diferente da atual");
		}
		user.changePassword(passwordEncoder.encode(change.newPassword()));
		String current = request.getSession().getId();
		endOtherSessions(userId, current);
		request.changeSessionId();
		emails.passwordChanged(user.getEmail(), user.getDisplayName());
	}

	void endOtherSessions(UUID userId, HttpServletRequest request) {
		endOtherSessions(userId, request.getSession().getId());
	}

	private void endOtherSessions(UUID userId, String current) {
		sessions.findByPrincipalName(userId.toString())
			.keySet()
			.stream()
			.filter(id -> !id.equals(current))
			.forEach(sessions::deleteById);
	}

}
