package com.questiverso.lab;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.questiverso.block.Blocks;
import com.questiverso.user.Audience;
import com.questiverso.quest.QuestType;
import com.questiverso.user.AuthorResponse;

@Repository
class LabRepository {

	static final String REPLAY_OPEN = """
			(l.status <> 'ended' OR NOT l.had_minor
			 OR EXISTS (SELECT 1 FROM lab_participants rp WHERE rp.lab_id = l.id AND rp.user_id = CAST(:viewer AS uuid))
			 OR EXISTS (SELECT 1 FROM users rm WHERE rm.id = CAST(:viewer AS uuid) AND rm.role IN ('moderator', 'admin')))
			"""
		.strip();

	private static final String LAB_COLUMNS = """
			l.id, l.type, l.title, l.status, l.scheduled_for, l.started_at, l.ended_at, l.forked_from_lab_id, l.forked_at_seq,
			l.format, l.host_id, h.username AS host_username, h.display_name AS host_display_name, h.avatar_id AS host_avatar_id,
			q.id AS quest_id, q.title AS quest_title, q.type AS quest_type,
			(SELECT count(*) FROM lab_events e WHERE e.lab_id = l.id) AS event_count,
			(SELECT count(*) FROM lab_reminders r WHERE r.lab_id = l.id) AS reminder_count
			FROM labs l
			JOIN quests q ON q.id = l.quest_id AND q.hidden_at IS NULL AND q.deleted_at IS NULL AND l.hidden_at IS NULL
			JOIN users h ON h.id = l.host_id
			""";

	private final JdbcClient jdbc;

	LabRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	boolean isQuestVisible(UUID questId) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM quests WHERE id = :id AND hidden_at IS NULL AND deleted_at IS NULL)")
			.param("id", questId)
			.query(Boolean.class)
			.single();
	}

	boolean isChat(UUID labId) {
		return jdbc.sql("SELECT format = 'chat' FROM labs WHERE id = :id")
			.param("id", labId)
			.query(Boolean.class)
			.optional()
			.orElse(false);
	}

	Optional<UUID> findLiveLabOf(UUID hostId) {
		return jdbc.sql("SELECT id FROM labs WHERE host_id = :host AND status = 'live'")
			.param("host", hostId)
			.query(UUID.class)
			.optional();
	}

	UUID create(UUID questId, UUID hostId, LabType type, String title, UUID forkedFrom, Long forkedAtSeq) {
		UUID id = jdbc.sql("""
				INSERT INTO labs (quest_id, host_id, type, title, status, started_at, forked_from_lab_id, forked_at_seq)
				VALUES (:quest, :host, :type, :title, 'live', now(), :forkedFrom, :forkedAtSeq)
				RETURNING id
				""")
			.param("quest", questId)
			.param("host", hostId)
			.param("type", type.value())
			.param("title", title)
			.param("forkedFrom", forkedFrom)
			.param("forkedAtSeq", forkedAtSeq)
			.query(UUID.class)
			.single();
		jdbc.sql("INSERT INTO lab_participants (lab_id, user_id, role) VALUES (:lab, :user, 'host')")
			.param("lab", id)
			.param("user", hostId)
			.update();
		return id;
	}

	UUID createScheduled(UUID questId, UUID hostId, LabType type, String title, Instant at) {
		UUID id = jdbc.sql("""
				INSERT INTO labs (quest_id, host_id, type, title, status, scheduled_for)
				VALUES (:quest, :host, :type, :title, 'scheduled', :at)
				RETURNING id
				""")
			.param("quest", questId)
			.param("host", hostId)
			.param("type", type.value())
			.param("title", title)
			.param("at", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
			.query(UUID.class)
			.single();
		jdbc.sql("INSERT INTO lab_participants (lab_id, user_id, role) VALUES (:lab, :user, 'host')")
			.param("lab", id)
			.param("user", hostId)
			.update();
		return id;
	}

	int countScheduledBy(UUID hostId) {
		return jdbc.sql("SELECT count(*) FROM labs WHERE host_id = :host AND status = 'scheduled'")
			.param("host", hostId)
			.query(Integer.class)
			.single();
	}

	boolean start(UUID labId) {
		return jdbc.sql("UPDATE labs SET status = 'live', started_at = now() WHERE id = :id AND status = 'scheduled'")
			.param("id", labId)
			.update() > 0;
	}

	boolean cancel(UUID labId) {
		return jdbc.sql("UPDATE labs SET status = 'canceled' WHERE id = :id AND status = 'scheduled'")
			.param("id", labId)
			.update() > 0;
	}

	void remind(UUID labId, UUID userId) {
		jdbc.sql("INSERT INTO lab_reminders (lab_id, user_id) VALUES (:lab, :user) ON CONFLICT DO NOTHING")
			.param("lab", labId)
			.param("user", userId)
			.update();
	}

	void forgetReminder(UUID labId, UUID userId) {
		jdbc.sql("DELETE FROM lab_reminders WHERE lab_id = :lab AND user_id = :user")
			.param("lab", labId)
			.param("user", userId)
			.update();
	}

	boolean isReminded(UUID labId, UUID userId) {
		if (userId == null) {
			return false;
		}
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM lab_reminders WHERE lab_id = :lab AND user_id = :user)")
			.param("lab", labId)
			.param("user", userId)
			.query(Boolean.class)
			.single();
	}

	List<LabResponse> findUpcoming(UUID viewerId, int limit) {
		return withPeople(jdbc.sql("SELECT " + LAB_COLUMNS + " WHERE l.status = 'scheduled' AND "
				+ Blocks.notBlocked("l.host_id") + " AND " + Audience.canSee("q.author_id") + " ORDER BY l.scheduled_for, l.id LIMIT :limit")
			.param("viewer", viewerId)
			.param("limit", limit)
			.query(LabRepository::toLab)
			.list());
	}

	List<LabResponse> findReplays(UUID viewerId, int minEvents, int days, int limit) {
		return withPeople(jdbc.sql("SELECT " + LAB_COLUMNS + """
				WHERE l.status = 'ended' AND l.format = 'chat' AND NOT l.had_minor AND l.ended_at > now() - make_interval(days => :days)
				AND (SELECT count(*) FROM lab_events e WHERE e.lab_id = l.id) >= :minEvents
				AND %s
				ORDER BY EXISTS (SELECT 1 FROM follows f WHERE f.follower_id = CAST(:viewer AS uuid) AND f.followed_id = l.host_id) DESC,
				         l.ended_at DESC
				LIMIT :limit
				""".formatted(Blocks.notBlocked("l.host_id") + " AND " + Audience.canSee("q.author_id")))
			.param("viewer", viewerId, java.sql.Types.OTHER)
			.param("days", days)
			.param("minEvents", minEvents)
			.param("limit", limit)
			.query(LabRepository::toLab)
			.list());
	}

	List<Due> remindHosts(Instant now) {
		return jdbc.sql("""
				UPDATE labs SET host_reminded_at = now()
				WHERE status = 'scheduled' AND scheduled_for <= :now AND host_reminded_at IS NULL
				RETURNING id, host_id
				""")
			.param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
			.query((row, number) -> new Due(row.getObject(1, UUID.class), row.getObject(2, UUID.class)))
			.list();
	}

	int cancelScheduledBefore(Instant limit) {
		return jdbc.sql("UPDATE labs SET status = 'canceled' WHERE status = 'scheduled' AND scheduled_for < :limit")
			.param("limit", OffsetDateTime.ofInstant(limit, ZoneOffset.UTC))
			.update();
	}

	Optional<LabResponse> find(UUID labId) {
		return jdbc.sql("SELECT " + LAB_COLUMNS + " WHERE l.id = :id")
			.param("id", labId)
			.query(LabRepository::toLab)
			.optional()
			.map(lab -> lab.withPeople(peopleOf(List.of(lab.id())).getOrDefault(lab.id(), List.of())));
	}

	List<LabResponse> findLive(UUID viewerId, int limit) {
		return withPeople(jdbc.sql("SELECT " + LAB_COLUMNS + " WHERE l.status = 'live' AND "
				+ Blocks.notBlocked("l.host_id") + " AND " + Audience.canSee("q.author_id") + " ORDER BY l.created_at DESC LIMIT :limit")
			.param("viewer", viewerId)
			.param("limit", limit)
			.query(LabRepository::toLab)
			.list());
	}

	List<LabResponse> findByQuest(UUID questId, UUID viewerId, int limit) {
		return withPeople(jdbc.sql("SELECT " + LAB_COLUMNS + """
				WHERE l.quest_id = :quest
				AND (l.status IN ('live', 'scheduled') OR (l.status = 'ended' AND EXISTS (SELECT 1 FROM lab_events e WHERE e.lab_id = l.id)))
				AND %s
				ORDER BY l.status = 'live' DESC, l.status = 'scheduled' DESC, l.scheduled_for, l.created_at DESC
				LIMIT :limit
				""".formatted(Blocks.notBlocked("l.host_id") + " AND " + Audience.canSee("q.author_id") + " AND " + REPLAY_OPEN))
			.param("quest", questId)
			.param("viewer", viewerId)
			.param("limit", limit)
			.query(LabRepository::toLab)
			.list());
	}

	boolean end(UUID labId) {
		return jdbc.sql("UPDATE labs SET status = 'ended', ended_at = now() WHERE id = :id AND status = 'live'")
			.param("id", labId)
			.update() > 0;
	}

	List<UUID> endAllLive() {
		return jdbc.sql("UPDATE labs SET status = 'ended', ended_at = now() WHERE status = 'live' RETURNING id")
			.query(UUID.class)
			.list();
	}

	boolean isEmailVerified(UUID userId) {
		return jdbc.sql("SELECT email_verified_at IS NOT NULL FROM users WHERE id = :id")
			.param("id", userId)
			.query(Boolean.class)
			.optional()
			.orElse(false);
	}

	boolean isModerator(UUID userId) {
		return jdbc.sql("SELECT role IN ('moderator', 'admin') FROM users WHERE id = :id")
			.param("id", userId)
			.query(Boolean.class)
			.optional()
			.orElse(false);
	}

	List<UUID> endIdleSince(Instant limit) {
		return jdbc.sql("""
				UPDATE labs l SET status = 'ended', ended_at = now()
				WHERE l.status = 'live'
				AND coalesce((SELECT max(e.created_at) FROM lab_events e WHERE e.lab_id = l.id), l.started_at) < :limit
				RETURNING l.id
				""")
			.param("limit", OffsetDateTime.ofInstant(limit, ZoneOffset.UTC))
			.query(UUID.class)
			.list();
	}

	Optional<String> findStatus(UUID labId) {
		return jdbc.sql("""
				SELECT l.status FROM labs l JOIN quests q ON q.id = l.quest_id
				WHERE l.id = :id AND l.hidden_at IS NULL AND q.hidden_at IS NULL AND q.deleted_at IS NULL
				""")
			.param("id", labId)
			.query(String.class)
			.optional();
	}

	Totals totals(UUID labId) {
		return jdbc.sql("SELECT coalesce(max(seq), 0), count(*), coalesce(sum(length(payload)), 0) FROM lab_events WHERE lab_id = :id")
			.param("id", labId)
			.query((row, number) -> new Totals(row.getLong(1), row.getLong(2), row.getLong(3)))
			.single();
	}

	LabEvent append(UUID labId, long seq, UUID authorId, byte[] payload) {
		return jdbc.sql("""
				INSERT INTO lab_events (lab_id, seq, author_id, payload) VALUES (:lab, :seq, :author, :payload)
				RETURNING seq, created_at
				""")
			.param("lab", labId)
			.param("seq", seq)
			.param("author", authorId)
			.param("payload", payload)
			.query((row, number) -> new LabEvent(row.getLong(1), instant(row, 2), payload))
			.single();
	}

	List<LabEvent> findEvents(UUID labId, long after, int limit) {
		return jdbc.sql("""
				SELECT seq, created_at, payload FROM lab_events WHERE lab_id = :lab AND seq > :after
				ORDER BY seq LIMIT :limit
				""")
			.param("lab", labId)
			.param("after", after)
			.param("limit", limit)
			.query((row, number) -> new LabEvent(row.getLong(1), instant(row, 2), row.getBytes(3)))
			.list();
	}

	void joined(UUID labId, UUID userId) {
		jdbc.sql("""
				INSERT INTO lab_participants (lab_id, user_id, role) VALUES (:lab, :user, 'speaker')
				ON CONFLICT (lab_id, user_id) DO UPDATE SET left_at = NULL
				""").param("lab", labId).param("user", userId).update();
		jdbc.sql("""
				UPDATE labs SET had_minor = true WHERE id = :lab AND NOT had_minor
				AND EXISTS (SELECT 1 FROM users u WHERE u.id = :user AND qv_is_minor(u.birth_date))
				""").param("lab", labId).param("user", userId).update();
	}

	boolean minorMayJoin(UUID labId, UUID userId) {
		return jdbc.sql("""
				SELECT NOT EXISTS (SELECT 1 FROM users u WHERE u.id = :user AND qv_is_minor(u.birth_date))
				    OR EXISTS (SELECT 1 FROM labs l WHERE l.id = :lab AND (l.host_id = :user OR EXISTS (
				        SELECT 1 FROM follows f WHERE f.follower_id = :user AND f.followed_id = l.host_id)))
				""").param("lab", labId).param("user", userId).query(Boolean.class).single();
	}

	List<UUID> findLiveHostedBy(UUID hostId) {
		return jdbc.sql("SELECT id FROM labs WHERE host_id = :host AND status = 'live'")
			.param("host", hostId)
			.query(UUID.class)
			.list();
	}

	Optional<UUID> findHost(UUID labId) {
		return jdbc.sql("SELECT host_id FROM labs WHERE id = :id")
			.param("id", labId)
			.query(UUID.class)
			.optional();
	}

	boolean visibleTo(UUID labId, UUID viewerId) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM labs l JOIN quests q ON q.id = l.quest_id WHERE l.id = :lab AND coalesce("
				+ Audience.canSee("q.author_id") + ", false) AND " + REPLAY_OPEN + ")")
			.param("lab", labId)
			.param("viewer", viewerId, java.sql.Types.OTHER)
			.query(Boolean.class)
			.single();
	}

	boolean isRemoved(UUID labId, UUID userId) {
		return jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM lab_participants WHERE lab_id = :lab AND user_id = :user AND removed_at IS NOT NULL)
				""").param("lab", labId).param("user", userId).query(Boolean.class).single();
	}

	void remove(UUID labId, UUID userId) {
		jdbc.sql("""
				INSERT INTO lab_participants (lab_id, user_id, role, left_at, removed_at) VALUES (:lab, :user, 'viewer', now(), now())
				ON CONFLICT (lab_id, user_id) DO UPDATE SET removed_at = now(), left_at = coalesce(lab_participants.left_at, now())
				""").param("lab", labId).param("user", userId).update();
	}

	boolean hide(UUID labId) {
		return jdbc.sql("""
				UPDATE labs SET hidden_at = now(),
				    ended_at = CASE WHEN status = 'live' THEN now() ELSE ended_at END,
				    status = CASE WHEN status = 'live' THEN 'ended' ELSE status END
				WHERE id = :id AND hidden_at IS NULL
				""").param("id", labId).update() > 0;
	}

	boolean restore(UUID labId) {
		return jdbc.sql("UPDATE labs SET hidden_at = NULL WHERE id = :id AND hidden_at IS NOT NULL")
			.param("id", labId)
			.update() > 0;
	}

	boolean exists(UUID labId) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM labs WHERE id = :id)").param("id", labId).query(Boolean.class).single();
	}

	void left(UUID labId, UUID userId) {
		jdbc.sql("UPDATE lab_participants SET left_at = now() WHERE lab_id = :lab AND user_id = :user")
			.param("lab", labId)
			.param("user", userId)
			.update();
	}

	Optional<AuthorResponse> findPerson(UUID userId) {
		return jdbc.sql("SELECT id, username, display_name, avatar_id FROM users WHERE id = :id")
			.param("id", userId)
			.query((row, number) -> AuthorResponse.of(row.getObject(1, UUID.class), row.getString(2), row.getString(3),
					row.getObject(4, UUID.class)))
			.optional();
	}

	private List<LabResponse> withPeople(List<LabResponse> labs) {
		Map<UUID, List<AuthorResponse>> people = peopleOf(labs.stream().map(LabResponse::id).toList());
		return labs.stream().map(lab -> lab.withPeople(people.getOrDefault(lab.id(), List.of()))).toList();
	}

	private Map<UUID, List<AuthorResponse>> peopleOf(Collection<UUID> labIds) {
		Map<UUID, List<AuthorResponse>> people = new LinkedHashMap<>();
		if (labIds.isEmpty()) {
			return people;
		}
		jdbc.sql("""
				SELECT p.lab_id, u.id, u.username, u.display_name, u.avatar_id
				FROM lab_participants p JOIN users u ON u.id = p.user_id
				WHERE p.lab_id IN (:ids) AND p.removed_at IS NULL ORDER BY p.role = 'host' DESC, p.joined_at
				""")
			.param("ids", labIds)
			.query((ResultSet row) -> {
				people.computeIfAbsent(row.getObject(1, UUID.class), key -> new ArrayList<>())
					.add(AuthorResponse.of(row.getObject(2, UUID.class), row.getString(3), row.getString(4),
							row.getObject(5, UUID.class)));
			});
		return people;
	}

	private static LabResponse toLab(ResultSet row, int number) throws SQLException {
		UUID forkedFrom = row.getObject("forked_from_lab_id", UUID.class);
		long forkedAt = row.getLong("forked_at_seq");
		return new LabResponse(row.getObject("id", UUID.class),
				new LabResponse.QuestRef(row.getObject("quest_id", UUID.class), row.getString("quest_title"),
						QuestType.fromValue(row.getString("quest_type"))),
				AuthorResponse.of(row.getObject("host_id", UUID.class), row.getString("host_username"),
						row.getString("host_display_name"), row.getObject("host_avatar_id", UUID.class)),
				LabType.fromValue(row.getString("type")), row.getString("title"),
				LabStatus.fromValue(row.getString("status")), instant(row, "scheduled_for"), instant(row, "started_at"),
				instant(row, "ended_at"), forkedFrom == null ? null : new LabResponse.ForkRef(forkedFrom, forkedAt),
				row.getLong("event_count"), row.getLong("reminder_count"), false, List.of(), row.getString("format"));
	}

	private static Instant instant(ResultSet row, String column) throws SQLException {
		OffsetDateTime value = row.getObject(column, OffsetDateTime.class);
		return value == null ? null : value.toInstant();
	}

	private static Instant instant(ResultSet row, int column) throws SQLException {
		return row.getObject(column, OffsetDateTime.class).toInstant();
	}

	record Totals(long lastSeq, long count, long bytes) {
	}

	record Due(UUID labId, UUID hostId) {
	}

}
