package com.questiverso.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.questiverso.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
		"questiverso.proxy.secret=segredo-dos-testes", "questiverso.limits.login-failures-per-ip=3",
		"questiverso.limits.registrations-per-ip=2" })
class ClientIpLimitTests {

	private static final String SECRET = "segredo-dos-testes";

	@LocalServerPort
	private int port;

	@Test
	void oneConnectionCanCreateOnlyAFewAccountsPerHour() {
		ApiClient first = from("203.0.113.10");
		assertThat(register(first).statusCode()).isEqualTo(201);
		assertThat(register(first).statusCode()).isEqualTo(201);
		HttpResponse<String> blocked = register(first);
		assertThat(blocked.statusCode()).isEqualTo(429);
		assertThat(blocked.headers().firstValue("Retry-After")).isPresent();

		assertThat(register(from("203.0.113.11")).statusCode()).isEqualTo(201);
	}

	@Test
	void failedSignUpsDoNotCountAgainstTheConnection() {
		ApiClient client = from("203.0.113.20");
		for (int i = 0; i < 4; i++) {
			assertThat(client.post("/api/auth/register", "{\"acceptedTerms\":true}").statusCode()).isEqualTo(400);
		}
		assertThat(register(client).statusCode()).isEqualTo(201);
	}

	@Test
	void guessingPasswordsAcrossManyAccountsBlocksTheConnection() {
		ApiClient attacker = from("198.51.100.7");
		for (int i = 0; i < 3; i++) {
			assertThat(login(attacker, "alvo" + i + "@example.com", "palpite errado " + i).statusCode()).isEqualTo(401);
		}
		String name = "c" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		register(from("198.51.100.99"), name);
		assertThat(login(attacker, name + "@example.com", "uma senha bem longa").statusCode()).isEqualTo(429);
		assertThat(login(from("198.51.100.8"), name + "@example.com", "uma senha bem longa").statusCode()).isEqualTo(200);
	}

	@Test
	void theAddressHeaderIsIgnoredWithoutTheProxySecret() {
		ApiClient forged = new ApiClient(port).withHeader("X-QV-Client-IP", "203.0.113.30")
			.withHeader("X-QV-Proxy-Secret", "palpite")
			.fetchCsrf();
		ApiClient sameMachine = new ApiClient(port).withHeader("X-QV-Client-IP", "203.0.113.31").fetchCsrf();
		assertThat(register(forged).statusCode()).isEqualTo(201);
		assertThat(register(sameMachine).statusCode()).isEqualTo(201);
		assertThat(register(new ApiClient(port).fetchCsrf()).statusCode()).isEqualTo(429);
	}

	private ApiClient from(String address) {
		return new ApiClient(port).withHeader("X-QV-Client-IP", address).withHeader("X-QV-Proxy-Secret", SECRET).fetchCsrf();
	}

	private static HttpResponse<String> register(ApiClient client) {
		return register(client, "c" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
	}

	private static HttpResponse<String> register(ApiClient client, String name) {
		return client.post("/api/auth/register", """
				{"username":"%s","email":"%s@example.com","password":"uma senha bem longa","displayName":"Ana",
				 "birthDate":"1990-05-20","acceptedTerms":true}""".formatted(name, name));
	}

	private static HttpResponse<String> login(ApiClient client, String email, String password) {
		return client.post("/api/auth/login", """
				{"email":"%s","password":"%s"}""".formatted(email, password));
	}

}
