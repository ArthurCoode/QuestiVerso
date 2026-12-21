package com.questiverso.guardian;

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
public class GuardianInvites {

	private final SecureRandom random = new SecureRandom();

	private final JdbcClient jdbc;

	GuardianInvites(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public String create(UUID minorId, String guardianName, String guardianEmail, Instant expiresAt) {
		byte[] bytes = new byte[32];
		random.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		jdbc.sql("""
				INSERT INTO guardian_consents (user_id, guardian_name, guardian_email, token_hash, expires_at)
				VALUES (:user, :name, :email, :hash, :expires)
				ON CONFLICT (user_id) DO UPDATE SET guardian_name = EXCLUDED.guardian_name,
				    guardian_email = EXCLUDED.guardian_email, token_hash = EXCLUDED.token_hash,
				    expires_at = EXCLUDED.expires_at, consented_at = NULL, revoked_at = NULL, guardian_id = NULL,
				    created_at = now()
				""")
			.param("user", minorId)
			.param("name", guardianName)
			.param("email", guardianEmail)
			.param("hash", hash(token))
			.param("expires", OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
			.update();
		return token;
	}

	Optional<Invite> find(String token, Instant now) {
		if (token == null || token.isBlank() || token.length() > 100) {
			return Optional.empty();
		}
		return jdbc.sql("""
				SELECT g.user_id, u.display_name, u.username, g.guardian_name, g.guardian_email
				FROM guardian_consents g JOIN users u ON u.id = g.user_id
				WHERE g.token_hash = :hash AND g.consented_at IS NULL AND g.revoked_at IS NULL AND g.expires_at > :now
				  AND u.deleted_at IS NULL
				""")
			.param("hash", hash(token))
			.param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
			.query((row, number) -> new Invite(row.getObject(1, UUID.class), row.getString(2), row.getString(3),
					row.getString(4), row.getString(5)))
			.optional();
	}

	boolean accept(String token, UUID guardianId, Instant now) {
		return jdbc.sql("""
				UPDATE guardian_consents SET consented_at = :now, guardian_id = :guardian
				WHERE token_hash = :hash AND consented_at IS NULL AND revoked_at IS NULL AND expires_at > :now
				""")
			.param("hash", hash(token))
			.param("guardian", guardianId)
			.param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
			.update() > 0;
	}

	boolean refuse(String token, Instant now) {
		return jdbc.sql("""
				UPDATE guardian_consents SET revoked_at = :now
				WHERE token_hash = :hash AND consented_at IS NULL AND revoked_at IS NULL AND expires_at > :now
				""")
			.param("hash", hash(token))
			.param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
			.update() > 0;
	}

	Optional<Pending> pending(UUID minorId) {
		return jdbc.sql("""
				SELECT guardian_name, guardian_email, created_at, expires_at, revoked_at FROM guardian_consents
				WHERE user_id = :user AND consented_at IS NULL
				""")
			.param("user", minorId)
			.query((row, number) -> new Pending(row.getString(1), mask(row.getString(2)),
					row.getObject(3, OffsetDateTime.class).toInstant(),
					row.getObject(4, OffsetDateTime.class) == null ? null : row.getObject(4, OffsetDateTime.class).toInstant(),
					row.getObject(5) != null))
			.optional();
	}

	int sentToday(UUID minorId) {
		return jdbc.sql("""
				SELECT count(*) FROM consent_events WHERE minor_id = :user AND kind = 'requested'
				  AND created_at > now() - interval '1 day'
				""")
			.param("user", minorId)
			.query(Integer.class)
			.single();
	}

	static String mask(String email) {
		int at = email.indexOf('@');
		if (at <= 1) {
			return email;
		}
		return email.charAt(0) + "•".repeat(Math.min(at - 1, 6)) + email.substring(at);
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

	record Invite(UUID minorId, String childName, String childUsername, String guardianName, String guardianEmail) {
	}

	record Pending(String guardianName, String guardianEmail, Instant sentAt, Instant expiresAt, boolean refused) {
	}

}
