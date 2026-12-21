package com.questiverso.guardian;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class MinorAccess {

	public static final String WAITING = "Falta a autorização do seu responsável para publicar. Enviamos um e-mail para ele";

	public static final String SUSPENDED = "Seu responsável pausou esta conta";

	public static final String LIMIT = "Seu tempo de hoje acabou. Volte amanhã";

	public static final String REST = "Agora é hora de descansar. Volte mais tarde";

	static final ZoneId BRAZIL = ZoneId.of("America/Sao_Paulo");

	static final int BEAT_SECONDS = 60;

	private final JdbcClient jdbc;

	private final GuardianLinks links;

	private final Clock clock;

	MinorAccess(JdbcClient jdbc, GuardianLinks links, Clock clock) {
		this.jdbc = jdbc;
		this.links = links;
		this.clock = clock;
	}

	public boolean isMinor(UUID userId) {
		return jdbc.sql("SELECT coalesce((SELECT qv_is_minor(birth_date) FROM users WHERE id = :user), false)")
			.param("user", userId)
			.query(Boolean.class)
			.single();
	}

	public boolean guardianApprovesFollowers(UUID userId) {
		return links.forMinor(userId).map(GuardianLinks.Link::approveFollowers).orElse(false);
	}

	public Optional<UUID> guardianOf(UUID userId) {
		return links.forMinor(userId).map(GuardianLinks.Link::guardianId);
	}

	public Optional<String> blockReason(UUID userId) {
		return Optional.ofNullable(usage(userId).reason());
	}

	public Usage usage(UUID userId) {
		if (!isMinor(userId)) {
			return Usage.FREE;
		}
		Optional<GuardianLinks.Link> found = links.forMinor(userId);
		if (found.isEmpty()) {
			return new Usage(true, 0, null, null, null, WAITING);
		}
		GuardianLinks.Link link = found.get();
		int used = minutesToday(userId);
		String reason = null;
		if (link.suspendedAt() != null) {
			reason = SUSPENDED;
		}
		else if (resting(link.restFrom(), link.restUntil(), ZonedDateTime.now(clock.withZone(BRAZIL)).getHour())) {
			reason = REST;
		}
		else if (link.dailyMinutes() != null && used >= link.dailyMinutes()) {
			reason = LIMIT;
		}
		return new Usage(true, used, link.dailyMinutes(), link.restFrom(), link.restUntil(), reason);
	}

	public Usage beat(UUID userId) {
		if (isMinor(userId) && links.forMinor(userId).isPresent()) {
			jdbc.sql("""
					INSERT INTO usage_days (user_id, day, seconds, beat_at) VALUES (:user, :day, :seconds, now())
					ON CONFLICT (user_id, day) DO UPDATE SET
					    seconds = usage_days.seconds + CASE WHEN usage_days.beat_at IS NULL
					              OR usage_days.beat_at < now() - interval '50 seconds' THEN :seconds ELSE 0 END,
					    beat_at = CASE WHEN usage_days.beat_at IS NULL OR usage_days.beat_at < now() - interval '50 seconds'
					              THEN now() ELSE usage_days.beat_at END
					""")
				.param("user", userId)
				.param("day", today())
				.param("seconds", BEAT_SECONDS)
				.update();
		}
		return usage(userId);
	}

	int minutesToday(UUID userId) {
		return jdbc.sql("SELECT coalesce((SELECT seconds FROM usage_days WHERE user_id = :user AND day = :day), 0)")
			.param("user", userId)
			.param("day", today())
			.query(Integer.class)
			.single() / 60;
	}

	static boolean resting(Integer from, Integer until, int hour) {
		if (from == null || until == null || from.equals(until)) {
			return false;
		}
		return from < until ? hour >= from && hour < until : hour >= from || hour < until;
	}

	private LocalDate today() {
		return LocalDate.now(clock.withZone(BRAZIL));
	}

	public record Usage(boolean tracked, int usedMinutes, Integer dailyMinutes, Integer restFrom, Integer restUntil,
			String reason) {

		static final Usage FREE = new Usage(false, 0, null, null, null, null);

		public boolean blocked() {
			return reason != null;
		}

		public boolean isTimeUp() {
			return REST.equals(reason) || LIMIT.equals(reason);
		}

	}

}
