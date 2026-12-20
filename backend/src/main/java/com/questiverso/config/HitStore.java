package com.questiverso.config;

import java.time.Duration;
import java.time.Instant;

interface HitStore {

	Window recent(String key, Duration window, Instant now);

	void add(String key, int max, Duration window, Instant now);

	void reset(String key);

	void forgetOlderThan(Duration longest, Instant now);

	record Window(int count, Instant oldest) {
	}

}
