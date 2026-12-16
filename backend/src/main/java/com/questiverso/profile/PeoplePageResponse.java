package com.questiverso.profile;

import java.util.List;
import java.util.UUID;

record PeoplePageResponse(List<Person> items, String nextCursor) {

	record Person(UUID id, String username, String displayName, String avatar, String bio, boolean followedByMe) {
	}

}
