package com.questiverso.moderation;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

enum ReportReason {

	SPAM, HARASSMENT, MISINFORMATION, SEXUAL_CONTENT, MINOR_SAFETY, OTHER;

	@JsonValue
	String value() {
		return name().toLowerCase(Locale.ROOT);
	}

	@JsonCreator
	static ReportReason fromValue(String value) {
		for (ReportReason reason : values()) {
			if (reason.value().equals(value)) {
				return reason;
			}
		}
		throw new IllegalArgumentException("Unknown report reason: " + value);
	}

}
