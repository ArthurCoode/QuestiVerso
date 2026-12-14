package com.questiverso.contribution;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

@Component
class ContributionCursorConverter implements Converter<String, ContributionCursor> {

	@Override
	public ContributionCursor convert(String value) {
		return ContributionCursor.parse(value);
	}

}
