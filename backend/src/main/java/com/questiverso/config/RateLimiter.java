package com.questiverso.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.questiverso.scale.RedisSupport;

@Component
public class RateLimiter {

	private static final Duration LONGEST_WINDOW = Duration.ofDays(1);

	private final HitStore hits;

	private final Clock clock;

	RateLimiter(Clock clock, RedisSupport redis) {
		this.clock = clock;
		this.hits = redis.enabled() ? new RedisHitStore(redis.client().connect()) : new MemoryHitStore();
	}

	public void check(String key, int max, Duration window, String message) {
		Instant now = clock.instant();
		HitStore.Window recent = hits.recent(key, window, now);
		if (recent.count() >= max) {
			throw new TooManyRequestsException(message, Duration.between(now, recent.oldest().plus(window)));
		}
	}

	public void add(String key, int max, Duration window) {
		hits.add(key, max, window, clock.instant());
	}

	public void record(String key, int max, Duration window, String message) {
		check(key, max, window, message);
		add(key, max, window);
	}

	public void reset(String key) {
		hits.reset(key);
	}

	@Scheduled(initialDelayString = "PT15M", fixedDelayString = "PT15M")
	void forgetOld() {
		hits.forgetOlderThan(LONGEST_WINDOW, clock.instant());
	}

}
