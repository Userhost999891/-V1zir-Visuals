package dev.v1zir.visuals.gui.hud.bk;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.media.AlbumArt;
import dev.v1zir.visuals.media.Media;
import dev.v1zir.visuals.media.NowPlaying;
import dev.v1zir.visuals.media.Track;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.hud.CompassModule;
import dev.v1zir.visuals.module.impl.hud.NotificationsModule;
import dev.v1zir.visuals.module.impl.hud.SpotifyLyricsModule;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Logo;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import dev.v1zir.visuals.util.Tween;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import org.joml.Matrix3x2fStack;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * The Dynamic Island in bkclient's design, its Dynamic Dock: a small pill at the top centre with the clock to its left
 * and the connection's bars to its right. Idle it carries the logo and the client's name; a notification (a module
 * toggled, the menu, a message) shows as a ring that empties with the time it stays, a divider and its text over a
 * soft wash of its colour; a song playing shows its cover, its title coming in word by word and a little equaliser.
 * The pill springs to the size of what it shows, and while it shows something else than its name a bubble with the
 * logo flows out of its right end and comes loose.
 * <p>
 * Ported from bkclient's DynamicDock, IslandStatus, DefaultStatus, NotificationStatus and MusicStatus (Copyright (c)
 * 2026 bkclient, used under its licence, see THIRD_PARTY_NOTICES.md): the design, the sizes, the animations and the
 * liquid bubble. Changes: this mod's events, words, fonts, icons and logo; the pill and its bubble are melted shapes of
 * this mod's own shaders (bkclient's were not in its source); the clock stays white with a shadow instead of turning
 * black over bright skies; the name shines in the theme's colours instead of white.
 */
public final class BkIsland {
	private static final float TOP = 7f;
	/** How long after its last frame the island still counts as shown (bottom()). */
	private static final long SHOWN_NANOS = 150_000_000L;
	private static final float HEIGHT = 15f;
	/** bkclient's dock is drawn at 1.5 x 0.75 of its size. */
	private static final float SCALE = 1.125f;
	private static final int[] PING = {450, 300, 150, 75};
	private static final int ON = 0xFF4ADE80;
	private static final int OFF = 0xFFEF4444;
	private static final String NAME = "Aesthetic";
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
	private static final Render2D.TextStyle SHADOWED = new Render2D.TextStyle().shadow(0x80000000);
	/** The name in a liquid gradient of the theme's colours (Render2D.TextStyle#liquid). */
	private static final Render2D.TextStyle NAME_STYLE = new Render2D.TextStyle().liquid();

	private static final int DEFAULT = 0;
	private static final int NOTIFY = 1;
	private static final int MUSIC = 2;

	private static final Tween WIDTH = new Tween(500L, 48f, Tween.SIZE);
	private static final Tween HEIGHT_TWEEN = new Tween(500L, HEIGHT, Tween.SIZE);
	private static final Tween SHOWN = new Tween(300L, 0f, Tween.SNAPPY);
	private static final Tween BUBBLE = new Tween(650L, 0f, Tween.EASE_IN_OUT);
	private static final Tween[] STATUS = {new Tween(500L, 1f, Tween.SIZE), new Tween(500L, 0f, Tween.SIZE), new Tween(500L, 0f, Tween.SIZE)};
	private static final Tween[] WAVES = {new Tween(1000L, 3f, Tween.EASE_IN_OUT), new Tween(1000L, 3f, Tween.EASE_IN_OUT),
		new Tween(1000L, 3f, Tween.EASE_IN_OUT), new Tween(1000L, 3f, Tween.EASE_IN_OUT)};

	private static String notifyText = "";
	private static String notifyDetail = "";
	private static int notifyColor = ON;
	private static long notifyAt;
	private static float notifyDuration;
	/** The island's bottom on the screen and when it was last drawn (bottom()). */
	private static float bottom;
	private static long drawnAt;
	private static String line = "";
	private static String[] words = new String[0];
	private static long lineChangedAt;
	/** The line before (a lyric slides up out of the way of the next), and whether the line is a sung lyric. */
	private static String previousLine = "";
	private static boolean lyric;
	/** How far the lyric is sung, 0..1: its bright fill. */
	private static float sung;
	private static long clockMinute = -1L;
	private static String clockText = "";
	/** The island's whole width on the screen as last drawn, the clock and connection beside it included (bounds()). */
	private static float boundsLeft;
	private static float boundsRight;
	private static float boundsTop;

	private BkIsland() {
	}

