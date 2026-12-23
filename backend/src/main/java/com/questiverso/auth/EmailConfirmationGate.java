package com.questiverso.auth;

import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import com.questiverso.config.ForbiddenException;
import com.questiverso.guardian.MinorAccess;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
class EmailConfirmationGate implements HandlerInterceptor {

	static final String MESSAGE = "Confirme seu e-mail para publicar. Enviamos um link para a sua caixa de entrada";

	private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

	private static final Set<String> ALWAYS_ALLOWED = Set.of("/api/auth/**", "/api/me", "/api/me/**",
			"/api/users/*/block", "/api/reports", "/api/client-errors", "/api/e2e/**");

	private static final Set<String> NO_EMAIL_NEEDED = Set.of("/api/users/*/follow", "/api/contributions/*/reaction");

	private final AntPathMatcher paths = new AntPathMatcher();

	private final UserRepository users;

	private final boolean required;

	private final MinorAccess minors;

	EmailConfirmationGate(UserRepository users, MinorAccess minors,
			@Value("${questiverso.email.verification-required:true}") boolean required) {
		this.minors = minors;
		this.users = users;
		this.required = required;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if (SAFE_METHODS.contains(request.getMethod())) {
			return true;
		}
		String path = request.getRequestURI().substring(request.getContextPath().length());
		if (ALWAYS_ALLOWED.stream().anyMatch(pattern -> paths.match(pattern, path))) {
			return true;
		}
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser principal) {
			minors.blockReason(principal.getId()).ifPresent(reason -> {
				throw new ForbiddenException(reason);
			});
		}
		if (!required || NO_EMAIL_NEEDED.stream().anyMatch(pattern -> paths.match(pattern, path))) {
			return true;
		}
		if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser principal
				&& !users.findById(principal.getId()).map(User::isEmailVerified).orElse(true)) {
			throw new ForbiddenException(MESSAGE);
		}
		return true;
	}

}
