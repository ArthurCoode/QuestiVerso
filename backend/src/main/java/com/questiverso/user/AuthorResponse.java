package com.questiverso.user;

import java.util.UUID;

import com.questiverso.media.MediaUrls;

public record AuthorResponse(UUID id, String username, String displayName, String avatar) {

	public AuthorResponse(UUID id, String username, String displayName) {
		this(id, username, displayName, null);
	}

	public static AuthorResponse of(UUID id, String username, String displayName, UUID avatarId) {
		return new AuthorResponse(id, username, displayName, MediaUrls.of(avatarId));
	}

	public static AuthorResponse from(User user) {
		return of(user.getId(), user.getUsername(), user.getDisplayName(), user.getAvatarId());
	}

}
