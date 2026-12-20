package com.questiverso.scale;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.lettuce.core.RedisClient;

@Component
public class RedisSupport implements DisposableBean {

	private final RedisClient client;

	RedisSupport(@Value("${questiverso.redis.url:}") String url) {
		this.client = url.isBlank() ? null : RedisClient.create(url);
	}

	public boolean enabled() {
		return client != null;
	}

	public RedisClient client() {
		if (client == null) {
			throw new IllegalStateException("Redis is not configured");
		}
		return client;
	}

	@Override
	public void destroy() {
		if (client != null) {
			client.shutdown();
		}
	}

}
