package com.questiverso.contribution;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonValue;

record ContributionCursor(int thinkCount, UUID id) {

	private static final String SEPARATOR = "_";

	static ContributionCursor after(Contribution contribution) {
		return new ContributionCursor(contribution.getThinkCount(), contribution.getId());
	}

	static ContributionCursor parse(String value) {
		String[] parts = value.split(SEPARATOR, -1);
		if (parts.length != 2) {
			throw new IllegalArgumentException("Invalid cursor");
		}
		return new ContributionCursor(Integer.parseInt(parts[0]), UUID.fromString(parts[1]));
	}

	@JsonValue
	String value() {
		return thinkCount + SEPARATOR + id;
	}

}
