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
class LabTests {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private LabService labService;

	private ApiClient visitor;

	private ApiClient ana;

	private ApiClient bia;

	private String quest;

	@BeforeEach
	void setUp() {
		visitor = new ApiClient(port).fetchCsrf();
		ana = ApiClient.loggedIn(port, newUsername());
		bia = ApiClient.loggedIn(port, newUsername());
		quest = JsonPath.read(ana.post("/api/quests", """
				{"title":"Por que o gelo boia?","type":"how_why","areas":["materia"]}""").body(), "$.id");
	}

	@Test
	void theHostOpensAndEndsALab() {
		HttpResponse<String> created = ana.post("/api/labs", """
				{"questId":"%s","type":"explore","title":"  Densidade da água  "}""".formatted(quest));

		assertThat(created.statusCode()).isEqualTo(201);
		String lab = JsonPath.read(created.body(), "$.id");
		assertThat(JsonPath.<String>read(created.body(), "$.status")).isEqualTo("live");
		assertThat(JsonPath.<String>read(created.body(), "$.title")).isEqualTo("Densidade da água");
		assertThat(JsonPath.<String>read(created.body(), "$.quest.title")).isEqualTo("Por que o gelo boia?");
		assertThat(JsonPath.<List<String>>read(created.body(), "$.people[*].id")).hasSize(1);
		assertThat(ana.post("/api/labs", """
				{"questId":"%s","type":"debate"}""".formatted(quest)).statusCode()).isEqualTo(409);
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/labs").body(), "$[*].id")).contains(lab);
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/quests/" + quest + "/labs").body(), "$[*].id"))
			.containsExactly(lab);

		assertThat(visitor.post("/api/labs/" + lab + "/end", "").statusCode()).isEqualTo(401);
		assertThat(bia.post("/api/labs/" + lab + "/end", "").statusCode()).isEqualTo(403);
		HttpResponse<String> ended = ana.post("/api/labs/" + lab + "/end", "");
		assertThat(ended.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<String>read(ended.body(), "$.status")).isEqualTo("ended");
		assertThat(JsonPath.<String>read(ana.post("/api/labs/" + lab + "/end", "").body(), "$.status")).isEqualTo("ended");
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/labs").body(), "$[*].id")).doesNotContain(lab);
		assertThat(JsonPath.<List<String>>read(visitor.get("/api/quests/" + quest + "/labs").body(), "$[*].id"))
			.isEmpty();
		assertThat(ana.post("/api/labs", """
				{"questId":"%s","type":"solve"}""".formatted(quest)).statusCode()).isEqualTo(201);
	}

	@Test
	void creatingALabValidatesTheRequest() {
		assertThat(visitor.post("/api/labs", """
				{"questId":"%s","type":"explore"}""".formatted(quest)).statusCode()).isEqualTo(401);
		assertThat(ana.post("/api/labs", """
				{"questId":"%s","type":"party"}""".formatted(quest)).statusCode()).isEqualTo(400);
		assertThat(ana.post("/api/labs", """
				{"questId":"%s","type":"explore"}""".formatted(UUID.randomUUID())).statusCode()).isEqualTo(404);
		assertThat(ana.post("/api/labs", """
				{"questId":"%s","type":"explore","title":"%s"}""".formatted(quest, "x".repeat(121))).statusCode())
			.isEqualTo(400);
	}

