package com.questiverso.feed;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

@Component
class FeedTabParameterConverter implements Converter<String, FeedTab> {

	@Override
	public FeedTab convert(String value) {
		return FeedTab.fromValue(value);
	}

}
