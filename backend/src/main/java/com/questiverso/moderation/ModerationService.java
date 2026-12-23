package com.questiverso.moderation;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.auth.AccountStatuses;
import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.config.TooManyRequestsException;
import com.questiverso.lab.LabModeration;
import com.questiverso.notification.Notifications;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
class ModerationService {

	static final int DAILY_REPORTS = 20;

	static final int AUTO_HIDE_REPORTERS = 3;

	private static final Set<Integer> SUSPENSION_DAYS = Set.of(1, 7, 30);

	private static final Instant FOREVER = LocalDate.of(9999, 12, 31).atStartOfDay().toInstant(ZoneOffset.UTC);

	private static final int QUEUE_REPORTS = 500;

	private static final int LATEST_PER_TARGET = 5;

	private static final int RECENT_ACTIONS = 100;

	private final ModerationRepository moderation;

	private final ModerationLog log;

	private final LabModeration labs;

	private final UserRepository users;

	private final Clock clock;

	private final Notifications notifications;

	private final AccountStatuses statuses;

	ModerationService(ModerationRepository moderation, ModerationLog log, LabModeration labs, UserRepository users,
			Clock clock, Notifications notifications, AccountStatuses statuses) {
		this.notifications = notifications;
		this.statuses = statuses;
		this.moderation = moderation;
		this.log = log;
		this.labs = labs;
		this.users = users;
		this.clock = clock;
	}

	void report(UUID reporterId, CreateReportRequest request) {
		UUID owner = moderation.findOwnerOfVisible(request.targetType(), request.targetId())
			.orElseThrow(() -> new NotFoundException("Não encontramos o que você quer denunciar"));
		if (owner.equals(reporterId)) {
			throw new ForbiddenException("Você não pode denunciar o que é seu");
		}
		if (moderation.countReportsSince(reporterId, clock.instant().minus(Duration.ofDays(1))) >= DAILY_REPORTS) {
			throw new TooManyRequestsException("Você chegou ao limite de denúncias de hoje", Duration.ofHours(1));
		}
		moderation.addReport(reporterId, request.targetType(), request.targetId(), request.reason(),
				request.cleanDetails());
		if (request.targetType().isContent()
				&& moderation.countOpenReporters(request.targetType(), request.targetId()) >= AUTO_HIDE_REPORTERS
				&& hide(request.targetType(), request.targetId())) {
			log.record(null, "auto_hide", request.targetType().value(), request.targetId(),
					"Escondido após " + AUTO_HIDE_REPORTERS + " denúncias");
			notifications.moderation(owner, request.targetType().value(), request.targetId(), "auto_hide");
		}
	}

	@Transactional(readOnly = true)
	List<ModerationQueueItem> queue(UUID moderatorId) {
		requireModerator(moderatorId);
		Map<String, List<ModerationRepository.OpenReport>> byTarget = new LinkedHashMap<>();
		for (ModerationRepository.OpenReport report : moderation.findOpenReports(QUEUE_REPORTS)) {
			byTarget.computeIfAbsent(report.target().value() + ":" + report.targetId(), key -> new ArrayList<>())
				.add(report);
		}
		List<ModerationQueueItem> items = new ArrayList<>();
		for (List<ModerationRepository.OpenReport> reports : byTarget.values()) {
			ModerationRepository.OpenReport first = reports.getFirst();
			Map<String, Long> reasons = new LinkedHashMap<>();
			reports.forEach(report -> reasons.merge(report.reason(), 1L, Long::sum));
			List<ModerationQueueItem.Report> latest = reports.reversed()
				.stream()
				.limit(LATEST_PER_TARGET)
				.map(report -> new ModerationQueueItem.Report(report.reason(), report.details(), report.reporter(),
						report.at()))
				.toList();
			moderation.preview(first.target(), first.targetId())
				.ifPresent(preview -> items.add(new ModerationQueueItem(first.target(), first.targetId(),
						reports.stream().anyMatch(ModerationRepository.OpenReport::priority), preview,
						reports.size(), reasons, latest, first.at(), reports.getLast().at())));
		}
		return items;
	}

	@Transactional(readOnly = true)
	List<ModerationActionResponse> history(UUID moderatorId) {
		requireModerator(moderatorId);
		return moderation.findRecentActions(RECENT_ACTIONS);
	}

