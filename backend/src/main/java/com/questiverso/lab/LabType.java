package com.questiverso.lab;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum LabType {

	EXPLORE, DEBATE, BUILD, SOLVE;

	@JsonValue
	public String value() {
		return name().toLowerCase(Locale.ROOT);
	}

	@JsonCreator
	static LabType fromValue(String value) {
		for (LabType type : values()) {
			if (type.value().equals(value)) {
				return type;
			}
		}
		throw new IllegalArgumentException("Unknown lab type: " + value);
	}

}
