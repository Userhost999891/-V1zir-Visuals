package dev.v1zir.visuals.module.impl.hud;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Staff ranks in a server's player list: a rank word (admin, moderator, helper, owner, właściciel, pomocnik, ekipa...,
 * in Polish, English and Russian, with head, junior, senior or trial before it) in a team's prefix or suffix or in a
 * name as the list shows it, also when servers write it in small capitals or with their resource pack's rank glyphs.
 * <p>
 * Ported from bkclient's StaffRankMatcher (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): the rank pattern, the glyphs and the name finding.
 */
final class StaffRanks {
	private static final Pattern COLORS = Pattern.compile("(?i)§[0-9a-fk-orx]");
	private static final Pattern NAMES = Pattern.compile("(?<![A-Za-z0-9_])[A-Za-z0-9_]{1,16}(?![A-Za-z0-9_])");
	private static final Pattern RANK = Pattern.compile("(?<![\\p{L}\\p{N}_])(?:(?:head|junior|senior|trial|jr|sr|co|t|s)(?:[ ._-]+|(?!op(?![\\p{L}\\p{N}_]))))?"
		+ "(?:administrator|administracja|admin|owner|właściciel|wlasciciel|właściciela|wlasciciela|moderator|moder|mod|helper|pomocnik"
		+ "|support|staff|opiekun|op|ceo|founder|założyciel|zalozyciel|gm|ekipa|builder|tester|manager|menadżer|menadzer|developer|dev"
		+ "|technik|zarząd|zarzad|администратор|админ"
		+ "|модератор|модер|хелпер"
		+ "|поддержка|куратор|стаж[её]р)\\+?(?![\\p{L}\\p{N}_])");
	private static final Pattern RANK_ANY_CASE = Pattern.compile(RANK.pattern(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
	private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡʏᴢ";
	private static final String LATIN = "abcdefghijklmnopqrstuvwyz";

	private StaffRanks() {
	}

	/** The rank in a team's prefix or suffix (upper case), or null. */
	static String match(String prefix) {
		if (prefix == null || prefix.isBlank()) return null;
		String plain = COLORS.matcher(Normalizer.normalize(prefix, Normalizer.Form.NFKC)).replaceAll("")
			// Rank glyphs of servers' resource packs.
			.replace("ꔉ", "helper").replace("ꔓ", "moder").replace("ꔗ", "moder").replace("ꔡ", "moder+").replace("ꔥ", "moder")
			.replace("羽", " s-mod ").replace("瑆", " dev ").replace("瑈", " helper ").replace("ぜ", " t-mod ").replace("Ԫ", " admin ")
			.replace("ꀇ", " gm ").replace("礼", " ceo ").replace("珈", " mod ").replace("作", " ekipa ").replace("龖", " t-helper ")
			.replace("瓢", " builder ").replace("阆", " tester ").replaceAll("[\\p{Cf}]", "").toLowerCase(Locale.ROOT);
		for (int i = 0; i < SMALL_CAPS.length(); i++) plain = plain.replace(SMALL_CAPS.charAt(i), LATIN.charAt(i));
		Matcher found = RANK.matcher(plain);
		return found.find() ? found.group().trim().toUpperCase(Locale.ROOT) : null;
	}

	/** The rank in a name as the player list shows it (the player's own name taken out first), or null. */
	static String matchDisplay(String display, String playerName) {
		if (display == null) return null;
		String text = COLORS.matcher(display).replaceAll("");
		if (playerName != null && !playerName.isBlank()) {
			text = Pattern.compile(Pattern.quote(playerName), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text).replaceAll(" ");
		}
		return match(text);
	}

	/** The name to show: as the list writes it if it holds the account's name, else the nickname in it, else the account's name. */
	static String tabName(String display, String profileName) {
		if (display == null || display.isBlank()) return profileName;
		String plain = COLORS.matcher(display).replaceAll("");
		Matcher original = NAMES.matcher(plain);
		while (original.find()) {
			if (original.group().equalsIgnoreCase(profileName)) return original.group();
		}
		plain = RANK_ANY_CASE.matcher(plain.replaceAll("\\[[^\\]]*\\]", " ")).replaceAll(" ");
		Matcher aliases = NAMES.matcher(plain);
		while (aliases.find()) {
			String alias = aliases.group();
			if (!alias.matches("[0-9]+")) return alias;
		}
		return profileName;
	}
}
