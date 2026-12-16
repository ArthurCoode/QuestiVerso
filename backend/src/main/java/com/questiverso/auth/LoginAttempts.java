package com.questiverso.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.questiverso.config.TooManyRequestsException;

@Component
class LoginAttempts {

	static final int MAX_FAILURES = 5;

	static final Duration WINDOW = Duration.ofMinutes(15);

	private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

	private final Clock clock;

	LoginAttempts(Clock clock) {
		this.clock = clock;
	}

	void check(String key) {
		Instant now = clock.instant();
		Deque<Instant> recent = failures.computeIfPresent(key, (ignored, times) -> prune(times, now));
		if (recent != null && recent.size() >= MAX_FAILURES) {
			throw new TooManyRequestsException("Muitas tentativas. Tente de novo em alguns minutos",
					Duration.between(now, recent.peekFirst().plus(WINDOW)));
		}
	}

	void failed(String key) {
		Instant now = clock.instant();
		failures.compute(key, (ignored, times) -> {
			Deque<Instant> recent = times == null ? new ArrayDeque<>() : prune(times, now);
			recent.addLast(now);
			while (recent.size() > MAX_FAILURES) {
				recent.removeFirst();
			}
			return recent;
		});
	}

	void succeeded(String key) {
		failures.remove(key);
	}

	@Scheduled(initialDelayString = "PT15M", fixedDelayString = "PT15M")
	void forgetOld() {
		Instant now = clock.instant();
		failures.keySet().forEach(key -> failures.computeIfPresent(key, (ignored, times) -> {
			Deque<Instant> recent = prune(times, now);
			return recent.isEmpty() ? null : recent;
		}));
	}

	private static Deque<Instant> prune(Deque<Instant> times, Instant now) {
		while (!times.isEmpty() && !times.peekFirst().plus(WINDOW).isAfter(now)) {
			times.removeFirst();
		}
		return times;
	}

}
