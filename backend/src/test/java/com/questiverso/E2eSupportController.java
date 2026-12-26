package com.questiverso;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;
import com.questiverso.config.NotFoundException;
import com.questiverso.guardian.GuardianService;
import com.questiverso.mail.Mail;

@RestController
class E2eSupportController {

	private final JdbcClient jdbc;

	private final RecordingMailer mailer;

	private final GuardianService guardians;

	E2eSupportController(JdbcClient jdbc, RecordingMailer mailer, GuardianService guardians) {
		this.jdbc = jdbc;
		this.mailer = mailer;
		this.guardians = guardians;
	}

	@PutMapping("/api/e2e/me/teenager")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void becomeTeenager(@AuthenticationPrincipal AuthenticatedUser user, @RequestParam String guardianEmail) {
		jdbc.sql("UPDATE users SET birth_date = ?, private_profile = true WHERE id = ?")
			.param(LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusYears(16))
			.param(user.getId())
			.update();
		String name = jdbc.sql("SELECT display_name FROM users WHERE id = ?").param(user.getId()).query(String.class).single();
		guardians.invite(user.getId(), name, "Rita", guardianEmail);
	}

	@GetMapping("/api/e2e/mail")
	Map<String, String> lastMail(@RequestParam String to) {
		Mail mail = mailer.last(to).orElseThrow(() -> new NotFoundException("Nenhum e-mail para " + to));
		return Map.of("subject", mail.subject(), "text", mail.text(), "code", mailer.lastCode(to).orElse(""));
	}

	@DeleteMapping("/api/e2e/me/email")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void forgetEmailConfirmation(@AuthenticationPrincipal AuthenticatedUser user) {
		jdbc.sql("UPDATE users SET email_verified_at = NULL WHERE id = ?").param(user.getId()).update();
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

	@PutMapping("/api/e2e/me/admin")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void becomeAdmin(@AuthenticationPrincipal AuthenticatedUser user) {
		jdbc.sql("UPDATE users SET role = 'admin' WHERE id = ?").param(user.getId()).update();
	}

	@PutMapping("/api/e2e/me/moderator")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void becomeModerator(@AuthenticationPrincipal AuthenticatedUser user) {
		jdbc.sql("UPDATE users SET role = 'moderator' WHERE id = ?").param(user.getId()).update();
	}

}
