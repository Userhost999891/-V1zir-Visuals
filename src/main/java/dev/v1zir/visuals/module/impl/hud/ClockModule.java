package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Dates;
import dev.v1zir.visuals.util.Theme;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.TimeZone;

/**
 * The time on a small card. A dial in the theme's colours whose hands move smoothly and whose ring fills with the
 * seconds of one minute and empties through the next (it glows up a moment as a minute begins); the time in big digits
 * that roll as they change, the colon breathing with the seconds; under it the date in the game's language and how
 * long this session has lasted. The texts are rebuilt only when they change (each second at most) and the card eases
 * to its new width when they grow or shrink.
 */
public final class ClockModule extends HudModule {
	public final BoolSetting hours24 = add(new BoolSetting("24 hour", true));
	public final BoolSetting seconds = add(new BoolSetting("Seconds", false));
	public final BoolSetting date = add(new BoolSetting("Date", true));
	public final BoolSetting session = add(new BoolSetting("Session", true));
	public final BoolSetting dial = add(new BoolSetting("Dial", true));

	private static final float TAU = (float) (Math.PI * 2.0);
	/** How long a digit takes to roll over (ms), and how far it travels (part of the digits' size). */
	private static final long ROLL = 420L;
	private static final float TRAVEL = 0.42f;
	/** The date and session line. */
	private static final float META = 6.5f;

	private final TimeZone zone = TimeZone.getDefault();
	private final StringBuilder sb = new StringBuilder(12);
	private final Rolling time = new Rolling();
	private final Rolling secs = new Rolling();
	private final Anim shownWidth = new Anim(96f, 12f);
	private boolean sized;
	/** The second the texts were made for, and what they were made with. */
	private long shownSecond = Long.MIN_VALUE;
	private boolean shown24;
	private String period = "";
	private long shownDay = Long.MIN_VALUE;
	private String language = "";
	private DateTimeFormatter dateFormat;
	private String dateText = "";
	private float dateWidth;
	private long shownSession = -1L;
	private String sessionText = "";
	private float sessionWidth;
	private long joined = System.currentTimeMillis();

	public ClockModule() {
		super("Clock", "The time on a dial, with the date and session time", 0.008f, 0.09f);
		setSubCategory("Info");
		width = 96f;
		height = 26f;
		// Heard even while the clock is off, so turning it on mid-game still counts from the join.
		// A new connection starts a new session; changing dimension keeps it.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> joined = System.currentTimeMillis());
	}

	@Override
	public boolean showInList() {
		return false;
	}

	@Override
	protected void render(DrawContext ctx, float tickDelta, float x, float y) {
		long now = System.currentTimeMillis();
		long local = now + zone.getOffset(now);
		long day = Math.floorDiv(local, 86_400_000L);
		int msOfDay = (int) Math.floorMod(local, 86_400_000L);
		int hour = msOfDay / 3_600_000;
		int minute = msOfDay / 60_000 % 60;
		int second = msOfDay / 1000 % 60;
		int ms = msOfDay % 1000;
		texts(now, day, hour, minute, second);

		SdfFont digits = Fonts.clock(true);
		SdfFont small = Fonts.semibold();
		SdfFont meta = Fonts.medium();
		boolean showDate = date.on();
		boolean showSession = session.on();
		boolean line = showDate || showSession;
		// As low as the card can be (the elements under it in the default layout start close below).
		float h = line ? 26f : 20f;
		float size = line ? 12f : 11f;
		float d = line ? h - 8f : h - 6f;
		float inset = (h - d) / 2f;
		float textX = dial.on() ? x + inset + d + 6f : x + 8f;

		// The time row: the digits, then the seconds and AM/PM smaller.
		float digit = digits.width("0", size);
		float timeW = time.width(digits, size, digit);
		float secSize = size * 0.58f;
		float secDigit = digits.width("0", secSize);
		float secW = seconds.on() ? 2f + secs.width(digits, secSize, secDigit) : 0f;
		float periodSize = 5.5f;
		float periodW = period.isEmpty() ? 0f : 2.5f + small.width(period, periodSize);
		float rowW = timeW + secW + periodW;

		// The date and session line.
		float metaW = 0f;
		if (showDate) metaW += dateWidth;
		if (showDate && showSession) metaW += 9f;
		if (showSession) metaW += 9f + sessionWidth;

		float w = textX - x + Math.max(rowW, metaW) + 8f;
		if (!sized || editing()) {
			sized = true;
			shownWidth.snap(w);
		}
		w = shownWidth.target(w).get();
		width = w;
		height = h;

		panel(ctx, x, y, w, h);
		if (dial.on()) dial(ctx, x + inset + d / 2f, y + h / 2f, d / 2f, hour, minute, second, ms);

		int white = BkHud.white(1f);
		// Centred on the digits themselves (the clock font has no capitals to measure).
		float rowY = line ? y + 10f : y + h / 2f;
		float digitHeight = -(digits.glyph('0').y0() + SdfFont.PADDING) * digits.k(size);
		float baseline = rowY + digitHeight / 2f;
		float top = baseline - digits.ascent(size);
		// The colon breathes with the seconds when they are not shown.
		float breath = 0.5f + 0.5f * (float) Math.cos(ms / 1000f * TAU);
		int colon = seconds.on() ? white : BkHud.white(0.4f + 0.6f * breath);
		time.render(ctx, digits, textX, top, size, digit, size * TRAVEL, white, colon, now);
		float after = textX + timeW;
		int dim = BkHud.white(0.55f);
		if (seconds.on()) {
			secs.render(ctx, digits, after + 2f, baseline - digits.ascent(secSize), secSize, secDigit, secSize * TRAVEL, dim, dim, now);
			after += secW;
		}
		if (!period.isEmpty()) Render2D.text(ctx, small, period, after + 2.5f, baseline - small.ascent(periodSize), periodSize, dim);

		if (line) {
			float metaY = y + 19.5f;
			float mx = textX;
			int text = BkHud.white(0.6f);
			if (showDate) {
				Render2D.textMiddle(ctx, meta, dateText, mx, metaY, META, text);
				mx += dateWidth;
			}
			if (showDate && showSession) {
				Render2D.circle(ctx, mx + 4.5f, metaY, 0.8f, BkHud.white(0.35f));
				mx += 9f;
			}
			if (showSession) {
				Render2D.icon(ctx, Icons.TIMER, mx + 3.5f, metaY, 7f, Theme.accentWave(0.3f));
				Render2D.textMiddle(ctx, meta, sessionText, mx + 9f, metaY, META, text);
			}
		}
	}

