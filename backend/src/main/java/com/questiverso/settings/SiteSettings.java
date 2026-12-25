package com.questiverso.settings;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.questiverso.user.AuthorResponse;

@Component
public class SiteSettings {

	public static final String LABS_OFF = "Os laboratórios ao vivo estão pausados no momento";

	public static final String REGISTRATION_OFF = "O cadastro está fechado no momento. Tente de novo mais tarde";

	public static final String VIDEOS_OFF = "O envio de vídeos está pausado no momento";

	private final JdbcClient jdbc;

	private final Map<Setting, Boolean> defaults = new EnumMap<>(Setting.class);

	SiteSettings(JdbcClient jdbc, @Value("${questiverso.settings.labs:true}") boolean labs,
			@Value("${questiverso.settings.registration:true}") boolean registration,
			@Value("${questiverso.settings.videos:true}") boolean videos,
			@Value("${questiverso.settings.review-media:true}") boolean reviewMedia) {
		this.jdbc = jdbc;
		defaults.put(Setting.LABS, labs);
		defaults.put(Setting.REGISTRATION, registration);
		defaults.put(Setting.VIDEOS, videos);
		defaults.put(Setting.REVIEW_MEDIA, reviewMedia);
	}

	public boolean on(Setting setting) {
		return jdbc.sql("SELECT enabled FROM site_setting_changes WHERE key = :key ORDER BY changed_at DESC, id DESC LIMIT 1")
			.param("key", setting.key())
			.query(Boolean.class)
			.optional()
			.orElse(defaults.get(setting));
	}

	Map<String, Boolean> flags() {
		Map<String, Boolean> flags = new LinkedHashMap<>();
		for (Setting setting : Setting.values()) {
			flags.put(setting.key(), on(setting));
		}
		return flags;
	}

	List<SettingState> states() {
		return Arrays.stream(Setting.values()).map(this::state).toList();
	}

	void record(Setting setting, boolean enabled, UUID actorId) {
		jdbc.sql("INSERT INTO site_setting_changes (key, enabled, changed_by) VALUES (:key, :enabled, :actor)")
			.param("key", setting.key())
			.param("enabled", enabled)
			.param("actor", actorId)
			.update();
	}

	private SettingState state(Setting setting) {
		return jdbc.sql("""
				SELECT c.enabled, c.changed_at, u.id, u.username, u.display_name, u.avatar_id
				FROM site_setting_changes c LEFT JOIN users u ON u.id = c.changed_by
				WHERE c.key = :key ORDER BY c.changed_at DESC, c.id DESC LIMIT 1
				""")
			.param("key", setting.key())
			.query((row, number) -> {
				UUID personId = row.getObject(3, UUID.class);
				AuthorResponse by = personId == null ? null
						: AuthorResponse.of(personId, row.getString(4), row.getString(5), row.getObject(6, UUID.class));
				return new SettingState(setting.key(), setting.label(), row.getBoolean(1),
						row.getObject(2, OffsetDateTime.class).toInstant(), by);
			})
			.optional()
			.orElse(new SettingState(setting.key(), setting.label(), defaults.get(setting), null, null));
	}

	record SettingState(String key, String label, boolean enabled, Instant changedAt, AuthorResponse changedBy) {
	}

}
