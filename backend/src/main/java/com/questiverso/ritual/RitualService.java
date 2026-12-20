package com.questiverso.ritual;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.moderation.ModerationLog;
import com.questiverso.notification.Notifications;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
public class RitualService {

	static final ZoneId BRAZIL = ZoneId.of("America/Sao_Paulo");

	static final int CANDIDATES = 5;

	static final int PLAN_DAYS = 7;

	static final int MAX_AHEAD_DAYS = 30;

	static final int ARCHIVE_PAGE = 20;

	private final RitualRepository rituals;

	private final UserRepository users;

	private final ModerationLog log;

	private final Notifications notifications;

	private final Clock clock;

	private final boolean draw;

	RitualService(RitualRepository rituals, UserRepository users, ModerationLog log, Notifications notifications,
			Clock clock, @Value("${questiverso.rituals.draw:true}") boolean draw) {
		this.draw = draw;
		this.rituals = rituals;
		this.users = users;
		this.log = log;
		this.notifications = notifications;
		this.clock = clock;
	}

	@Transactional
	public TodayResponse today() {
		return new TodayResponse(dailyFor(today(clock)), weeklyFor(lastWeek(clock)));
	}

	@Transactional(readOnly = true)
	List<DailyQuestion> dailyArchive(LocalDate before) {
		LocalDate limit = before == null || before.isAfter(today(clock)) ? today(clock) : before;
		return rituals.dailyArchive(limit, ARCHIVE_PAGE);
	}

	@Transactional
	List<WeeklyAnswer> weeklyArchive(LocalDate before) {
		weeklyFor(lastWeek(clock));
		LocalDate limit = before == null || before.isAfter(lastWeek(clock)) ? lastWeek(clock).plusDays(1) : before;
		return rituals.weeklyArchive(limit, ARCHIVE_PAGE);
	}

	@Transactional
	List<PlannedDay> plan(UUID moderatorId) {
		requireModerator(moderatorId);
		LocalDate today = today(clock);
		dailyFor(today);
		Map<LocalDate, DailyQuestion> known = rituals.planned(today, today.plusDays(PLAN_DAYS - 1))
			.stream()
			.collect(Collectors.toMap(DailyQuestion::day, Function.identity()));
		List<PlannedDay> days = new ArrayList<>();
		for (int offset = 0; offset < PLAN_DAYS; offset++) {
			LocalDate day = today.plusDays(offset);
			DailyQuestion found = known.get(day);
			days.add(new PlannedDay(day, found == null ? null : found.quest(), found != null && found.chosen()));
		}
		return days;
	}

	@Transactional
	PlannedDay choose(UUID moderatorId, LocalDate day, UUID questId) {
		requireModerator(moderatorId);
		requirePlannable(day);
		if (!rituals.isQuestVisible(questId)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "questId", "Quest não encontrada");
		}
		rituals.choose(day, questId, moderatorId);
		log.record(moderatorId, "pick_daily", "quest", questId, "Pergunta do dia " + day);
		DailyQuestion chosen = rituals.daily(day).orElseThrow();
		return new PlannedDay(day, chosen.quest(), true);
	}

	@Transactional
	void forget(UUID moderatorId, LocalDate day) {
		requireModerator(moderatorId);
		requirePlannable(day);
		if (!rituals.forget(day)) {
			throw new NotFoundException("Nada escolhido para esse dia");
		}
	}

	@Scheduled(cron = "${questiverso.rituals.weekly-cron:0 10 0 * * MON}", zone = "America/Sao_Paulo")
	@Transactional
	public void closeWeek() {
		weeklyFor(lastWeek(clock));
	}

	private DailyQuestion dailyFor(LocalDate day) {
		var found = rituals.daily(day);
		if (found.isPresent()) {
			return found.get();
		}
		if (!draw) {
			return null;
		}
		return rituals.drawQuest(day, CANDIDATES).map(questId -> {
			rituals.saveDraw(day, questId);
			return rituals.daily(day).orElse(null);
		}).orElse(null);
	}

	private WeeklyAnswer weeklyFor(LocalDate week) {
		if (!rituals.hasWeekly(week)) {
			OffsetDateTime from = week.atStartOfDay(BRAZIL).toOffsetDateTime();
			OffsetDateTime to = week.plusWeeks(1).atStartOfDay(BRAZIL).toOffsetDateTime();
			rituals.mostThought(from, to).ifPresent(winner -> {
				if (rituals.saveWeekly(week, winner)) {
					notifications.weeklyAnswer(winner.authorId(), winner.contributionId());
				}
			});
		}
		return rituals.weekly(week).orElse(null);
	}

	private void requirePlannable(LocalDate day) {
		LocalDate today = today(clock);
		if (day.isBefore(today) || day.isAfter(today.plusDays(MAX_AHEAD_DAYS))) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "day", "Escolha um dia entre hoje e os próximos 30 dias");
		}
	}

	private void requireModerator(UUID userId) {
		if (!users.findById(userId).map(User::isModerator).orElse(false)) {
			throw new ForbiddenException("Só a moderação pode escolher a Pergunta do dia");
		}
	}

	static LocalDate today(Clock clock) {
		return LocalDate.now(clock.withZone(BRAZIL));
	}

	static LocalDate lastWeek(Clock clock) {
		return today(clock).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);
	}

}
