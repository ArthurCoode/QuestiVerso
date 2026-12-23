package com.questiverso.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.jayway.jsonpath.JsonPath;
import com.questiverso.RecordingMailer;
import com.questiverso.TestcontainersConfiguration;
import com.questiverso.mail.Mail;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = { "questiverso.email.verification-required=true", "questiverso.site-url=https://questiverso.test" })
class EmailFlowTests {

	private static final String QUEST = """
			{"title":"Por que o tempo parece passar mais rápido?","type":"how_why","areas":["tempo"]}""";

	@LocalServerPort
	private int port;

	@Autowired
	private RecordingMailer mailer;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void newPeopleConfirmTheirEmailBeforePublishing() {
		String name = unique();
		String email = name + "@example.com";
		ApiClient ana = ApiClient.loggedIn(port, name);

		Mail welcome = mailer.last(email).orElseThrow();
		assertThat(welcome.subject()).isEqualTo("Confirme seu e-mail no QuestiVerso");
		assertThat(welcome.text()).contains("Olá, Ana!").contains("https://questiverso.test/confirmar-email?codigo=");
		assertThat(welcome.html()).contains("Confirmar meu e-mail").doesNotContain("<script");
		String code = mailer.lastCode(email).orElseThrow();
		assertThat(jdbc.sql("SELECT count(*) FROM email_tokens WHERE token_hash = ?").param(code).query(Long.class).single())
			.as("only the hash of the code is stored")
			.isZero();

		assertThat(JsonPath.<Boolean>read(ana.get("/api/me").body(), "$.emailVerified")).isFalse();
		HttpResponse<String> refused = ana.post("/api/quests", QUEST);
		assertThat(refused.statusCode()).isEqualTo(403);
		assertThat(JsonPath.<String>read(refused.body(), "$.detail")).startsWith("Confirme seu e-mail para publicar");
		assertThat(ana.get("/api/feed").statusCode()).isEqualTo(200);
		String biaName = unique();
		ApiClient.loggedIn(port, biaName);
		assertThat(ana.put("/api/users/" + biaName + "/follow").statusCode())
			.as("following does not need a confirmed email")
			.isEqualTo(200);
		assertThat(ana.put("/api/contributions/" + UUID.randomUUID() + "/reaction").statusCode())
			.as("reacting does not need a confirmed email, so a missing answer is simply not found")
			.isEqualTo(404);

		assertThat(ana.post("/api/me/email/verification", "{}").statusCode()).isEqualTo(204);
		String newest = mailer.lastCode(email).orElseThrow();
		assertThat(newest).isNotEqualTo(code);
		assertThat(new ApiClient(port).fetchCsrf().post("/api/auth/email/verify", "{\"token\":\"%s\"}".formatted(code)).statusCode())
			.as("asking for a new email cancels the previous link")
			.isEqualTo(400);

		ApiClient otherDevice = new ApiClient(port).fetchCsrf();
		assertThat(otherDevice.post("/api/auth/email/verify", "{\"token\":\"%s\"}".formatted(newest)).statusCode()).isEqualTo(204);
		HttpResponse<String> again = otherDevice.post("/api/auth/email/verify", "{\"token\":\"%s\"}".formatted(newest));
		assertThat(again.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<String>read(again.body(), "$.errors.token")).contains("expirou ou já foi usado");

		assertThat(JsonPath.<Boolean>read(ana.get("/api/me").body(), "$.emailVerified")).isTrue();
		assertThat(ana.post("/api/quests", QUEST).statusCode()).isEqualTo(201);
	}

	@Test
	void resendingTheConfirmationIsLimited() {
		String name = unique();
		ApiClient ana = ApiClient.loggedIn(port, name);
		for (int i = 0; i < EmailVerificationService.RESENDS_PER_HOUR; i++) {
			assertThat(ana.post("/api/me/email/verification", "{}").statusCode()).isEqualTo(204);
		}
		assertThat(ana.post("/api/me/email/verification", "{}").statusCode()).isEqualTo(429);
	}

