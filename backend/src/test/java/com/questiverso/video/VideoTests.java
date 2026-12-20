package com.questiverso.video;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeAll;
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
class VideoTests {

	private static byte[] sample;

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private VideoProcessor processor;

	@BeforeAll
	static void makeSample() throws IOException, InterruptedException {
		Path file = Files.createTempFile("qv-sample", ".mp4");
		Process process = new ProcessBuilder("ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc=size=1920x1080:rate=24:duration=3",
				"-f", "lavfi", "-i", "sine=frequency=440:duration=3", "-shortest", "-c:v", "libx264", "-preset", "ultrafast",
				"-c:a", "aac", "-metadata", "location=+48.8577+002.2950/", file.toString())
			.redirectErrorStream(true)
			.redirectOutput(ProcessBuilder.Redirect.DISCARD)
			.start();
		sample = process.waitFor(60, TimeUnit.SECONDS) && process.exitValue() == 0 ? Files.readAllBytes(file) : null;
		Files.deleteIfExists(file);
	}

	@Test
	void aVideoIsSentConvertedAndPlayedInAQuest() {
		assumeTrue(sample != null && processor.installed(), "ffmpeg is needed for this test");
		ApiClient ana = ApiClient.loggedIn(port, name());
		assertThat(JsonPath.<Boolean>read(ana.get("/api/videos/config").body(), "$.enabled")).isTrue();

		HttpResponse<String> created = ana.post("/api/videos", """
				{"contentType":"video/mp4","size":%d}""".formatted(sample.length));
		assertThat(created.statusCode()).isEqualTo(201);
		String id = JsonPath.read(created.body(), "$.id");
		String url = JsonPath.read(created.body(), "$.url");
		assertThat(JsonPath.<Boolean>read(created.body(), "$.direct")).isFalse();
		assertThat(ana.putBytes(url, "video/mp4", sample).statusCode()).isEqualTo(204);
		assertThat(ana.putBytes(url, "video/mp4", sample).statusCode()).as("the file is sent only once").isIn(204, 409);

		String processing = ana.post("/api/videos/" + id + "/complete", "{}").body();
		assertThat(JsonPath.<String>read(processing, "$.status")).isIn("processing", "ready");
		String ready = waitUntilReady(ana, id);
		assertThat(JsonPath.<Integer>read(ready, "$.width")).isEqualTo(1280);
		assertThat(JsonPath.<Integer>read(ready, "$.height")).isEqualTo(720);
		assertThat(JsonPath.<Integer>read(ready, "$.durationMs")).isBetween(2500, 3500);

		HttpResponse<String> captions = ana.put("/api/videos/" + id + "/captions", """
				{"text":"1\\n00:00:00,000 --> 00:00:02,000\\nOlá, tempo!\\n"}""");
		assertThat(captions.statusCode()).isEqualTo(200);
		assertThat(ana.put("/api/videos/" + id + "/captions", """
				{"text":"isto não é legenda"}""").statusCode()).isEqualTo(400);

		ApiClient stranger = new ApiClient(port);
		assertThat(stranger.getBytes("/api/videos/" + id + "/stream").statusCode()).as("not public before the quest").isEqualTo(404);

		HttpResponse<String> both = ana.post("/api/quests", """
				{"title":"O tempo passa igual para todo mundo?","type":"how_why","areas":["materia"],
				 "videoId":"%s","imageId":"%s"}""".formatted(id, UUID.randomUUID()));
		assertThat(both.statusCode()).isEqualTo(400);
		HttpResponse<String> quest = ana.post("/api/quests", """
				{"title":"O tempo passa igual para todo mundo?","type":"how_why","areas":["materia"],"videoId":"%s"}""".formatted(id));
		assertThat(quest.statusCode()).isEqualTo(201);
		assertThat(JsonPath.<String>read(quest.body(), "$.video.src")).isEqualTo("/api/videos/" + id + "/stream");
		assertThat(JsonPath.<String>read(quest.body(), "$.video.captions")).isEqualTo("/api/videos/" + id + "/captions");

		HttpResponse<byte[]> whole = stranger.getBytes("/api/videos/" + id + "/stream");
		assertThat(whole.statusCode()).isEqualTo(200);
		assertThat(whole.headers().firstValue("Accept-Ranges")).hasValue("bytes");
		HttpResponse<byte[]> part = stranger.getBytes("/api/videos/" + id + "/stream", "Range", "bytes=0-99");
		assertThat(part.statusCode()).isEqualTo(206);
		assertThat(part.body()).hasSize(100);
		assertThat(part.headers().firstValue("Content-Range")).hasValue("bytes 0-99/" + whole.body().length);
		assertThat(new String(whole.body(), java.nio.charset.StandardCharsets.ISO_8859_1)).doesNotContain("+48.8577");
		assertThat(stranger.getBytes("/api/videos/" + id + "/poster").headers().firstValue("Content-Type")).hasValue("image/jpeg");
		assertThat(stranger.get("/api/videos/" + id + "/captions").body()).startsWith("WEBVTT").contains("00:00:00.000 --> 00:00:02.000");

		assertThat(jdbc.sql("SELECT original_key IS NULL FROM videos WHERE id = ?::uuid").param(id).query(Boolean.class).single()).isTrue();
	}

