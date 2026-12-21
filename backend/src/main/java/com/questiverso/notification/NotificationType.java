package com.questiverso.notification;

import java.util.Locale;
import java.util.Optional;

enum NotificationType {

	NEW_CONTRIBUTION(true), REACTION(true), NEW_FOLLOWER(true), NEW_LINK(true), LAB_SCHEDULED(true), LAB_STARTING(true),
	MODERATION(false), WEEKLY_ANSWER(false), FOLLOW_REQUEST(true), FOLLOW_ACCEPTED(false),
	GUARDIAN(false);

	private final boolean mutable;

	NotificationType(boolean mutable) {
		this.mutable = mutable;
	}

	String value() {
		return name().toLowerCase(Locale.ROOT);
	}

	boolean isMutable() {
		return mutable;
	}

	static Optional<NotificationType> of(String value) {
		for (NotificationType type : values()) {
			if (type.value().equals(value)) {
				return Optional.of(type);
			}
		}
		return Optional.empty();
	}

}
