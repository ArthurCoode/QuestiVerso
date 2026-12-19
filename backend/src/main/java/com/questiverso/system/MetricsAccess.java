package com.questiverso.system;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

@Component
public class MetricsAccess implements AuthorizationManager<RequestAuthorizationContext> {

	public static final String PATH = "/api/system/prometheus";

	private final byte[] expected;

	MetricsAccess(@Value("${questiverso.metrics.token:}") String token) {
		this.expected = token.isBlank() ? null : ("Bearer " + token).getBytes(StandardCharsets.UTF_8);
	}

	@Override
	public AuthorizationResult authorize(Supplier<? extends Authentication> authentication, RequestAuthorizationContext context) {
		String offered = context.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
		boolean allowed = expected != null && offered != null
				&& MessageDigest.isEqual(expected, offered.getBytes(StandardCharsets.UTF_8));
		return new AuthorizationDecision(allowed);
	}

}
