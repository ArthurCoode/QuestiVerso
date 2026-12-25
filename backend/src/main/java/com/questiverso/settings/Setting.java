package com.questiverso.settings;

import java.util.Arrays;
import java.util.Optional;

public enum Setting {

	LABS("labs", "Laboratórios ao vivo"),
	REGISTRATION("registration", "Cadastro aberto"),
	VIDEOS("videos", "Vídeos"),
	REVIEW_MEDIA("review_media", "Revisar toda mídia antes de aparecer");

	private final String key;

	private final String label;

	Setting(String key, String label) {
		this.key = key;
		this.label = label;
	}

	public String key() {
		return key;
	}

	public String label() {
		return label;
	}

	static Optional<Setting> of(String key) {
		return Arrays.stream(values()).filter(setting -> setting.key.equals(key)).findFirst();
	}

}
