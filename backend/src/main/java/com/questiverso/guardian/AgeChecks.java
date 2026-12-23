package com.questiverso.guardian;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.config.TooManyRequestsException;

@Service
public class AgeChecks {

	static final int DAILY_LIMIT = 3;

	static final String UNAVAILABLE = "A verificação de idade ainda não está disponível";

	private final JdbcClient jdbc;

	private final AgeVerifier verifier;

	private final ConsentLog log;

	private final Clock clock;

	private final String siteUrl;

	AgeChecks(JdbcClient jdbc, AgeVerifier verifier, ConsentLog log, Clock clock,
			@Value("${questiverso.site-url}") String siteUrl) {
		this.jdbc = jdbc;
		this.verifier = verifier;
		this.log = log;
		this.clock = clock;
		this.siteUrl = siteUrl.replaceAll("/$", "");
	}

	public boolean available() {
		return verifier.available();
	}

	Status status(UUID userId) {
		return jdbc.sql("""
				SELECT u.age_verified_at IS NOT NULL, u.age_verified_adult,
				       EXISTS (SELECT 1 FROM age_checks c WHERE c.user_id = u.id AND c.status = 'pending'
				               AND c.created_at > now() - interval '1 hour')
				FROM users u WHERE u.id = :user
				""")
			.param("user", userId)
			.query((row, number) -> new Status(verifier.available(), row.getBoolean(1),
					(Boolean) row.getObject(2), row.getBoolean(3)))
			.single();
	}

	static boolean validReturnTo(String returnTo) {
		if (returnTo == null || !returnTo.startsWith("/") || returnTo.startsWith("//") || returnTo.length() > 300
				|| returnTo.contains("\\")) {
			return false;
		}
		try {
			URI uri = new URI(returnTo);
			return uri.getScheme() == null && uri.getRawAuthority() == null;
		}
		catch (URISyntaxException ex) {
			return false;
		}
	}

	@Transactional
	URI start(UUID userId, String returnTo) {
		if (!verifier.available()) {
			throw new ForbiddenException(UNAVAILABLE);
		}
		if (!validReturnTo(returnTo)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "returnTo", "Endereço de volta inválido");
		}
		long today = jdbc.sql("SELECT count(*) FROM age_checks WHERE user_id = :user AND created_at > now() - interval '1 day'")
			.param("user", userId)
			.query(Long.class)
			.single();
		if (today >= DAILY_LIMIT) {
			throw new TooManyRequestsException("Você já tentou verificar a idade " + DAILY_LIMIT + " vezes hoje. Tente amanhã",
					java.time.Duration.ofHours(24));
		}
		UUID id = jdbc.sql("INSERT INTO age_checks (user_id, provider) VALUES (:user, :provider) RETURNING id")
			.param("user", userId)
			.param("provider", verifier.name())
			.query(UUID.class)
			.single();
		AgeVerifier.Started started = verifier.start(id, URI.create(siteUrl + returnTo));
		jdbc.sql("UPDATE age_checks SET reference = :reference WHERE id = :id")
			.param("reference", started.reference())
			.param("id", id)
			.update();
		return started.redirect();
	}

	@Transactional
	void callback(Map<String, String> headers, String body) {
		AgeVerifier.Outcome outcome = verifier.read(headers, body)
			.orElseThrow(() -> new InvalidFieldException(HttpStatus.BAD_REQUEST, "body", "Resposta não reconhecida"));
		UUID id = jdbc.sql("SELECT id FROM age_checks WHERE provider = :provider AND reference = :reference")
			.param("provider", verifier.name())
			.param("reference", outcome.reference())
			.query(UUID.class)
			.optional()
			.orElseThrow(() -> new NotFoundException("Verificação não encontrada"));
		decide(id, outcome.verified(), outcome.adult());
	}

	@Transactional
	void decideForTests(UUID userId, UUID checkId, boolean adult) {
		if (!verifier.forTestsOnly()) {
			throw new NotFoundException("Verificação não encontrada");
		}
		boolean mine = jdbc.sql("SELECT EXISTS (SELECT 1 FROM age_checks WHERE id = :id AND user_id = :user)")
			.param("id", checkId)
			.param("user", userId)
			.query(Boolean.class)
			.single();
		if (!mine) {
			throw new NotFoundException("Verificação não encontrada");
		}
		decide(checkId, true, adult);
	}

	private void decide(UUID checkId, boolean verified, Boolean adult) {
		OffsetDateTime now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
		Optional<UUID> user = jdbc.sql("""
				UPDATE age_checks SET status = :status, adult = :adult, decided_at = :now
				WHERE id = :id AND status = 'pending'
				RETURNING user_id
				""")
			.param("status", verified ? "verified" : "rejected")
			.param("adult", verified ? adult : null)
			.param("now", now)
			.param("id", checkId)
			.query(UUID.class)
			.optional();
		if (user.isEmpty() || !verified) {
			user.ifPresent(id -> logForMinor(id, "age_rejected", Map.of()));
			return;
		}
		jdbc.sql("UPDATE users SET age_verified_at = :now, age_verified_adult = :adult WHERE id = :user")
			.param("now", now)
			.param("adult", adult)
			.param("user", user.get())
			.update();
		logForMinor(user.get(), "age_verified", Map.of("adult", Boolean.TRUE.equals(adult)));
	}

	private void logForMinor(UUID userId, String kind, Map<String, ?> detail) {
		boolean minor = jdbc.sql("SELECT qv_is_minor(birth_date) FROM users WHERE id = :user")
			.param("user", userId)
			.query(Boolean.class)
			.single();
		if (minor) {
			log.record(userId, userId, kind, detail);
		}
	}

	record Status(boolean available, boolean verified, Boolean adult, boolean pending) {
	}

}
