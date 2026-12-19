package com.questiverso.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.UUID;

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
class SystemTests {

	@LocalServerPort
	private int port;

	@Test
	void anUptimeMonitorSeesTheHealthWithoutDetails() {
		HttpResponse<String> health = new ApiClient(port).get("/api/system/health");

		assertThat(health.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<String>read(health.body(), "$.status")).isEqualTo("UP");
		assertThat(health.body()).doesNotContain("components").doesNotContain("db");
		assertThat(new ApiClient(port).get("/api/system/health/readiness").statusCode()).isEqualTo(200);
		assertThat(new ApiClient(port).get("/api/system/env").statusCode()).isIn(401, 404);
		assertThat(new ApiClient(port).get("/api/system/beans").statusCode()).isIn(401, 404);
		assertThat(new ApiClient(port).withHeader("Authorization", "Bearer ").get("/api/system/prometheus").statusCode())
			.as("without a configured token the metrics stay closed")
			.isIn(401, 403);
	}

	@Test
	void everyResponseCarriesARequestCode() {
		HttpResponse<String> generated = new ApiClient(port).get("/api/areas");
		assertThat(generated.headers().firstValue("X-Request-Id").orElse("")).matches("[0-9a-f]{12}");

		HttpResponse<String> kept = new ApiClient(port).withHeader("X-Request-Id", "pedido-do-front-123").get("/api/areas");
		assertThat(kept.headers().firstValue("X-Request-Id")).contains("pedido-do-front-123");

		HttpResponse<String> replaced = new ApiClient(port).withHeader("X-Request-Id", "<script>").get("/api/areas");
		assertThat(replaced.headers().firstValue("X-Request-Id").orElse("")).matches("[0-9a-f]{12}");
	}

	@Test
	void anUnexpectedFailureShowsAFriendlyMessageWithItsCode() {
		ApiClient ana = ApiClient.loggedIn(port, "f" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));

		HttpResponse<String> failure = ana.get("/api/e2e/failure");

		assertThat(failure.statusCode()).isEqualTo(500);
		assertThat(JsonPath.<String>read(failure.body(), "$.detail")).isEqualTo("Algo deu errado do nosso lado. Tente de novo em instantes");
		assertThat(JsonPath.<String>read(failure.body(), "$.reference"))
			.isEqualTo(failure.headers().firstValue("X-Request-Id").orElseThrow());
		assertThat(failure.body()).doesNotContain("IllegalStateException").doesNotContain("de propósito");
	}

	@Test
	void browsersReportTheirErrorsWithinALimit() {
		ApiClient visitor = new ApiClient(port).fetchCsrf();
		String error = """
				{"message":"Cannot read properties of undefined","digest":"123","path":"/quest/abc","source":"render"}""";
		assertThat(visitor.post("/api/client-errors", error).statusCode()).isEqualTo(204);
		assertThat(visitor.post("/api/client-errors", "{\"message\":\"x\",\"path\":\"/\",\"source\":\"outro\"}").statusCode())
			.isEqualTo(400);
		assertThat(new ApiClient(port).post("/api/client-errors", error).statusCode()).isEqualTo(403);
	}

}
