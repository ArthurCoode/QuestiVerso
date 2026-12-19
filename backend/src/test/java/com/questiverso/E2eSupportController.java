package com.questiverso;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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

	@GetMapping("/api/e2e/failure")
	void fail() {
		throw new IllegalStateException("Falha de propósito para testar o código de referência");
	}

	@DeleteMapping("/api/e2e/me/terms")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void forgetTerms(@AuthenticationPrincipal AuthenticatedUser user) {
		jdbc.sql("UPDATE users SET terms_version = NULL, terms_accepted_at = NULL WHERE id = ?").param(user.getId()).update();
	}

	@PutMapping("/api/e2e/me/moderator")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void becomeModerator(@AuthenticationPrincipal AuthenticatedUser user) {
		jdbc.sql("UPDATE users SET role = 'moderator' WHERE id = ?").param(user.getId()).update();
	}

}
