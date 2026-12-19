package com.questiverso.auth;

import java.time.Duration;

import org.springframework.stereotype.Component;

import com.questiverso.config.RateLimiter;

@Component
class LoginAttempts {

	static final int MAX_FAILURES = 5;

	static final Duration WINDOW = Duration.ofMinutes(15);

	private static final String MESSAGE = "Muitas tentativas. Tente de novo em alguns minutos";

	private final RateLimiter limiter;

	LoginAttempts(RateLimiter limiter) {
		this.limiter = limiter;
	}

	void check(String key) {
		check(key, MAX_FAILURES);
	}

	void check(String key, int max) {
		limiter.check(key, max, WINDOW, MESSAGE);
	}

	void failed(String key) {
		failed(key, MAX_FAILURES);
	}

	void failed(String key, int max) {
		limiter.add(key, max, WINDOW);
	}

	void succeeded(String key) {
		limiter.reset(key);
	}

}
