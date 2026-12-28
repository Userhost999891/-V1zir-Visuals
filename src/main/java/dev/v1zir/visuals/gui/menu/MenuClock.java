package dev.v1zir.visuals.gui.menu;

import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.module.impl.client.MainMenuModule;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Dates;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.resource.language.I18n;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The time, the date in the game's language, a greeting for the time of day and the lock screen's other strings, shown
 * by the lock screen and the main menu header. The texts are rebuilt once a second (or when a setting or the language
 * changes), never per frame.
 */
final class MenuClock {
	private static final String[] ENGLISH = {"Good morning", "Good afternoon", "Good evening", "Good night"};
	/** Polish has no afternoon greeting: "Dzień dobry" lasts until the evening. */
	private static final String[] POLISH = {"Dzień dobry", "Dzień dobry", "Dobry wieczór", "Dobranoc"};
	/** AM/PM in the time's style (so a soft shadow pass stays soft), refilled per draw. */
	private static final Render2D.TextStyle PERIOD = new Render2D.TextStyle();
	/** The big digits, the soft copy of them that is their shadow, and small words' shadow. */
	private static final Render2D.TextStyle BIG = new Render2D.TextStyle().weight(0f);
	private static final Render2D.TextStyle DEPTH = new Render2D.TextStyle().weight(0.1f).soft(0.42f);
	private static final Render2D.TextStyle SHADE = new Render2D.TextStyle().weight(0.12f).soft(0.4f);
	/** The lock screen notification's tip of the day. */
	private static final String[] TIPS = {
		"Hold anywhere for 3 seconds to change the wallpaper.",
		"The lock and home screens can each have their own wallpaper.",
		"Add your own pictures and GIFs in the wallpaper picker."
	};
	private static final String[] POLISH_TIPS = {
		"Przytrzymaj ekran 3 sekundy, aby zmienić tapetę.",
		"Ekran blokady i ekran główny mogą mieć osobne tapety.",
		"Własne obrazy i GIF-y dodasz w wyborze tapet."
	};

	/** "14:07", "2:07" in 12-hour mode, with ":32" when seconds are shown. */
	String time = "";
	/** "AM" or "PM" in 12-hour mode, otherwise empty. */
	String period = "";
	/** "Monday, 26 October", or "poniedziałek, 26 października" in Polish. */
	String date = "";
	/** "Good evening, Steve"; empty when the greeting is off. */
	String greeting = "";
	String hint = "";
	String tip = "";
	/** "now" next to the notification's title. */
	String nowLabel = "";
	String lastPlayed = "";
	String singleplayer = "";
	String multiplayer = "";

	private long second = Long.MIN_VALUE;
	private String language = "";
	private boolean twelveHour;
	private boolean seconds;
	private boolean greet;
	/** The name the greeting was made for: a switch of account makes it again. */
	private String name = "";
	private boolean bold = true;
	private DateTimeFormatter timeFormat;
	private DateTimeFormatter dateFormat;
	private boolean polish;

	/** Whether the game speaks Polish (the menu's own strings follow it). */
	boolean polish() {
		return polish;
	}

	/** The same before the first update(). */
	static boolean polish(MinecraftClient client) {
		return client.getLanguageManager().getLanguage().startsWith("pl_");
	}

