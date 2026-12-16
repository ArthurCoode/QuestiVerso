package com.questiverso.profile;

import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.block.Blocks;
import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
class ProfileService {

	private static final int PAGE_SIZE = 30;

	private final UserRepository users;

	private final ProfileRepository profiles;

	private final Blocks blocks;

	ProfileService(UserRepository users, ProfileRepository profiles, Blocks blocks) {
		this.users = users;
		this.profiles = profiles;
		this.blocks = blocks;
	}

	@Transactional(readOnly = true)
	ProfileResponse get(String username, UUID viewerId) {
		User user = find(username);
		if (blocks.blocks(user.getId(), viewerId)) {
			throw new NotFoundException("Pessoa não encontrada");
		}
		return toResponse(user, viewerId);
	}

	@Transactional
	ProfileResponse update(UUID userId, UpdateProfileRequest request) {
		User user = users.findById(userId)
			.orElseThrow(() -> new InsufficientAuthenticationException("Account no longer exists"));
		user.editProfile(request.displayName(), request.bio());
		users.flush();
		return toResponse(user, userId);
	}

	@Transactional
	FollowResponse follow(UUID followerId, String username) {
		User followed = find(username);
		if (followed.getId().equals(followerId)) {
			throw new ForbiddenException("Você não pode seguir a si mesmo");
		}
		if (blocks.between(followerId, followed.getId())) {
			throw new ForbiddenException("Não é possível seguir esta pessoa");
		}
		profiles.follow(followerId, followed.getId());
		return new FollowResponse(profiles.countFollowers(followed.getId()), true);
	}

	@Transactional
	FollowResponse unfollow(UUID followerId, String username) {
		User followed = find(username);
		profiles.unfollow(followerId, followed.getId());
		return new FollowResponse(profiles.countFollowers(followed.getId()), false);
	}

	@Transactional(readOnly = true)
	PeoplePageResponse people(String username, boolean followers, String cursor, UUID viewerId) {
		User user = find(username);
		if (blocks.between(viewerId, user.getId())) {
			return new PeoplePageResponse(List.of(), null);
		}
		List<ProfileRepository.Row> found = profiles.findPeople(user.getId(), followers, parse(cursor), viewerId,
				PAGE_SIZE + 1);
		boolean hasMore = found.size() > PAGE_SIZE;
		List<ProfileRepository.Row> page = hasMore ? found.subList(0, PAGE_SIZE) : found;
		Set<UUID> followed = profiles.followedAmong(viewerId, page.stream().map(ProfileRepository.Row::id).toList());
		ProfileRepository.Row last = hasMore ? page.getLast() : null;
		return new PeoplePageResponse(
				page.stream()
					.map(row -> new PeoplePageResponse.Person(row.id(), row.username(), row.displayName(), row.bio(),
							followed.contains(row.id())))
					.toList(),
				last == null ? null : new ProfileRepository.Cursor(last.followedAt(), last.id()).value());
	}

	private ProfileResponse toResponse(User user, UUID viewerId) {
		return new ProfileResponse(user.getId(), user.getUsername(), user.getDisplayName(), user.getBio(),
				profiles.countsOf(user.getId()), profiles.follows(viewerId, user.getId()),
				blocks.blocks(viewerId, user.getId()));
	}

	private User find(String username) {
		return users.findByUsername(username).orElseThrow(() -> new NotFoundException("Pessoa não encontrada"));
	}

	private static ProfileRepository.Cursor parse(String cursor) {
		if (cursor == null) {
			return null;
		}
		try {
			return ProfileRepository.Cursor.parse(cursor);
		}
		catch (IllegalArgumentException | DateTimeParseException ex) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "cursor", "Cursor inválido");
		}
	}

}
