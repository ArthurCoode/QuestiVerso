package com.questiverso.lab;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import tools.jackson.databind.JsonNode;

final class LabChat {

	static final int MAX_TEXT = 1000;

	private final Map<String, Message> messages = new LinkedHashMap<>();

	private final Map<String, Set<UUID>> thinkers = new HashMap<>();

	private String pinned;

	static LabChat fold(List<Recorded> events) {
		LabChat chat = new LabChat();
		for (int index = 0; index < events.size(); index++) {
			chat.apply(events.get(index), events.subList(0, index));
		}
		return chat;
	}

	void apply(Recorded recorded, List<Recorded> before) {
		JsonNode event = recorded.event();
		switch (text(event, "t")) {
			case "say" -> {
				String id = text(event, "id");
				UUID by = uuid(event, "by");
				String body = text(event, "text");
				if (!id.isEmpty() && by != null && !body.isEmpty()) {
					String reply = text(event, "reply");
					messages.put(id, new Message(id, by, body, reply.isEmpty() ? null : reply, recorded.at()));
				}
			}
			case "delete" -> remove(text(event, "id"));
			case "think" -> {
				String id = text(event, "id");
				UUID by = uuid(event, "by");
				if (messages.containsKey(id) && by != null) {
					Set<UUID> people = thinkers.computeIfAbsent(id, key -> new LinkedHashSet<>());
					if (event.path("on").asBoolean(false)) {
						people.add(by);
					}
					else {
						people.remove(by);
					}
				}
			}
			case "pin" -> {
				String id = text(event, "id");
				pinned = messages.containsKey(id) ? id : null;
			}
			case "revert" -> {
				long to = event.path("to").asLong(-1);
				LabChat earlier = fold(before.stream().filter(previous -> previous.seq() <= to).toList());
				replaceWith(earlier);
			}
			case "seed" -> {
				messages.clear();
				thinkers.clear();
				for (JsonNode item : event.path("messages")) {
					String id = text(item, "id");
					UUID by = uuid(item, "by");
					String body = text(item, "text");
					if (id.isEmpty() || by == null || body.isEmpty()) {
						continue;
					}
					String reply = text(item, "reply");
					messages.put(id, new Message(id, by, body, reply.isEmpty() ? null : reply, item.path("at").asLong(recorded.at())));
					Set<UUID> people = new LinkedHashSet<>();
					for (JsonNode person : item.path("thinkers")) {
						UUID personId = parse(person.asString(""));
						if (personId != null) {
							people.add(personId);
						}
					}
					thinkers.put(id, people);
				}
				String id = text(event, "pinned");
				pinned = messages.containsKey(id) ? id : null;
			}
			default -> {
			}
		}
	}

	Map<String, Object> accept(JsonNode command, UUID me, boolean manage) {
		String kind = text(command, "t");
		Map<String, Object> event = new LinkedHashMap<>();
		switch (kind) {
			case "say" -> {
				String body = command.path("text").asString("").strip();
				if (body.isEmpty()) {
					throw new Rejected("Escreva alguma coisa antes de enviar");
				}
				if (body.codePointCount(0, body.length()) > MAX_TEXT) {
					throw new Rejected("Use até 1000 caracteres por mensagem");
				}
				String reply = text(command, "reply");
				if (!reply.isEmpty() && !messages.containsKey(reply)) {
					throw new Rejected("A mensagem que você respondeu foi apagada");
				}
				event.put("t", "say");
				event.put("id", UUID.randomUUID().toString());
				event.put("by", me.toString());
				event.put("text", body);
				if (!reply.isEmpty()) {
					event.put("reply", reply);
				}
			}
			case "delete" -> {
				Message message = existing(command);
				if (!message.by().equals(me) && !manage) {
					throw new Rejected("Só quem abriu o laboratório ou a moderação apaga a mensagem de outra pessoa");
				}
				event.put("t", "delete");
				event.put("id", message.id());
				event.put("by", me.toString());
			}
			case "think" -> {
				Message message = existing(command);
				if (message.by().equals(me)) {
					throw new Rejected("Você não marca a própria mensagem");
				}
				event.put("t", "think");
				event.put("id", message.id());
				event.put("by", me.toString());
				event.put("on", !thinkers.getOrDefault(message.id(), Set.of()).contains(me));
			}
			case "pin" -> {
				if (!manage) {
					throw new Rejected("Só quem abriu o laboratório ou a moderação fixa mensagens");
				}
				String id = text(command, "id");
				if (!id.isEmpty() && !messages.containsKey(id)) {
					throw new Rejected("Essa mensagem foi apagada");
				}
				event.put("t", "pin");
				event.put("id", id.isEmpty() ? null : id);
				event.put("by", me.toString());
			}
			default -> throw new Rejected("Pedido inválido");
		}
		return event;
	}

	Map<String, Object> seed() {
		List<Map<String, Object>> items = new ArrayList<>();
		for (Message message : messages.values()) {
			Map<String, Object> item = new LinkedHashMap<>();
			item.put("id", message.id());
			item.put("by", message.by().toString());
			item.put("text", message.text());
			if (message.reply() != null) {
				item.put("reply", message.reply());
			}
			item.put("at", message.at());
			item.put("thinkers", thinkers.getOrDefault(message.id(), Set.of()).stream().map(UUID::toString).toList());
			items.add(item);
		}
		Map<String, Object> seed = new LinkedHashMap<>();
		seed.put("t", "seed");
		seed.put("messages", items);
		seed.put("pinned", pinned);
		return seed;
	}

	List<Message> messages() {
		return List.copyOf(messages.values());
	}

	String pinned() {
		return pinned;
	}

	Set<UUID> thinkersOf(String id) {
		return Set.copyOf(thinkers.getOrDefault(id, Set.of()));
	}

	private Message existing(JsonNode command) {
		Message message = messages.get(text(command, "id"));
		if (message == null) {
			throw new Rejected("Essa mensagem foi apagada");
		}
		return message;
	}

	private void remove(String id) {
		if (messages.remove(id) != null) {
			thinkers.remove(id);
			if (id.equals(pinned)) {
				pinned = null;
			}
		}
	}

	private void replaceWith(LabChat other) {
		messages.clear();
		messages.putAll(other.messages);
		thinkers.clear();
		other.thinkers.forEach((id, people) -> thinkers.put(id, new LinkedHashSet<>(people)));
		pinned = other.pinned;
	}

	private static String text(JsonNode node, String field) {
		JsonNode value = node.path(field);
		return value.isString() ? value.asString() : "";
	}

	private static UUID uuid(JsonNode node, String field) {
		return parse(text(node, field));
	}

	private static UUID parse(String value) {
		try {
			return value.isEmpty() ? null : UUID.fromString(value);
		}
		catch (IllegalArgumentException ex) {
			return null;
		}
	}

	record Message(String id, UUID by, String text, String reply, long at) {
	}

	record Recorded(long seq, long at, JsonNode event) {
	}

	static final class Rejected extends RuntimeException {

		Rejected(String message) {
			super(message);
		}

	}

}
