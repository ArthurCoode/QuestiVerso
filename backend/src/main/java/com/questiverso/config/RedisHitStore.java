package com.questiverso.config;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.lettuce.core.Range;
import io.lettuce.core.ScoredValue;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;

class RedisHitStore implements HitStore {

	private static final String PREFIX = "qv:limit:";

	private final RedisCommands<String, String> redis;

	RedisHitStore(StatefulRedisConnection<String, String> connection) {
		this.redis = connection.sync();
	}

	@Override
	public Window recent(String key, Duration window, Instant now) {
		String name = PREFIX + key;
		redis.zremrangebyscore(name, Range.create(Double.NEGATIVE_INFINITY, (double) now.minus(window).toEpochMilli()));
		long count = redis.zcard(name);
		if (count == 0) {
			return new Window(0, null);
		}
		List<ScoredValue<String>> first = redis.zrangeWithScores(name, 0, 0);
		Instant oldest = first.isEmpty() ? now : Instant.ofEpochMilli((long) first.getFirst().getScore());
		return new Window((int) count, oldest);
	}

	@Override
	public void add(String key, int max, Duration window, Instant now) {
		String name = PREFIX + key;
		redis.zadd(name, (double) now.toEpochMilli(), now.toEpochMilli() + ":" + UUID.randomUUID());
		redis.zremrangebyrank(name, 0, -(max + 1L));
		redis.pexpire(name, window.toMillis());
	}

	@Override
	public void reset(String key) {
		redis.del(PREFIX + key);
	}

	@Override
	public void forgetOlderThan(Duration longest, Instant now) {
	}

}
