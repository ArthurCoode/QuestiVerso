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

	AuthController(RegistrationService registration, LoginService login, ClientIp clientIp) {
		this.registration = registration;
		this.login = login;
		this.clientIp = clientIp;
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
