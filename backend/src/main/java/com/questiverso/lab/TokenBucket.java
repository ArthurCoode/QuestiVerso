package com.questiverso.lab;

final class TokenBucket {

	private final double perSecond;

	private final double capacity;

	private double tokens;

	private long lastRefill;

	TokenBucket(double perSecond, double capacity) {
		this.perSecond = perSecond;
		this.capacity = capacity;
		this.tokens = capacity;
		this.lastRefill = System.nanoTime();
	}

	boolean tryTake() {
		long now = System.nanoTime();
		tokens = Math.min(capacity, tokens + (now - lastRefill) / 1_000_000_000.0 * perSecond);
		lastRefill = now;
		if (tokens < 1) {
			return false;
		}
		tokens -= 1;
		return true;
	}

}
