package com.questiverso.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class GuardianConsents {

	private final SecureRandom random = new SecureRandom();

	private final JdbcClient jdbc;

	GuardianConsents(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	String request(UUID userId, String guardianName, String guardianEmail, Instant expiresAt) {
		byte[] bytes = new byte[32];
		random.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		jdbc.sql("""
				INSERT INTO guardian_consents (user_id, guardian_name, guardian_email, token_hash, expires_at)
				VALUES (:user, :name, :email, :hash, :expires)
				""")
			.param("user", userId)
			.param("name", guardianName)
			.param("email", guardianEmail)
			.param("hash", hash(token))
			.param("expires", OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
			.update();
		return token;
	}

	Optional<Pending> find(String token, Instant now) {
		if (token == null || token.isBlank() || token.length() > 100) {
			return Optional.empty();
		}
		return jdbc.sql("""
				SELECT g.user_id, u.display_name, g.guardian_name FROM guardian_consents g JOIN users u ON u.id = g.user_id
				WHERE g.token_hash = :hash AND g.consented_at IS NULL AND g.revoked_at IS NULL AND g.expires_at > :now
				  AND u.deleted_at IS NULL
				""")
			.param("hash", hash(token))
			.param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
			.query((row, number) -> new Pending(row.getObject(1, UUID.class), row.getString(2), row.getString(3)))
			.optional();
	}

	boolean decide(String token, boolean consent, Instant now) {
		String column = consent ? "consented_at" : "revoked_at";
		return jdbc.sql("""
				UPDATE guardian_consents SET %s = :now
				WHERE token_hash = :hash AND consented_at IS NULL AND revoked_at IS NULL AND expires_at > :now
				""".formatted(column))
			.param("hash", hash(token))
			.param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
			.update() > 0;
	}

	boolean isPending(UUID userId) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM guardian_consents WHERE user_id = :user AND consented_at IS NULL)")
			.param("user", userId)
			.query(Boolean.class)
			.single();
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

	record Pending(UUID userId, String childName, String guardianName) {
	}

}
