package com.questiverso.settings;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.jayway.jsonpath.JsonPath;
import com.questiverso.TestcontainersConfiguration;
import com.questiverso.auth.ApiClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class SettingsTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@AfterEach
	void restoreDefaults() {
		jdbc.sql("DELETE FROM site_setting_changes").update();
	}

	@Test
	void onlyTheAdministrationChangesTheSwitchesAndEveryChangeIsRecorded() {
		ApiClient admin = admin();
		ApiClient moderator = ApiClient.loggedIn(port, name());
		jdbc.sql("UPDATE users SET role = 'moderator' WHERE id = ?").param(idOf(moderator)).update();

		assertThat(moderator.get("/api/mod/settings").statusCode()).isEqualTo(403);
		assertThat(moderator.put("/api/mod/settings/registration", "{\"enabled\":false}").statusCode()).isEqualTo(403);
		assertThat(admin.put("/api/mod/settings/nada", "{\"enabled\":false}").statusCode()).isEqualTo(404);

		assertThat(JsonPath.<List<String>>read(admin.get("/api/mod/settings").body(), "$[*].key"))
			.containsExactly("labs", "registration", "videos", "review_media");
		String changed = admin.put("/api/mod/settings/registration", "{\"enabled\":false}").body();
		assertThat(JsonPath.<Boolean>read(changed, "$[1].enabled")).isFalse();
		assertThat(JsonPath.<String>read(changed, "$[1].changedBy.id")).isEqualTo(idOf(admin).toString());
		assertThat(jdbc.sql("SELECT count(*) FROM site_setting_changes").query(Long.class).single()).isEqualTo(1);
	}

	@Test
	void closingTheRegistrationRefusesNewAccounts() {
		admin().put("/api/mod/settings/registration", "{\"enabled\":false}");
		ApiClient visitor = new ApiClient(port).fetchCsrf();

		assertThat(JsonPath.<Boolean>read(visitor.get("/api/auth/registration-rules").body(), "$.registrationOpen")).isFalse();
		String username = name();
		assertThat(visitor.post("/api/auth/register", """
				{"username":"%s","email":"%s@example.com","password":"uma senha bem longa","displayName":"Ana",
				 "birthDate":"1990-05-20","acceptedTerms":true}""".formatted(username, username)).statusCode()).isEqualTo(403);
	}

	@Test
	void videosCanBeTurnedOffAndEveryImageCanWaitForReview() throws IOException {
		ApiClient admin = admin();
		ApiClient ana = ApiClient.loggedIn(port, name());

		admin.put("/api/mod/settings/videos", "{\"enabled\":false}");
		assertThat(JsonPath.<Boolean>read(ana.get("/api/videos/config").body(), "$.enabled")).isFalse();
		assertThat(ana.post("/api/videos", "{\"contentType\":\"video/mp4\",\"size\":1000}").statusCode()).isEqualTo(503);

		String first = JsonPath.read(ana.upload("/api/media?purpose=quest", "image/png", png()).body(), "$.id");
		assertThat(reviewOf(first)).isEqualTo("approved");
		admin.put("/api/mod/settings/review_media", "{\"enabled\":true}");
		String second = JsonPath.read(ana.upload("/api/media?purpose=quest", "image/png", png()).body(), "$.id");
		assertThat(reviewOf(second)).isEqualTo("pending");
	}

	private String reviewOf(String mediaId) {
		return jdbc.sql("SELECT review_status FROM media WHERE id = ?").param(UUID.fromString(mediaId)).query(String.class).single();
	}

	private ApiClient admin() {
		ApiClient admin = ApiClient.loggedIn(port, name());
		jdbc.sql("UPDATE users SET role = 'admin' WHERE id = ?").param(idOf(admin)).update();
		return admin;
	}

	private static UUID idOf(ApiClient client) {
		return UUID.fromString(JsonPath.read(client.get("/api/me").body(), "$.id"));
	}

	private static byte[] png() throws IOException {
		BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
		for (int x = 0; x < 400; x++) {
			image.setRGB(x, x % 300, (int) (Math.random() * 0xFFFFFF));
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, "png", out);
		return out.toByteArray();
	}

	private static String name() {
		return "s_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

}
