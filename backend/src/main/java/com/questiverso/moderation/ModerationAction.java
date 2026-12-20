package com.questiverso.moderation;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

enum ModerationAction {

	HIDE_CONTENT, RESTORE_CONTENT, SUSPEND_USER, UNSUSPEND_USER, WARN_USER, END_LAB, DISMISS_REPORT, REMOVE_IMAGE, REMOVE_VIDEO;

	@JsonValue
	String value() {
		return name().toLowerCase(Locale.ROOT);
	}

	@JsonCreator
	static ModerationAction fromValue(String value) {
		for (ModerationAction action : values()) {
			if (action.value().equals(value)) {
				return action;
			}
		}
		throw new IllegalArgumentException("Unknown moderation action: " + value);
	}

}
