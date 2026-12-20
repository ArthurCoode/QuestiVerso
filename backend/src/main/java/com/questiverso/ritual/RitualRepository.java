package com.questiverso.ritual;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.questiverso.user.Audience;
import com.questiverso.user.AuthorResponse;

@Repository
class RitualRepository {

	private static final int EXCERPT = 280;

	private static final String QUEST_COLUMNS = """
			q.id AS quest_id, q.title AS quest_title, q.type AS quest_type,
			a.id AS author_id, a.username AS author_username, a.display_name AS author_name, a.avatar_id AS author_avatar,
			(SELECT count(*) FROM contributions c WHERE c.quest_id = q.id AND c.hidden_at IS NULL AND c.deleted_at IS NULL) AS answers,
			(SELECT count(*) FROM reactions r JOIN contributions c ON c.id = r.contribution_id WHERE c.quest_id = q.id) AS thinks
			""";

	private static final String VISIBLE_QUEST = "q.hidden_at IS NULL AND q.deleted_at IS NULL AND a.deleted_at IS NULL"
			+ " AND NOT a.private_profile AND " + Audience.isOpen("q.author_id");

	private final JdbcClient jdbc;

	RitualRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	Optional<DailyQuestion> daily(LocalDate day) {
		return jdbc.sql("SELECT d.day, d.chosen_by IS NOT NULL AS chosen, " + QUEST_COLUMNS + """
				FROM daily_questions d JOIN quests q ON q.id = d.quest_id JOIN users a ON a.id = q.author_id
				WHERE d.day = :day AND %s
				""".formatted(VISIBLE_QUEST))
			.param("day", day)
			.query(RitualRepository::toDaily)
			.optional();
	}


	Optional<UUID> drawQuest(LocalDate day, int candidates) {
		return jdbc.sql("""
				SELECT id FROM (
				    SELECT q.id FROM quests q JOIN users a ON a.id = q.author_id
				    WHERE %s
				      AND NOT EXISTS (SELECT 1 FROM daily_questions d WHERE d.quest_id = q.id AND d.day > CAST(:day AS date) - 60)
				    ORDER BY 3 * (SELECT count(*) FROM reactions r JOIN contributions c ON c.id = r.contribution_id
				                  WHERE c.quest_id = q.id AND r.created_at > now() - interval '7 days')
				           + (SELECT count(*) FROM contributions c WHERE c.quest_id = q.id AND c.hidden_at IS NULL
				                  AND c.deleted_at IS NULL AND c.created_at > now() - interval '7 days') DESC,
				             q.created_at DESC
				    LIMIT :candidates
				) top ORDER BY random() LIMIT 1
				""".formatted(VISIBLE_QUEST))
			.param("day", day)
			.param("candidates", candidates)
			.query(UUID.class)
			.optional();
	}

	void saveDraw(LocalDate day, UUID questId) {
		jdbc.sql("""
				INSERT INTO daily_questions (day, quest_id) VALUES (:day, :quest)
				ON CONFLICT (day) DO UPDATE SET quest_id = EXCLUDED.quest_id, chosen_by = NULL, created_at = now()
				WHERE NOT EXISTS (SELECT 1 FROM quests q JOIN users a ON a.id = q.author_id
				                  WHERE q.id = daily_questions.quest_id AND %s)
				""".formatted(VISIBLE_QUEST)).param("day", day).param("quest", questId).update();
	}

	void choose(LocalDate day, UUID questId, UUID moderatorId) {
		jdbc.sql("""
				INSERT INTO daily_questions (day, quest_id, chosen_by) VALUES (:day, :quest, :moderator)
				ON CONFLICT (day) DO UPDATE SET quest_id = EXCLUDED.quest_id, chosen_by = EXCLUDED.chosen_by, created_at = now()
				""").param("day", day).param("quest", questId).param("moderator", moderatorId).update();
	}

	boolean forget(LocalDate day) {
		return jdbc.sql("DELETE FROM daily_questions WHERE day = :day").param("day", day).update() > 0;
	}

