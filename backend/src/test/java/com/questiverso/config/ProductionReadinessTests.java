package com.questiverso.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ProductionReadinessTests {

	@Test
	void namesEveryMissingVariable() {
		assertThat(ProductionReadiness.missing(name -> "")).containsExactly("SITE_URL (https)", "SESSION_COOKIE_DOMAIN", "PROXY_SECRET",
				"RESEND_API_KEY", "METRICS_TOKEN", "S3_BUCKET", "S3_ENDPOINT", "S3_ACCESS_KEY_ID", "S3_SECRET_ACCESS_KEY");
	}

	@Test
	void acceptsACompleteProductionSetup() {
		Map<String, String> values = new HashMap<>(Map.of("questiverso.site-url", "https://questiverso.com.br",
				"questiverso.proxy.secret", "segredo", "questiverso.mail.resend-api-key", "chave",
				"questiverso.metrics.token", "x".repeat(40), "questiverso.storage.s3.bucket", "arquivos",
				"questiverso.storage.s3.endpoint", "https://r2.example.com", "questiverso.storage.s3.access-key", "id",
				"questiverso.storage.s3.secret-key", "segredo", "questiverso.backup.bucket", "backups"));
		values.put("questiverso.session.cookie-domain", "questiverso.com.br");
		values.put("questiverso.mail.from", "QuestiVerso <ola@questiverso.com.br>");

		assertThat(ProductionReadiness.missing(name -> values.getOrDefault(name, ""))).isEmpty();
		assertThat(ProductionReadiness.advice(name -> values.getOrDefault(name, ""))).isEmpty();
	}

	@Test
	void requiresARealAgeCheckBeforeOpeningToTeenagers() {
		assertThat(ProductionReadiness.missing(name -> switch (name) {
			case "questiverso.site-url" -> "https://questiverso.com.br";
			case "questiverso.session.cookie-domain" -> "questiverso.com.br";
			case "questiverso.age-verification.provider" -> "test";
			default -> "x";
		})).containsExactly("AGE_VERIFICATION_PROVIDER (test only works outside production)");
		assertThat(ProductionReadiness.missing(name -> switch (name) {
			case "questiverso.site-url" -> "https://questiverso.com.br";
			case "questiverso.session.cookie-domain" -> "questiverso.com.br";
			case "questiverso.minors.enabled" -> "true";
			case "questiverso.age-verification.provider" -> "none";
			default -> "x";
		})).containsExactly("AGE_VERIFICATION_PROVIDER (required while MINORS_ENABLED=true)");
	}

	@Test
	void refusesAPlainHttpSite() {
		assertThat(ProductionReadiness.missing(name -> switch (name) {
			case "questiverso.site-url" -> "http://localhost:3000";
			case "questiverso.session.cookie-domain" -> "localhost";
			default -> "x";
		})).containsExactly("SITE_URL (https)");
	}

	@Test
	void requiresACookieDomainThatCoversTheSite() {
		assertThat(missingWith("https://questiverso.com.br", "questiverso.com.br")).isEmpty();
		assertThat(missingWith("https://www.questiverso.com.br", "questiverso.com.br")).isEmpty();
		assertThat(missingWith("https://questiverso.com.br", ".QuestiVerso.com.br")).isEmpty();
		assertThat(missingWith("https://questiverso.com.br", "api.questiverso.com.br"))
			.containsExactly("SESSION_COOKIE_DOMAIN (must be the SITE_URL domain, such as questiverso.com.br)");
		assertThat(missingWith("https://questiverso.com.br", "outroverso.com.br"))
			.containsExactly("SESSION_COOKIE_DOMAIN (must be the SITE_URL domain, such as questiverso.com.br)");
		assertThat(missingWith("https://questiverso.com.br", "verso.com.br"))
			.containsExactly("SESSION_COOKIE_DOMAIN (must be the SITE_URL domain, such as questiverso.com.br)");
	}

	private static List<String> missingWith(String site, String cookieDomain) {
		return ProductionReadiness.missing(name -> switch (name) {
			case "questiverso.site-url" -> site;
			case "questiverso.session.cookie-domain" -> cookieDomain;
			case "questiverso.age-verification.provider" -> "none";
			default -> "x";
		});
	}

}
