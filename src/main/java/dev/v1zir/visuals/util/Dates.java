package dev.v1zir.visuals.util;

import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;

import java.text.DateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;

/** Dates in the game's language (the lock screen's clock, the HUD's Clock). */
public final class Dates {
	private Dates() {
	}

	/**
	 * The game language (as the language manager names it, "pl_pl") as a date locale, or English when Java has no names
	 * for it or the UI fonts (Latin and Cyrillic) cannot draw them.
	 */
	public static Locale locale(String language) {
		Locale locale = Locale.forLanguageTag(language.replace('_', '-'));
		if (!Arrays.asList(DateFormat.getAvailableLocales()).contains(locale)) return Locale.ENGLISH;
		SdfFont font = Fonts.medium();
		String sample = DateTimeFormatter.ofPattern("EEEE MMMM", locale).format(LocalDate.of(2026, 9, 30));
		for (int i = 0; i < sample.length(); ) {
			int cp = sample.codePointAt(i);
			i += Character.charCount(cp);
			if (!font.has(cp)) return Locale.ENGLISH;
		}
		return locale;
	}
}
