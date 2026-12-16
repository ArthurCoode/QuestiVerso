package com.questiverso.feed;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonValue;

enum FeedTab {

	FOR_YOU, FOLLOWING;

	@JsonValue
	String value() {
		return name().toLowerCase(Locale.ROOT);
	}

	static FeedTab fromValue(String value) {
		for (FeedTab tab : values()) {
			if (tab.value().equals(value)) {
				return tab;
			}
		}
		throw new IllegalArgumentException("Unknown feed tab: " + value);
	}

}
