package com.questiverso.lab;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;

final class LabSocketClient implements WebSocket.Listener, AutoCloseable {

	private final BlockingQueue<Object> received = new LinkedBlockingQueue<>();

	private final CompletableFuture<Integer> closed = new CompletableFuture<>();

	private final StringBuilder text = new StringBuilder();

	private final ByteArrayOutputStream binary = new ByteArrayOutputStream();

	private final WebSocket socket;

	private LabSocketClient(int port, String labId, String sessionCookie) {
		WebSocket.Builder builder = HttpClient.newHttpClient().newWebSocketBuilder().header("Origin", "http://localhost:3000");
		if (sessionCookie != null) {
			builder.header("Cookie", "SESSION=" + sessionCookie);
		}
		this.socket = builder.buildAsync(URI.create("ws://localhost:" + port + "/api/labs/" + labId + "/socket"), this).join();
	}

	static LabSocketClient connect(int port, String labId, String sessionCookie) {
		return new LabSocketClient(port, labId, sessionCookie);
	}

	@Override
	public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
		text.append(data);
		if (last) {
			received.add(text.toString());
			text.setLength(0);
		}
		webSocket.request(1);
		return null;
	}

	@Override
	public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
		byte[] chunk = new byte[data.remaining()];
		data.get(chunk);
		binary.writeBytes(chunk);
		if (last) {
			received.add(binary.toByteArray());
			binary.reset();
		}
		webSocket.request(1);
		return null;
	}

	@Override
	public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
		closed.complete(statusCode);
		return null;
	}

	@Override
	public void onError(WebSocket webSocket, Throwable error) {
		closed.complete(-1);
	}

	void send(byte kind, byte[] payload) {
		socket.sendBinary(ByteBuffer.allocate(1 + payload.length).put(kind).put(payload).flip(), true).join();
	}

	boolean trySend(byte kind, byte[] payload) {
		try {
			send(kind, payload);
			return true;
		}
		catch (CompletionException ex) {
			return false;
		}
	}

	String nextText(String type) {
		while (true) {
			Object message = next();
			if (message instanceof String json && JsonPath.read(json, "$.type").equals(type)) {
				return json;
			}
		}
	}

	byte[] nextBinary() {
		while (true) {
			if (next() instanceof byte[] bytes) {
				return bytes;
			}
		}
	}

	int closeCode() {
		return closed.orTimeout(5, TimeUnit.SECONDS).join();
	}

	private Object next() {
		try {
			Object message = received.poll(5, TimeUnit.SECONDS);
			if (message == null) {
				throw new AssertionError("No message from the lab socket");
			}
			return message;
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

	@Override
	public void close() {
		if (!socket.isOutputClosed()) {
			socket.sendClose(WebSocket.NORMAL_CLOSURE, "").exceptionally(ex -> null);
		}
		socket.abort();
	}

}
