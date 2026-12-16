package com.questiverso.quest;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonValue;

public enum QuestType {

	HOW_WHY, PARADOX, WHAT_IF, COUNTERFACTUAL, WHAT_BREAKS, STEELMAN, FRONTIER;

	@JsonValue
	public String value() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static QuestType fromValue(String value) {
		for (QuestType type : values()) {
			if (type.value().equals(value)) {
				return type;
			}
		}
		throw new IllegalArgumentException("Unknown quest type: " + value);
	}

}
