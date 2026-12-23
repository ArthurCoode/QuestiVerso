package com.questiverso.lab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.questiverso.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = { "questiverso.site-url=https://questiverso.com.br", "questiverso.lab.allowed-origins=" })
class LabSocketOriginTests {

	@LocalServerPort
	private int port;

	@Test
	void theSiteOpensTheLabSocket() {
		WebSocket socket = open("https://questiverso.com.br");
		socket.abort();
	}

	@Test
	void anotherSiteCannotOpenTheLabSocket() {
		assertThat(statusFor("https://outro-site.example")).isEqualTo(403);
		assertThat(statusFor("http://localhost:3000")).isEqualTo(403);
	}

	private int statusFor(String origin) {
		Throwable failure = catchThrowable(() -> open(origin));
		assertThat(failure).hasCauseInstanceOf(WebSocketHandshakeException.class);
		return ((WebSocketHandshakeException) failure.getCause()).getResponse().statusCode();
	}

	private WebSocket open(String origin) {
		return HttpClient.newHttpClient()
			.newWebSocketBuilder()
			.header("Origin", origin)
			.buildAsync(URI.create("ws://localhost:" + port + "/api/labs/" + UUID.randomUUID() + "/socket"),
					new WebSocket.Listener() {
					})
			.join();
	}

}
