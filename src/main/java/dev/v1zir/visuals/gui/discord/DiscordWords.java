package dev.v1zir.visuals.gui.discord;

import dev.v1zir.visuals.discord.DiscordNotes;
import dev.v1zir.visuals.discord.DiscordPresence;
import dev.v1zir.visuals.render.font.SdfFont;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Discord screens' words: Polish when the game is in Polish, English otherwise. Shared bits too (how Discord's
 * messages come, in words and a colour; text broken into lines).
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

	/** How Discord's messages come, in a few words. */
	static String state() {
		return switch (DiscordNotes.state()) {
			case OFF -> t("Discord Overlay jest wyłączony", "Discord Overlay is off");
			case UNSUPPORTED -> t("Wiadomości z Discorda działają na Windowsie 10 i 11", "Discord's messages work on Windows 10 and 11");
			case STARTING -> t("Sprawdzam powiadomienia…", "Looking at the notifications…");
			case NO_LIST -> t("Windows nie ma jeszcze listy powiadomień: włącz powiadomienia (poradnik)",
				"Windows has no notification list yet: switch notifications on (guide)");
			case WAITING -> t("Discord nie pokazał jeszcze powiadomienia: włącz je w Discordzie (poradnik)",
				"Discord has not shown a notification yet: switch them on in Discord (guide)");
			case BLOCKED -> t("Windows wyłączył powiadomienia Discorda: włącz je (poradnik)",
				"Windows has Discord's notifications off: switch them on (guide)");
			case READING -> DiscordNotes.appRunning() ? t("Wiadomości z Discorda przychodzą do gry", "Discord's messages come into the game")
				: t("Włącz aplikację Discord, a jego wiadomości przyjdą do gry", "Start the Discord app and its messages come into the game");
			case FAILED -> {
				String detail = DiscordNotes.detail();
				yield t("Nie mogę odczytać powiadomień", "Cannot read the notifications") + (detail.isBlank() ? "" : ": " + detail);
			}
		};
	}

	/** The state's colour for a dot: green when messages come, amber while waiting on something, red when they cannot. */
	static int dot() {
		return switch (DiscordNotes.state()) {
			case READING -> DiscordNotes.appRunning() ? GREEN : AMBER;
			case STARTING, NO_LIST, WAITING -> AMBER;
			case BLOCKED, FAILED -> RED;
			default -> 0xFF80848E;
		};
	}

	/** How the Rich Presence (the status on the Discord profile) is, in a few words. */
	static String presence() {
		String detail = DiscordPresence.detail();
		String why = detail.isBlank() ? "" : ": " + detail;
		return switch (DiscordPresence.state()) {
			case OFF -> t("Status na profilu (Rich Presence) jest wyłączony", "The profile status (Rich Presence) is off");
			case NO_APP -> t("Brak ID aplikacji Discord w discord-presence.properties", "No Discord application ID in discord-presence.properties") + why;
			case NO_DISCORD -> t("Włącz aplikację Discord, a status pojawi się na profilu", "Start the Discord app and the status shows on your profile");
			case CONNECTING -> t("Łączę się z Discordem…", "Connecting to Discord…");
			case SHOWING -> DiscordPresence.user().isEmpty() ? t("Status widać na twoim profilu Discord", "Your status shows on your Discord profile")
				: t("Status widać na profilu Discord: ", "Your status shows on the Discord profile of ") + DiscordPresence.user();
			case REFUSED -> t("Discord odrzucił ID aplikacji", "Discord refused the application ID") + why;
			case FAILED -> t("Status na profilu nie działa", "The profile status does not work") + why;
		};
	}

	/**
	 * The one-time hint about the messages, short enough for a banner's line: what to switch on, and that a click opens
	 * the guide ("" when nothing is to be done).
	 */
	static String notesHint() {
		return switch (DiscordNotes.state()) {
			case NO_LIST -> t("Włącz powiadomienia w Windowsie – kliknij po poradnik", "Turn on Windows notifications – click for the guide");
			case WAITING -> t("Włącz powiadomienia w Discordzie – kliknij po poradnik", "Turn on notifications in Discord – click for the guide");
			case BLOCKED -> t("Windows blokuje powiadomienia Discorda – kliknij", "Windows blocks Discord's notifications – click for help");
			case FAILED -> t("Nie mogę odczytać powiadomień – kliknij po poradnik", "Cannot read the notifications – click for the guide");
			default -> "";
		};
	}

	/** The one-time hint about the profile status, short enough for a banner's line ("" when nothing is to be done). */
	static String presenceHint() {
		return switch (DiscordPresence.state()) {
			case NO_APP -> t("Status na profilu: brak ID aplikacji – kliknij", "Profile status: no application ID – click for the guide");
			case REFUSED -> t("Discord odrzucił ID aplikacji – kliknij po poradnik", "Discord refused the application ID – click for the guide");
			case FAILED -> t("Status na profilu nie działa – kliknij po poradnik", "The profile status does not work – click for the guide");
			default -> "";
		};
	}

	/** The Rich Presence's colour for a dot: green when it shows, amber while waiting for Discord, red when it cannot. */
	static int presenceDot() {
		return switch (DiscordPresence.state()) {
			case SHOWING -> GREEN;
			case CONNECTING, NO_DISCORD -> AMBER;
			case NO_APP, REFUSED, FAILED -> RED;
			default -> 0xFF80848E;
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
