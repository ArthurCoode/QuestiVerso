package com.questiverso.config;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

class MemoryHitStore implements HitStore {

	private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();

	@Override
	public Window recent(String key, Duration window, Instant now) {
		Deque<Instant> recent = hits.computeIfPresent(key, (ignored, times) -> prune(times, now, window));
		return recent == null || recent.isEmpty() ? new Window(0, null) : new Window(recent.size(), recent.peekFirst());
	}

	@Override
	public void add(String key, int max, Duration window, Instant now) {
		hits.compute(key, (ignored, times) -> {
			Deque<Instant> recent = times == null ? new ArrayDeque<>() : prune(times, now, window);
			recent.addLast(now);
			while (recent.size() > max) {
				recent.removeFirst();
			}
			return recent;
		});
	}

	@Override
	public void reset(String key) {
		hits.remove(key);
	}

	@Override
	public void forgetOlderThan(Duration longest, Instant now) {
		hits.keySet().forEach(key -> hits.computeIfPresent(key, (ignored, times) -> {
			Deque<Instant> recent = prune(times, now, longest);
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
