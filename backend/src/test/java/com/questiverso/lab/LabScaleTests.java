package com.questiverso.lab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.jayway.jsonpath.JsonPath;
import com.questiverso.TestcontainersConfiguration;
import com.questiverso.auth.ApiClient;
import com.questiverso.block.Blocks;
import com.questiverso.config.RateLimiterProbe;
import com.questiverso.config.TooManyRequestsException;
import com.questiverso.scale.RedisSupport;
import com.questiverso.guardian.MinorAccess;
import com.questiverso.settings.SiteSettings;

import tools.jackson.databind.json.JsonMapper;

@Testcontainers
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class LabScaleTests {

	@Container
	static final GenericContainer<?> redis = new GenericContainer<>("redis:8-alpine").withExposedPorts(6379);

	@DynamicPropertySource
	static void redisUrl(DynamicPropertyRegistry registry) {
		registry.add("questiverso.redis.url", () -> "redis://" + redis.getHost() + ":" + redis.getMappedPort(6379));
	}

	@LocalServerPort
	private int port;

	@Autowired
	private LabRepository labs;

	@Autowired
	private Blocks blocks;

	@Autowired
	private JsonMapper json;

	@Autowired
	private SiteSettings settings;

	@Autowired
	private MinorAccess minors;

	@Autowired
	private RedisSupport redisSupport;

	@Autowired
	private Clock clock;

	@Test
	void anotherInstanceReachesPeopleConnectedHere() {
		LabRooms other = new LabRooms(labs, blocks, json, new LabBusConfig.RedisLabBus(redisSupport, "outra-instancia"), settings, minors, false);
		ApiClient ana = ApiClient.loggedIn(port, name());
		HttpResponse<String> quest = ana.post("/api/quests", """
				{"title":"Dá para dividir o tempo em pedaços?","type":"how_why","areas":["tempo"]}""");
		String questId = JsonPath.read(quest.body(), "$.id");
		String lab = JsonPath.read(ana.post("/api/labs", """
				{"questId":"%s","type":"explore"}""".formatted(questId)).body(), "$.id");
		UUID labId = UUID.fromString(lab);
		UUID anaId = UUID.fromString(JsonPath.read(ana.get("/api/me").body(), "$.id"));

		try (LabSocketClient socket = LabSocketClient.connect(port, lab, ana.sessionCookie())) {
			socket.nextText("ready");
			socket.nextText("presence");
			assertThat(other.inject(labId, anaId, Map.of("t", "say", "id", UUID.randomUUID().toString(), "by", anaId.toString(), "text", "vinda de longe"))).isTrue();
			byte[] frame = socket.nextBinary();
			assertThat(frame[0]).isEqualTo(LabRooms.UPDATE);
			assertThat(new String(frame, StandardCharsets.UTF_8)).contains("vinda de longe");

			socket.send(LabRooms.UPDATE, LabTests.say("daqui"));
			long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
			while (labs.totals(labId).count() < 2 && System.nanoTime() < deadline) {
				Thread.onSpinWait();
			}
			assertThat(other.inject(labId, anaId, Map.of("t", "say", "id", UUID.randomUUID().toString(), "by", anaId.toString(), "text", "de novo"))).as("the other instance learns the next number").isTrue();
			assertThat(labs.findEvents(labId, 0, 10)).extracting(LabEvent::seq).containsExactly(1L, 2L, 3L);

			other.close(labId);
			assertThat(socket.nextText("ended")).contains("ended");
		}
	}

	@Test
	void limitsAreSharedBetweenInstances() {
		String key = "teste:" + UUID.randomUUID();
		RateLimiterProbe first = new RateLimiterProbe(clock, redisSupport);
		RateLimiterProbe second = new RateLimiterProbe(clock, redisSupport);
		first.record(key, 2, Duration.ofMinutes(5), "Calma");
		second.record(key, 2, Duration.ofMinutes(5), "Calma");
		assertThatThrownBy(() -> first.record(key, 2, Duration.ofMinutes(5), "Calma")).isInstanceOf(TooManyRequestsException.class);
		second.reset(key);
		first.record(key, 2, Duration.ofMinutes(5), "Calma");
	}

	private static String name() {
		return "x" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

}
