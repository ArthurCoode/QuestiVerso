package com.questiverso.media;

import com.fasterxml.jackson.annotation.JsonValue;

public enum MediaPurpose {

	QUEST("quest", 1600, false), AVATAR("avatar", 512, true);

	private final String value;

	private final int maxSide;

	private final boolean square;

	MediaPurpose(String value, int maxSide, boolean square) {
		this.value = value;
		this.maxSide = maxSide;
		this.square = square;
	}

	@JsonValue
	public String value() {
		return value;
	}

	int maxSide() {
		return maxSide;
	}

	boolean square() {
		return square;
	}

	static MediaPurpose fromValue(String value) {
		for (MediaPurpose purpose : values()) {
			if (purpose.value.equals(value)) {
				return purpose;
			}
		}
		throw new IllegalArgumentException("Unknown media purpose: " + value);
	}

}
