package com.questiverso.contribution;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
class AngleColumnConverter implements AttributeConverter<Angle, String> {

	@Override
	public String convertToDatabaseColumn(Angle angle) {
		return angle == null ? null : angle.value();
	}

	@Override
	public Angle convertToEntityAttribute(String value) {
		return value == null ? null : Angle.fromValue(value);
	}

}
