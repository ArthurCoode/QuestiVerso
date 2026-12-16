package com.questiverso;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

@RestController
class E2eSupportController {

	private final JdbcClient jdbc;

	E2eSupportController(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@PutMapping("/api/e2e/me/moderator")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void becomeModerator(@AuthenticationPrincipal AuthenticatedUser user) {
		jdbc.sql("UPDATE users SET role = 'moderator' WHERE id = ?").param(user.getId()).update();
	}

}