	/** Rebuilds what is shown when it changed: the time each second (or minute), the date each day or language. */
	private void texts(long now, long day, int hour, int minute, int second) {
		boolean h24 = hours24.on();
		long key = seconds.on() ? Math.floorDiv(now, 1000L) : Math.floorDiv(now, 60_000L);
		if (key != shownSecond || h24 != shown24) {
			shownSecond = key;
			shown24 = h24;
			sb.setLength(0);
			if (h24) {
				two(hour);
			} else {
				sb.append(hour % 12 == 0 ? 12 : hour % 12);
			}
			sb.append(':');
			two(minute);
			time.set(sb, now);
			sb.setLength(0);
			two(second);
			secs.set(sb, now);
			period = h24 ? "" : hour < 12 ? "AM" : "PM";
		}
		String lang = mc.getLanguageManager().getLanguage();
		if (day != shownDay || !lang.equals(language) || dateFormat == null) {
			shownDay = day;
			if (!lang.equals(language) || dateFormat == null) {
				language = lang;
				dateFormat = DateTimeFormatter.ofPattern("EEE d MMM", Dates.locale(lang));
			}
			dateText = dateFormat.format(LocalDate.ofEpochDay(day));
			dateWidth = Fonts.medium().width(dateText, META);
		}
		long elapsed = Math.max(0L, (now - joined) / 1000L);
		if (elapsed != shownSession) {
			int before = sessionText.length();
			shownSession = elapsed;
			sessionText = duration(elapsed);
			// As wide as its digits could ever be, so the card does not twitch each second.
			if (sessionText.length() != before || sessionWidth == 0f) {
				sessionWidth = Fonts.medium().width(sessionText.replaceAll("[0-9]", "0"), META);
			}
		}
	}