	@Test
	void peopleWhoForgotTheirPasswordChooseANewOneByEmail() {
		String name = unique();
		String email = name + "@example.com";
		ApiClient oldSession = ApiClient.loggedIn(port, name);
		ApiClient visitor = new ApiClient(port).fetchCsrf();

		assertThat(visitor.post("/api/auth/password/forgot", "{\"email\":\"ninguem-%s@example.com\"}".formatted(name)).statusCode())
			.as("unknown addresses get the same answer")
			.isEqualTo(204);
		assertThat(mailer.to("ninguem-" + name + "@example.com")).isEmpty();

		assertThat(visitor.post("/api/auth/password/forgot", "{\"email\":\"%s\"}".formatted(email.toUpperCase())).statusCode())
			.isEqualTo(204);
		Mail reset = mailer.last(email).orElseThrow();
		assertThat(reset.subject()).isEqualTo("Crie uma nova senha no QuestiVerso");
		String code = mailer.lastCode(email).orElseThrow();

		HttpResponse<String> shortPassword = visitor.post("/api/auth/password/reset",
				"{\"token\":\"%s\",\"newPassword\":\"curta\"}".formatted(code));
		assertThat(shortPassword.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<String>read(shortPassword.body(), "$.errors.newPassword")).contains("10 caracteres");

		assertThat(visitor.post("/api/auth/password/reset", "{\"token\":\"%s\",\"newPassword\":\"outra senha bem longa\"}".formatted(code))
			.statusCode()).isEqualTo(204);
		assertThat(mailer.last(email).orElseThrow().subject()).isEqualTo("Sua senha do QuestiVerso foi trocada");
		assertThat(visitor.post("/api/auth/password/reset", "{\"token\":\"%s\",\"newPassword\":\"mais uma senha longa\"}".formatted(code))
			.statusCode()).as("a link works once").isEqualTo(400);

		assertThat(oldSession.get("/api/me").statusCode()).as("every session ends").isEqualTo(401);
		ApiClient fresh = new ApiClient(port).fetchCsrf();
		assertThat(fresh.post("/api/auth/login", "{\"email\":\"%s\",\"password\":\"uma senha bem longa\"}".formatted(email)).statusCode())
			.isEqualTo(401);
		HttpResponse<String> login = fresh.post("/api/auth/login",
				"{\"email\":\"%s\",\"password\":\"outra senha bem longa\"}".formatted(email));
		assertThat(login.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<Boolean>read(login.body(), "$.emailVerified")).as("opening the link proves the inbox").isTrue();
	}

	@Test
	void aResetLinkExpiresAfterAnHour() {
		String name = unique();
		String email = name + "@example.com";
		ApiClient.loggedIn(port, name);
		ApiClient visitor = new ApiClient(port).fetchCsrf();
		visitor.post("/api/auth/password/forgot", "{\"email\":\"%s\"}".formatted(email));
		String code = mailer.lastCode(email).orElseThrow();
		jdbc.sql("""
				UPDATE email_tokens SET expires_at = now() - interval '1 minute'
				WHERE user_id = (SELECT id FROM users WHERE username = ?) AND purpose = 'reset_password'
				""").param(name).update();
		assertThat(visitor.post("/api/auth/password/reset", "{\"token\":\"%s\",\"newPassword\":\"outra senha bem longa\"}".formatted(code))
			.statusCode()).isEqualTo(400);
	}

	@Test
	void askingForManyResetLinksForOneAddressSendsOnlyAFew() {
		String name = unique();
		String email = name + "@example.com";
		ApiClient.loggedIn(port, name);
		ApiClient visitor = new ApiClient(port).fetchCsrf();
		for (int i = 0; i < 6; i++) {
			assertThat(visitor.post("/api/auth/password/forgot", "{\"email\":\"%s\"}".formatted(email)).statusCode()).isEqualTo(204);
		}
		assertThat(mailer.to(email).stream().filter(mail -> mail.subject().startsWith("Crie uma nova senha")))
			.hasSize(PasswordResetService.PER_EMAIL);
	}

	@Test
	void changingThePasswordSendsANotice() {
		String name = unique();
		ApiClient ana = ApiClient.loggedIn(port, name);
		assertThat(ana.put("/api/me/password", """
				{"currentPassword":"uma senha bem longa","newPassword":"uma senha nova e longa"}""").statusCode()).isEqualTo(204);
		assertThat(mailer.last(name + "@example.com").orElseThrow().subject()).isEqualTo("Sua senha do QuestiVerso foi trocada");
	}

	private static String unique() {
		return "e" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

}
