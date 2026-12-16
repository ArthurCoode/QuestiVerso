package com.questiverso.lab;

import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.block.Blocks;
import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.moderation.ModerationLog;
import com.questiverso.user.AuthorResponse;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;

@Service
class LabService {

	static final Duration IDLE_LIMIT = Duration.ofMinutes(60);

	static final int MAX_SEED_BYTES = 2 * 1024 * 1024;

	static final int EVENTS_PAGE = 1000;

	private static final int LIST_LIMIT = 20;

	private final LabRepository labs;

	private final LabRooms rooms;

	private final Blocks blocks;

	private final UserRepository users;

	private final ModerationLog log;

	private final Clock clock;

	LabService(LabRepository labs, LabRooms rooms, Blocks blocks, UserRepository users, ModerationLog log,
			Clock clock) {
		this.labs = labs;
		this.rooms = rooms;
		this.blocks = blocks;
		this.users = users;
		this.log = log;
		this.clock = clock;
	}

	@Transactional
	LabResponse create(UUID hostId, CreateLabRequest request) {
		if (!labs.isQuestVisible(request.questId())) {
			throw new NotFoundException("Quest não encontrada");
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
			if (request.from().seq() > labs.totals(source.id()).lastSeq()) {
				throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "from", "Esse ponto não existe no replay");
			}
			seed = decode("seed", request.seed());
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
		return labs.find(id).orElseThrow();
	}

	@Transactional(readOnly = true)
	LabResponse get(UUID labId, UUID viewerId) {
		return findFor(labId, viewerId);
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
		if (!rooms.inject(labId, actorId, decode("update", request.update()))) {
			throw new InvalidFieldException(HttpStatus.CONFLICT, "lab",
					"O quadro chegou ao limite de mudanças. Encerre e continue num laboratório novo");
		}
		log.record(actorId, "revert_lab", "lab", labId, "Voltou o quadro ao ponto " + request.seq());
	}

	@Transactional(readOnly = true)
	Events events(UUID labId, long after, UUID viewerId) {
		if (labs.findStatus(labId).isEmpty() || blocks.between(viewerId, labs.findHost(labId).orElse(null))) {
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

	private static byte[] decode(String field, String value) {
		if (value == null || value.isBlank()) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, field, "Falta o estado do quadro");
		}
		byte[] bytes;
		try {
			bytes = Base64.getDecoder().decode(value);
		}
		catch (IllegalArgumentException ex) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, field, "Estado do quadro inválido");
		}
		if (bytes.length == 0 || bytes.length > MAX_SEED_BYTES) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, field, "Estado do quadro inválido");
		}
		return bytes;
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