	@Test
	void limitsAndOwnershipAreChecked() {
		assumeTrue(processor.installed(), "ffmpeg is needed for this test");
		ApiClient ana = ApiClient.loggedIn(port, name());
		ApiClient bia = ApiClient.loggedIn(port, name());
		assertThat(ana.post("/api/videos", """
				{"contentType":"video/mp4","size":%d}""".formatted(VideoService.MAX_BYTES + 1)).statusCode()).isEqualTo(413);
		assertThat(ana.post("/api/videos", """
				{"contentType":"image/gif","size":10}""").statusCode()).isEqualTo(400);

		String id = JsonPath.read(ana.post("/api/videos", """
				{"contentType":"video/mp4","size":10}""").body(), "$.id");
		assertThat(bia.putBytes("/api/videos/" + id + "/file", "video/mp4", new byte[10]).statusCode()).isEqualTo(403);
		assertThat(ana.putBytes("/api/videos/" + id + "/file", "video/mp4", new byte[20]).statusCode()).isEqualTo(413);
		assertThat(ana.post("/api/videos/" + id + "/complete", "{}").statusCode()).isEqualTo(400);

		assertThat(ana.putBytes("/api/videos/" + id + "/file", "video/mp4", "não é vídeo".getBytes(java.nio.charset.StandardCharsets.UTF_8)).statusCode())
			.isIn(400, 413);
		byte[] notVideo = "nada de video".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
		String broken = JsonPath.read(ana.post("/api/videos", """
				{"contentType":"video/mp4","size":%d}""".formatted(notVideo.length)).body(), "$.id");
		assertThat(ana.putBytes("/api/videos/" + broken + "/file", "video/mp4", notVideo).statusCode()).isEqualTo(204);
		ana.post("/api/videos/" + broken + "/complete", "{}");
		long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
		String status = "";
		while (System.nanoTime() < deadline && !status.equals("failed")) {
			status = JsonPath.read(ana.get("/api/videos/" + broken).body(), "$.status");
			sleep();
		}
		assertThat(status).isEqualTo("failed");
		assertThat(ana.post("/api/quests", """
				{"title":"Um vídeo quebrado pode virar quest?","type":"how_why","areas":["materia"],"videoId":"%s"}""".formatted(broken))
			.statusCode()).isEqualTo(400);
		assertThat(bia.get("/api/videos/" + broken).statusCode()).isEqualTo(404);
	}

	private static String waitUntilReady(ApiClient client, String id) {
		long deadline = System.nanoTime() + Duration.ofSeconds(90).toNanos();
		while (System.nanoTime() < deadline) {
			String body = client.get("/api/videos/" + id).body();
			String status = JsonPath.read(body, "$.status");
			if (status.equals("ready")) {
				return body;
			}
			assertThat(status).as(body).isNotEqualTo("failed");
			sleep();
		}
		throw new AssertionError("The video was not ready in time");
	}

	private static void sleep() {
		try {
			Thread.sleep(300);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	private static String name() {
		return "v" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

}
