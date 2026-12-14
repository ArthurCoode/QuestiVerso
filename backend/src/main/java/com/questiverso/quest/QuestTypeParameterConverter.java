package com.questiverso.quest;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

@Component
class QuestTypeParameterConverter implements Converter<String, QuestType> {

	@Override
	public QuestType convert(String value) {
		return QuestType.fromValue(value);
	}

}
