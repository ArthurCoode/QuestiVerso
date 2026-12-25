package com.questiverso.lab;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.block.Blocks;
import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.moderation.ModerationLog;
import com.questiverso.notification.Notifications;
import com.questiverso.settings.Setting;
import com.questiverso.settings.SettingChanged;
import com.questiverso.settings.SiteSettings;
import com.questiverso.user.Audience;
import com.questiverso.user.AuthorResponse;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Service
class LabService {

	static final Duration IDLE_LIMIT = Duration.ofMinutes(60);

	static final int MAX_SEED_BYTES = 2 * 1024 * 1024;

	static final int EVENTS_PAGE = 1000;

	static final Duration MIN_NOTICE = Duration.ofMinutes(5);

	static final Duration MAX_NOTICE = Duration.ofDays(30);

	static final Duration NO_SHOW = Duration.ofHours(2);

	static final int MAX_SCHEDULED = 5;

	static final int REPLAY_MIN_EVENTS = 5;

	static final int REPLAY_DAYS = 14;

	private static final int LIST_LIMIT = 20;

	private static final int REPLAY_LIMIT = 6;

	private final LabRepository labs;

	private final LabRooms rooms;

	private final Blocks blocks;

	private final UserRepository users;

	private final ModerationLog log;

	private final Notifications notifications;

	private final Clock clock;

	private final SiteSettings settings;

	private final JsonMapper json;

	LabService(LabRepository labs, LabRooms rooms, Blocks blocks, UserRepository users, ModerationLog log,
			Notifications notifications, Clock clock, SiteSettings settings, JsonMapper json) {
		this.settings = settings;
		this.json = json;
		this.notifications = notifications;
		this.labs = labs;
		this.rooms = rooms;
		this.blocks = blocks;
		this.users = users;
		this.log = log;
		this.clock = clock;
	}

