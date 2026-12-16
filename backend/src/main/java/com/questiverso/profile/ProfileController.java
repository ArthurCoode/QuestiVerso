package com.questiverso.profile;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
class ProfileController {

	private final ProfileService profiles;

	ProfileController(ProfileService profiles) {
		this.profiles = profiles;
	}

	@GetMapping("/api/users")
	PeoplePageResponse search(@AuthenticationPrincipal AuthenticatedUser viewer,
			@RequestParam(required = false) String q) {
		return profiles.search(q, viewer == null ? null : viewer.getId());
	}

	@GetMapping("/api/users/{username}")
	ProfileResponse get(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable String username) {
		return profiles.get(username, viewer == null ? null : viewer.getId());
	}

	@PutMapping("/api/me/profile")
	ProfileResponse update(@AuthenticationPrincipal AuthenticatedUser user,
			@Valid @RequestBody UpdateProfileRequest request) {
		return profiles.update(user.getId(), request);
	}

	@PutMapping("/api/me/avatar")
	ProfileResponse changeAvatar(@AuthenticationPrincipal AuthenticatedUser user,
			@Valid @RequestBody ChangeAvatarRequest request) {
		return profiles.changeAvatar(user.getId(), request.imageId());
	}

	@DeleteMapping("/api/me/avatar")
	ProfileResponse removeAvatar(@AuthenticationPrincipal AuthenticatedUser user) {
		return profiles.changeAvatar(user.getId(), null);
	}

	@PutMapping("/api/users/{username}/follow")
	FollowResponse follow(@AuthenticationPrincipal AuthenticatedUser follower, @PathVariable String username) {
		return profiles.follow(follower.getId(), username);
	}

	@DeleteMapping("/api/users/{username}/follow")
	FollowResponse unfollow(@AuthenticationPrincipal AuthenticatedUser follower, @PathVariable String username) {
		return profiles.unfollow(follower.getId(), username);
	}

	@GetMapping("/api/users/{username}/followers")
	PeoplePageResponse followers(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable String username,
			@RequestParam(required = false) String cursor) {
		return profiles.people(username, true, cursor, viewer == null ? null : viewer.getId());
	}

	@GetMapping("/api/users/{username}/following")
	PeoplePageResponse following(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable String username,
			@RequestParam(required = false) String cursor) {
		return profiles.people(username, false, cursor, viewer == null ? null : viewer.getId());
	}

}
