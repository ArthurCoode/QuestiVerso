package com.questiverso.lab;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonValue;

public enum LabStatus {

	SCHEDULED, LIVE, ENDED, CANCELED;

	@JsonValue
	public String value() {
		return name().toLowerCase(Locale.ROOT);
	}

	static LabStatus fromValue(String value) {
		return valueOf(value.toUpperCase(Locale.ROOT));
	}

}