	/** A notification: its text (white), a detail after it (dimmer), the colour of its ring and wash, how long it stays. */
	public static void notify(String text, String detail, int color, float seconds) {
		notifyText = text;
		notifyDetail = detail == null ? "" : detail;
		notifyColor = color;
		notifyAt = System.nanoTime();
		notifyDuration = seconds;
	}

	/** A module toggled: green while on, red when off. */
	public static void toggled(String module, boolean on) {
		notify(module, on ? "enabled" : "disabled", on ? ON : OFF, 1.8f);
	}

	private static float notifyLeft() {
		if (notifyAt == 0L) return 0f;
		float age = (System.nanoTime() - notifyAt) / 1.0e9f;
		return Math.max(0f, 1f - age / Math.max(0.1f, notifyDuration));
	}

	private static String clock() {
		long minute = System.currentTimeMillis() / 60_000L;
		if (minute != clockMinute) {
			clockMinute = minute;
			clockText = LocalTime.now().format(CLOCK);
		}
		return clockText;
	}

	/** Draws the island at the top centre of a screenWidth wide screen. */
	public static void render(DrawContext ctx, int screenWidth, int screenHeight, NotificationsModule settings) {
		MinecraftClient mc = V1zir.mc();
		SdfFont font = Fonts.medium();
		NowPlaying playing = Media.now();
		Track track = playing.track();
		boolean music = settings.songs.on() && track != null && playing.playing();
		int status = notifyLeft() > 0f ? NOTIFY : music ? MUSIC : DEFAULT;
		if (music) {
			String title = track.title().isBlank() ? (track.artist().isBlank() ? "Music" : track.artist()) : track.title();
			// Karaoke (Spotify Lyrics): the line being sung in place of the title, as bkclient's dock shows it.
			SpotifyLyricsModule.SungLine singing = SpotifyLyricsModule.islandLine();
			String shownLine = singing != null ? singing.text() : title;
			if (!shownLine.equals(line)) {
				previousLine = lyric || singing != null ? line : "";
				line = shownLine;
				words = shownLine.split("\\s+");
				lineChangedAt = System.nanoTime();
			}
			lyric = singing != null;
			sung = singing != null ? singing.progress() : 1f;
		} else {
			lyric = false;
		}
		float wanted = switch (status) {
			case NOTIFY -> 16f + 6f + 5f + 1f + 5f + font.width(notifyText, 7f) + (notifyDetail.isEmpty() ? 0f : font.width(" " + notifyDetail, 7f));
			case MUSIC -> Math.min(Math.max(100f, 36f + font.width(line, 7f)), Math.min(170f, screenWidth - 24f));
			default -> 16f + 13f + 5f + 1f + 5f + font.width(NAME, 7f);
		};
		boolean visible = status != DEFAULT || settings.idle.is("Pill");
		float shown = SHOWN.update(visible);
		float w = WIDTH.update(wanted);
		float h = HEIGHT_TWEEN.update(HEIGHT);
		for (int i = 0; i < STATUS.length; i++) STATUS[i].update(i == status ? 1f : 0f);
		float bubble = Math.max(0f, Math.min(1f, BUBBLE.update(settings.bubble.on() && status != DEFAULT)));
		if (shown <= 0.004f) return;

		float cx = screenWidth / 2f;
		float top = top(screenWidth, screenHeight);
		float x = cx - w / 2f;
		float y = top;
		float scale = (0.5f + 0.5f * shown) * SCALE;
		bottom = y + h / 2f + h / 2f * scale;
		drawnAt = System.nanoTime();
		String time = mc.player != null && settings.clock.on() ? clock() : null;
		float before = time != null ? font.width(time, 7f) + 4f : 0f;
		float after = 19f * bubble + (mc.player != null && settings.connection.on() ? 20f : 0f);
		boundsLeft = cx + (x - before - cx) * scale;
		boundsRight = cx + (x + w + after - cx) * scale;
		boundsTop = y + h / 2f - h / 2f * scale;
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(cx, y + h / 2f);
		m.scale(scale, scale);
		m.translate(-cx, -(y + h / 2f));
		float alpha = Render2D.alpha();
		Render2D.setAlpha(alpha * Math.min(1f, shown));

		// The pill, with the bubble flowing out of its right end and coming loose.
		boolean glow = status != NOTIFY;
		float bubbleX = w - 7.5f + 19f * bubble;
		if (bubble > 0.001f) {
			float merge = Math.max(0f, 8f - 2f * Math.abs(bubbleX - 7.5f - w));
			BkHud.bubble(ctx, x, y, Math.max(w, bubbleX + 7.5f), h, w, merge, glow);
		} else {
			BkHud.panel(ctx, x, y, w, h, BkHud.RADIUS, glow);
		}
		float logo = Math.max(0f, Math.min(1f, (bubble - 0.55f) / 0.45f));
		if (logo > 0f) {
			float back = logo - 1f;
			float k = 0.35f + 0.65f * (1f + back * back * (2.7f * back + 1.7f));
			float size = 10f * k;
			Render2D.setAlpha(alpha * Math.min(1f, shown) * logo * logo * (3f - 2f * logo));
			Logo.drawGui(ctx, x + bubbleX - size / 2f, y + h / 2f - size / 2f, size);
			Render2D.setAlpha(alpha * Math.min(1f, shown));
		}
		if (mc.player != null) {
			if (time != null) {
				SHADOWED.color = BkHud.white(1f);
				Render2D.textMiddle(ctx, font, time, x - font.width(time, 7f) - 4f, y + h / 2f, 7f, SHADOWED);
			}
			if (settings.connection.on()) connection(ctx, mc, x + w + 19f * bubble, y, h);
		}

		// What it shows, the old fading out as the new comes in.
		ctx.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + h));
		for (int i = 0; i < STATUS.length; i++) {
			float a = Math.max(0f, Math.min(1f, STATUS[i].value()));
			if (a <= 0.004f) continue;
			Render2D.setAlpha(alpha * Math.min(1f, shown) * a);
			switch (i) {
				case NOTIFY -> notification(ctx, font, x, y, w, h, a);
				case MUSIC -> music(ctx, font, playing, x, y, w, h, a);
				default -> name(ctx, font, x, y, h);
			}
		}
		ctx.disableScissor();
		Render2D.setAlpha(alpha);
		m.popMatrix();
	}

	/**
	 * How far down the island reaches on the screen as it was last drawn, or 0 while it is not shown, so what the game
	 * draws at the top centre (the boss bars) can go under it.
	 */
	public static float bottom() {
		return System.nanoTime() - drawnAt < SHOWN_NANOS ? bottom : 0f;
	}

	/**
	 * Where the island is on the screen as it was last drawn, its clock and connection with it (x, y, width and height
	 * into out), or false while it is not shown, so what is laid out at the top (the HUD editor's tags) can keep clear.
	 */
	public static boolean bounds(float[] out) {
		if (System.nanoTime() - drawnAt >= SHOWN_NANOS) return false;
		out[0] = boundsLeft;
		out[1] = boundsTop;
		out[2] = boundsRight - boundsLeft;
		out[3] = bottom - boundsTop;
		return true;
	}

	/** Under the compass when it sits at the top centre, else at the top of the screen. */
	private static float top(int screenWidth, int screenHeight) {
		CompassModule compass = ModuleManager.get(CompassModule.class);
		if (compass == null || !compass.isEnabled()) return TOP;
		float y = compass.y(screenHeight);
		float x = compass.x(screenWidth);
		boolean centre = x < screenWidth / 2f + 30f && x + compass.width() > screenWidth / 2f - 30f;
		return centre && y < 40f ? y + compass.height() + 4f : TOP;
	}

	/** The connection right of the pill: four bars lit by the ping, or a house in singleplayer. */
	private static void connection(DrawContext ctx, MinecraftClient mc, float left, float y, float h) {
		int white = BkHud.white(1f);
		if (mc.isInSingleplayer() || mc.getNetworkHandler() == null) {
			Render2D.icon(ctx, Icons.HOUSE, left + 12f, y + h / 2f, 9f, white);
			return;
		}
		PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
		int ping = entry != null ? entry.getLatency() : 0;
		for (int i = 0; i < 4; i++) {
			float bx = left + 9f + i * 2.7f;
			float by = y + 8f - i;
			Render2D.round(ctx, bx, by, 2f, 3f + i, 0.1f, BkHud.white(0.2f));
			if (ping < PING[i]) Render2D.round(ctx, bx, by, 2f, 3f + i, 0.1f, white);
		}
	}

	/** Idle: the logo, a divider and the client's name, shining in the theme's colours. */
	private static void name(DrawContext ctx, SdfFont font, float x, float y, float h) {
		float cursor = x + 8f;
		float cy = y + h / 2f;
		Logo.drawGui(ctx, cursor - 1f, cy - 6.5f, 13f);
		cursor += 13f + 5f;
		BkHud.divider(ctx, cursor, cy, BkHud.white(0.25f));
		cursor += 1f + 5f;
		NAME_STYLE.color = Theme.accent();
		NAME_STYLE.colorEnd = Theme.accent2();
		Render2D.textMiddle(ctx, font, NAME, cursor, cy, 7f, NAME_STYLE);
	}

	/** A notification: its colour washing in from the left, the ring of the time it has left, a divider, its text. */
	private static void notification(DrawContext ctx, SdfFont font, float x, float y, float w, float h, float a) {
		float left = notifyLeft();
		float fade = Math.min(1f, left * notifyDuration / 0.25f);
		float cy = y + h / 2f;
		float wash = w * 0.69f;
		Render2D.gradientH(ctx, x, y, wash, h, Math.min(BkHud.RADIUS, Math.min(h, wash) / 2f),
			ColorUtil.withAlpha(notifyColor, Math.round(71.4f * fade)), ColorUtil.withAlpha(notifyColor, 0));
		float cursor = x + 8f;
		BkHud.ring(ctx, cursor + 3f, cy, 3f, 1f, left, ColorUtil.withAlpha(notifyColor, 38), notifyColor);
		cursor += 6f + 5f;
		BkHud.divider(ctx, cursor, cy, BkHud.white(0.25f));
		cursor += 1f + 5f;
		Render2D.textMiddle(ctx, font, notifyText, cursor, cy, 7f, BkHud.white(fade));
		if (!notifyDetail.isEmpty()) {
			Render2D.textMiddle(ctx, font, " " + notifyDetail, cursor + font.width(notifyText, 7f), cy, 7f, BkHud.white(0.6f * fade));
		}
	}

	/**
	 * A song playing: its cover, its title (or, in Karaoke, the line being sung) word by word and an equaliser in the
	 * cover's colour. A sung line is dim with its sung part bright, the line before slides up out of its way, and a line
	 * longer than the pill scrolls along as it is sung (bkclient's MusicStatus).
	 */
	private static void music(DrawContext ctx, SdfFont font, NowPlaying playing, float x, float y, float w, float h, float a) {
		AlbumArt.sync(playing.art());
		int accent = AlbumArt.color(Theme.accent());
		float cy = y + h / 2f;
		AlbumArt.draw(ctx, x + 4f - 10f + 10f * a, cy - 3.5f, 7f, 1f, 0xFFFFFFFF, accent, Theme.accent2());
		float textX = x + 15f;
		float textW = Math.max(0f, w - 34f);
		float elapsed = (System.nanoTime() - lineChangedAt) / 1.0e9f;
		ctx.enableScissor((int) Math.floor(textX), (int) Math.floor(y + 2f), (int) Math.ceil(textX + textW), (int) Math.ceil(y + 13f));
		float transition = Math.min(1f, elapsed / 0.32f);
		if (transition < 1f && !previousLine.isEmpty()) {
			Render2D.textMiddle(ctx, font, previousLine, textX, cy - transition * 7f, 7f, BkHud.white(1f - transition));
		}
		float textWidth = font.width(line, 7f);
		float scroll = lyric ? Math.min(Math.max(0f, textWidth - textW), Math.max(0f, elapsed - 0.8f) * 24f) : 0f;
		float start = textX - scroll;
		for (int pass = 0; pass < (lyric ? 2 : 1); pass++) {
			boolean fill = pass == 1;
			if (fill) {
				if (sung <= 0f) break;
				ctx.enableScissor((int) Math.floor(start), (int) Math.floor(y), (int) Math.ceil(start + textWidth * sung), (int) Math.ceil(y + h));
			}
			float wx = start;
			for (int i = 0; i < words.length; i++) {
				float p = Math.max(0f, Math.min(1f, (elapsed - Math.min(i, 10) * 0.025f) / 0.3f));
				float eased = 1f - (float) Math.pow(1f - p, 3);
				float base = lyric && !fill ? 0.43f : 1f;
				Render2D.textMiddle(ctx, font, words[i], wx, cy + (1f - eased) * 6f, 7f, BkHud.white(base * eased));
				wx += font.width(words[i] + " ", 7f);
			}
			if (fill) ctx.disableScissor();
		}
		ctx.disableScissor();
		long position = playing.position();
		for (int i = 0; i < WAVES.length; i++) {
			float phase = position / 1000f * 8f + i * 0.7f;
			float size = WAVES[i].update(playing.playing() ? 2f + Math.abs((float) Math.sin(phase)) * 8f : 3f);
			Render2D.round(ctx, x + w - 2f - 10f * a + i * 2f, y + 4.25f + (7f - size) / 2f, 1f, size, 0.5f, accent);
		}
	}
}
