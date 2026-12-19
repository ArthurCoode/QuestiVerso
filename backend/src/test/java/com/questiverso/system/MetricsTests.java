package com.questiverso.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import com.questiverso.TestcontainersConfiguration;
import com.questiverso.auth.ApiClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "questiverso.metrics.token=token-das-metricas")
class MetricsTests {

	@LocalServerPort
	private int port;

	@Autowired
	private ContentGauges gauges;

	@Test
	void prometheusReadsTheMetricsOnlyWithTheToken() {
		ApiClient.loggedIn(port, "m" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
		new ApiClient(port).get("/api/areas");
		gauges.refresh();

		assertThat(new ApiClient(port).get("/api/system/prometheus").statusCode()).isIn(401, 403);
		assertThat(new ApiClient(port).withHeader("Authorization", "Bearer outro-token").get("/api/system/prometheus").statusCode())
			.isIn(401, 403);

		HttpResponse<String> metrics = new ApiClient(port).withHeader("Authorization", "Bearer token-das-metricas")
			.get("/api/system/prometheus");

		assertThat(metrics.statusCode()).isEqualTo(200);
		assertThat(metrics.body())
			.contains("http_server_requests_seconds_bucket")
			.contains("uri=\"/api/areas\"")
			.contains("application=\"questiverso-backend\"")
			.contains("questiverso_labs_connections")
			.contains("questiverso_labs_rooms")
			.contains("questiverso_content{application=\"questiverso-backend\",kind=\"people\"}")
			.contains("hikaricp_connections_active")
			.contains("jvm_memory_used_bytes");
		assertThat(metrics.body()).containsPattern("questiverso_content\\{application=\"questiverso-backend\",kind=\"people\"\\} [1-9]");
	}

	@Test
	void theUptimeCheckStillNeedsNoToken() {
		assertThat(new ApiClient(port).get("/api/system/health").statusCode()).isEqualTo(200);
	}

}
