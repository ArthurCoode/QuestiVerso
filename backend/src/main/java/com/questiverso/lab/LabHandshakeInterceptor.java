package com.questiverso.lab;

import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import com.questiverso.auth.AuthenticatedUser;

class LabHandshakeInterceptor implements HandshakeInterceptor {

	@Override
	public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
			Map<String, Object> attributes) {
		String[] parts = request.getURI().getPath().split("/");
		UUID labId;
		try {
			labId = UUID.fromString(parts[parts.length - 2]);
		}
		catch (IllegalArgumentException | ArrayIndexOutOfBoundsException ex) {
			response.setStatusCode(HttpStatus.NOT_FOUND);
			return false;
		}
		attributes.put(LabSocketHandler.LAB_ID, labId);
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
			attributes.put(LabSocketHandler.USER_ID, user.getId());
		}
		return true;
	}

	@Override
	public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
			Exception exception) {
	}

}
