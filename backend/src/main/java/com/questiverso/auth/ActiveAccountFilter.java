package com.questiverso.auth;

import java.io.IOException;
import java.time.Clock;
import java.util.Optional;

import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;


class ActiveAccountFilter extends OncePerRequestFilter {

	private final UserRepository users;

	private final Clock clock;

	ActiveAccountFilter(UserRepository users, Clock clock) {
		this.users = users;
		this.clock = clock;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser principal) {
			Optional<User> user = users.findById(principal.getId());
			if (user.isEmpty() || user.get().isDeleted()) {
				request.getSession().invalidate();
				throw new InsufficientAuthenticationException("Account no longer exists");
			}
			if (user.get().isSuspendedAt(clock.instant())) {
				request.getSession().invalidate();
				throw new LockedException("Account suspended");
			}
		}
		chain.doFilter(request, response);
	}

}