	@Transactional
	LabResponse create(UUID hostId, CreateLabRequest request) {
		requireLabsOn();
		if (!labs.isQuestVisible(request.questId())) {
			throw new NotFoundException("Quest não encontrada");
		}
		if (request.scheduledFor() != null) {
			return schedule(hostId, request);
		}
		if (labs.findLiveLabOf(hostId).isPresent()) {
			throw alreadyLive();
		}
		byte[] seed = null;
		if (request.from() != null) {
			LabResponse source = labs.find(request.from().lab())
				.orElseThrow(() -> new InvalidFieldException(HttpStatus.BAD_REQUEST, "from", "Laboratório de origem não encontrado"));
			if (!source.quest().id().equals(request.questId())) {
				throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "from", "O laboratório de origem é de outra quest");
			}
			if (!labs.isChat(source.id())) {
				throw new InvalidFieldException(HttpStatus.CONFLICT, "from", "Este laboratório é do formato antigo e não pode ser continuado");
			}
			if (request.from().seq() > labs.totals(source.id()).lastSeq()) {
				throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "from", "Esse ponto não existe no replay");
			}
			seed = seedAt(source.id(), request.from().seq());
		}
		UUID id;
		try {
			id = labs.create(request.questId(), hostId, request.type(), request.cleanTitle(),
					request.from() == null ? null : request.from().lab(),
					request.from() == null ? null : request.from().seq());
		}
		catch (DuplicateKeyException ex) {
			throw alreadyLive();
		}
		if (seed != null) {
			labs.append(id, 1, hostId, seed);
		}
		notifications.labStarted(hostId, id);
		return labs.find(id).orElseThrow();
	}

	private LabResponse schedule(UUID hostId, CreateLabRequest request) {
		if (request.from() != null) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "scheduledFor", "Continuar um replay só funciona ao vivo");
		}
		Instant now = clock.instant();
		Instant at = request.scheduledFor();
		if (at.isBefore(now.plus(MIN_NOTICE))) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "scheduledFor", "Escolha um horário daqui a pelo menos 5 minutos");
		}
		if (at.isAfter(now.plus(MAX_NOTICE))) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "scheduledFor", "Agende para os próximos 30 dias");
		}
		if (labs.countScheduledBy(hostId) >= MAX_SCHEDULED) {
			throw new InvalidFieldException(HttpStatus.CONFLICT, "scheduledFor",
					"Você já tem 5 laboratórios agendados. Abra ou cancele um antes de marcar outro");
		}
		UUID id = labs.createScheduled(request.questId(), hostId, request.type(), request.cleanTitle(), at);
		notifications.labScheduled(hostId, id);
		return labs.find(id).orElseThrow();
	}

	@Transactional
	LabResponse start(UUID userId, UUID labId) {
		requireLabsOn();
		LabResponse lab = labs.find(labId).orElseThrow(LabService::notFound);
		if (!lab.host().id().equals(userId)) {
			throw new ForbiddenException("Só quem agendou o laboratório pode abri-lo");
		}
		if (lab.status() != LabStatus.SCHEDULED) {
			throw new InvalidFieldException(HttpStatus.CONFLICT, "lab", "Este laboratório não está agendado");
		}
		if (labs.findLiveLabOf(userId).isPresent()) {
			throw alreadyLive();
		}
		try {
			labs.start(labId);
		}
		catch (DuplicateKeyException ex) {
			throw alreadyLive();
		}
		notifications.labStarted(userId, labId);
		return labs.find(labId).orElseThrow();
	}

	@Transactional
	LabResponse cancel(UUID userId, UUID labId) {
		LabResponse lab = labs.find(labId).orElseThrow(LabService::notFound);
		boolean host = lab.host().id().equals(userId);
		if (!host && !isModerator(userId)) {
			throw new ForbiddenException("Só quem agendou o laboratório pode cancelá-lo");
		}
		if (!labs.cancel(labId)) {
			throw new InvalidFieldException(HttpStatus.CONFLICT, "lab", "Este laboratório não está agendado");
		}
		if (!host) {
			log.record(userId, "end_lab", "lab", labId, "Cancelou o agendamento");
		}
		return labs.find(labId).orElseThrow();
	}

	@Transactional
	LabResponse remind(UUID userId, UUID labId, boolean on) {
		LabResponse lab = findFor(labId, userId);
		if (lab.status() != LabStatus.SCHEDULED) {
			throw new InvalidFieldException(HttpStatus.CONFLICT, "lab", "Este laboratório não está agendado");
		}
		if (lab.host().id().equals(userId)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "lab", "Você será lembrado por ter agendado");
		}
		if (on) {
			labs.remind(labId, userId);
		}
		else {
			labs.forgetReminder(labId, userId);
		}
		return labs.find(labId).orElseThrow().withReminded(on);
	}

	@Transactional(readOnly = true)
	List<LabResponse> upcoming(UUID viewerId) {
		return labs.findUpcoming(viewerId, LIST_LIMIT);
	}

	@Transactional(readOnly = true)
	List<LabResponse> replays(UUID viewerId) {
		return labs.findReplays(viewerId, REPLAY_MIN_EVENTS, REPLAY_DAYS, REPLAY_LIMIT);
	}

	@Transactional
	void followSchedule() {
		Instant now = clock.instant();
		labs.remindHosts(now).forEach(due -> notifications.labTimeToStart(due.hostId(), due.labId()));
		labs.cancelScheduledBefore(now.minus(NO_SHOW));
	}

	@Transactional(readOnly = true)
	LabResponse get(UUID labId, UUID viewerId) {
		LabResponse lab = findFor(labId, viewerId);
		return lab.status() == LabStatus.SCHEDULED ? lab.withReminded(labs.isReminded(labId, viewerId)) : lab;
	}

	@Transactional(readOnly = true)
	List<LabResponse> live(UUID viewerId) {
		return labs.findLive(viewerId, LIST_LIMIT);
	}

	@Transactional(readOnly = true)
	List<LabResponse> ofQuest(UUID questId, UUID viewerId) {
		if (!labs.isQuestVisible(questId)) {
			throw new NotFoundException("Quest não encontrada");
		}
		return labs.findByQuest(questId, viewerId, LIST_LIMIT);
	}

	LabResponse end(UUID userId, UUID labId) {
		LabResponse lab = labs.find(labId).orElseThrow(LabService::notFound);
		boolean host = lab.host().id().equals(userId);
		if (!host && !isModerator(userId)) {
			throw new ForbiddenException("Só quem abriu o laboratório pode encerrá-lo");
		}
		if (labs.end(labId)) {
			rooms.close(labId);
			if (!host) {
				log.record(userId, "end_lab", "lab", labId, null);
			}
		}
		return labs.find(labId).orElseThrow();
	}

	void kick(UUID actorId, UUID labId, UUID userId) {
		LabResponse lab = findFor(labId, actorId);
		requireHostOrModerator(lab, actorId);
		if (userId.equals(lab.host().id())) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "userId", "Não é possível remover quem abriu o laboratório");
		}
		if (userId.equals(actorId)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "userId", "Você não pode remover a si mesmo");
		}
		AuthorResponse person = labs.findPerson(userId)
			.orElseThrow(() -> new InvalidFieldException(HttpStatus.BAD_REQUEST, "userId", "Pessoa não encontrada"));
		labs.remove(labId, userId);
		log.record(actorId, "kick_from_lab", "lab", labId, "Removeu @" + person.username());
		rooms.kick(labId, userId);
	}

	void revert(UUID actorId, UUID labId, RevertLabRequest request) {
		LabResponse lab = findFor(labId, actorId);
		requireHostOrModerator(lab, actorId);
		if (lab.status() != LabStatus.LIVE) {
			throw new InvalidFieldException(HttpStatus.CONFLICT, "lab", "O laboratório já terminou");
		}
		if (request.seq() > labs.totals(labId).lastSeq()) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "seq", "Esse ponto não existe no replay");
		}
		Map<String, Object> event = new LinkedHashMap<>();
		event.put("t", "revert");
		event.put("to", request.seq());
		event.put("by", actorId.toString());
		if (!rooms.inject(labId, actorId, event)) {
			throw new InvalidFieldException(HttpStatus.CONFLICT, "lab",
					"A conversa chegou ao limite de mensagens. Encerre e continue num laboratório novo");
		}
		log.record(actorId, "revert_lab", "lab", labId, "Voltou a conversa ao ponto " + request.seq());
	}

	@Transactional(readOnly = true)
	Events events(UUID labId, long after, UUID viewerId) {
		if (labs.findStatus(labId).isEmpty() || blocks.between(viewerId, labs.findHost(labId).orElse(null))
				|| !labs.visibleTo(labId, viewerId)) {
			throw notFound();
		}
		List<LabEvent> page = labs.findEvents(labId, Math.max(0, after), EVENTS_PAGE);
		return new Events(LabEvent.encode(page), page.size() == EVENTS_PAGE);
	}

	void endIdleLabs() {
		labs.endIdleSince(clock.instant().minus(IDLE_LIMIT)).forEach(rooms::close);
	}

	private LabResponse findFor(UUID labId, UUID viewerId) {
		LabResponse lab = labs.find(labId).orElseThrow(LabService::notFound);
		if (blocks.between(viewerId, lab.host().id())) {
			throw notFound();
		}
		if (!labs.visibleTo(labId, viewerId) && (viewerId == null || !isModerator(viewerId))) {
			throw new ForbiddenException(Audience.PRIVATE);
		}
		return lab;
	}

	private void requireHostOrModerator(LabResponse lab, UUID userId) {
		if (!lab.host().id().equals(userId) && !isModerator(userId)) {
			throw new ForbiddenException("Só quem abriu o laboratório ou a moderação pode fazer isso");
		}
	}

	private boolean isModerator(UUID userId) {
		return users.findById(userId).map(User::isModerator).orElse(false);
	}

	@EventListener
	void onSettingChanged(SettingChanged change) {
		if (change.setting() == Setting.LABS && !change.enabled()) {
			labs.endAllLive().forEach(rooms::close);
		}
	}

	private void requireLabsOn() {
		if (!settings.on(Setting.LABS)) {
			throw new InvalidFieldException(HttpStatus.SERVICE_UNAVAILABLE, "lab", SiteSettings.LABS_OFF);
		}
	}

	private byte[] seedAt(UUID labId, long seq) {
		List<LabChat.Recorded> recorded = new ArrayList<>();
		long after = 0;
		while (after < seq) {
			List<LabEvent> page = labs.findEvents(labId, after, EVENTS_PAGE);
			for (LabEvent event : page) {
				if (event.seq() > seq) {
					break;
				}
				try {
					recorded.add(new LabChat.Recorded(event.seq(), event.at().toEpochMilli(), json.readTree(event.payload())));
				}
				catch (JacksonException ex) {
					continue;
				}
			}
			if (page.size() < EVENTS_PAGE) {
				break;
			}
			after = page.getLast().seq();
		}
		byte[] seed = json.writeValueAsBytes(LabChat.fold(recorded).seed());
		if (seed.length > MAX_SEED_BYTES) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "from", "Esta conversa é grande demais para continuar");
		}
		return seed;
	}

	private static InvalidFieldException alreadyLive() {
		return new InvalidFieldException(HttpStatus.CONFLICT, "lab",
				"Você já tem um laboratório ao vivo. Encerre-o antes de abrir outro");
	}

	private static NotFoundException notFound() {
		return new NotFoundException("Laboratório não encontrado");
	}

	record Events(byte[] body, boolean more) {
	}

}
