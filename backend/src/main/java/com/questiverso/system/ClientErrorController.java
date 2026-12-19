package com.questiverso.system;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.config.ClientIp;
import com.questiverso.config.RateLimiter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
class ClientErrorController {

	private static final Logger log = LoggerFactory.getLogger(ClientErrorController.class);

	private static final int PER_WINDOW = 20;

	private static final Duration WINDOW = Duration.ofMinutes(10);

	private final RateLimiter limiter;

	private final ClientIp clientIp;

	ClientErrorController(RateLimiter limiter, ClientIp clientIp) {
		this.limiter = limiter;
		this.clientIp = clientIp;
	}

	@PostMapping("/api/client-errors")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void report(@Valid @RequestBody ClientErrorRequest error, HttpServletRequest request) {
		limiter.record("client-errors:" + clientIp.of(request), PER_WINDOW, WINDOW, "Erros demais registrados agora");
		log.warn("Browser error ({}) on {}: {} digest={}", error.source(), clean(error.path()), clean(error.message()),
				error.digest() == null ? "-" : clean(error.digest()));
	}

	private static String clean(String text) {
		return text.replaceAll("\\p{Cntrl}", " ");
	}

}
