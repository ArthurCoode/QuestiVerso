package com.questiverso.link;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum LinkRelation {

	LEADS_TO, RELATED, PREREQUISITE;

	@JsonValue
	public String value() {
		return name().toLowerCase(Locale.ROOT);
	}

	@JsonCreator
	static LinkRelation fromValue(String value) {
		for (LinkRelation relation : values()) {
			if (relation.value().equals(value)) {
				return relation;
			}
		}
		throw new IllegalArgumentException("Unknown link relation: " + value);
	}

}
