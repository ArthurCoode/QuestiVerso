package com.questiverso.media;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.jayway.jsonpath.JsonPath;
import com.questiverso.TestcontainersConfiguration;
import com.questiverso.auth.ApiClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class MediaTests {

	private static final String SECRET = "GPS-LAT-23.55-LNG-46.63";

	@LocalServerPort
	private int port;

	private ApiClient visitor;

	private String anaName;

	private ApiClient ana;

	private ApiClient bia;

	@BeforeEach
	void setUp() {
		visitor = new ApiClient(port).fetchCsrf();
		anaName = "m" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
		ana = ApiClient.loggedIn(port, anaName);
		bia = ApiClient.loggedIn(port, "m" + UUID.randomUUID().toString().substring(0, 12).replace("-", ""));
	}

	@Test
	void imagesAreShrunkAndRewrittenWithoutTheirMetadata() {
		HttpResponse<String> upload = ana.upload("/api/media?purpose=quest", "image/jpeg",
				withComment(image("jpg", 3000, 2000, false), SECRET));

		assertThat(upload.statusCode()).isEqualTo(201);
		assertThat(JsonPath.<Integer>read(upload.body(), "$.width")).isEqualTo(1600);
		assertThat(JsonPath.<Integer>read(upload.body(), "$.height")).isEqualTo(1067);
		HttpResponse<byte[]> stored = ana.getBytes(JsonPath.read(upload.body(), "$.url"));
		assertThat(stored.statusCode()).isEqualTo(200);
		assertThat(stored.headers().firstValue("Content-Type")).hasValue("image/jpeg");
		assertThat(Arrays.copyOf(stored.body(), 2)).containsExactly(0xFF, 0xD8);
		assertThat(new String(stored.body(), StandardCharsets.ISO_8859_1)).doesNotContain(SECRET);

		HttpResponse<String> avatar = ana.upload("/api/media?purpose=avatar", "image/png", image("png", 900, 600, true));
		assertThat(JsonPath.<Integer>read(avatar.body(), "$.width")).isEqualTo(512);
		assertThat(JsonPath.<Integer>read(avatar.body(), "$.height")).isEqualTo(512);
	}

	@Test
	void onlyRealImagesOfAllowedSizeAreAccepted() {
		HttpResponse<String> text = ana.upload("/api/media?purpose=quest", "image/png",
				"não sou imagem".getBytes(StandardCharsets.UTF_8));
		assertThat(text.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<String>read(text.body(), "$.errors.file")).contains("JPEG ou PNG");

		HttpResponse<String> gif = ana.upload("/api/media?purpose=quest", "image/gif", image("gif", 20, 20, false));
		assertThat(gif.statusCode()).isEqualTo(400);

		byte[] huge = new byte[5 * 1024 * 1024 + 1024];
		HttpResponse<String> tooBig = ana.upload("/api/media?purpose=quest", "image/jpeg", huge);
		assertThat(tooBig.statusCode()).isEqualTo(413);

		assertThat(ana.upload("/api/media?purpose=banner", "image/png", image("png", 20, 20, false)).statusCode())
			.isEqualTo(400);
		assertThat(visitor.upload("/api/media?purpose=quest", "image/png", image("png", 20, 20, false)).statusCode())
			.isEqualTo(401);
	}

	@Test
	void aQuestImageIsPublicOnlyWhileTheQuestIsVisible() {
		String image = JsonPath.read(ana.upload("/api/media?purpose=quest", "image/png", image("png", 800, 1000, false))
			.body(), "$.id");
		assertThat(visitor.getBytes("/api/media/" + image).statusCode()).isEqualTo(404);
		assertThat(ana.getBytes("/api/media/" + image).statusCode()).isEqualTo(200);

		assertThat(bia.post("/api/quests", quest("A Bia usa a imagem da Ana", image)).statusCode()).isEqualTo(400);
		HttpResponse<String> created = ana.post("/api/quests", quest("Por que o gelo boia na água?", image));
		assertThat(created.statusCode()).isEqualTo(201);
		String questId = JsonPath.read(created.body(), "$.id");
		assertThat(JsonPath.<String>read(created.body(), "$.image")).isEqualTo("/api/media/" + image);
		assertThat(JsonPath.<String>read(visitor.get("/api/quests?author=" + anaName).body(), "$.items[0].image"))
			.isEqualTo("/api/media/" + image);
		assertThat(JsonPath.<java.util.List<String>>read(visitor.get("/api/feed").body(),
				"$.items[?(@.quest.id == '%s')].quest.image".formatted(questId))).containsExactly("/api/media/" + image);
		HttpResponse<byte[]> shown = visitor.getBytes("/api/media/" + image);
		assertThat(shown.statusCode()).isEqualTo(200);
		assertThat(shown.headers().firstValue("Cache-Control").orElse("")).contains("public");

		HttpResponse<String> edited = ana.put("/api/quests/" + questId, quest("Por que o gelo boia na água?", null));
		assertThat(JsonPath.<String>read(edited.body(), "$.image")).isNull();
		assertThat(JsonPath.<String>read(edited.body(), "$.editedAt")).isNotNull();
		assertThat(visitor.getBytes("/api/media/" + image).statusCode()).isEqualTo(404);

		ana.put("/api/quests/" + questId, quest("Por que o gelo boia na água?", image));
		ana.delete("/api/quests/" + questId);
		assertThat(visitor.getBytes("/api/media/" + image).statusCode()).isEqualTo(404);
	}

	@Test
	void aQuestImageCarriesItsDescriptionAndIsCachedByItsId() {
		String image = JsonPath.read(ana.upload("/api/media?purpose=quest", "image/png", image("png", 400, 300, false))
			.body(), "$.id");
		String body = """
				{"title":"Por que o céu fica vermelho no fim da tarde?","type":"how_why","areas":["materia"],
				 "imageId":"%s","imageAlt":"  Pôr do sol alaranjado sobre o mar  "}""".formatted(image);
		HttpResponse<String> created = ana.post("/api/quests", body);
		assertThat(created.statusCode()).isEqualTo(201);
		String questId = JsonPath.read(created.body(), "$.id");
		assertThat(JsonPath.<String>read(created.body(), "$.imageAlt")).isEqualTo("Pôr do sol alaranjado sobre o mar");
		assertThat(JsonPath.<String>read(visitor.get("/api/quests?author=" + anaName).body(), "$.items[0].imageAlt"))
			.isEqualTo("Pôr do sol alaranjado sobre o mar");

		HttpResponse<byte[]> first = visitor.getBytes("/api/media/" + image);
		String etag = first.headers().firstValue("ETag").orElseThrow();
		assertThat(first.headers().firstValue("Cache-Control").orElse("")).contains("max-age=86400");
		HttpResponse<byte[]> again = visitor.getBytes("/api/media/" + image, "If-None-Match", etag);
		assertThat(again.statusCode()).isEqualTo(304);
		assertThat(again.body()).isEmpty();

		assertThat(ana.post("/api/quests", body.replace("Pôr do sol alaranjado sobre o mar", "x".repeat(301)))
			.statusCode()).isEqualTo(400);
		HttpResponse<String> withoutImage = ana.put("/api/quests/" + questId, body.replace("\"" + image + "\"", "null"));
		assertThat(JsonPath.<String>read(withoutImage.body(), "$.imageAlt")).isNull();
	}

	@Test
	void peopleChangeAndRemoveTheirPhoto() {
		String quest = JsonPath.read(ana.upload("/api/media?purpose=quest", "image/png", image("png", 50, 50, false))
			.body(), "$.id");
		assertThat(ana.put("/api/me/avatar", "{\"imageId\":\"%s\"}".formatted(quest)).statusCode()).isEqualTo(400);

		String photo = JsonPath.read(ana.upload("/api/media?purpose=avatar", "image/png", image("png", 50, 50, false))
			.body(), "$.id");
		HttpResponse<String> changed = ana.put("/api/me/avatar", "{\"imageId\":\"%s\"}".formatted(photo));
		assertThat(changed.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<String>read(changed.body(), "$.avatar")).isEqualTo("/api/media/" + photo);
		assertThat(JsonPath.<String>read(ana.get("/api/me").body(), "$.avatar")).isEqualTo("/api/media/" + photo);
		String questId = JsonPath.read(ana.post("/api/quests", quest("O que existia antes do Big Bang?", null)).body(),
				"$.id");
		assertThat(JsonPath.<String>read(visitor.get("/api/quests/" + questId).body(), "$.author.avatar"))
			.isEqualTo("/api/media/" + photo);
		assertThat(visitor.getBytes("/api/media/" + photo).statusCode()).isEqualTo(200);

		HttpResponse<String> removed = ana.delete("/api/me/avatar");
		assertThat(JsonPath.<String>read(removed.body(), "$.avatar")).isNull();
		assertThat(visitor.getBytes("/api/media/" + photo).statusCode()).isEqualTo(404);
	}

	private static String quest(String title, String imageId) {
		return """
				{"title":"%s","type":"how_why","areas":["materia"],"imageId":%s}"""
			.formatted(title, imageId == null ? "null" : "\"" + imageId + "\"");
	}

	private static byte[] image(String format, int width, int height, boolean transparent) {
		BufferedImage image = new BufferedImage(width, height,
				transparent ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(new Color(40, 120, 200, transparent ? 120 : 255));
		graphics.fillRect(0, 0, width / 2, height);
		graphics.dispose();
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try {
			ImageIO.write(image, format, bytes);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return bytes.toByteArray();
	}

	private static byte[] withComment(byte[] jpeg, String comment) {
		byte[] text = comment.getBytes(StandardCharsets.US_ASCII);
		int length = text.length + 2;
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(jpeg, 0, 2);
		out.write(0xFF);
		out.write(0xFE);
		out.write(length >> 8);
		out.write(length & 0xFF);
		out.writeBytes(text);
		out.write(jpeg, 2, jpeg.length - 2);
		return out.toByteArray();
	}

}
