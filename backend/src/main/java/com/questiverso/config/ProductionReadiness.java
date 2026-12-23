package com.questiverso.config;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
class ProductionReadiness {

	private static final Logger log = LoggerFactory.getLogger(ProductionReadiness.class);

	ProductionReadiness(Environment environment, @Value("${questiverso.readiness.check:true}") boolean enforce) {
		List<String> missing = missing(name -> environment.getProperty(name, ""));
		List<String> advice = advice(name -> environment.getProperty(name, ""));
		advice.forEach(item -> log.warn("Production setting to review: {}", item));
		if (missing.isEmpty()) {
			return;
		}
		if (!enforce) {
			log.warn("Production settings missing (check disabled): {}", String.join(", ", missing));
			return;
		}
		throw new IllegalStateException("Production settings missing: " + String.join(", ", missing)
				+ ". Fill them in or set READINESS_CHECK=false outside production.");
	}

	static List<String> missing(UnaryOperator<String> property) {
		List<String> missing = new ArrayList<>();
		String site = property.apply("questiverso.site-url");
		if (site.isBlank() || !site.startsWith("https://")) {
			missing.add("SITE_URL (https)");
		}
		String cookieDomain = property.apply("questiverso.session.cookie-domain").trim();
		if (cookieDomain.isBlank()) {
			missing.add("SESSION_COOKIE_DOMAIN");
		}
		else if (!coversSite(cookieDomain, site)) {
			missing.add("SESSION_COOKIE_DOMAIN (must be the SITE_URL domain, such as questiverso.com.br)");
		}
		require(property, "questiverso.proxy.secret", "PROXY_SECRET", missing);
		require(property, "questiverso.mail.resend-api-key", "RESEND_API_KEY", missing);
		require(property, "questiverso.metrics.token", "METRICS_TOKEN", missing);
		require(property, "questiverso.storage.s3.bucket", "S3_BUCKET", missing);
		require(property, "questiverso.storage.s3.endpoint", "S3_ENDPOINT", missing);
		require(property, "questiverso.storage.s3.access-key", "S3_ACCESS_KEY_ID", missing);
		require(property, "questiverso.storage.s3.secret-key", "S3_SECRET_ACCESS_KEY", missing);
		String provider = property.apply("questiverso.age-verification.provider");
		if ("test".equals(provider)) {
			missing.add("AGE_VERIFICATION_PROVIDER (test only works outside production)");
		}
		else if ("true".equals(property.apply("questiverso.minors.enabled")) && (provider.isBlank() || "none".equals(provider))) {
			missing.add("AGE_VERIFICATION_PROVIDER (required while MINORS_ENABLED=true)");
		}
		return missing;
	}

	static List<String> advice(UnaryOperator<String> property) {
		List<String> advice = new ArrayList<>();
		if (property.apply("questiverso.backup.bucket").isBlank()) {
			advice.add("BACKUP_BUCKET is empty, so the monitor cannot see the database backups");
		}
		if (property.apply("questiverso.mail.from").contains("onboarding@resend.dev")) {
			advice.add("MAIL_FROM still uses the Resend test sender, which only delivers to the account owner");
		}
		if (property.apply("questiverso.metrics.token").length() < 32) {
			advice.add("METRICS_TOKEN is shorter than 32 characters");
		}
		return advice;
	}

	private static boolean coversSite(String cookieDomain, String site) {
		String domain = cookieDomain.toLowerCase(Locale.ROOT).replaceFirst("^\\.", "");
		String host;
		try {
			host = URI.create(site).getHost();
		}
		catch (IllegalArgumentException ex) {
			return false;
		}
		if (host == null || domain.isEmpty()) {
			return false;
		}
		host = host.toLowerCase(Locale.ROOT);
		return host.equals(domain) || host.endsWith("." + domain);
	}

	private static void require(UnaryOperator<String> property, String name, String variable, List<String> missing) {
		if (property.apply(name).isBlank()) {
			missing.add(variable);
		}
	}

}
