package com.questiverso.user;

import java.util.UUID;

import com.questiverso.media.MediaUrls;
import com.questiverso.privacy.Terms;

public record UserResponse(UUID id, String username, String email, String displayName, String role, String avatar,
		boolean termsAccepted, boolean emailVerified, boolean privateProfile, boolean guardianPending, boolean minor, boolean guardian, boolean ageVerified) {

	public static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getDisplayName(),
				user.getRole() == null ? "user" : user.getRole(), MediaUrls.of(user.getAvatarId()),
				user.hasAcceptedTerms(Terms.CURRENT_VERSION), user.isEmailVerified(), user.isPrivateProfile(),
				user.isGuardianPending(), user.isMinor(), user.isGuardian(), user.isAgeVerified());
	}

}