	void update(MinecraftClient client, MainMenuModule module) {
		long now = System.currentTimeMillis() / 1000L;
		String lang = client.getLanguageManager().getLanguage();
		boolean twelve = module != null && module.timeFormat.is("12-hour");
		boolean secs = module != null && module.seconds.on();
		boolean hello = module == null || module.greeting.on();
		bold = module == null || module.clockStyle.is("Bold");
		String user = client.getSession().getUsername();
		if (now == second && lang.equals(language) && twelve == twelveHour && secs == seconds && hello == greet && user.equals(name)) return;
		name = user;
		if (!lang.equals(language) || dateFormat == null) {
			language = lang;
			polish = lang.startsWith("pl_");
			dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", Dates.locale(lang));
			hint = polish ? "Przesuń w górę, aby otworzyć" : "Swipe up to open";
			nowLabel = polish ? "teraz" : "now";
			lastPlayed = polish ? "Ostatnio grane" : "Last played";
			singleplayer = I18n.translate("menu.singleplayer");
			multiplayer = I18n.translate("menu.multiplayer");
		}
		if (timeFormat == null || twelve != twelveHour || secs != seconds) {
			timeFormat = DateTimeFormatter.ofPattern((twelve ? "h:mm" : "HH:mm") + (secs ? ":ss" : ""));
		}
		second = now;
		twelveHour = twelve;
		seconds = secs;
		greet = hello;

		LocalDateTime t = LocalDateTime.now();
		int hour = t.getHour();
		time = timeFormat.format(t);
		period = twelve ? (hour < 12 ? "AM" : "PM") : "";
		date = dateFormat.format(t);
		int slot = hour < 5 ? 3 : hour < 12 ? 0 : hour < 18 ? 1 : hour < 22 ? 2 : 3;
		greeting = hello ? (polish ? POLISH : ENGLISH)[slot] + ", " + user : "";
		tip = (polish ? POLISH_TIPS : TIPS)[t.getDayOfYear() % TIPS.length];
	}

	/** The big clocks' digits in the chosen style. */
	SdfFont font() {
		return Fonts.clock(bold);
	}

	/** Height of the digits at this size, to centre the time on them rather than on its line box. */
	float digitHeight(float size) {
		SdfFont font = font();
		return -(font.glyph('0').y0() + SdfFont.PADDING) * font.k(size);
	}

	/** Draws the time (and a small AM/PM) centred on cx with its digits standing on baseline; returns their left edge. */
	float drawTime(DrawContext ctx, float cx, float baseline, float size, Render2D.TextStyle style) {
		SdfFont font = font();
		SdfFont small = Fonts.semibold();
		float periodSize = size * 0.2f;
		float gap = size * 0.08f;
		float timeW = font.width(time, size);
		float periodW = period.isEmpty() ? 0f : gap + small.width(period, periodSize);
		float x = cx - (timeW + periodW) / 2f;
		Render2D.text(ctx, font, time, x, baseline - font.ascent(size), size, style);
		if (periodW > 0f) {
			PERIOD.color = ColorUtil.fade(style.color, 0.8f);
			PERIOD.weight = style.weight;
			PERIOD.softness = style.softness;
			Render2D.text(ctx, small, period, x + timeW + gap, baseline - small.ascent(periodSize), periodSize, PERIOD);
		}
		return x;
	}

	/**
	 * The time as the screens show it, big: its digits cast in liquid glass over the wallpaper (plain white in the dark
	 * look), on a soft shadow of their own. Shrunk to keep room beside it (seconds, 12-hour time); returns the size drawn.
	 */
	float big(DrawContext ctx, float cx, float baseline, float size, float opacity) {
		float room = ctx.getScaledWindowWidth() * 0.86f;
		float w = font().width(time, size);
		if (w > room) size *= room / w;
		boolean glass = Ui.glass();
		// A light wallpaper would swallow light glass: the shadow round the digits holds them out of it.
		DEPTH.color = ColorUtil.withAlpha(0x000000, Math.round((glass ? 74 : 64) * opacity));
		drawTime(ctx, cx, baseline + size * 0.022f, size, DEPTH);
		BIG.color = ColorUtil.withAlpha(0xFFFFFF, Math.round((glass ? 255 : 247) * opacity));
		BIG.glass(glass ? 0.42f : 0f);
		drawTime(ctx, cx, baseline, size, BIG);
		return size;
	}

	/** A line of small words over the wallpaper, centred on (cx, cy), on a soft shadow. */
	void caption(DrawContext ctx, String text, float cx, float cy, float size, int color) {
		SdfFont font = Fonts.semibold();
		float y = Render2D.middle(font, cy, size);
		SHADE.color = ColorUtil.withAlpha(0x000000, Math.round(ColorUtil.alpha(color) * 0.34f));
		Render2D.textCentered(ctx, font, text, cx, y + size * 0.06f, size, SHADE);
		Render2D.textCentered(ctx, font, text, cx, y, size, color);
	}
}
