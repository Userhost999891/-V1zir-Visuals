package dev.v1zir.visuals.gui.discord;

import dev.v1zir.visuals.discord.DiscordLink;
import dev.v1zir.visuals.render.font.SdfFont;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Discord screens' words: Polish when the game is in Polish, English otherwise. Shared bits too (what the link
 * is doing, in words; text broken into lines).
 */
final class DiscordWords {
	/** Discord's colour, its red, and the green of "on". */
	static final int BLURPLE = 0xFF5865F2;
	static final int RED = 0xFFED4245;
	static final int GREEN = 0xFF3BA55D;
	static final int AMBER = 0xFFFAA61A;

	private DiscordWords() {
	}

	static boolean polish() {
		String code = MinecraftClient.getInstance().getLanguageManager().getLanguage();
		return code != null && code.toLowerCase(Locale.ROOT).startsWith("pl");
	}

	/** The Polish words in a Polish game, else the English. */
	static String t(String pl, String en) {
		return polish() ? pl : en;
	}

	/** What the link is doing, in a few words. */
	static String state() {
		return switch (DiscordLink.state()) {
			case OFF -> t("Wyłączone", "Off");
			case SETUP -> t("Nie połączono", "Not linked");
			case IDLE -> t("Nie połączono", "Not linked");
			case SEARCHING -> t("Czekam na aplikację Discord…", "Waiting for the Discord app…");
			case CONNECTING -> t("Łączę…", "Connecting…");
			case AUTHORIZING -> t("Zatwierdź okno w Discordzie", "Approve the window in Discord");
			case CONNECTED -> t("Połączono", "Linked");
			case FAILED -> problem();
		};
	}

	/** What went wrong, and what to do about it. */
	static String problem() {
		return switch (DiscordLink.problem()) {
			case NONE -> t("Nie udało się połączyć", "Could not link");
			case INVALID_ID -> t("Discord nie zna tego Client ID: skopiuj Application ID z zakładki General Information",
				"Discord does not know this Client ID: copy the Application ID from General Information");
			case DENIED -> t("Anulowano w Discordzie. Kliknij Połącz, aby spróbować jeszcze raz",
				"Cancelled in Discord. Click Connect to try again");
			case BAD_SECRET -> t("Discord odrzucił Client Secret: wygeneruj nowy (Reset Secret) i wklej go",
				"Discord refused the Client Secret: make a new one (Reset Secret) and paste it");
			case REDIRECT -> t("Brakuje http://localhost w OAuth2 → Redirects (krok 2)",
				"http://localhost is missing from OAuth2 → Redirects (step 2)");
			case TIMEOUT -> t("Okno w Discordzie nie zostało zatwierdzone. Kliknij Połącz jeszcze raz",
				"The window in Discord was not approved. Click Connect again");
			case NETWORK -> t("Brak połączenia z serwerami Discorda, spróbuję za chwilę",
				"Discord's servers cannot be reached, trying again soon");
			case OTHER -> {
				String detail = DiscordLink.detail();
				yield t("Nie udało się połączyć", "Could not link") + (detail.isBlank() ? "" : ": " + detail);
			}
		};
	}

	/** The text broken into lines that fit the width, at spaces (inside a word only when it alone is too long). */
	static List<String> wrap(SdfFont font, String text, float size, float maxWidth) {
		List<String> lines = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String candidate = line.isEmpty() ? word : line + " " + word;
			if (font.width(candidate, size) <= maxWidth) {
				line.setLength(0);
				line.append(candidate);
				continue;
			}
			if (!line.isEmpty()) lines.add(line.toString());
			line.setLength(0);
			String rest = word;
			while (font.width(rest, size) > maxWidth && rest.length() > 1) {
				int end = 1;
				while (end < rest.length() && font.width(rest.substring(0, end + 1), size) <= maxWidth) end++;
				lines.add(rest.substring(0, end));
				rest = rest.substring(end);
			}
			line.append(rest);
		}
		if (!line.isEmpty()) lines.add(line.toString());
		return lines;
	}
}
