package com.questiverso.profile;

import java.util.UUID;

record ProfileResponse(UUID id, String username, String displayName, String bio, Counts counts,
		boolean followedByMe) {

	record Counts(long quests, long answers, long followers, long following) {
	}

}
