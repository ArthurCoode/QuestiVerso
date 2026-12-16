package com.questiverso.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.jayway.jsonpath.JsonPath;
import com.questiverso.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class AccountSecurityTests {

	private static final String PASSWORD = "uma senha bem longa";

	@LocalServerPort
	private int port;

	private String username;

	private ApiClient ana;

	@BeforeEach
	void setUp() {
		username = "s_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
		ana = ApiClient.loggedIn(port, username);
	}

	@Test
	void repeatedWrongPasswordsLockTheEmailForAWhile() {
		ApiClient stranger = new ApiClient(port).fetchCsrf();
		for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
			assertThat(login(stranger, username, "senha errada demais").statusCode()).isEqualTo(401);
		}

		HttpResponse<String> locked = login(stranger, username, PASSWORD);

		assertThat(locked.statusCode()).isEqualTo(429);
		assertThat(JsonPath.<String>read(locked.body(), "$.detail")).contains("Muitas tentativas");
		assertThat(Long.parseLong(locked.headers().firstValue("Retry-After").orElseThrow())).isPositive();
		String other = "s_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
		ApiClient.loggedIn(port, other);
		assertThat(login(new ApiClient(port).fetchCsrf(), other, PASSWORD).statusCode()).isEqualTo(200);
	}

	@Test
	void aRightPasswordClearsEarlierMistakes() {
		ApiClient client = new ApiClient(port).fetchCsrf();
		for (int i = 0; i < LoginAttempts.MAX_FAILURES - 1; i++) {
			login(client, username, "senha errada demais");
		}
		assertThat(login(client, username, PASSWORD).statusCode()).isEqualTo(200);
		client.fetchCsrf();
		for (int i = 0; i < LoginAttempts.MAX_FAILURES - 1; i++) {
			login(new ApiClient(port).fetchCsrf(), username, "senha errada demais");
		}
		assertThat(login(new ApiClient(port).fetchCsrf(), username, PASSWORD).statusCode()).isEqualTo(200);
	}

	@Test
	void changingThePasswordEndsTheOtherSessions() {
		ApiClient phone = new ApiClient(port).fetchCsrf();
		login(phone, username, PASSWORD);
		assertThat(phone.get("/api/me").statusCode()).isEqualTo(200);

		HttpResponse<String> wrong = ana.put("/api/me/password", change("errada mesmo", "nova senha bem longa"));
		assertThat(wrong.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<Object>read(wrong.body(), "$.errors.currentPassword")).isNotNull();
		assertThat(ana.put("/api/me/password", change(PASSWORD, "curta")).statusCode()).isEqualTo(400);
		assertThat(ana.put("/api/me/password", change(PASSWORD, PASSWORD)).statusCode()).isEqualTo(400);

		assertThat(ana.put("/api/me/password", change(PASSWORD, "nova senha bem longa")).statusCode()).isEqualTo(204);

		assertThat(ana.get("/api/me").statusCode()).isEqualTo(200);
		assertThat(phone.get("/api/me").statusCode()).isEqualTo(401);
		assertThat(login(new ApiClient(port).fetchCsrf(), username, PASSWORD).statusCode()).isEqualTo(401);
		assertThat(login(new ApiClient(port).fetchCsrf(), username, "nova senha bem longa").statusCode())
			.isEqualTo(200);
	}

	@Test
	void peopleEndTheirOtherSessions() {
		ApiClient laptop = new ApiClient(port).fetchCsrf();
		login(laptop, username, PASSWORD);

		assertThat(ana.delete("/api/me/sessions").statusCode()).isEqualTo(204);

		assertThat(ana.get("/api/me").statusCode()).isEqualTo(200);
		assertThat(laptop.get("/api/me").statusCode()).isEqualTo(401);
		assertThat(new ApiClient(port).fetchCsrf().delete("/api/me/sessions").statusCode()).isEqualTo(401);
	}

	private static HttpResponse<String> login(ApiClient client, String username, String password) {
		return client.post("/api/auth/login", """
				{"email":"%s@example.com","password":"%s"}""".formatted(username, password));
	}

	private static String change(String current, String next) {
		return """
				{"currentPassword":"%s","newPassword":"%s"}""".formatted(current, next);
	}

}
