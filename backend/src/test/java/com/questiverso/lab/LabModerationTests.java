package com.questiverso.lab;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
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
class LabModerationTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	private ApiClient visitor;

	private ApiClient ana;

	private ApiClient bia;

	private String biaId;

	private String biaName;

	private String quest;

	@BeforeEach
	void setUp() {
		visitor = new ApiClient(port).fetchCsrf();
		ana = ApiClient.loggedIn(port, newUsername());
		biaName = newUsername();
		bia = ApiClient.loggedIn(port, biaName);
		biaId = JsonPath.read(bia.get("/api/me").body(), "$.id");
		quest = JsonPath.read(ana.post("/api/quests", """
				{"title":"Por que o gelo boia?","type":"how_why","areas":["materia"]}""").body(), "$.id");
	}

	@Test
	void blockingSomeoneTakesThemOutOfYourLiveLabAtOnce() throws Exception {
		String lab = openLab(ana);
		String anaName = JsonPath.read(ana.get("/api/me").body(), "$.username");
		try (LabSocketClient biaSocket = LabSocketClient.connect(port, lab, bia.sessionCookie())) {
			biaSocket.nextText("ready");
			assertThat(ana.put("/api/users/" + biaName + "/block").statusCode()).isEqualTo(200);
			biaSocket.nextText("removed");
			assertThat(biaSocket.closeCode()).isEqualTo(1000);
		}
		assertThat(ana.delete("/api/users/" + biaName + "/block").statusCode()).isEqualTo(200);

		String biaLab = JsonPath.read(bia.post("/api/labs", """
				{"questId":"%s","type":"explore"}""".formatted(quest)).body(), "$.id");
		try (LabSocketClient anaSocket = LabSocketClient.connect(port, biaLab, ana.sessionCookie())) {
			anaSocket.nextText("ready");
			assertThat(ana.put("/api/users/" + biaName + "/block").statusCode()).isEqualTo(200);
			anaSocket.nextText("removed");
		}
		assertThat(anaName).isNotBlank();
	}

	@Test
	void theHostRemovesSomeoneWhoCannotComeBack() throws Exception {
		String lab = openLab(ana);
		String anaId = JsonPath.read(ana.get("/api/me").body(), "$.id");
		try (LabSocketClient biaSocket = LabSocketClient.connect(port, lab, bia.sessionCookie())) {
			biaSocket.nextText("ready");

			assertThat(bia.post(kick(lab), body(anaId)).statusCode()).isEqualTo(403);
			assertThat(ana.post(kick(lab), body(anaId)).statusCode()).isEqualTo(400);
			assertThat(visitor.post(kick(lab), body(biaId)).statusCode()).isEqualTo(401);
			assertThat(ana.post(kick(lab), body(biaId)).statusCode()).isEqualTo(204);

			biaSocket.nextText("removed");
			assertThat(biaSocket.closeCode()).isEqualTo(1000);
		}
		try (LabSocketClient again = LabSocketClient.connect(port, lab, bia.sessionCookie())) {
			again.nextText("removed");
		}
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/labs/" + lab).body(), "$.people[*].id"))
			.doesNotContain(biaId);
		assertThat(actions(lab)).containsExactly("kick_from_lab");
	}

	@Test
	void theHostTakesTheBoardBackToAnEarlierPoint() throws Exception {
		String lab = openLab(ana);
		try (LabSocketClient anaSocket = LabSocketClient.connect(port, lab, ana.sessionCookie());
				LabSocketClient watcher = LabSocketClient.connect(port, lab, null)) {
			anaSocket.nextText("ready");
			watcher.nextText("ready");
			anaSocket.send(LabRooms.UPDATE, bytes("bom"));
			anaSocket.send(LabRooms.UPDATE, bytes("vandalismo"));
			assertThat(texts(watcher.nextBinary())).containsExactly("bom");
			assertThat(texts(watcher.nextBinary())).containsExactly("vandalismo");

			assertThat(bia.post(revert(lab), revertBody(1, "desfaz")).statusCode()).isEqualTo(403);
			assertThat(ana.post(revert(lab), revertBody(9, "desfaz")).statusCode()).isEqualTo(400);
			assertThat(ana.post(revert(lab), "{\"seq\":1,\"update\":\"***\"}").statusCode()).isEqualTo(400);
			assertThat(ana.post(revert(lab), revertBody(1, "desfaz")).statusCode()).isEqualTo(204);

			assertThat(texts(watcher.nextBinary())).containsExactly("desfaz");
			assertThat(texts(anaSocket.nextBinary())).containsExactly("desfaz");
		}
		assertThat(JsonPath.<Integer>read(visitor.get("/api/labs/" + lab).body(), "$.eventCount")).isEqualTo(3);
		assertThat(actions(lab)).containsExactly("revert_lab");

		ana.post("/api/labs/" + lab + "/end", "");
		assertThat(ana.post(revert(lab), revertBody(1, "tarde")).statusCode()).isEqualTo(409);
	}

	@Test
	void theBoardCanBeRevertedWhenNobodyIsConnected() {
		String lab = openLab(ana);

		assertThat(ana.post(revert(lab), revertBody(0, "limpa")).statusCode()).isEqualTo(204);

		assertThat(JsonPath.<Integer>read(visitor.get("/api/labs/" + lab).body(), "$.eventCount")).isEqualTo(1);
	}

	@Test
	void moderatorsEndAnyLab() {
		String lab = openLab(ana);
		ApiClient carla = moderator();

		HttpResponse<String> ended = carla.post("/api/labs/" + lab + "/end", "");

		assertThat(ended.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<String>read(ended.body(), "$.status")).isEqualTo("ended");
		assertThat(actions(lab)).containsExactly("end_lab");
	}

	@Test
	void peopleBlockedByTheHostStayOut() throws Exception {
		String lab = openLab(ana);

		ana.put("/api/users/" + biaName + "/block");

		assertThat(bia.get("/api/labs/" + lab).statusCode()).isEqualTo(404);
		assertThat(bia.get("/api/labs/" + lab + "/events").statusCode()).isEqualTo(404);
		assertThat(JsonPath.<List<String>>read(bia.get("/api/labs").body(), "$[*].id")).doesNotContain(lab);
		assertThat(JsonPath.<List<String>>read(bia.get("/api/quests/" + quest + "/labs").body(), "$[*].id"))
			.doesNotContain(lab);
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/labs").body(), "$[*].id")).contains(lab);
		try (LabSocketClient socket = LabSocketClient.connect(port, lab, bia.sessionCookie())) {
			socket.nextText("removed");
		}
	}

	private ApiClient moderator() {
		String name = newUsername();
		ApiClient client = ApiClient.loggedIn(port, name);
		jdbc.sql("UPDATE users SET role = 'moderator' WHERE username = ?").param(name).update();
		return client;
	}

	private List<String> actions(String lab) {
		return jdbc.sql("SELECT action FROM moderation_actions WHERE target_id = ? ORDER BY created_at")
			.param(UUID.fromString(lab))
			.query(String.class)
			.list();
	}

	private String openLab(ApiClient host) {
		return JsonPath.read(host.post("/api/labs", """
				{"questId":"%s","type":"explore"}""".formatted(quest)).body(), "$.id");
	}

	private static String kick(String lab) {
		return "/api/labs/" + lab + "/kick";
	}

	private static String revert(String lab) {
		return "/api/labs/" + lab + "/revert";
	}

	private static String body(String userId) {
		return "{\"userId\":\"%s\"}".formatted(userId);
	}

	private static String revertBody(long seq, String text) {
		return "{\"seq\":%d,\"update\":\"%s\"}".formatted(seq, Base64.getEncoder().encodeToString(bytes(text)));
	}

	private static byte[] bytes(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}

	private static List<String> texts(byte[] frame) {
		assertThat(frame[0]).isEqualTo(LabRooms.UPDATE);
		ByteBuffer buffer = ByteBuffer.wrap(frame, 1, frame.length - 1);
		List<String> texts = new ArrayList<>();
		while (buffer.hasRemaining()) {
			buffer.getLong();
			buffer.getLong();
			byte[] payload = new byte[buffer.getInt()];
			buffer.get(payload);
			texts.add(new String(payload, StandardCharsets.UTF_8));
		}
		return texts;
	}

	private static String newUsername() {
		return "m_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

}
