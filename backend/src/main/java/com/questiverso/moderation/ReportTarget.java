package com.questiverso.moderation;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

enum ReportTarget {

	USER, QUEST, CONTRIBUTION, LAB;

	@JsonValue
	String value() {
		return name().toLowerCase(Locale.ROOT);
	}

	boolean isContent() {
		return this != USER;
	}

	@JsonCreator
	static ReportTarget fromValue(String value) {
		for (ReportTarget target : values()) {
			if (target.value().equals(value)) {
				return target;
			}
		}
		throw new IllegalArgumentException("Unknown report target: " + value);
	}

}
