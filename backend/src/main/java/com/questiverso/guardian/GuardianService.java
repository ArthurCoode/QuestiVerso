package com.questiverso.guardian;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.auth.MinorsPolicy;
import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.config.TooManyRequestsException;
import com.questiverso.mail.Emails;
import com.questiverso.media.MediaUrls;
import com.questiverso.notification.Notifications;
import com.questiverso.privacy.AccountEraser;
import com.questiverso.privacy.DataExport;
import com.questiverso.profile.ProfileService;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
public class GuardianService {

	static final Duration INVITE_VALIDITY = Duration.ofDays(7);

	static final int MAX_MINORS = 10;

	static final int INVITES_PER_DAY = 3;

	static final String EXPIRED = "Este convite expirou ou já foi usado";

	static final String NOT_YOURS = "Você não é responsável por esta conta";

	private final GuardianInvites invites;

	private final GuardianLinks links;

	private final ConsentLog log;

	private final MinorAccess access;

	private final MinorsPolicy minors;

	private final UserRepository users;

	private final Emails emails;

	private final Notifications notifications;

	private final ProfileService profiles;

	private final DataExport export;

	private final AccountEraser eraser;

	private final PasswordEncoder passwords;

	private final JdbcClient jdbc;

	private final Clock clock;

	GuardianService(GuardianInvites invites, GuardianLinks links, ConsentLog log, MinorAccess access,
			MinorsPolicy minors, UserRepository users, Emails emails, Notifications notifications,
			ProfileService profiles, DataExport export, AccountEraser eraser, PasswordEncoder passwords, JdbcClient jdbc,
			Clock clock) {
		this.invites = invites;
		this.links = links;
		this.log = log;
		this.access = access;
		this.minors = minors;
		this.users = users;
		this.emails = emails;
		this.notifications = notifications;
		this.profiles = profiles;
		this.export = export;
		this.eraser = eraser;
		this.passwords = passwords;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional
	public void invite(UUID minorId, String childName, String guardianName, String guardianEmail) {
		String token = invites.create(minorId, guardianName, guardianEmail, clock.instant().plus(INVITE_VALIDITY));
		log.record(minorId, minorId, "requested", Map.of("guardianName", guardianName, "guardianEmail",
				GuardianInvites.mask(guardianEmail)));
		emails.guardianConsent(guardianEmail, guardianName, childName, token);
	}

	@Transactional
	void reinvite(UUID minorId, String guardianName, String guardianEmail) {
		User minor = users.findById(minorId).orElseThrow(() -> new NotFoundException("Conta não encontrada"));
		if (!access.isMinor(minorId)) {
			throw new ForbiddenException("Só contas de menores de 18 anos têm responsável");
		}
		if (links.forMinor(minorId).isPresent()) {
			throw new ForbiddenException("Sua conta já está ligada a um responsável");
		}
		if (guardianName == null || guardianName.isBlank() || guardianName.strip().length() > 120) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "guardianName", "Informe o nome do seu responsável");
		}
		if (guardianEmail == null || !guardianEmail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || guardianEmail.length() > 255) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "guardianEmail", "Informe um e-mail válido");
		}
		if (guardianEmail.equalsIgnoreCase(minor.getEmail())) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "guardianEmail",
					"O e-mail do responsável precisa ser diferente do seu");
		}
		if (invites.sentToday(minorId) >= INVITES_PER_DAY) {
			throw new TooManyRequestsException("Você já enviou " + INVITES_PER_DAY + " convites hoje. Tente amanhã",
					Duration.ofHours(24));
		}
		invite(minorId, minor.getDisplayName(), guardianName.strip(), guardianEmail.strip().toLowerCase(java.util.Locale.ROOT));
	}

	@Transactional(readOnly = true)
	InviteView inviteView(String token) {
		GuardianInvites.Invite invite = invites.find(token, clock.instant())
			.orElseThrow(() -> new InvalidFieldException(HttpStatus.BAD_REQUEST, "token", EXPIRED));
		return new InviteView(invite.childName(), invite.childUsername(), invite.guardianName());
	}

	@Transactional
	void accept(String token, UUID guardianId) {
		Instant now = clock.instant();
		GuardianInvites.Invite invite = invites.find(token, now)
			.orElseThrow(() -> new InvalidFieldException(HttpStatus.BAD_REQUEST, "token", EXPIRED));
		User guardian = users.findById(guardianId).orElseThrow(() -> new NotFoundException("Conta não encontrada"));
		if (guardian.getId().equals(invite.minorId())) {
			throw new ForbiddenException("Você não pode ser responsável pela própria conta");
		}
		if (guardian.getBirthDate() == null || minors.isMinor(guardian.getBirthDate())) {
			throw new ForbiddenException("O responsável precisa ter 18 anos ou mais");
		}
		if (!guardian.isVerifiedAdult()) {
			throw new ForbiddenException("Antes de autorizar, verifique a sua idade");
		}
		if (!access.isMinor(invite.minorId())) {
			throw new ForbiddenException("Esta conta não é mais de um menor de idade");
		}
		if (links.countFor(guardianId) >= MAX_MINORS) {
			throw new ForbiddenException("Uma pessoa pode ser responsável por até " + MAX_MINORS + " contas");
		}
		if (!invites.accept(token, guardianId, now) || !links.link(invite.minorId(), guardianId)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "token", EXPIRED);
		}
		log.record(invite.minorId(), guardianId, "linked", Map.of("guardian", guardian.getUsername()));
		notifications.guardian(invite.minorId(), guardianId, invite.minorId(), "linked");
	}

	@Transactional
	void refuse(String token, UUID actorId) {
		Instant now = clock.instant();
		GuardianInvites.Invite invite = invites.find(token, now)
			.orElseThrow(() -> new InvalidFieldException(HttpStatus.BAD_REQUEST, "token", EXPIRED));
		if (!invites.refuse(token, now)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "token", EXPIRED);
		}
		log.record(invite.minorId(), actorId, "refused", Map.of());
	}

	@Transactional(readOnly = true)
	MinorView forMinor(UUID minorId) {
		boolean minor = access.isMinor(minorId);
		Optional<GuardianLinks.Link> link = links.forMinor(minorId);
		GuardianView guardian = link.flatMap(found -> users.findById(found.guardianId()))
			.map(found -> new GuardianView(found.getUsername(), found.getDisplayName(), MediaUrls.of(found.getAvatarId())))
			.orElse(null);
		return new MinorView(minor, guardian, link.map(GuardianLinks.Link::linkedAt).orElse(null),
				link.map(GuardianLinks.Link::controls).orElse(null),
				link.isEmpty() && minor ? invites.pending(minorId).orElse(null) : null, access.usage(minorId));
	}

	@Transactional(readOnly = true)
	List<MinorSummary> panel(UUID guardianId) {
		return links.forGuardian(guardianId).stream().map(link -> summary(link)).toList();
	}

	@Transactional(readOnly = true)
	MinorDetail detail(UUID guardianId, String username) {
		GuardianLinks.Link link = linkOf(guardianId, username);
		List<Activity> activity = jdbc.sql("""
				SELECT kind, id, quest_id, title, created_at FROM (
				    SELECT 'quest' AS kind, q.id, q.id AS quest_id, q.title, q.created_at FROM quests q
				    WHERE q.author_id = :minor AND q.deleted_at IS NULL
				    UNION ALL
				    SELECT 'answer', c.id, c.quest_id, q.title, c.created_at FROM contributions c JOIN quests q ON q.id = c.quest_id
				    WHERE c.author_id = :minor AND c.deleted_at IS NULL
				    UNION ALL
				    SELECT 'lab', l.id, l.quest_id, coalesce(l.title, q.title), p.joined_at FROM lab_participants p
				    JOIN labs l ON l.id = p.lab_id JOIN quests q ON q.id = l.quest_id WHERE p.user_id = :minor
				) items ORDER BY created_at DESC LIMIT 30
				""")
			.param("minor", link.minorId())
			.query((row, number) -> new Activity(row.getString(1), row.getObject(2, UUID.class),
					row.getObject(3, UUID.class), row.getString(4),
					row.getObject(5, java.time.OffsetDateTime.class).toInstant()))
			.list();
		List<Person> requests = people("""
				SELECT u.username, u.display_name, u.avatar_id FROM follow_requests r JOIN users u ON u.id = r.requester_id
				WHERE r.target_id = :minor AND u.deleted_at IS NULL ORDER BY r.created_at
				""", link.minorId());
		List<Person> followers = people("""
				SELECT u.username, u.display_name, u.avatar_id FROM follows f JOIN users u ON u.id = f.follower_id
				WHERE f.followed_id = :minor AND u.deleted_at IS NULL ORDER BY f.created_at DESC
				""", link.minorId());
		List<UsageDay> week = jdbc.sql("""
				SELECT d::date, coalesce(u.seconds, 0) / 60
				FROM generate_series((now() AT TIME ZONE 'America/Sao_Paulo')::date - 6,
				                     (now() AT TIME ZONE 'America/Sao_Paulo')::date, interval '1 day') d
				LEFT JOIN usage_days u ON u.user_id = :minor AND u.day = d::date
				ORDER BY d
				""")
			.param("minor", link.minorId())
			.query((row, number) -> new UsageDay(row.getObject(1, java.time.LocalDate.class), row.getInt(2)))
			.list();
		return new MinorDetail(summary(link), activity, requests, followers, week, log.history(link.minorId()));
	}

	@Transactional
	MinorSummary controls(UUID guardianId, String username, GuardianLinks.Controls controls) {
		GuardianLinks.Link link = linkOf(guardianId, username);
		if (controls.dailyMinutes() != null && (controls.dailyMinutes() < 15 || controls.dailyMinutes() > 480)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "dailyMinutes", "Escolha de 15 minutos a 8 horas");
		}
		if ((controls.restFrom() == null) != (controls.restUntil() == null)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "restUntil", "Escolha o começo e o fim do descanso");
		}
		if (controls.restFrom() != null && (controls.restFrom() < 0 || controls.restFrom() > 23 || controls.restUntil() < 0
				|| controls.restUntil() > 23)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "restFrom", "Escolha horas de 0 a 23");
		}
		links.controls(link.minorId(), guardianId, controls);
		log.record(link.minorId(), guardianId, "controls", Map.of("dailyMinutes", String.valueOf(controls.dailyMinutes()),
				"rest", controls.restFrom() == null ? "desligado" : controls.restFrom() + "-" + controls.restUntil(),
				"approveFollowers", controls.approveFollowers()));
		return summary(linkOf(guardianId, username));
	}

	@Transactional
	MinorSummary suspend(UUID guardianId, String username, boolean suspended) {
		GuardianLinks.Link link = linkOf(guardianId, username);
		if (links.suspend(link.minorId(), guardianId, suspended)) {
			log.record(link.minorId(), guardianId, suspended ? "suspended" : "resumed", Map.of());
		}
		return summary(linkOf(guardianId, username));
	}

	@Transactional
	void answerRequest(UUID guardianId, String username, String requester, boolean accept) {
		GuardianLinks.Link link = linkOf(guardianId, username);
		profiles.decideRequest(link.minorId(), requester, accept);
	}

	@Transactional
	void removeFollower(UUID guardianId, String username, String follower) {
		profiles.removeFollower(linkOf(guardianId, username).minorId(), follower);
	}

	@Transactional(readOnly = true)
	Map<String, Object> export(UUID guardianId, String username) {
		return export.of(linkOf(guardianId, username).minorId());
	}

	@Transactional
	void erase(UUID guardianId, String username) {
		GuardianLinks.Link link = linkOf(guardianId, username);
		log.record(link.minorId(), guardianId, "erased", Map.of());
		eraser.erase(link.minorId(), passwords.encode(UUID.randomUUID().toString() + UUID.randomUUID()), clock.instant());
	}

	@Scheduled(cron = "0 15 3 * * *", zone = "America/Sao_Paulo")
	@Transactional
	public void releaseAdults() {
		for (UUID minorId : links.reachedAdulthood()) {
			UUID guardianId = links.forMinor(minorId).map(GuardianLinks.Link::guardianId).orElse(null);
			links.remove(minorId);
			log.record(minorId, null, "adult", Map.of());
			notifications.guardian(minorId, null, minorId, "adult");
			if (guardianId != null) {
				notifications.guardian(guardianId, minorId, minorId, "adult_guardian");
			}
		}
		jdbc.sql("DELETE FROM usage_days WHERE day < current_date - 90").update();
	}

	private MinorSummary summary(GuardianLinks.Link link) {
		User minor = users.findById(link.minorId()).orElseThrow(() -> new NotFoundException("Conta não encontrada"));
		Map<String, Object> counts = jdbc.sql("""
				SELECT
				  (SELECT count(*) FROM quests WHERE author_id = :minor AND deleted_at IS NULL AND created_at > now() - interval '7 days') AS quests,
				  (SELECT count(*) FROM contributions WHERE author_id = :minor AND deleted_at IS NULL AND created_at > now() - interval '7 days') AS answers,
				  (SELECT count(*) FROM follows WHERE followed_id = :minor) AS followers,
				  (SELECT count(*) FROM follow_requests WHERE target_id = :minor) AS requests,
				  (SELECT count(DISTINCT r.id) FROM reports r
				     LEFT JOIN quests q ON r.target_type = 'quest' AND q.id = r.target_id
				     LEFT JOIN contributions c ON r.target_type = 'contribution' AND c.id = r.target_id
				   WHERE r.created_at > now() - interval '30 days'
				     AND (q.author_id = :minor OR c.author_id = :minor OR (r.target_type = 'user' AND r.target_id = :minor))) AS reports
				""")
			.param("minor", link.minorId())
			.query()
			.singleRow();
		MinorAccess.Usage usage = access.usage(link.minorId());
		return new MinorSummary(minor.getUsername(), minor.getDisplayName(), MediaUrls.of(minor.getAvatarId()),
				minors.ageOf(minor.getBirthDate()), link.linkedAt(), link.controls(), link.suspendedAt() != null,
				usage.usedMinutes(), ((Number) counts.get("quests")).intValue(), ((Number) counts.get("answers")).intValue(),
				((Number) counts.get("followers")).intValue(), ((Number) counts.get("requests")).intValue(),
				((Number) counts.get("reports")).intValue());
	}

	private GuardianLinks.Link linkOf(UUID guardianId, String username) {
		User minor = users.findByUsername(username == null ? "" : username)
			.orElseThrow(() -> new NotFoundException(NOT_YOURS));
		return links.forMinor(minor.getId())
			.filter(link -> link.guardianId().equals(guardianId))
			.orElseThrow(() -> new NotFoundException(NOT_YOURS));
	}

	private List<Person> people(String sql, UUID minorId) {
		return jdbc.sql(sql + " LIMIT 200")
			.param("minor", minorId)
			.query((row, number) -> new Person(row.getString(1), row.getString(2),
					MediaUrls.of(row.getObject(3, UUID.class))))
			.list();
	}

	record InviteView(String childName, String childUsername, String guardianName) {
	}

	record GuardianView(String username, String displayName, String avatar) {
	}

	record MinorView(boolean minor, GuardianView guardian, Instant linkedAt, GuardianLinks.Controls controls,
			GuardianInvites.Pending invite, MinorAccess.Usage usage) {
	}

	record MinorSummary(String username, String displayName, String avatar, int age, Instant linkedAt,
			GuardianLinks.Controls controls, boolean suspended, int usedMinutesToday, int questsThisWeek,
			int answersThisWeek, int followers, int pendingRequests, int reportsThisMonth) {
	}

	record MinorDetail(MinorSummary minor, List<Activity> activity, List<Person> requests, List<Person> followers,
			List<UsageDay> week, List<Map<String, Object>> history) {
	}

	record Activity(String kind, UUID id, UUID questId, String title, Instant at) {
	}

	record Person(String username, String displayName, String avatar) {
	}

	record UsageDay(java.time.LocalDate day, int minutes) {
	}

}
