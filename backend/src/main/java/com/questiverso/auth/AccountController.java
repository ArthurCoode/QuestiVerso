package com.questiverso.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
class AccountController {

	private final AccountService accounts;

	private final EmailVerificationService verification;

	AccountController(AccountService accounts, EmailVerificationService verification) {
		this.accounts = accounts;
		this.verification = verification;
	}

	@PostMapping("/api/me/email/verification")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void resendVerification(@AuthenticationPrincipal AuthenticatedUser user) {
		verification.resend(user.getId());
	}

	@PutMapping("/api/me/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void changePassword(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody ChangePasswordRequest change,
			HttpServletRequest request) {
		accounts.changePassword(user.getId(), change, request);
	}

	@DeleteMapping("/api/me")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteAccount(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody DeleteAccountRequest confirmation,
			HttpServletRequest request) {
		accounts.deleteAccount(user.getId(), confirmation, request);
	}

	@DeleteMapping("/api/me/sessions")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void endOtherSessions(@AuthenticationPrincipal AuthenticatedUser user, HttpServletRequest request) {
		accounts.endOtherSessions(user.getId(), request);
	}

}
