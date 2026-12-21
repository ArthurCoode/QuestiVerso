package com.questiverso.profile;

import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.auth.MinorsPolicy;
import com.questiverso.block.Blocks;
import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.guardian.MinorAccess;
import com.questiverso.media.MediaPurpose;
import com.questiverso.media.MediaService;
import com.questiverso.notification.Notifications;
import com.questiverso.media.MediaUrls;
import com.questiverso.user.Audience;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
public class ProfileService {

	private static final int PAGE_SIZE = 30;

	private static final int SEARCH_SIZE = 20;

	private static final int MAX_SEARCH = 60;

	private static final int REQUESTS_SIZE = 100;

	private final UserRepository users;

	private final ProfileRepository profiles;

	private final Blocks blocks;

	private final MediaService media;

	private final Notifications notifications;

	private final Audience audience;

	private final MinorsPolicy minors;

	private final MinorAccess minorAccess;

	ProfileService(UserRepository users, ProfileRepository profiles, Blocks blocks, MediaService media,
			Notifications notifications, Audience audience, MinorsPolicy minors, MinorAccess minorAccess) {
		this.minorAccess = minorAccess;
		this.audience = audience;
		this.minors = minors;
		this.notifications = notifications;
		this.users = users;
		this.profiles = profiles;
		this.blocks = blocks;
		this.media = media;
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
	ProfileResponse changeAvatar(UUID userId, UUID imageId) {
		User user = users.findById(userId)
			.orElseThrow(() -> new InsufficientAuthenticationException("Account no longer exists"));
		media.requireUsable(imageId, userId, MediaPurpose.AVATAR, "imageId");
		user.changeAvatar(imageId);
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
		if (profiles.follows(followerId, followed.getId())) {
			return new FollowResponse(profiles.countFollowers(followed.getId()), true, false);
		}
		if (followed.isPrivateProfile()) {
			if (profiles.request(followerId, followed.getId())) {
				if (minorAccess.guardianApprovesFollowers(followed.getId())) {
					minorAccess.guardianOf(followed.getId())
						.ifPresent(guardian -> notifications.guardian(guardian, followerId, followed.getId(), "for_guardian"));
				}
				else {
					notifications.followRequest(followed.getId(), followerId);
				}
			}
			return new FollowResponse(profiles.countFollowers(followed.getId()), false, true);
		}
		if (profiles.follow(followerId, followed.getId())) {
			notifications.newFollower(followed.getId(), followerId);
		}
		return new FollowResponse(profiles.countFollowers(followed.getId()), true, false);
	}

	@Transactional
	FollowResponse unfollow(UUID followerId, String username) {
		User followed = find(username);
		profiles.unfollow(followerId, followed.getId());
		profiles.forgetRequest(followerId, followed.getId());
		return new FollowResponse(profiles.countFollowers(followed.getId()), false, false);
	}

	@Transactional
	ProfileResponse changePrivacy(UUID userId, boolean privateProfile) {
		User user = users.findById(userId)
			.orElseThrow(() -> new InsufficientAuthenticationException("Account no longer exists"));
		if (!privateProfile && minors.isMinor(user.getBirthDate())) {
			throw new ForbiddenException("Contas de menores de 18 anos ficam sempre privadas");
		}
		user.makePrivate(privateProfile);
		users.flush();
		if (!privateProfile) {
			profiles.acceptAll(userId).forEach(requester -> notifications.followAccepted(requester, userId));
		}
		return toResponse(user, userId);
	}

	@Transactional(readOnly = true)
	PeoplePageResponse requests(UUID userId) {
		List<ProfileRepository.Row> found = profiles.findRequests(userId, REQUESTS_SIZE);
		return new PeoplePageResponse(found.stream()
			.map(row -> new PeoplePageResponse.Person(row.id(), row.username(), row.displayName(),
					MediaUrls.of(row.avatarId()), row.bio(), false))
			.toList(), null);
	}

	@Transactional
	void answerRequest(UUID userId, String username, boolean accept) {
		if (minorAccess.guardianApprovesFollowers(userId)) {
			throw new ForbiddenException("Quem aprova seus novos seguidores é seu responsável");
		}
		decideRequest(userId, username, accept);
	}

	@Transactional
	public void decideRequest(UUID userId, String username, boolean accept) {
		User requester = find(username);
		if (!profiles.forgetRequest(requester.getId(), userId)) {
			throw new NotFoundException("Pedido não encontrado");
		}
		if (accept && !blocks.between(userId, requester.getId()) && profiles.follow(requester.getId(), userId)) {
			notifications.followAccepted(requester.getId(), userId);
		}
	}

	@Transactional
	public void removeFollower(UUID userId, String username) {
		profiles.unfollow(find(username).getId(), userId);
	}

	@Transactional(readOnly = true)
	PeoplePageResponse people(String username, boolean followers, String cursor, UUID viewerId) {
		User user = find(username);
		if (blocks.between(viewerId, user.getId()) || !audience.canSee(viewerId, user.getId())) {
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
					.map(row -> new PeoplePageResponse.Person(row.id(), row.username(), row.displayName(),
							MediaUrls.of(row.avatarId()), row.bio(),
							followed.contains(row.id())))
					.toList(),
				last == null ? null : new ProfileRepository.Cursor(last.followedAt(), last.id()).value());
	}

	@Transactional(readOnly = true)
	PeoplePageResponse search(String query, UUID viewerId) {
		String term = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
		if (term.startsWith("@")) {
			term = term.substring(1).strip();
		}
		if (term.length() > MAX_SEARCH) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "q", "Use no máximo " + MAX_SEARCH + " caracteres");
		}
		if (term.isEmpty()) {
			return new PeoplePageResponse(List.of(), null);
		}
		List<ProfileRepository.Row> found = profiles.search(term, viewerId, SEARCH_SIZE);
		Set<UUID> followed = profiles.followedAmong(viewerId, found.stream().map(ProfileRepository.Row::id).toList());
		return new PeoplePageResponse(found.stream()
			.map(row -> new PeoplePageResponse.Person(row.id(), row.username(), row.displayName(),
					MediaUrls.of(row.avatarId()), row.bio(), followed.contains(row.id())))
			.toList(), null);
	}

	private ProfileResponse toResponse(User user, UUID viewerId) {
		boolean own = user.getId().equals(viewerId);
		boolean shown = !user.isMinor() || profiles.visibleTo(user.getId(), viewerId);
		return new ProfileResponse(user.getId(), user.getUsername(), user.getDisplayName(),
				shown ? MediaUrls.of(user.getAvatarId()) : null, shown ? user.getBio() : null,
				profiles.countsOf(user.getId()), profiles.follows(viewerId, user.getId()),
				blocks.blocks(viewerId, user.getId()), user.isPrivateProfile(), profiles.requested(viewerId, user.getId()),
				audience.canSee(viewerId, user.getId()), own ? profiles.countRequests(user.getId()) : null);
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
