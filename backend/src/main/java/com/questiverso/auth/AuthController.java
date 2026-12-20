package com.questiverso.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.config.ClientIp;
import com.questiverso.user.UserResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
class AuthController {

	private final RegistrationService registration;

	private final LoginService login;

	private final ClientIp clientIp;

	private final EmailVerificationService verification;

	private final PasswordResetService passwordReset;

	AuthController(RegistrationService registration, LoginService login, ClientIp clientIp,
			EmailVerificationService verification, PasswordResetService passwordReset) {
		this.registration = registration;
		this.login = login;
		this.clientIp = clientIp;
		this.verification = verification;
		this.passwordReset = passwordReset;
	}

	@PostMapping("/email/verify")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
		verification.verify(request.token());
	}

	@PostMapping("/password/forgot")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest http) {
		passwordReset.requestLink(request.email(), clientIp.of(http));
	}

	@PostMapping("/password/reset")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
		passwordReset.reset(request);
	}

	@GetMapping("/csrf")
	CsrfResponse csrf(CsrfToken token) {
		return new CsrfResponse(token.getHeaderName(), token.getToken());
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	UserResponse register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
		return UserResponse.from(registration.register(request, clientIp.of(http)));
	}

	@PostMapping("/login")
	UserResponse login(@Valid @RequestBody LoginRequest credentials, HttpServletRequest request,
			HttpServletResponse response) {
		return UserResponse.from(login.login(credentials, request, response));
	}

	record CsrfResponse(String headerName, String token) {
	}

}
