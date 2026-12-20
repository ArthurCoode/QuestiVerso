package com.questiverso.config;

import java.time.Clock;

import com.questiverso.scale.RedisSupport;

public class RateLimiterProbe extends RateLimiter {

	public RateLimiterProbe(Clock clock, RedisSupport redis) {
		super(clock, redis);
	}

}
