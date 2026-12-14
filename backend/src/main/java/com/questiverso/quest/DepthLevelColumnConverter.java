package com.questiverso.quest;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
class DepthLevelColumnConverter implements AttributeConverter<DepthLevel, String> {

	@Override
	public String convertToDatabaseColumn(DepthLevel level) {
		return level == null ? null : level.value();
	}

	@Override
	public DepthLevel convertToEntityAttribute(String value) {
		return value == null ? null : DepthLevel.fromValue(value);
	}

}
