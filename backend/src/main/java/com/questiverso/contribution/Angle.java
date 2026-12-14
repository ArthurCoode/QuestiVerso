package com.questiverso.contribution;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonValue;

public enum Angle {

	PHYSICS, MATH, PHILOSOPHY, HISTORY, ANALOGY, SIMULATION, OTHER;

	@JsonValue
	public String value() {
		return name().toLowerCase(Locale.ROOT);
	}

	static Angle fromValue(String value) {
		for (Angle angle : values()) {
			if (angle.value().equals(value)) {
				return angle;
			}
		}
		throw new IllegalArgumentException("Unknown angle: " + value);
	}

}
