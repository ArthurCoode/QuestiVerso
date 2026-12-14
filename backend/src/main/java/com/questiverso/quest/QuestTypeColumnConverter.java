package com.questiverso.quest;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
class QuestTypeColumnConverter implements AttributeConverter<QuestType, String> {

	@Override
	public String convertToDatabaseColumn(QuestType type) {
		return type == null ? null : type.value();
	}

	@Override
	public QuestType convertToEntityAttribute(String value) {
		return value == null ? null : QuestType.fromValue(value);
	}

}
