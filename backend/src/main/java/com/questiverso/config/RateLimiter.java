package com.questiverso.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RateLimiter {

	private static final Duration LONGEST_WINDOW = Duration.ofDays(1);

	private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();

	private final Clock clock;

	RateLimiter(Clock clock) {
		this.clock = clock;
	}

	public void check(String key, int max, Duration window, String message) {
		Instant now = clock.instant();
		Deque<Instant> recent = hits.computeIfPresent(key, (ignored, times) -> prune(times, now, window));
		if (recent != null && recent.size() >= max) {
			throw new TooManyRequestsException(message, Duration.between(now, recent.peekFirst().plus(window)));
		}
	}

	public void add(String key, int max, Duration window) {
		Instant now = clock.instant();
		hits.compute(key, (ignored, times) -> {
			Deque<Instant> recent = times == null ? new ArrayDeque<>() : prune(times, now, window);
			recent.addLast(now);
			while (recent.size() > max) {
				recent.removeFirst();
			}
			return recent;
		});
	}

	public void record(String key, int max, Duration window, String message) {
		check(key, max, window, message);
		add(key, max, window);
	}

	public void reset(String key) {
		hits.remove(key);
	}

	@Scheduled(initialDelayString = "PT15M", fixedDelayString = "PT15M")
	void forgetOld() {
		Instant now = clock.instant();
		hits.keySet().forEach(key -> hits.computeIfPresent(key, (ignored, times) -> {
			Deque<Instant> recent = prune(times, now, LONGEST_WINDOW);
			return recent.isEmpty() ? null : recent;
		}));
	}

	private static Deque<Instant> prune(Deque<Instant> times, Instant now, Duration window) {
		while (!times.isEmpty() && !times.peekFirst().plus(window).isAfter(now)) {
			times.removeFirst();
		}
		return times;
	}

}
