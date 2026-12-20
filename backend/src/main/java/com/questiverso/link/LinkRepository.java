package com.questiverso.link;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.questiverso.block.Blocks;
import com.questiverso.user.Audience;
import com.questiverso.user.AuthorResponse;

@Repository
class LinkRepository {

	private static final String VISIBLE = "hidden_at IS NULL AND deleted_at IS NULL";

	private static final String LINK_COLUMNS = """
			q.id AS quest_id, q.title, q.type, l.relation, l.created_at, l.from_quest_id,
			u.id AS creator_id, u.username, u.display_name, u.avatar_id, l.created_by,
			(SELECT author_id FROM quests WHERE id = l.from_quest_id) AS from_author_id
			""";

	private final JdbcClient jdbc;

	LinkRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	boolean isVisible(UUID questId) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM quests WHERE id = :id AND " + VISIBLE + ")")
			.param("id", questId)
			.query(Boolean.class)
			.single();
	}

	boolean existsBetween(UUID one, UUID other) {
		return jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM quest_links WHERE (from_quest_id = :one AND to_quest_id = :other)
				OR (from_quest_id = :other AND to_quest_id = :one))
				""").param("one", one).param("other", other).query(Boolean.class).single();
	}

	void add(UUID from, UUID to, LinkRelation relation, UUID createdBy) {
		jdbc.sql("""
				INSERT INTO quest_links (from_quest_id, to_quest_id, relation, created_by)
				VALUES (:from, :to, :relation, :createdBy)
				""")
			.param("from", from)
			.param("to", to)
			.param("relation", relation.value())
			.param("createdBy", createdBy)
			.update();
	}

	Optional<Owners> findOwners(UUID from, UUID to) {
		return jdbc.sql("""
				SELECT l.created_by, q.author_id FROM quest_links l JOIN quests q ON q.id = l.from_quest_id
				WHERE l.from_quest_id = :from AND l.to_quest_id = :to
				""")
			.param("from", from)
			.param("to", to)
			.query((row, number) -> new Owners(row.getObject(1, UUID.class), row.getObject(2, UUID.class)))
			.optional();
	}

	void remove(UUID from, UUID to) {
		jdbc.sql("DELETE FROM quest_links WHERE from_quest_id = :from AND to_quest_id = :to")
			.param("from", from)
			.param("to", to)
			.update();
	}

	List<LinkResponse> findOutgoing(UUID questId, UUID viewerId) {
		return findLinks("l.from_quest_id = :id", "l.to_quest_id", questId, viewerId);
	}

	List<LinkResponse> findIncoming(UUID questId, UUID viewerId) {
		return findLinks("l.to_quest_id = :id", "l.from_quest_id", questId, viewerId);
	}

	Optional<LinkResponse> findOne(UUID from, UUID to, UUID viewerId) {
		return findOutgoing(from, viewerId).stream().filter(link -> link.quest().id().equals(to)).findFirst();
	}

	List<QuestMapResponse.Node> findNeighborhood(UUID questId, int depth, UUID viewerId, int limit) {
		return jdbc.sql("""
				WITH RECURSIVE edges AS (
				    SELECT l.from_quest_id AS a, l.to_quest_id AS b FROM quest_links l
				    JOIN quests f ON f.id = l.from_quest_id AND f.hidden_at IS NULL AND f.deleted_at IS NULL
				    JOIN quests t ON t.id = l.to_quest_id AND t.hidden_at IS NULL AND t.deleted_at IS NULL
				    WHERE %s AND %s
				), walk (id, distance) AS (
				    SELECT CAST(:id AS uuid), 0
				    UNION
				    SELECT CASE WHEN e.a = w.id THEN e.b ELSE e.a END, w.distance + 1
				    FROM walk w JOIN edges e ON e.a = w.id OR e.b = w.id
				    WHERE w.distance < :depth
				), nearest AS (
				    SELECT id, min(distance) AS distance FROM walk GROUP BY id
				)
				SELECT q.id, q.title, q.type, n.distance FROM nearest n JOIN quests q ON q.id = n.id
				ORDER BY n.distance, q.id DESC LIMIT :limit
				""".formatted(Blocks.notBlocked("f.author_id") + " AND " + Audience.canSee("f.author_id"), Blocks.notBlocked("t.author_id") + " AND " + Audience.canSee("t.author_id")))
			.param("id", questId)
			.param("viewer", viewerId)
			.param("depth", depth)
			.param("limit", limit)
			.query((row, number) -> new QuestMapResponse.Node(row.getObject("id", UUID.class),
					row.getString("title"), row.getString("type"), row.getInt("distance")))
			.list();
	}

	List<QuestMapResponse.Edge> findEdgesAmong(Collection<UUID> questIds) {
		return jdbc.sql("""
				SELECT from_quest_id, to_quest_id, relation FROM quest_links
				WHERE from_quest_id IN (:ids) AND to_quest_id IN (:ids) ORDER BY created_at
				""")
			.param("ids", questIds)
			.query((row, number) -> new QuestMapResponse.Edge(row.getObject(1, UUID.class),
					row.getObject(2, UUID.class), LinkRelation.fromValue(row.getString(3))))
			.list();
	}

	private List<LinkResponse> findLinks(String condition, String otherSide, UUID questId, UUID viewerId) {
		return jdbc.sql("SELECT " + LINK_COLUMNS + """
				FROM quest_links l
				JOIN quests q ON q.id = %s AND q.hidden_at IS NULL AND q.deleted_at IS NULL
				JOIN users u ON u.id = l.created_by
				WHERE %s AND %s ORDER BY l.created_at DESC
				""".formatted(otherSide, condition, Blocks.notBlocked("q.author_id") + " AND " + Audience.canSee("q.author_id")))
			.param("id", questId)
			.param("viewer", viewerId)
			.query((row, number) -> toLink(row, viewerId))
			.list();
	}

	private static LinkResponse toLink(ResultSet row, UUID viewerId) throws SQLException {
		UUID creator = row.getObject("created_by", UUID.class);
		UUID fromAuthor = row.getObject("from_author_id", UUID.class);
		boolean removable = viewerId != null && (viewerId.equals(creator) || viewerId.equals(fromAuthor));
		return new LinkResponse(
				new LinkResponse.QuestRef(row.getObject("quest_id", UUID.class), row.getString("title"),
						row.getString("type")),
				LinkRelation.fromValue(row.getString("relation")),
				AuthorResponse.of(row.getObject("creator_id", UUID.class), row.getString("username"),
						row.getString("display_name"), row.getObject("avatar_id", UUID.class)),
				row.getTimestamp("created_at").toInstant(), removable);
	}

	record Owners(UUID createdBy, UUID fromAuthor) {

		boolean includes(UUID userId) {
			return userId.equals(createdBy) || userId.equals(fromAuthor);
		}

	}

}
