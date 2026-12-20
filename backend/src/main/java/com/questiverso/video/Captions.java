package com.questiverso.video;

import java.util.regex.Pattern;

final class Captions {

	private static final Pattern SRT_TIME = Pattern.compile("(\\d{2}:\\d{2}:\\d{2}),(\\d{3})");

	private static final Pattern CUE_TIME = Pattern.compile("\\d{2}:\\d{2}(:\\d{2})?\\.\\d{3} --> \\d{2}:\\d{2}(:\\d{2})?\\.\\d{3}.*");

	private Captions() {
	}

	static String toWebVtt(String text) {
		String clean = text.replace("﻿", "").replace("\r\n", "\n").replace('\r', '\n').strip();
		String body = clean.startsWith("WEBVTT") ? clean : "WEBVTT\n\n" + SRT_TIME.matcher(clean).replaceAll("$1.$2");
		boolean hasCue = body.lines().anyMatch(line -> CUE_TIME.matcher(line.strip()).matches());
		if (!hasCue) {
			return null;
		}
		return body.replaceAll("(?i)<\\s*/?\\s*(script|style)[^>]*>", "") + "\n";
	}

}
