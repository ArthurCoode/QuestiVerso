package com.questiverso.lab;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.time.Instant;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

import com.questiverso.block.Blocks;
import com.questiverso.guardian.MinorAccess;
import com.questiverso.settings.Setting;
import com.questiverso.settings.SiteSettings;
import com.questiverso.user.AuthorResponse;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class LabRooms {

	static final String MINOR_LAB = "Você pode entrar nos laboratórios de quem você segue";

	static final byte UPDATE = 1;

	static final byte CURSOR = 2;

	static final byte CURSOR_GONE = 3;

	static final int MAX_EDITORS = 20;

	static final int MAX_SESSIONS = 200;

	static final long MAX_EVENTS = 20_000;

	static final long MAX_BYTES = 16L * 1024 * 1024;

	static final Duration PRESENCE_TTL = Duration.ofSeconds(90);

	static final int MAX_COMMAND_BYTES = 8 * 1024;

	private static final Logger log = LoggerFactory.getLogger(LabRooms.class);

	private static final UUID EVERY_LAB = new UUID(0, 0);

	private final Map<UUID, Room> rooms = new ConcurrentHashMap<>();

	private final Map<String, Room> roomOfSession = new ConcurrentHashMap<>();

	private final LabRepository labs;

	private final Blocks blocks;

	private final JsonMapper json;

	private final LabBus bus;

	private final SiteSettings settings;

	private final MinorAccess minors;

	private final boolean emailRequired;

	LabRooms(LabRepository labs, Blocks blocks, JsonMapper json, LabBus bus, SiteSettings settings, MinorAccess minors,
			@Value("${questiverso.email.verification-required:true}") boolean emailRequired) {
		this.settings = settings;
		this.minors = minors;
		this.emailRequired = emailRequired;
		this.labs = labs;
		this.blocks = blocks;
		this.json = json;
		this.bus = bus;
		bus.listen(this::remote);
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
		if (!settings.on(Setting.LABS)) {
			refuse(session, Map.of("type", "error", "code", "paused", "message", SiteSettings.LABS_OFF));
			return;
		}
		if (!labs.visibleTo(labId, userId) || userId != null
				&& (labs.isRemoved(labId, userId) || blocks.between(labs.findHost(labId).orElse(null), userId))) {
			refuse(session, Map.of("type", "removed"));
			return;
		}
		if (userId != null && !labs.minorMayJoin(labId, userId)) {
			refuse(session, Map.of("type", "error", "message", MINOR_LAB));
			return;
		}
		AuthorResponse person = userId == null ? null : labs.findPerson(userId).orElse(null);
		String blocked = person == null ? null : writeBlock(person.id());
		boolean moderator = person != null && labs.isModerator(person.id());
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
				boolean seat = person != null && (room.editorIds().contains(person.id()) || room.editorIds().size() < MAX_EDITORS);
				boolean editor = seat && blocked == null && room.chat != null;
				Member member = new Member(session, person, editor, moderator || person != null && person.id().equals(room.hostId));
				room.members.put(session.getId(), member);
				roomOfSession.put(session.getId(), room);
				if (editor) {
					labs.joined(labId, person.id());
				}
				sendHistory(room, member);
				Map<String, Object> ready = new LinkedHashMap<>();
				ready.put("type", "ready");
				ready.put("role", editor ? "editor" : "viewer");
				ready.put("reason", editor ? null
						: person == null ? "visitor" : room.chat == null ? "legacy" : blocked != null ? "email" : "full");
				ready.put("blocked", editor ? null : blocked);
				ready.put("manage", member.manage);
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
			room.load();
			if (!member.editor) {
				send(member, text(Map.of("type", "error", "message", "Entre na sua conta para participar da conversa")));
				return;
			}
			if (kind == UPDATE) {
				receiveUpdate(room, member, message);
			}
			else if (kind == CURSOR && message.remaining() == 2 * Float.BYTES && member.cursors.tryTake()) {
				ByteBuffer out = ByteBuffer.allocate(1 + 16 + 2 * Float.BYTES);
				out.put(CURSOR).putLong(member.person.id().getMostSignificantBits())
					.putLong(member.person.id().getLeastSignificantBits()).put(message);
				relay(room, out.flip().array(), member);
			}
			else if (kind == CURSOR_GONE) {
				relay(room, cursorGoneFrame(member.person.id()), member);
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
				relay(room, cursorGoneFrame(member.person.id()), null);
			}
			if (room.members.isEmpty()) {
				room.closed = true;
				rooms.remove(room.labId, room);
				publishPresence(room);
			}
			else {
				broadcastPresence(room);
			}
		}
	}

	void close(UUID labId) {
		bus.publish(LabBus.CLOSE, labId, new byte[0]);
		closeHere(labId);
	}

	private void closeHere(UUID labId) {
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
		bus.publish(LabBus.KICK, labId, bytesOf(userId));
		kickHere(labId, userId);
	}

	private void kickHere(UUID labId, UUID userId) {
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
		bus.publish(LabBus.DISCONNECT, EVERY_LAB, bytesOf(userId));
		disconnectHere(userId);
	}

	private void disconnectHere(UUID userId) {
		List.copyOf(rooms.keySet()).forEach(labId -> kickHere(labId, userId));
	}

	@Scheduled(initialDelayString = "PT30S", fixedDelayString = "PT30S")
	void heartbeat() {
		if (!bus.distributed()) {
			return;
		}
		for (Room room : List.copyOf(rooms.values())) {
			synchronized (room) {
				if (!room.closed) {
					publishPresence(room);
				}
			}
		}
	}

	private void remote(byte kind, UUID labId, String instance, byte[] payload) {
		if (kind == LabBus.DISCONNECT) {
			disconnectHere(uuidOf(payload));
			return;
		}
		if (kind == LabBus.CLOSE) {
			closeHere(labId);
			return;
		}
		if (kind == LabBus.KICK) {
			kickHere(labId, uuidOf(payload));
			return;
		}
		Room room = rooms.get(labId);
		if (room == null) {
			return;
		}
		synchronized (room) {
			if (room.closed) {
				return;
			}
			if (kind == LabBus.EVENTS) {
				ByteBuffer buffer = ByteBuffer.wrap(payload);
				buffer.getLong();
				room.loaded = false;
				byte[] frame = new byte[buffer.remaining()];
				buffer.get(frame);
				broadcast(room, new BinaryMessage(frame), null);
			}
			else if (kind == LabBus.FRAME) {
				broadcast(room, new BinaryMessage(payload), null);
			}
			else if (kind == LabBus.PRESENCE) {
				RemotePresence presence = json.readValue(payload, RemotePresence.class);
				if (presence.people().isEmpty() && presence.viewers() == 0) {
					room.remote.remove(instance);
				}
				else {
					room.remote.put(instance, new Seen(presence, Instant.now()));
				}
				sendPresence(room);
			}
		}
	}

	boolean inject(UUID labId, UUID authorId, Map<String, Object> event) {
		byte[] payload = json.writeValueAsBytes(event);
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
					LabEvent recorded = append(room, authorId, payload);
					broadcast(room, events(List.of(recorded)), null);
					publishEvent(room, recorded);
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
		if (message.remaining() == 0 || message.remaining() > MAX_COMMAND_BYTES) {
			send(member, text(Map.of("type", "error", "message", "Mensagem grande demais")));
			return;
		}
		byte[] raw = new byte[message.remaining()];
		message.get(raw);
		byte[] payload;
		try {
			JsonNode command = json.readTree(raw);
			payload = json.writeValueAsBytes(room.chat.accept(command, member.person.id(), member.manage));
		}
		catch (JacksonException ex) {
			send(member, text(Map.of("type", "error", "message", "Pedido inválido")));
			return;
		}
		catch (LabChat.Rejected ex) {
			send(member, text(Map.of("type", "error", "message", ex.getMessage())));
			return;
		}
		if (room.count >= MAX_EVENTS || room.bytes + payload.length > MAX_BYTES) {
			send(member, text(Map.of("type", "error", "code", "full", "message",
					"A conversa chegou ao limite de mensagens. Encerre e continue num laboratório novo")));
			return;
		}
		LabEvent event = append(room, member.person.id(), payload);
		broadcast(room, events(List.of(event)), null);
		publishEvent(room, event);
	}

	private LabEvent append(Room room, UUID authorId, byte[] payload) {
		LabEvent event;
		try {
			event = labs.append(room.labId, room.nextSeq, authorId, payload);
		}
		catch (DuplicateKeyException ex) {
			room.loaded = false;
			room.load();
			event = labs.append(room.labId, room.nextSeq, authorId, payload);
		}
		room.nextSeq = event.seq() + 1;
		room.count++;
		room.bytes += payload.length;
		room.record(event);
		return event;
	}

	private void publishEvent(Room room, LabEvent event) {
		if (bus.distributed()) {
			byte[] frame = toBytes(events(List.of(event)));
			bus.publish(LabBus.EVENTS, room.labId, ByteBuffer.allocate(Long.BYTES + frame.length).putLong(event.seq()).put(frame).array());
		}
	}

	private void relay(Room room, byte[] frame, Member except) {
		broadcast(room, new BinaryMessage(frame), except);
		bus.publish(LabBus.FRAME, room.labId, frame);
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

	private String writeBlock(UUID userId) {
		Optional<String> minor = minors.blockReason(userId);
		if (minor.isPresent()) {
			return minor.get();
		}
		if (emailRequired && !labs.isEmailVerified(userId)) {
			return "Confirme o seu e-mail para participar da conversa";
		}
		return null;
	}

	private void broadcastPresence(Room room) {
		publishPresence(room);
		sendPresence(room);
	}

	private RemotePresence localPresence(Room room) {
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
		return new RemotePresence(List.copyOf(people.values()), viewers);
	}

	private void publishPresence(Room room) {
		if (bus.distributed()) {
			bus.publish(LabBus.PRESENCE, room.labId, json.writeValueAsBytes(localPresence(room)));
		}
	}

	private void sendPresence(Room room) {
		RemotePresence local = localPresence(room);
		Map<UUID, AuthorResponse> people = new LinkedHashMap<>();
		local.people().forEach(person -> people.putIfAbsent(person.id(), person));
		long viewers = local.viewers();
		Instant fresh = Instant.now().minus(PRESENCE_TTL);
		room.remote.values().removeIf(seen -> seen.at().isBefore(fresh));
		for (Seen seen : room.remote.values()) {
			seen.presence().people().forEach(person -> people.putIfAbsent(person.id(), person));
			viewers += seen.presence().viewers();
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

	private static byte[] cursorGoneFrame(UUID userId) {
		return ByteBuffer.allocate(1 + 16)
			.put(CURSOR_GONE)
			.putLong(userId.getMostSignificantBits())
			.putLong(userId.getLeastSignificantBits())
			.array();
	}

	private static byte[] toBytes(BinaryMessage message) {
		ByteBuffer payload = message.getPayload().duplicate();
		byte[] bytes = new byte[payload.remaining()];
		payload.get(bytes);
		return bytes;
	}

	private static byte[] bytesOf(UUID id) {
		return ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array();
	}

	private static UUID uuidOf(byte[] bytes) {
		ByteBuffer buffer = ByteBuffer.wrap(bytes);
		return new UUID(buffer.getLong(), buffer.getLong());
	}

	record RemotePresence(List<AuthorResponse> people, long viewers) {
	}

	private record Seen(RemotePresence presence, Instant at) {
	}

	private TextMessage text(Map<String, ?> message) {
		return new TextMessage(json.writeValueAsString(message));
	}

	private final class Room {

		private final UUID labId;

		private final Map<String, Member> members = new LinkedHashMap<>();

		private final Map<String, Seen> remote = new LinkedHashMap<>();

		private boolean loaded;

		private boolean closed;

		private UUID hostId;

		private LabChat chat;

		private final List<LabChat.Recorded> history = new ArrayList<>();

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
				hostId = labs.findHost(labId).orElse(null);
				history.clear();
				chat = null;
				if (labs.isChat(labId)) {
					chat = new LabChat();
					long after = 0;
					while (true) {
						List<LabEvent> page = labs.findEvents(labId, after, LabService.EVENTS_PAGE);
						page.forEach(this::record);
						if (page.size() < LabService.EVENTS_PAGE) {
							break;
						}
						after = page.getLast().seq();
					}
				}
				loaded = true;
			}
		}

		void record(LabEvent event) {
			if (chat == null) {
				return;
			}
			JsonNode node;
			try {
				node = json.readTree(event.payload());
			}
			catch (JacksonException ex) {
				return;
			}
			LabChat.Recorded recorded = new LabChat.Recorded(event.seq(), event.at().toEpochMilli(), node);
			chat.apply(recorded, history);
			history.add(recorded);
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

		private final boolean manage;

		private final TokenBucket updates = new TokenBucket(5, 20);

		private final TokenBucket cursors = new TokenBucket(30, 30);

		Member(WebSocketSession session, AuthorResponse person, boolean editor, boolean manage) {
			this.session = session;
			this.person = person;
			this.editor = editor;
			this.manage = manage;
		}

	}

}
