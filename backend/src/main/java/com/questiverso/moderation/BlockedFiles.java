package com.questiverso.moderation;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class BlockedFiles {

	public static final String REFUSED = "Este arquivo não pode ser enviado ao QuestiVerso";

	private final JdbcClient jdbc;

	BlockedFiles(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public boolean isBlocked(String sha256) {
		return sha256 != null && jdbc.sql("SELECT EXISTS (SELECT 1 FROM blocked_files WHERE sha256 = :sha)")
			.param("sha", sha256)
			.query(Boolean.class)
			.single();
	}

	boolean block(String sha256, String kind, String reason, UUID moderatorId) {
		return sha256 != null && jdbc.sql("""
				INSERT INTO blocked_files (sha256, kind, reason, blocked_by) VALUES (:sha, :kind, :reason, :by)
				ON CONFLICT (sha256) DO NOTHING
				""")
			.param("sha", sha256)
			.param("kind", kind)
			.param("reason", reason)
			.param("by", moderatorId)
			.update() > 0;
	}

	public static String sha256(byte[] bytes) {
		return HexFormat.of().formatHex(digest().digest(bytes));
	}

	public static String sha256(InputStream input) throws IOException {
		MessageDigest digest = digest();
		byte[] buffer = new byte[64 * 1024];
		int read;
		while ((read = input.read(buffer)) != -1) {
			digest.update(buffer, 0, read);
		}
		return HexFormat.of().formatHex(digest.digest());
	}

	private static MessageDigest digest() {
		try {
			return MessageDigest.getInstance("SHA-256");
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
