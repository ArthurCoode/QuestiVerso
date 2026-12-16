package com.questiverso.auth;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Service
class LoginService {

	private static final Duration SESSION_IDLE_TIMEOUT = Duration.ofDays(7);

	private final AuthenticationManager authenticationManager;

	private final SessionAuthenticationStrategy sessionStrategy;

	private final SecurityContextRepository securityContexts = new HttpSessionSecurityContextRepository();

	private final UserRepository users;

	private final LoginAttempts attempts;

	private final Clock clock;

	LoginService(AuthenticationManager authenticationManager, SessionAuthenticationStrategy sessionStrategy,
			UserRepository users, LoginAttempts attempts, Clock clock) {
		this.authenticationManager = authenticationManager;
		this.sessionStrategy = sessionStrategy;
		this.users = users;
		this.attempts = attempts;
		this.clock = clock;
	}

	User login(LoginRequest credentials, HttpServletRequest request, HttpServletResponse response) {
		String key = "login:" + credentials.email().strip().toLowerCase(Locale.ROOT);
		attempts.check(key);
		Authentication authentication;
		try {
			authentication = authenticationManager.authenticate(
					UsernamePasswordAuthenticationToken.unauthenticated(credentials.email(), credentials.password()));
		}
		catch (BadCredentialsException ex) {
			attempts.failed(key);
			throw ex;
		}
		attempts.succeeded(key);
		AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
		User user = users.findById(principal.getId())
			.orElseThrow(() -> new BadCredentialsException("Account no longer exists"));

		if (user.isSuspendedAt(clock.instant())) {
			throw new LockedException("Account suspended");
		}

		sessionStrategy.onAuthentication(authentication, request, response);
		request.getSession().setMaxInactiveInterval((int) SESSION_IDLE_TIMEOUT.toSeconds());

		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		securityContexts.saveContext(context, request, response);
		return user;
	}

}
