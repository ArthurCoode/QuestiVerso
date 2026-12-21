package com.questiverso.guardian;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class GuardianLinks {

	private static final String COLUMNS = """
			l.minor_id, l.guardian_id, l.linked_at, l.daily_minutes, l.rest_from, l.rest_until, l.approve_followers,
			l.suspended_at
			""";

	private final JdbcClient jdbc;

	GuardianLinks(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Optional<Link> forMinor(UUID minorId) {
		return jdbc.sql("SELECT " + COLUMNS + " FROM guardian_links l WHERE l.minor_id = :minor")
			.param("minor", minorId)
			.query(GuardianLinks::link)
			.optional();
	}

	List<Link> forGuardian(UUID guardianId) {
		return jdbc.sql("""
				SELECT %s FROM guardian_links l JOIN users m ON m.id = l.minor_id
				WHERE l.guardian_id = :guardian AND m.deleted_at IS NULL ORDER BY l.linked_at
				""".formatted(COLUMNS))
			.param("guardian", guardianId)
			.query(GuardianLinks::link)
			.list();
	}

	int countFor(UUID guardianId) {
		return jdbc.sql("SELECT count(*) FROM guardian_links WHERE guardian_id = :guardian")
			.param("guardian", guardianId)
			.query(Integer.class)
			.single();
	}

	boolean link(UUID minorId, UUID guardianId) {
		return jdbc.sql("""
				INSERT INTO guardian_links (minor_id, guardian_id) VALUES (:minor, :guardian)
				ON CONFLICT (minor_id) DO NOTHING
				""")
			.param("minor", minorId)
			.param("guardian", guardianId)
			.update() > 0;
	}

	boolean controls(UUID minorId, UUID guardianId, Controls controls) {
		return jdbc.sql("""
				UPDATE guardian_links SET daily_minutes = :minutes, rest_from = :from, rest_until = :until,
				       approve_followers = :approve
				WHERE minor_id = :minor AND guardian_id = :guardian
				""")
			.param("minutes", controls.dailyMinutes())
			.param("from", controls.restFrom())
			.param("until", controls.restUntil())
			.param("approve", controls.approveFollowers())
			.param("minor", minorId)
			.param("guardian", guardianId)
			.update() > 0;
	}

	boolean suspend(UUID minorId, UUID guardianId, boolean suspended) {
		return jdbc.sql("""
				UPDATE guardian_links SET suspended_at = CASE WHEN :suspended THEN now() END
				WHERE minor_id = :minor AND guardian_id = :guardian
				  AND (suspended_at IS NULL) = :suspended
				""")
			.param("suspended", suspended)
			.param("minor", minorId)
			.param("guardian", guardianId)
			.update() > 0;
	}

	public void removeFor(UUID userId) {
		jdbc.sql("DELETE FROM guardian_links WHERE minor_id = :user OR guardian_id = :user").param("user", userId).update();
	}

	List<UUID> reachedAdulthood() {
		return jdbc.sql("""
				SELECT l.minor_id FROM guardian_links l JOIN users u ON u.id = l.minor_id
				WHERE NOT qv_is_minor(u.birth_date)
				""")
			.query(UUID.class)
			.list();
	}

	void remove(UUID minorId) {
		jdbc.sql("DELETE FROM guardian_links WHERE minor_id = :minor").param("minor", minorId).update();
	}

	private static Link link(ResultSet row, int number) throws SQLException {
		OffsetDateTime suspended = row.getObject(8, OffsetDateTime.class);
		return new Link(row.getObject(1, UUID.class), row.getObject(2, UUID.class),
				row.getObject(3, OffsetDateTime.class).toInstant(), (Integer) row.getObject(4, Integer.class),
				(Integer) row.getObject(5, Integer.class), (Integer) row.getObject(6, Integer.class), row.getBoolean(7),
				suspended == null ? null : suspended.toInstant());
	}

	public record Link(UUID minorId, UUID guardianId, Instant linkedAt, Integer dailyMinutes, Integer restFrom,
			Integer restUntil, boolean approveFollowers, Instant suspendedAt) {

		Controls controls() {
			return new Controls(dailyMinutes, restFrom, restUntil, approveFollowers);
		}

	}

	public record Controls(Integer dailyMinutes, Integer restFrom, Integer restUntil, boolean approveFollowers) {
	}

}
