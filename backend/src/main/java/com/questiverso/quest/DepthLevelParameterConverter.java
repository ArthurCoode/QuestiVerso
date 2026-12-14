package com.questiverso.quest;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

@Component
class DepthLevelParameterConverter implements Converter<String, DepthLevel> {

	@Override
	public DepthLevel convert(String value) {
		return DepthLevel.fromValue(value);
	}

}