	@Test
	void peopleInTheRoomSeeEachOthersChangesAndTheyAreRecorded() throws Exception {
		String lab = openLab(ana);
		try (LabSocketClient anaSocket = LabSocketClient.connect(port, lab, ana.sessionCookie());
				LabSocketClient biaSocket = LabSocketClient.connect(port, lab, bia.sessionCookie());
				LabSocketClient watcher = LabSocketClient.connect(port, lab, null)) {
			assertThat(JsonPath.<String>read(anaSocket.nextText("ready"), "$.role")).isEqualTo("editor");
			assertThat(JsonPath.<String>read(biaSocket.nextText("ready"), "$.role")).isEqualTo("editor");
			String watching = watcher.nextText("ready");
			assertThat(JsonPath.<String>read(watching, "$.role")).isEqualTo("viewer");
			assertThat(JsonPath.<String>read(watching, "$.reason")).isEqualTo("visitor");
			String presence = watcher.nextText("presence");
			while (JsonPath.<List<String>>read(presence, "$.people[*].id").size() < 2) {
				presence = watcher.nextText("presence");
			}
			assertThat(JsonPath.<List<String>>read(presence, "$.people[*].id")).hasSize(2);
			assertThat(JsonPath.<Integer>read(presence, "$.viewers")).isEqualTo(1);

			anaSocket.send(LabRooms.UPDATE, bytes("primeira mudança"));
			assertThat(records(biaSocket.nextBinary())).extracting(Record::text).containsExactly("primeira mudança");
			biaSocket.send(LabRooms.UPDATE, bytes("segunda mudança"));

			List<Record> seenByWatcher = new ArrayList<>();
			seenByWatcher.addAll(records(watcher.nextBinary()));
			seenByWatcher.addAll(records(watcher.nextBinary()));
			assertThat(seenByWatcher).extracting(Record::text).containsExactly("primeira mudança", "segunda mudança");
			assertThat(seenByWatcher).extracting(Record::seq).containsExactly(1L, 2L);
			assertThat(records(anaSocket.nextBinary())).extracting(Record::text).containsExactly("segunda mudança");

			watcher.send(LabRooms.UPDATE, bytes("visitante tentando"));
			assertThat(JsonPath.<String>read(watcher.nextText("error"), "$.message")).contains("Entre");

			anaSocket.send(LabRooms.CURSOR, ByteBuffer.allocate(8).putFloat(120f).putFloat(80f).array());
			byte[] cursor = biaSocket.nextBinary();
			assertThat(cursor[0]).isEqualTo(LabRooms.CURSOR);
			assertThat(ByteBuffer.wrap(cursor, 17, 8).getFloat()).isEqualTo(120f);

			try (LabSocketClient late = LabSocketClient.connect(port, lab, null)) {
				assertThat(records(late.nextBinary())).extracting(Record::text)
					.containsExactly("primeira mudança", "segunda mudança");
				assertThat(JsonPath.<Integer>read(late.nextText("ready"), "$.lastSeq")).isEqualTo(2);
			}

			HttpResponse<String> events = visitor.get("/api/labs/" + lab + "/events");
			assertThat(events.headers().firstValue("X-More-Events")).hasValue("false");
			assertThat(JsonPath.<Integer>read(visitor.get("/api/labs/" + lab).body(), "$.eventCount")).isEqualTo(2);
			assertThat(JsonPath.<List<String>>read(visitor.get("/api/labs/" + lab).body(), "$.people[*].id")).hasSize(2);

			ana.post("/api/labs/" + lab + "/end", "");
			watcher.nextText("ended");
			biaSocket.nextText("ended");
			assertThat(biaSocket.closeCode()).isEqualTo(1000);
		}

		try (LabSocketClient afterwards = LabSocketClient.connect(port, lab, bia.sessionCookie())) {
			afterwards.nextText("ended");
		}
	}

	@Test
	void theReplayStreamsEveryEventInOrder() throws Exception {
		String lab = openLab(ana);
		try (LabSocketClient anaSocket = LabSocketClient.connect(port, lab, ana.sessionCookie());
				LabSocketClient watcher = LabSocketClient.connect(port, lab, null)) {
			anaSocket.nextText("ready");
			watcher.nextText("ready");
			for (int i = 1; i <= 3; i++) {
				anaSocket.send(LabRooms.UPDATE, bytes("passo " + i));
				watcher.nextBinary();
			}
		}
		byte[] body = visitor.getBytes("/api/labs/" + lab + "/events?after=1").body();
		assertThat(parse(ByteBuffer.wrap(body))).extracting(Record::text).containsExactly("passo 2", "passo 3");
	}

