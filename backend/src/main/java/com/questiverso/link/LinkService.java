package com.questiverso.link;

import java.util.List;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.notification.Notifications;

@Service
class LinkService {

	static final int MAX_DEPTH = 3;

	private static final int MAP_LIMIT = 50;

	private final LinkRepository links;

	private final Notifications notifications;

	LinkService(LinkRepository links, Notifications notifications) {
		this.links = links;
		this.notifications = notifications;
	}

	@Transactional(readOnly = true)
	LinksResponse list(UUID questId, UUID viewerId) {
		requireVisible(questId);
		return new LinksResponse(links.findOutgoing(questId, viewerId), links.findIncoming(questId, viewerId));
	}

	@Transactional
	LinkResponse create(UUID userId, UUID questId, CreateLinkRequest request) {
		requireVisible(questId);
		if (questId.equals(request.to())) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "to", "Escolha outra quest");
		}
		if (!links.isVisible(request.to())) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "to", "Quest de destino não encontrada");
		}
		if (links.existsBetween(questId, request.to())) {
			throw new InvalidFieldException(HttpStatus.CONFLICT, "to", "Essas quests já estão ligadas");
		}
		try {
			links.add(questId, request.to(), request.relation(), userId);
		}
		catch (DuplicateKeyException ex) {
			throw new InvalidFieldException(HttpStatus.CONFLICT, "to", "Essas quests já estão ligadas");
		}
		notifications.newLink(userId, List.of(questId, request.to()));
		return links.findOne(questId, request.to(), userId).orElseThrow();
	}

	@Transactional
	void remove(UUID userId, UUID questId, UUID to) {
		requireVisible(questId);
		LinkRepository.Owners owners = links.findOwners(questId, to)
			.orElseThrow(() -> new NotFoundException("Ligação não encontrada"));
		if (!owners.includes(userId)) {
			throw new ForbiddenException("Só quem criou a ligação ou a quest pode removê-la");
		}
		links.remove(questId, to);
	}

	@Transactional(readOnly = true)
	QuestMapResponse map(UUID questId, int depth, UUID viewerId) {
		requireVisible(questId);
		if (depth < 1 || depth > MAX_DEPTH) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "depth", "Use de 1 a " + MAX_DEPTH + " saltos");
		}
		List<QuestMapResponse.Node> nodes = links.findNeighborhood(questId, depth, viewerId, MAP_LIMIT);
		return new QuestMapResponse(nodes,
				links.findEdgesAmong(nodes.stream().map(QuestMapResponse.Node::id).toList()));
	}

	private void requireVisible(UUID questId) {
		if (!links.isVisible(questId)) {
			throw new NotFoundException("Quest não encontrada");
		}
	}

}
