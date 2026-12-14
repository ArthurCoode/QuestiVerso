package com.questiverso.auth;

import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.user.UserRepository;
import com.questiverso.user.UserResponse;

@RestController
class MeController {

	private final UserRepository users;

	MeController(UserRepository users) {
		this.users = users;
	}

	@GetMapping("/api/me")
	UserResponse me(@AuthenticationPrincipal AuthenticatedUser principal) {
		return users.findById(principal.getId())
			.map(UserResponse::from)
			.orElseThrow(() -> new InsufficientAuthenticationException("Account no longer exists"));
	}

}
