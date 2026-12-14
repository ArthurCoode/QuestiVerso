package com.questiverso.user;

import java.util.UUID;

public record AuthorResponse(UUID id, String username, String displayName) {

	public static AuthorResponse from(User user) {
		return new AuthorResponse(user.getId(), user.getUsername(), user.getDisplayName());
	}

}