	/** The dial: its face, the seconds' ring, the four hour marks and the hands, all moving smoothly. */
	private static void dial(DrawContext ctx, float cx, float cy, float r, int hour, int minute, int second, int ms) {
		int accent = Theme.accent();
		int accent2 = Theme.accent2();
		float d = r * 2f;
		boolean big = r >= 9f;
		// A minute beginning: the glow swells and settles.
		float into = (second * 1000 + ms) / 1000f;
		float pulse = into < 0.9f ? 1f - into / 0.9f : 0f;
		pulse *= pulse;
		int glow = Math.round(70f + 110f * pulse);
		Render2D.glow(ctx, cx - r, cy - r, d, d, r, 5f + 3f * pulse, ColorUtil.withAlpha(accent, glow), ColorUtil.withAlpha(accent2, glow));
		Render2D.round(ctx, cx - r, cy - r, d, d, r, accent, accent2, accent2, accent);
		Render2D.gradientV(ctx, cx - r, cy - r, d, d, r, ColorUtil.withAlpha(0xFFFFFF, 50), ColorUtil.withAlpha(0xFFFFFF, 0));

		// The seconds: the ring fills through an even minute and empties through the odd one after it.
		float p = (second * 1000 + ms) / 60_000f;
		float ringR = r - 0.8f;
		float ringT = big ? 1.3f : 1f;
		Render2D.ring(ctx, cx, cy, ringR, ringT, ColorUtil.withAlpha(0xFFFFFF, 56));
		Matrix3x2fStack m = ctx.getMatrices();
		if (minute % 2 == 0) {
			Render2D.arc(ctx, cx, cy, ringR, ringT, p, 0xF0FFFFFF);
		} else {
			m.pushMatrix();
			m.translate(cx, cy);
			m.rotate(p * TAU);
			Render2D.arc(ctx, 0f, 0f, ringR, ringT, 1f - p, 0xF0FFFFFF);
			m.popMatrix();
		}
		if (big) {
			int mark = ColorUtil.withAlpha(0xFFFFFF, 150);
			float at = r - 4.4f;
			Render2D.circle(ctx, cx, cy - at, 0.7f, mark);
			Render2D.circle(ctx, cx + at, cy, 0.7f, mark);
			Render2D.circle(ctx, cx, cy + at, 0.7f, mark);
			Render2D.circle(ctx, cx - at, cy, 0.7f, mark);
		}

		float minuteTurn = (minute + p) / 60f;
		float hourTurn = (hour % 12 + minuteTurn) / 12f;
		hand(ctx, cx, cy, hourTurn * TAU, r * 0.5f, big ? 1.8f : 1.4f);
		hand(ctx, cx, cy, minuteTurn * TAU, r * 0.72f, big ? 1.25f : 1f);
		Render2D.circle(ctx, cx, cy, big ? 1.5f : 1.1f, 0xFFFFFFFF);
		Render2D.circle(ctx, cx, cy, big ? 0.6f : 0.45f, accent);
	}

	/** A hand turned clockwise from twelve by angle (radians): from just behind the centre out to its tip. */
	private static void hand(DrawContext ctx, float cx, float cy, float angle, float length, float thickness) {
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(cx, cy);
		m.rotate(angle);
		Render2D.round(ctx, -thickness / 2f, -length, thickness, length + 1.2f, thickness / 2f, 0xFFFFFFFF);
		m.popMatrix();
	}

	private String duration(long elapsed) {
		sb.setLength(0);
		long hours = elapsed / 3600L;
		if (hours > 0) sb.append(hours).append(':');
		int minutes = (int) (elapsed / 60L % 60L);
		if (hours > 0) two(minutes);
		else sb.append(minutes);
		sb.append(':');
		two((int) (elapsed % 60L));
		return sb.toString();
	}

	private void two(int value) {
		if (value < 10) sb.append('0');
		sb.append(value);
	}

	/**
	 * A short text whose characters roll over as they change: the old one drops and fades as the new one comes down
	 * from above. A text of another length (12 to 1 o'clock) is shown at once. Digits sit in cells of one width.
	 */
	private static final class Rolling {
		private static final String[] ONE = new String[128];
		private final char[] chars = new char[8];
		private final char[] old = new char[8];
		private final long[] since = new long[8];
		private int length;

		void set(CharSequence text, long now) {
			int n = Math.min(text.length(), chars.length);
			boolean reshaped = n != length;
			for (int i = 0; i < n; i++) {
				char c = text.charAt(i);
				if (reshaped) {
					chars[i] = c;
					since[i] = 0L;
				} else if (c != chars[i]) {
					old[i] = chars[i];
					chars[i] = c;
					since[i] = now;
				}
			}
			length = n;
		}

		float width(SdfFont font, float size, float digit) {
			float w = 0f;
			for (int i = 0; i < length; i++) w += cell(font, chars[i], size, digit);
			return w;
		}

		void render(DrawContext ctx, SdfFont font, float x, float top, float size, float digit, float travel, int color, int colon, long now) {
			for (int i = 0; i < length; i++) {
				char c = chars[i];
				float cw = cell(font, c, size, digit);
				int base = c == ':' ? colon : color;
				float t = since[i] == 0L ? 1f : Math.min(1f, (now - since[i]) / (float) ROLL);
				if (t >= 1f) {
					draw(ctx, font, c, x, top, size, cw, base);
				} else {
					float e = Anim.easeOutCubic(t);
					draw(ctx, font, old[i], x, top + travel * e, size, cw, ColorUtil.fade(base, 1f - e));
					draw(ctx, font, c, x, top - travel * (1f - e), size, cw, ColorUtil.fade(base, e));
				}
				x += cw;
			}
		}

		private static float cell(SdfFont font, char c, float size, float digit) {
			return c >= '0' && c <= '9' ? digit : font.width(one(c), size);
		}

		private static void draw(DrawContext ctx, SdfFont font, char c, float x, float top, float size, float cell, int color) {
			String s = one(c);
			Render2D.text(ctx, font, s, x + (cell - font.width(s, size)) / 2f, top, size, color);
		}

		private static String one(char c) {
			if (c >= ONE.length) return String.valueOf(c);
			String s = ONE[c];
			if (s == null) ONE[c] = s = String.valueOf(c);
			return s;
		}
	}
}
