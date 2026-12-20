package com.questiverso.config;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class SearchText {

	private static final Pattern MARKS = Pattern.compile("\\p{M}+");

	private SearchText() {
	}

	public static String fold(String text) {
		return MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
	}

	public static String containing(String term) {
		return "%" + fold(term).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
	}

}
