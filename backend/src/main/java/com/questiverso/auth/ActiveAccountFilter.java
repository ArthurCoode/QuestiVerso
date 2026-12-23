package com.questiverso.auth;

import java.io.IOException;
import java.time.Clock;

import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;


class ActiveAccountFilter extends OncePerRequestFilter {

	private final AccountStatuses statuses;

	private final Clock clock;

	ActiveAccountFilter(AccountStatuses statuses, Clock clock) {
		this.statuses = statuses;
		this.clock = clock;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser principal) {
			AccountStatuses.Status status = statuses.of(principal.getId());
			if (!status.exists()) {
				request.getSession().invalidate();
				throw new InsufficientAuthenticationException("Account no longer exists");
			}
			if (status.suspendedAt(clock.instant())) {
				request.getSession().invalidate();
				throw new LockedException("Account suspended");
			}
		}
		chain.doFilter(request, response);
	}

}
