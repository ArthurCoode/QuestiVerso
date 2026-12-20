package com.questiverso.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Repository;

@Repository
class EmailTokens {

	static final String VERIFY_EMAIL = "verify_email";

	static final String RESET_PASSWORD = "reset_password";

	private static final int TOKEN_BYTES = 32;

	private static final int MAX_LENGTH = 100;

	private final SecureRandom random = new SecureRandom();

	private final JdbcClient jdbc;

	private final Clock clock;

	EmailTokens(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	String issue(UUID userId, String purpose, Duration validity) {
		jdbc.sql("UPDATE email_tokens SET used_at = now() WHERE user_id = :user AND purpose = :purpose AND used_at IS NULL")
			.param("user", userId)
			.param("purpose", purpose)
			.update();
		byte[] bytes = new byte[TOKEN_BYTES];
		random.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		jdbc.sql("""
				INSERT INTO email_tokens (user_id, purpose, token_hash, expires_at)
				VALUES (:user, :purpose, :hash, :expires)
				""")
			.param("user", userId)
			.param("purpose", purpose)
			.param("hash", hash(token))
			.param("expires", OffsetDateTime.ofInstant(clock.instant().plus(validity), ZoneOffset.UTC))
			.update();
		return token;
	}

	Optional<UUID> consume(String token, String purpose) {
		if (token == null || token.isBlank() || token.length() > MAX_LENGTH) {
			return Optional.empty();
		}
		return jdbc.sql("""
				UPDATE email_tokens SET used_at = now()
				WHERE token_hash = :hash AND purpose = :purpose AND used_at IS NULL AND expires_at > :now
				RETURNING user_id
				""")
			.param("hash", hash(token))
			.param("purpose", purpose)
			.param("now", OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC))
			.query(UUID.class)
			.optional();
	}

	@Scheduled(initialDelayString = "PT5M", fixedDelayString = "PT6H")
	void forgetOld() {
		jdbc.sql("DELETE FROM email_tokens WHERE created_at < now() - interval '7 days'").update();
	}

	private static String hash(String token) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
