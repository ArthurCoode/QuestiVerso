package com.questiverso.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.jayway.jsonpath.JsonPath;
import com.questiverso.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class AuthenticationTests {

	private static final String PASSWORD = "uma senha bem longa";

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private AccountStatuses statuses;

	private ApiClient client;

	private String username;

	private String email;

	@BeforeEach
	void setUp() {
		client = new ApiClient(port).fetchCsrf();
		username = "u_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
		email = username + "@example.com";
	}

	@Test
	void registersLogsInAndLogsOut() {
		HttpResponse<String> registered = register(username, email, PASSWORD, "1990-05-20");
		assertThat(registered.statusCode()).isEqualTo(201);
		assertThat(registered.body()).contains(username).doesNotContainIgnoringCase("password");
		assertThat(client.get("/api/me").statusCode()).as("registering does not log in").isEqualTo(401);

		assertThat(login(email, PASSWORD).statusCode()).isEqualTo(200);
		HttpResponse<String> me = client.get("/api/me");
		assertThat(me.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<String>read(me.body(), "$.email")).isEqualTo(email);

		assertThat(client.fetchCsrf().post("/api/auth/logout", "").statusCode()).isEqualTo(204);
		assertThat(client.get("/api/me").statusCode()).isEqualTo(401);
	}

	@Test
	void storesThePasswordHashedAndIgnoresARoleSentByTheClient() {
		HttpResponse<String> response = client.post("/api/auth/register", """
				{"username":"%s","email":"%s","password":"%s","displayName":"Ana","birthDate":"1990-05-20","role":"admin",
				 "acceptedTerms":true}
				""".formatted(username, email, PASSWORD));

		assertThat(response.statusCode()).isEqualTo(201);
		assertThat(column("password_hash")).startsWith("{bcrypt}").doesNotContain(PASSWORD);
		assertThat(column("role")).isEqualTo("user");
	}

	@Test
	void loginChangesTheSessionIdAndTheCsrfToken() {
		register(username, email, PASSWORD, "1990-05-20");
		String sessionBefore = client.sessionCookie();

		assertThat(login(email, PASSWORD).statusCode()).isEqualTo(200);

		assertThat(client.sessionCookie()).isNotNull().isNotEqualTo(sessionBefore);
		assertThat(client.post("/api/auth/logout", "").statusCode()).as("old CSRF token").isEqualTo(403);
	}

	@Test
	void emailIsCaseInsensitive() {
		register(username, email.toUpperCase(), PASSWORD, "1990-05-20");

		assertThat(login(email, PASSWORD).statusCode()).isEqualTo(200);
	}

	@Test
	void unknownEmailAndWrongPasswordGiveTheSameAnswer() {
		register(username, email, PASSWORD, "1990-05-20");

		HttpResponse<String> wrongPassword = login(email, "senha errada");
		HttpResponse<String> unknownEmail = login("ninguem-" + email, PASSWORD);

		assertThat(wrongPassword.statusCode()).isEqualTo(401);
		assertThat(unknownEmail.statusCode()).isEqualTo(401);
		assertThat(unknownEmail.body()).isEqualTo(wrongPassword.body()).contains("E-mail ou senha inválidos");
	}

	@Test
	void rejectsDuplicatesIgnoringCase() {
		register(username, email, PASSWORD, "1990-05-20");

		HttpResponse<String> sameUsername = register(username.toUpperCase(), "outro-" + email, PASSWORD, "1990-05-20");
		HttpResponse<String> sameEmail = register(username + "x", email.toUpperCase(), PASSWORD, "1990-05-20");

		assertThat(sameUsername.statusCode()).isEqualTo(409);
		assertThat(errorFor(sameUsername, "username")).isNotNull();
		assertThat(sameEmail.statusCode()).isEqualTo(409);
		assertThat(errorFor(sameEmail, "email")).isNotNull();
	}

	@ParameterizedTest
	@CsvSource(textBlock = """
			username,    ab,          a@example.com, uma senha longa, Ana,         1990-05-20
			username,    com espaço,  a@example.com, uma senha longa, Ana,         1990-05-20
			email,       usuario_ok,  sem-arroba,    uma senha longa, Ana,         1990-05-20
			password,    usuario_ok,  a@example.com, curta,           Ana,         1990-05-20
			displayName, usuario_ok,  a@example.com, uma senha longa, '   ',       1990-05-20
			displayName, usuario_ok,  a@example.com, uma senha longa, Ana\\u0000,  1990-05-20
			""")
	void rejectsInvalidFields(String field, String username, String email, String password, String displayName,
			String birthDate) {
		HttpResponse<String> response = client.post("/api/auth/register", """
				{"username":"%s","email":"%s","password":"%s","displayName":"%s","birthDate":"%s","acceptedTerms":true}
				""".formatted(username, email, password, displayName, birthDate));

		assertThat(response.statusCode()).isEqualTo(400);
		assertThat(errorFor(response, field)).isNotNull();
	}

	@Test
	void rejectsAPasswordLongerThanBcryptSupports() {
		HttpResponse<String> response = register(username, email, "ã".repeat(37), "1990-05-20");

		assertThat(response.statusCode()).isEqualTo(400);
		assertThat(errorFor(response, "password")).isNotNull();
	}

	@Test
	void acceptsOnlyAdults() {
		LocalDate turns18Today = LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusYears(18);

		HttpResponse<String> minor = register(username, email, PASSWORD, turns18Today.plusDays(1).toString());
		assertThat(minor.statusCode()).isEqualTo(400);
		assertThat(errorFor(minor, "birthDate")).isNotNull();

		assertThat(register(username, email, PASSWORD, turns18Today.toString()).statusCode()).isEqualTo(201);
	}

	@Test
	void suspensionBlocksLoginAndEndsTheOpenSession() {
		register(username, email, PASSWORD, "1990-05-20");
		login(email, PASSWORD);
		suspendUntil("now() + interval '1 day'");

		assertThat(client.get("/api/me").statusCode()).as("open session").isEqualTo(403);
		assertThat(client.get("/api/me").statusCode()).as("session is gone").isEqualTo(401);

		client.fetchCsrf();
		assertThat(login(email, PASSWORD).statusCode()).isEqualTo(403);
		assertThat(login(email, "senha errada").statusCode()).as("does not reveal the suspension").isEqualTo(401);

		suspendUntil("now() - interval '1 second'");
		assertThat(login(email, PASSWORD).statusCode()).as("expired suspension").isEqualTo(200);
	}

	@Test
	void requiresTheCsrfToken() {
		HttpResponse<String> response = new ApiClient(port).post("/api/auth/login", """
				{"email":"%s","password":"%s"}""".formatted(email, PASSWORD));

		assertThat(response.statusCode()).isEqualTo(403);
		assertThat(response.body()).contains("CSRF");
	}

	@Test
	void requiresLoginForEverythingElse() {
		assertThat(client.get("/api/me").statusCode()).isEqualTo(401);
		assertThat(client.get("/qualquer-outra-rota").statusCode()).isEqualTo(401);
	}

	@Test
	void malformedJsonIsAClientError() {
		assertThat(client.post("/api/auth/register", "{").statusCode()).isEqualTo(400);
		assertThat(register(username, email, PASSWORD, "20/05/1990").statusCode()).isEqualTo(400);
	}

	private HttpResponse<String> register(String username, String email, String password, String birthDate) {
		return client.post("/api/auth/register", """
				{"username":"%s","email":"%s","password":"%s","displayName":"Ana","birthDate":"%s","acceptedTerms":true}
				""".formatted(username, email, password, birthDate));
	}

	private HttpResponse<String> login(String email, String password) {
		return client.post("/api/auth/login", """
				{"email":"%s","password":"%s"}""".formatted(email, password));
	}

	private void suspendUntil(String sqlExpression) {
		jdbc.sql("UPDATE users SET suspended_until = " + sqlExpression + " WHERE email = ?").param(email).update();
		statuses.forgetAll();
	}

	private String column(String name) {
		return jdbc.sql("SELECT " + name + " FROM users WHERE email = ?").param(email).query(String.class).single();
	}

	private static String errorFor(HttpResponse<String> response, String field) {
		return JsonPath.read(response.body(), "$.errors." + field);
	}

}
