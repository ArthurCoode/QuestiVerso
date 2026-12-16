package com.questiverso.quest;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonValue;

public enum DepthLevel {

	SURFACE(false), ORBIT(false), DEEP_DIVE(true), ABYSS(true);

	private final boolean sourceRequired;

	DepthLevel(boolean sourceRequired) {
		this.sourceRequired = sourceRequired;
	}

	public boolean isSourceRequired() {
		return sourceRequired;
	}

	@JsonValue
	public String value() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static DepthLevel fromValue(String value) {
		for (DepthLevel level : values()) {
			if (level.value().equals(value)) {
				return level;
			}
		}
		throw new IllegalArgumentException("Unknown depth level: " + value);
	}

}
