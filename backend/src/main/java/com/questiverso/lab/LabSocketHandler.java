package com.questiverso.lab;

import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

@Component
class LabSocketHandler extends AbstractWebSocketHandler {

	static final String LAB_ID = "labId";

	static final String USER_ID = "userId";

	private static final int MAX_MESSAGE_BYTES = 64 * 1024;

	private static final int MAX_TEXT_BYTES = 1024;

	private static final int SEND_TIME_LIMIT = 10_000;

	private static final int BUFFER_LIMIT = 8 * 1024 * 1024;

	private static final String DECORATED = "decorated";

	private final LabRooms rooms;

	LabSocketHandler(LabRooms rooms) {
		this.rooms = rooms;
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession session) {
		session.setBinaryMessageSizeLimit(MAX_MESSAGE_BYTES);
		session.setTextMessageSizeLimit(MAX_TEXT_BYTES);
		WebSocketSession decorated = new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT, BUFFER_LIMIT);
		session.getAttributes().put(DECORATED, decorated);
		rooms.join(decorated, (UUID) session.getAttributes().get(LAB_ID), (UUID) session.getAttributes().get(USER_ID));
	}

	@Override
	protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) {
		rooms.receive(decorated(session), message.getPayload());
	}

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
		session.close(CloseStatus.NOT_ACCEPTABLE);
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		rooms.leave(decorated(session));
	}

	private static WebSocketSession decorated(WebSocketSession session) {
		Object decorated = session.getAttributes().get(DECORATED);
		return decorated instanceof WebSocketSession value ? value : session;
	}

}
