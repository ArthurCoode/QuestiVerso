package com.questiverso.lab;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

import com.questiverso.block.Blocks;
import com.questiverso.user.AuthorResponse;

import tools.jackson.databind.json.JsonMapper;

@Component
class LabRooms {

	static final byte UPDATE = 1;

	static final byte CURSOR = 2;

	static final byte CURSOR_GONE = 3;

	static final int MAX_EDITORS = 20;

	static final int MAX_SESSIONS = 200;

	static final long MAX_EVENTS = 20_000;

	static final long MAX_BYTES = 16L * 1024 * 1024;

	private static final Logger log = LoggerFactory.getLogger(LabRooms.class);

	private final Map<UUID, Room> rooms = new ConcurrentHashMap<>();

	private final Map<String, Room> roomOfSession = new ConcurrentHashMap<>();

	private final LabRepository labs;

	private final Blocks blocks;

	private final JsonMapper json;

	LabRooms(LabRepository labs, Blocks blocks, JsonMapper json) {
		this.labs = labs;
		this.blocks = blocks;
		this.json = json;
	}

	int openRooms() {
		return rooms.size();
	}

	int connections() {
		return roomOfSession.size();
	}

	void join(WebSocketSession session, UUID labId, UUID userId) {
		Optional<String> status = labs.findStatus(labId);
		if (status.isEmpty()) {
			refuse(session, Map.of("type", "error", "message", "Laboratório não encontrado"));
			return;
		}
		if (!status.get().equals("live")) {
			refuse(session, Map.of("type", "ended"));
			return;
		}
		if (userId != null
				&& (labs.isRemoved(labId, userId) || blocks.between(labs.findHost(labId).orElse(null), userId))) {
			refuse(session, Map.of("type", "removed"));
			return;
		}
		AuthorResponse person = userId == null ? null : labs.findPerson(userId).orElse(null);
		while (true) {
			Room room = rooms.computeIfAbsent(labId, Room::new);
			synchronized (room) {
				if (room.closed) {
					continue;
				}
				room.load();
				if (room.members.size() >= MAX_SESSIONS) {
					refuse(session, Map.of("type", "error", "message", "Esta sala está cheia"));
					return;
				}
				boolean editor = person != null && (room.editorIds().contains(person.id()) || room.editorIds().size() < MAX_EDITORS);
				Member member = new Member(session, person, editor);
				room.members.put(session.getId(), member);
				roomOfSession.put(session.getId(), room);
				if (editor) {
					labs.joined(labId, person.id());
				}
				sendHistory(room, member);
				Map<String, Object> ready = new LinkedHashMap<>();
				ready.put("type", "ready");
				ready.put("role", editor ? "editor" : "viewer");
				ready.put("reason", editor ? null : person == null ? "visitor" : "full");
				ready.put("me", person == null ? null : person.id());
				ready.put("lastSeq", room.nextSeq - 1);
				send(member, text(ready));
				broadcastPresence(room);
				return;
			}
		}
	}

	void receive(WebSocketSession session, ByteBuffer message) {
		Room room = roomOfSession.get(session.getId());
		if (room == null || !message.hasRemaining()) {
			return;
		}
		synchronized (room) {
			Member member = room.members.get(session.getId());
			if (member == null || room.closed) {
				return;
			}
			byte kind = message.get();
			if (!member.editor) {
				send(member, text(Map.of("type", "error", "message", "Entre na sua conta para editar o quadro")));
				return;
			}
			if (kind == UPDATE) {
				receiveUpdate(room, member, message);
			}
			else if (kind == CURSOR && message.remaining() == 2 * Float.BYTES && member.cursors.tryTake()) {
				ByteBuffer out = ByteBuffer.allocate(1 + 16 + 2 * Float.BYTES);
				out.put(CURSOR).putLong(member.person.id().getMostSignificantBits())
					.putLong(member.person.id().getLeastSignificantBits()).put(message);
				broadcast(room, new BinaryMessage(out.flip()), member);
			}
			else if (kind == CURSOR_GONE) {
				broadcast(room, cursorGone(member.person.id()), member);
			}
		}
	}

	void leave(WebSocketSession session) {
		Room room = roomOfSession.remove(session.getId());
		if (room == null) {
			return;
		}
		synchronized (room) {
			Member member = room.members.remove(session.getId());
			if (member == null) {
				return;
			}
			if (member.editor && !room.editorIds().contains(member.person.id())) {
				labs.left(room.labId, member.person.id());
				broadcast(room, cursorGone(member.person.id()), null);
			}
			if (room.members.isEmpty()) {
				room.closed = true;
				rooms.remove(room.labId, room);
			}
			else {
				broadcastPresence(room);
			}
		}
	}

	void close(UUID labId) {
		Room room = rooms.get(labId);
		if (room == null) {
			return;
		}
		List<Member> members;
		synchronized (room) {
			room.closed = true;
			rooms.remove(labId, room);
			members = new ArrayList<>(room.members.values());
			TextMessage ended = text(Map.of("type", "ended"));
			members.forEach(member -> send(member, ended));
		}
		members.forEach(member -> closeQuietly(member.session, CloseStatus.NORMAL));
	}

	void kick(UUID labId, UUID userId) {
		Room room = rooms.get(labId);
		if (room == null) {
			return;
		}
		List<Member> kicked;
		synchronized (room) {
			kicked = room.members.values()
				.stream()
				.filter(member -> member.person != null && member.person.id().equals(userId))
				.toList();
			TextMessage removed = text(Map.of("type", "removed"));
			kicked.forEach(member -> send(member, removed));
		}
		kicked.forEach(member -> closeQuietly(member.session, CloseStatus.NORMAL));
	}

