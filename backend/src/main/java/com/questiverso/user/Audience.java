package com.questiverso.user;

import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class Audience {

	public static final String PRIVATE = "Este conteúdo é de um perfil privado. Siga a pessoa para ver";

	private final JdbcClient jdbc;

	Audience(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public static String canSee(String authorColumn) {
		return """
				(NOT EXISTS (SELECT 1 FROM users pu WHERE pu.id = %1$s AND pu.private_profile)
				 OR %1$s = CAST(:viewer AS uuid)
				 OR EXISTS (SELECT 1 FROM follows pf WHERE pf.followed_id = %1$s AND pf.follower_id = CAST(:viewer AS uuid)))
				""".formatted(authorColumn);
	}

	public static String isOpen(String authorColumn) {
		return "NOT EXISTS (SELECT 1 FROM users pu WHERE pu.id = %s AND pu.private_profile)".formatted(authorColumn);
	}

	public boolean canSee(UUID viewerId, UUID authorId) {
		return jdbc.sql("SELECT coalesce(" + canSee("CAST(:author AS uuid)") + """
				OR EXISTS (SELECT 1 FROM users mu WHERE mu.id = CAST(:viewer AS uuid) AND mu.role IN ('moderator', 'admin')), false)
				""")
			.param("author", authorId)
			.param("viewer", viewerId, java.sql.Types.OTHER)
			.query(Boolean.class)
			.single();
	}

	public boolean isOpen(UUID authorId) {
		return jdbc.sql("SELECT " + isOpen("CAST(:author AS uuid)")).param("author", authorId).query(Boolean.class).single();
	}

	public Set<UUID> privateFollowedBy(UUID viewerId) {
		if (viewerId == null) {
			return Set.of();
		}
		return jdbc.sql("""
				SELECT f.followed_id FROM follows f JOIN users u ON u.id = f.followed_id
				WHERE f.follower_id = :viewer AND u.private_profile
				""").param("viewer", viewerId).query(UUID.class).set();
	}

}