	@Test
	void aReplayCanContinueInANewLab() throws Exception {
		String lab = openLab(ana);
		try (LabSocketClient anaSocket = LabSocketClient.connect(port, lab, ana.sessionCookie());
				LabSocketClient watcher = LabSocketClient.connect(port, lab, null)) {
			anaSocket.nextText("ready");
			watcher.nextText("ready");
			anaSocket.send(LabRooms.UPDATE, bytes("um"));
			watcher.nextBinary();
			anaSocket.send(LabRooms.UPDATE, bytes("dois"));
			watcher.nextBinary();
		}
		ana.post("/api/labs/" + lab + "/end", "");
		String seed = Base64.getEncoder().encodeToString(bytes("estado no passo 1"));

		assertThat(bia.post("/api/labs", fork(quest, lab, 9, seed)).statusCode()).isEqualTo(400);
		assertThat(bia.post("/api/labs", fork(quest, lab, 1, "não é base64!")).statusCode()).isEqualTo(400);
		String otherQuest = JsonPath.read(bia.post("/api/quests", """
				{"title":"Outra quest qualquer","type":"how_why","areas":["materia"]}""").body(), "$.id");
		assertThat(bia.post("/api/labs", fork(otherQuest, lab, 1, seed)).statusCode()).isEqualTo(400);

		HttpResponse<String> created = bia.post("/api/labs", fork(quest, lab, 1, seed));
		assertThat(created.statusCode()).isEqualTo(201);
		assertThat(JsonPath.<String>read(created.body(), "$.forkedFrom.id")).isEqualTo(lab);
		assertThat(JsonPath.<Integer>read(created.body(), "$.forkedFrom.seq")).isEqualTo(1);
		String newLab = JsonPath.read(created.body(), "$.id");
		assertThat(parse(ByteBuffer.wrap(visitor.getBytes("/api/labs/" + newLab + "/events").body()))).extracting(Record::text)
			.containsExactly("estado no passo 1");
	}

	@Test
	void idleLabsEndOnTheirOwn() {
		String lab = openLab(ana);
		jdbc.sql("UPDATE labs SET started_at = now() - interval '2 hours', created_at = now() - interval '2 hours' WHERE id = ?")
			.param(UUID.fromString(lab))
			.update();

		labService.endIdleLabs();

		assertThat(JsonPath.<String>read(visitor.get("/api/labs/" + lab).body(), "$.status")).isEqualTo("ended");
	}

	@Test
	void labsOfAHiddenQuestDisappear() throws Exception {
		String lab = openLab(ana);
		jdbc.sql("UPDATE quests SET hidden_at = now() WHERE id = ?").param(UUID.fromString(quest)).update();

		assertThat(visitor.get("/api/labs/" + lab).statusCode()).isEqualTo(404);
		assertThat(visitor.get("/api/labs/" + lab + "/events").statusCode()).isEqualTo(404);
		try (LabSocketClient socket = LabSocketClient.connect(port, lab, ana.sessionCookie())) {
			assertThat(JsonPath.<String>read(socket.nextText("error"), "$.message")).isEqualTo("Laboratório não encontrado");
		}
	}

	@Test
	void tooManyChangesAtOnceCloseTheConnection() throws Exception {
		String lab = openLab(ana);
		try (LabSocketClient anaSocket = LabSocketClient.connect(port, lab, ana.sessionCookie())) {
			anaSocket.nextText("ready");
			for (int i = 0; i < 400; i++) {
				anaSocket.send(LabRooms.UPDATE, bytes("x"));
			}
			assertThat(anaSocket.closeCode()).isEqualTo(1008);
		}
		assertThat(JsonPath.<Integer>read(visitor.get("/api/labs/" + lab).body(), "$.eventCount")).isLessThan(400);
	}

	private String openLab(ApiClient host) {
		return JsonPath.read(host.post("/api/labs", """
				{"questId":"%s","type":"explore"}""".formatted(quest)).body(), "$.id");
	}

	private static String fork(String questId, String lab, long seq, String seed) {
		return """
				{"questId":"%s","type":"explore","from":{"lab":"%s","seq":%d},"seed":"%s"}"""
			.formatted(questId, lab, seq, seed);
	}

	private static byte[] bytes(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}

	private static List<Record> records(byte[] frame) {
		assertThat(frame[0]).isEqualTo(LabRooms.UPDATE);
		return parse(ByteBuffer.wrap(frame, 1, frame.length - 1));
	}

	private static List<Record> parse(ByteBuffer buffer) {
		List<Record> records = new ArrayList<>();
		while (buffer.hasRemaining()) {
			long seq = buffer.getLong();
			buffer.getLong();
			byte[] payload = new byte[buffer.getInt()];
			buffer.get(payload);
			records.add(new Record(seq, new String(payload, StandardCharsets.UTF_8)));
		}
		return records;
	}

	private static String newUsername() {
		return "l_" + UUID.randomUUID().toString().substring(0, 12).replace("-", "");
	}

	record Record(long seq, String text) {
	}

}
