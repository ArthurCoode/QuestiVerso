package com.questiverso.quest;

import java.util.UUID;

import com.questiverso.user.User;

record AuthorResponse(UUID id, String username, String displayName) {

	static AuthorResponse from(User user) {
		return new AuthorResponse(user.getId(), user.getUsername(), user.getDisplayName());
	}

}