	boolean isQuestVisible(UUID questId) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM quests q JOIN users a ON a.id = q.author_id WHERE q.id = :id AND "
				+ VISIBLE_QUEST + ")").param("id", questId).query(Boolean.class).single();
	}

	List<DailyQuestion> dailyArchive(LocalDate before, int limit) {
		return jdbc.sql("SELECT d.day, d.chosen_by IS NOT NULL AS chosen, " + QUEST_COLUMNS + """
				FROM daily_questions d JOIN quests q ON q.id = d.quest_id JOIN users a ON a.id = q.author_id
				WHERE d.day < :before AND %s
				ORDER BY d.day DESC LIMIT :limit
				""".formatted(VISIBLE_QUEST))
			.param("before", before)
			.param("limit", limit)
			.query(RitualRepository::toDaily)
			.list();
	}

	List<DailyQuestion> planned(LocalDate from, LocalDate to) {
		return jdbc.sql("SELECT d.day, d.chosen_by IS NOT NULL AS chosen, " + QUEST_COLUMNS + """
				FROM daily_questions d JOIN quests q ON q.id = d.quest_id JOIN users a ON a.id = q.author_id
				WHERE d.day BETWEEN :from AND :to
				ORDER BY d.day
				""")
			.param("from", from)
			.param("to", to)
			.query(RitualRepository::toDaily)
			.list();
	}

	Optional<WeeklyAnswer> weekly(LocalDate week) {
		return weeklyWhere("w.week = :week", week, 1).stream().findFirst();
	}

	boolean hasWeekly(LocalDate week) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM weekly_answers WHERE week = :week)")
			.param("week", week)
			.query(Boolean.class)
			.single();
	}

	List<WeeklyAnswer> weeklyArchive(LocalDate before, int limit) {
		return weeklyWhere("w.week < :week", before, limit);
	}

	Optional<Winner> mostThought(OffsetDateTime from, OffsetDateTime to) {
		return jdbc.sql("""
				SELECT c.id, c.author_id, count(*) AS reactions
				FROM reactions r
				JOIN contributions c ON c.id = r.contribution_id
				JOIN quests q ON q.id = c.quest_id
				JOIN users u ON u.id = c.author_id
				WHERE r.created_at >= :from AND r.created_at < :to
				  AND c.hidden_at IS NULL AND c.deleted_at IS NULL AND q.hidden_at IS NULL AND q.deleted_at IS NULL
				  AND u.deleted_at IS NULL AND NOT u.private_profile AND %s
				GROUP BY c.id, c.author_id
				ORDER BY count(*) DESC, min(r.created_at)
				LIMIT 1
				""".formatted(Audience.isOpen("q.author_id")))
			.param("from", from)
			.param("to", to)
			.query((row, number) -> new Winner(row.getObject(1, UUID.class), row.getObject(2, UUID.class), row.getInt(3)))
			.optional();
	}

	boolean saveWeekly(LocalDate week, Winner winner) {
		return jdbc.sql("""
				INSERT INTO weekly_answers (week, contribution_id, reactions) VALUES (:week, :contribution, :reactions)
				ON CONFLICT (week) DO NOTHING
				""")
			.param("week", week)
			.param("contribution", winner.contributionId())
			.param("reactions", winner.reactions())
			.update() > 0;
	}

	private List<WeeklyAnswer> weeklyWhere(String condition, LocalDate week, int limit) {
		return jdbc.sql("""
				SELECT w.week, w.reactions, c.id, c.body, c.depth_level, c.angle,
				       a.id, a.username, a.display_name, a.avatar_id, q.id, q.title
				FROM weekly_answers w
				JOIN contributions c ON c.id = w.contribution_id
				JOIN quests q ON q.id = c.quest_id
				JOIN users a ON a.id = c.author_id
				WHERE %s AND c.hidden_at IS NULL AND c.deleted_at IS NULL AND %s
				ORDER BY w.week DESC LIMIT :limit
				""".formatted(condition, VISIBLE_QUEST))
			.param("week", week)
			.param("limit", limit)
			.query((row, number) -> new WeeklyAnswer(row.getObject(1, LocalDate.class), row.getObject(3, UUID.class),
					excerpt(row.getString(4)), row.getString(5), row.getString(6),
					AuthorResponse.of(row.getObject(7, UUID.class), row.getString(8), row.getString(9),
							row.getObject(10, UUID.class)),
					row.getObject(11, UUID.class), row.getString(12), row.getInt(2)))
			.list();
	}

	private static DailyQuestion toDaily(ResultSet row, int number) throws SQLException {
		return new DailyQuestion(row.getObject("day", LocalDate.class),
				new RitualQuest(row.getObject("quest_id", UUID.class), row.getString("quest_title"),
						row.getString("quest_type"),
						AuthorResponse.of(row.getObject("author_id", UUID.class), row.getString("author_username"),
								row.getString("author_name"), row.getObject("author_avatar", UUID.class)),
						row.getLong("answers"), row.getLong("thinks")),
				row.getBoolean("chosen"));
	}

	private static String excerpt(String text) {
		String flat = text.replaceAll("\\s+", " ").strip();
		return flat.length() <= EXCERPT ? flat : flat.substring(0, EXCERPT).strip() + "…";
	}

	record Winner(UUID contributionId, UUID authorId, int reactions) {
	}

}