	@Transactional
	void act(UUID moderatorId, ModerationActionRequest request) {
		User moderator = requireModerator(moderatorId);
		ReportTarget target = request.targetType();
		UUID id = request.targetId();
		UUID owner = moderation.findOwner(target, id).orElseThrow(() -> new NotFoundException("Alvo não encontrado"));
		String note = request.cleanNote();
		switch (request.action()) {
			case HIDE_CONTENT -> {
				requireContent(target);
				hide(target, id);
				moderation.closeReports(target, id, "resolved", moderatorId);
				notifications.moderation(owner, target.value(), id, "hide_content");
			}
			case RESTORE_CONTENT -> {
				requireContent(target);
				if (target == ReportTarget.LAB) {
					labs.restore(id);
				}
				else {
					moderation.restore(target, id);
				}
				moderation.closeReports(target, id, "dismissed", moderatorId);
			}
			case SUSPEND_USER -> {
				User person = requirePerson(target, id, moderator);
				Instant until = suspensionEnd(request.days());
				person.suspendUntil(until);
				statuses.forget(person.getId());
				labs.disconnect(person.getId());
				moderation.closeReports(target, id, "resolved", moderatorId);
				notifications.moderation(person.getId(), target.value(), id, "suspend_user");
				note = join(request.days() == null ? "Para sempre" : request.days() + (request.days() == 1 ? " dia" : " dias"), note);
			}
			case UNSUSPEND_USER -> {
				User person = requirePerson(target, id, moderator);
				person.suspendUntil(null);
				statuses.forget(person.getId());
			}
			case WARN_USER -> {
				User person = requirePerson(target, id, moderator);
				moderation.closeReports(target, id, "resolved", moderatorId);
				notifications.moderation(person.getId(), target.value(), id, "warn_user");
			}
			case END_LAB -> {
				if (target != ReportTarget.LAB) {
					throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "action", "Só um laboratório pode ser encerrado");
				}
				labs.end(id);
			}
			case DISMISS_REPORT -> moderation.closeReports(target, id, "dismissed", moderatorId);
			case REMOVE_IMAGE -> {
				if (target != ReportTarget.QUEST && target != ReportTarget.USER) {
					throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "action", "Só quests e perfis têm imagem");
				}
				if (target == ReportTarget.USER) {
					requirePerson(target, id, moderator);
				}
				if (!moderation.removeImage(target, id)) {
					throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "action", "Não há imagem para remover");
				}
				moderation.closeReports(target, id, "resolved", moderatorId);
				notifications.moderation(owner, target.value(), id, "remove_image");
			}
			case REMOVE_VIDEO -> {
				if (target != ReportTarget.QUEST || !moderation.removeVideo(id)) {
					throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "action", "Não há vídeo para remover");
				}
				moderation.closeReports(target, id, "resolved", moderatorId);
				notifications.moderation(owner, target.value(), id, "remove_video");
			}
		}
		log.record(moderatorId, request.action().value(), target.value(), id, note);
	}

	private boolean hide(ReportTarget target, UUID id) {
		return target == ReportTarget.LAB ? labs.hide(id) : moderation.hide(target, id);
	}

	private User requireModerator(UUID userId) {
		return users.findById(userId)
			.filter(User::isModerator)
			.orElseThrow(() -> new ForbiddenException("Só a moderação pode fazer isso"));
	}

	private User requirePerson(ReportTarget target, UUID id, User moderator) {
		if (target != ReportTarget.USER) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "action", "Essa ação vale só para pessoas");
		}
		User person = users.findById(id).orElseThrow(() -> new NotFoundException("Pessoa não encontrada"));
		if (person.getId().equals(moderator.getId())) {
			throw new ForbiddenException("Você não pode moderar a si mesmo");
		}
		if (person.isAdmin() || (person.isModerator() && !moderator.isAdmin())) {
			throw new ForbiddenException("Só a administração pode moderar outra pessoa da moderação");
		}
		return person;
	}

	private static void requireContent(ReportTarget target) {
		if (!target.isContent()) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "action", "Pessoas são suspensas, não escondidas");
		}
	}

	private Instant suspensionEnd(Integer days) {
		if (days == null) {
			return FOREVER;
		}
		if (!SUSPENSION_DAYS.contains(days)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "days", "Suspenda por 1, 7 ou 30 dias, ou para sempre");
		}
		return clock.instant().plus(Duration.ofDays(days));
	}

	private static String join(String first, String second) {
		return second == null ? first : first + " · " + second;
	}

}
