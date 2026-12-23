package com.questiverso.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import com.jayway.jsonpath.JsonPath;
import com.questiverso.TestcontainersConfiguration;
import com.questiverso.auth.ApiClient;

@Testcontainers
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class StorageTests {

	@Container
	static final GenericContainer<?> s3 = new GenericContainer<>("adobe/s3mock:latest")
		.withExposedPorts(9090)
		.waitingFor(Wait.forListeningPort().withStartupTimeout(Duration.ofMinutes(2)));

	@DynamicPropertySource
	static void storage(DynamicPropertyRegistry registry) {
		registry.add("questiverso.storage.s3.endpoint", () -> "http://" + s3.getHost() + ":" + s3.getMappedPort(9090));
		registry.add("questiverso.storage.s3.bucket", () -> "questiverso-test");
		registry.add("questiverso.storage.s3.access-key", () -> "questiverso");
		registry.add("questiverso.storage.s3.secret-key", () -> "questiverso-secret");
		registry.add("questiverso.storage.s3.region", () -> "us-east-1");
		registry.add("questiverso.storage.s3.create-bucket", () -> "true");
		registry.add("questiverso.backup.bucket", () -> "questiverso-backups");
	}

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private BlobStore store;

	@Autowired
	private StorageJobs jobs;

	@Autowired
	private S3Clients clients;

	@Autowired
	private BackupWatch backups;

	@Test
	void theMonitorKnowsHowOldTheLatestBackupIs() {
		S3Client client = clients.client();
		client.createBucket(CreateBucketRequest.builder().bucket("questiverso-backups").build());
		backups.refresh(Clock.systemUTC());
		assertThat(backups.ageMinutes()).isEqualTo(-1);

		client.putObject(PutObjectRequest.builder().bucket("questiverso-backups").key("postgres/2026-12-21.dump").build(),
				RequestBody.fromBytes(new byte[] { 1, 2, 3 }));
		client.putObject(PutObjectRequest.builder().bucket("questiverso-backups").key("outra-pasta/x").build(),
				RequestBody.fromBytes(new byte[] { 1 }));
		backups.refresh(Clock.offset(Clock.systemUTC(), Duration.ofHours(3)));

		assertThat(backups.configured()).isTrue();
		assertThat(backups.ageMinutes()).isBetween(170L, 190L);
	}

	@Test
	void newImagesGoToTheBucketAndAreServedFromIt() {
		ApiClient ana = ApiClient.loggedIn(port, name());
		HttpResponse<String> upload = ana.upload("/api/media?purpose=avatar", "image/png", png());
		assertThat(upload.statusCode()).isEqualTo(201);
		UUID id = UUID.fromString(JsonPath.read(upload.body(), "$.id"));

		assertThat(jdbc.sql("SELECT bytes IS NULL FROM media WHERE id = ?").param(id).query(Boolean.class).single()).isTrue();
		assertThat(jdbc.sql("SELECT storage_key FROM media WHERE id = ?").param(id).query(String.class).single())
			.isEqualTo("images/" + id + ".jpg");
		assertThat(store.read("images/" + id + ".jpg")).isPresent();

		HttpResponse<byte[]> served = ana.getBytes("/api/media/" + id);
		assertThat(served.statusCode()).isEqualTo(302);
		assertThat(served.headers().firstValue("Cache-Control").orElseThrow()).contains("private").contains("max-age=");
		String link = served.headers().firstValue("Location").orElseThrow();
		assertThat(link).contains("/questiverso-test/images/" + id + ".jpg").contains("X-Amz-Signature=")
			.contains("X-Amz-Expires=3600");
		assertThat(ana.getBytes("/api/media/" + id).headers().firstValue("Location")).hasValue(link);
		assertThat(follow(link)).isEqualTo(store.read("images/" + id + ".jpg").orElseThrow());
	}

	@Test
	void videosAndPostersAreServedFromTheBucketOnlyToWhoCanSeeThem() {
		String username = name();
		ApiClient ana = ApiClient.loggedIn(port, username);
		UUID owner = jdbc.sql("SELECT id FROM users WHERE username = ?").param(username).query(UUID.class).single();
		UUID id = UUID.randomUUID();
		store.put("videos/" + id + "/video.mp4", new byte[] { 1, 2, 3, 4 }, "video/mp4");
		store.put("videos/" + id + "/poster.jpg", new byte[] { 9, 8, 7 }, "image/jpeg");
		jdbc.sql("""
				INSERT INTO videos (id, owner_id, status, content_type, declared_bytes, video_key, poster_key, size_bytes, ready_at)
				VALUES (?, ?, 'ready', 'video/mp4', 4, ?, ?, 4, now())
				""").params(id, owner, "videos/" + id + "/video.mp4", "videos/" + id + "/poster.jpg").update();

		HttpResponse<byte[]> stream = ana.getBytes("/api/videos/" + id + "/stream");
		assertThat(stream.statusCode()).isEqualTo(302);
		assertThat(stream.headers().firstValue("Cache-Control").orElseThrow()).contains("private");
		assertThat(follow(stream.headers().firstValue("Location").orElseThrow())).containsExactly(1, 2, 3, 4);

		HttpResponse<byte[]> poster = ana.getBytes("/api/videos/" + id + "/poster");
		assertThat(poster.statusCode()).isEqualTo(302);
		assertThat(follow(poster.headers().firstValue("Location").orElseThrow())).containsExactly(9, 8, 7);

		assertThat(new ApiClient(port).getBytes("/api/videos/" + id + "/stream").statusCode()).isEqualTo(404);
		assertThat(new ApiClient(port).getBytes("/api/videos/" + id + "/poster").statusCode()).isEqualTo(404);
	}

	@Test
	void imagesKeptInTheDatabaseMoveToTheBucketAndDeletedOnesLeaveIt() {
		ApiClient ana = ApiClient.loggedIn(port, name());
		UUID owner = jdbc.sql("SELECT id FROM users WHERE username = (SELECT username FROM users ORDER BY created_at DESC LIMIT 1)")
			.query(UUID.class)
			.single();
		byte[] legacy = new byte[] { (byte) 0xFF, (byte) 0xD8, 1, 2, 3 };
		UUID id = jdbc.sql("""
				INSERT INTO media (owner_id, purpose, content_type, width, height, bytes, size_bytes)
				VALUES (?, 'avatar', 'image/jpeg', 10, 10, ?, 5) RETURNING id
				""").params(owner, legacy).query(UUID.class).single();
		jdbc.sql("UPDATE users SET avatar_id = ? WHERE id = ?").params(id, owner).update();

		while (jobs.moveImages() > 0) {
		}
		assertThat(jdbc.sql("SELECT bytes IS NULL AND storage_key IS NOT NULL FROM media WHERE id = ?").param(id)
			.query(Boolean.class).single()).isTrue();
		assertThat(follow(ana.getBytes("/api/media/" + id).headers().firstValue("Location").orElseThrow())).isEqualTo(legacy);

		jdbc.sql("UPDATE users SET avatar_id = NULL WHERE id = ?").param(owner).update();
		jdbc.sql("DELETE FROM media WHERE id = ?").param(id).update();
		assertThat(jdbc.sql("SELECT count(*) FROM media_trash WHERE storage_key = ?").param(StorageJobs.imageKey(id))
			.query(Integer.class).single()).isEqualTo(1);
		jobs.emptyTrash();
		assertThat(store.read(StorageJobs.imageKey(id))).isEmpty();
		assertThat(jdbc.sql("SELECT count(*) FROM media_trash").query(Integer.class).single()).isZero();
	}

	private static byte[] png() {
		BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(new Color(40, 120, 200));
		graphics.fillRect(0, 0, 200, 300);
		graphics.dispose();
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try {
			ImageIO.write(image, "png", bytes);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return bytes.toByteArray();
	}

	private static String name() {
		return "s" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

	private static byte[] follow(String link) {
		try {
			HttpResponse<byte[]> response = HttpClient.newHttpClient()
				.send(HttpRequest.newBuilder(URI.create(link)).build(), HttpResponse.BodyHandlers.ofByteArray());
			assertThat(response.statusCode()).isEqualTo(200);
			return response.body();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

}
