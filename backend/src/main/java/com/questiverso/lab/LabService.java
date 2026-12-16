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

import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;

@Service
class LabService {

	static final Duration IDLE_LIMIT = Duration.ofMinutes(60);

	static final int MAX_SEED_BYTES = 2 * 1024 * 1024;

	static final int EVENTS_PAGE = 1000;

	private static final int LIST_LIMIT = 20;

	private final LabRepository labs;

	private final LabRooms rooms;

	private final Clock clock;

	LabService(LabRepository labs, LabRooms rooms, Clock clock) {
		this.labs = labs;
		this.rooms = rooms;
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
			seed = decodeSeed(request.seed());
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
	LabResponse get(UUID labId) {
		return labs.find(labId).orElseThrow(LabService::notFound);
	}

	@Transactional(readOnly = true)
	List<LabResponse> live() {
		return labs.findLive(LIST_LIMIT);
	}

	@Transactional(readOnly = true)
	List<LabResponse> ofQuest(UUID questId) {
		if (!labs.isQuestVisible(questId)) {
			throw new NotFoundException("Quest não encontrada");
		}
		return labs.findByQuest(questId, LIST_LIMIT);
	}

	LabResponse end(UUID userId, UUID labId) {
		LabResponse lab = labs.find(labId).orElseThrow(LabService::notFound);
		if (!lab.host().id().equals(userId)) {
			throw new ForbiddenException("Só quem abriu o laboratório pode encerrá-lo");
		}
		if (labs.end(labId)) {
			rooms.close(labId);
		}
		return labs.find(labId).orElseThrow();
	}

	@Transactional(readOnly = true)
	Events events(UUID labId, long after) {
		if (labs.findStatus(labId).isEmpty()) {
			throw notFound();
		}
		List<LabEvent> page = labs.findEvents(labId, Math.max(0, after), EVENTS_PAGE);
		return new Events(LabEvent.encode(page), page.size() == EVENTS_PAGE);
	}

	void endIdleLabs() {
		labs.endIdleSince(clock.instant().minus(IDLE_LIMIT)).forEach(rooms::close);
	}

	private static byte[] decodeSeed(String seed) {
		if (seed == null || seed.isBlank()) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "seed", "Falta o estado do quadro");
		}
		byte[] bytes;
		try {
			bytes = Base64.getDecoder().decode(seed);
		}
		catch (IllegalArgumentException ex) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "seed", "Estado do quadro inválido");
		}
		if (bytes.length == 0 || bytes.length > MAX_SEED_BYTES) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "seed", "Estado do quadro inválido");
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
