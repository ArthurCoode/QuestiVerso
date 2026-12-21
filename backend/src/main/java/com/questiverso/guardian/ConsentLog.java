package com.questiverso.guardian;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.json.JsonMapper;

@Repository
public class ConsentLog {

	private final JdbcClient jdbc;

	private final JsonMapper json;

	ConsentLog(JdbcClient jdbc, JsonMapper json) {
		this.jdbc = jdbc;
		this.json = json;
	}

	public void record(UUID minorId, UUID actorId, String kind, Map<String, ?> detail) {
		jdbc.sql("""
				INSERT INTO consent_events (minor_id, actor_id, kind, detail)
				VALUES (:minor, :actor, :kind, CAST(:detail AS jsonb))
				""")
			.param("minor", minorId)
			.param("actor", actorId)
			.param("kind", kind)
			.param("detail", json.writeValueAsString(detail))
			.update();
	}

	public List<Map<String, Object>> history(UUID minorId) {
		return jdbc.sql("""
				SELECT e.kind, e.detail::text AS detail, e.created_at AS at, a.username AS actor
				FROM consent_events e LEFT JOIN users a ON a.id = e.actor_id
				WHERE e.minor_id = :minor ORDER BY e.created_at, e.id
				""")
			.param("minor", minorId)
			.query()
			.listOfRows();
	}

}