	void disconnect(UUID userId) {
		List.copyOf(rooms.keySet()).forEach(labId -> kick(labId, userId));
	}

	boolean inject(UUID labId, UUID authorId, byte[] payload) {
		while (true) {
			Room room = rooms.computeIfAbsent(labId, Room::new);
			synchronized (room) {
				if (room.closed) {
					continue;
				}
				try {
					room.load();
					if (room.count >= MAX_EVENTS || room.bytes + payload.length > MAX_BYTES) {
						return false;
					}
					LabEvent event = labs.append(room.labId, room.nextSeq, authorId, payload);
					room.nextSeq++;
					room.count++;
					room.bytes += payload.length;
					broadcast(room, events(List.of(event)), null);
					return true;
				}
				finally {
					if (room.members.isEmpty()) {
						room.closed = true;
						rooms.remove(labId, room);
					}
				}
			}
		}
	}

	private void receiveUpdate(Room room, Member member, ByteBuffer message) {
		if (!member.updates.tryTake()) {
			send(member, text(Map.of("type", "error", "message", "Muitas mudanças de uma vez. Vá com calma")));
			closeQuietly(member.session, CloseStatus.POLICY_VIOLATION);
			return;
		}
		byte[] payload = new byte[message.remaining()];
		message.get(payload);
		if (payload.length == 0) {
			return;
		}
		if (room.count >= MAX_EVENTS || room.bytes + payload.length > MAX_BYTES) {
			send(member, text(Map.of("type", "error", "code", "full", "message",
					"O quadro chegou ao limite de mudanças. Encerre e continue num laboratório novo")));
			return;
		}
		LabEvent event = labs.append(room.labId, room.nextSeq, member.person.id(), payload);
		room.nextSeq++;
		room.count++;
		room.bytes += payload.length;
		broadcast(room, events(List.of(event)), member);
	}

	private void sendHistory(Room room, Member member) {
		long after = 0;
		while (true) {
			List<LabEvent> page = labs.findEvents(room.labId, after, LabService.EVENTS_PAGE);
			if (page.isEmpty()) {
				return;
			}
			send(member, events(page));
			if (page.size() < LabService.EVENTS_PAGE) {
				return;
			}
			after = page.getLast().seq();
		}
	}

	private void broadcastPresence(Room room) {
		Map<UUID, AuthorResponse> people = new LinkedHashMap<>();
		long viewers = 0;
		for (Member member : room.members.values()) {
			if (member.editor) {
				people.putIfAbsent(member.person.id(), member.person);
			}
			else {
				viewers++;
			}
		}
		Map<String, Object> presence = new LinkedHashMap<>();
		presence.put("type", "presence");
		presence.put("people", List.copyOf(people.values()));
		presence.put("viewers", viewers);
		broadcast(room, text(presence), null);
	}

	private void broadcast(Room room, WebSocketMessage<?> message, Member except) {
		for (Member member : room.members.values()) {
			if (member != except) {
				send(member, message);
			}
		}
	}

	private void send(Member member, WebSocketMessage<?> message) {
		try {
			if (member.session.isOpen()) {
				member.session.sendMessage(message);
			}
		}
		catch (IOException | RuntimeException ex) {
			log.debug("Could not send to lab session {}", member.session.getId(), ex);
		}
	}

	private void refuse(WebSocketSession session, Map<String, Object> reason) {
		try {
			session.sendMessage(text(reason));
		}
		catch (IOException | RuntimeException ex) {
			log.debug("Could not refuse lab session {}", session.getId(), ex);
		}
		closeQuietly(session, CloseStatus.NORMAL);
	}

	private static void closeQuietly(WebSocketSession session, CloseStatus status) {
		try {
			session.close(status);
		}
		catch (IOException | RuntimeException ex) {
			log.debug("Could not close lab session {}", session.getId(), ex);
		}
	}

	private static BinaryMessage events(List<LabEvent> events) {
		byte[] records = LabEvent.encode(events);
		return new BinaryMessage(ByteBuffer.allocate(1 + records.length).put(UPDATE).put(records).flip());
	}

	private static BinaryMessage cursorGone(UUID userId) {
		return new BinaryMessage(ByteBuffer.allocate(1 + 16)
			.put(CURSOR_GONE)
			.putLong(userId.getMostSignificantBits())
			.putLong(userId.getLeastSignificantBits())
			.flip());
	}

	private TextMessage text(Map<String, ?> message) {
		return new TextMessage(json.writeValueAsString(message));
	}

	private final class Room {

		private final UUID labId;

		private final Map<String, Member> members = new LinkedHashMap<>();

		private boolean loaded;

		private boolean closed;

		private long nextSeq;

		private long count;

		private long bytes;

		Room(UUID labId) {
			this.labId = labId;
		}

		void load() {
			if (!loaded) {
				LabRepository.Totals totals = labs.totals(labId);
				nextSeq = totals.lastSeq() + 1;
				count = totals.count();
				bytes = totals.bytes();
				loaded = true;
			}
		}

		Set<UUID> editorIds() {
			Set<UUID> ids = new HashSet<>();
			members.values().stream().filter(member -> member.editor).forEach(member -> ids.add(member.person.id()));
			return ids;
		}

	}

	private static final class Member {

		private final WebSocketSession session;

		private final AuthorResponse person;

		private final boolean editor;

		private final TokenBucket updates = new TokenBucket(40, 200);

		private final TokenBucket cursors = new TokenBucket(30, 30);

		Member(WebSocketSession session, AuthorResponse person, boolean editor) {
			this.session = session;
			this.person = person;
			this.editor = editor;
		}

	}

}
