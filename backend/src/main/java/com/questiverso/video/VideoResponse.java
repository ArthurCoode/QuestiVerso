package com.questiverso.video;

import java.util.UUID;

public record VideoResponse(UUID id, String status, String error, String src, String poster, String captions,
		Integer durationMs, Integer width, Integer height, boolean reviewing) {

	public static VideoResponse of(Video video) {
		if (video == null) {
			return null;
		}
		return ready(video.getId(), video.isCaptioned(), video.getDurationMs(), video.getWidth(), video.getHeight(),
				video.isReviewing());
	}

	static VideoResponse ready(UUID id, boolean captioned, Integer durationMs, Integer width, Integer height,
			boolean reviewing) {
		String base = "/api/videos/" + id;
		return new VideoResponse(id, "ready", null, base + "/stream", base + "/poster", captioned ? base + "/captions" : null,
				durationMs, width, height, reviewing);
	}

}
