package com.questiverso.media;

import java.util.UUID;

public final class MediaUrls {

	private MediaUrls() {
	}

	public static String of(UUID id) {
		return id == null ? null : "/api/media/" + id;
	}

}
