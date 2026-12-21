package com.questiverso.moderation;

public final class SafetyQueue {

	static final String OWNER = """
			CASE r.target_type
			    WHEN 'user' THEN r.target_id
			    WHEN 'quest' THEN (SELECT sq.author_id FROM quests sq WHERE sq.id = r.target_id)
			    WHEN 'contribution' THEN (SELECT sc.author_id FROM contributions sc WHERE sc.id = r.target_id)
			    WHEN 'lab' THEN (SELECT sl.host_id FROM labs sl WHERE sl.id = r.target_id)
			END""";

	public static final String PRIORITY = """
			(r.reason = 'minor_safety'
			 OR EXISTS (SELECT 1 FROM users su WHERE su.id = %s AND qv_is_minor(su.birth_date))
			 OR (r.target_type = 'lab' AND EXISTS (SELECT 1 FROM labs sm WHERE sm.id = r.target_id AND sm.had_minor)))
			""".formatted(OWNER).strip();

	public static final String OLDEST_PRIORITY_MINUTES = """
			SELECT coalesce(floor(extract(epoch FROM now() - min(r.created_at)) / 60), 0)::bigint
			FROM reports r WHERE r.status IN ('open', 'reviewing') AND %s
			""".formatted(PRIORITY);

	public static final String MEDIA_IN_REVIEW = """
			SELECT (SELECT count(*) FROM media WHERE review_status = 'pending')
			     + (SELECT count(*) FROM videos WHERE review_status = 'pending' AND status = 'ready')
			""";

	private SafetyQueue() {
	}

}
