package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

/**
 * A short text whose characters roll over as they change (the Clock's and the Speedrun Timer's digits): the old one
 * drops and fades as the new one comes down from above. A text of another length (12 to 1 o'clock) is shown at once.
 * Digits sit in cells of one width, so the text never jitters.
 */
final class RollingText {
	private static final String[] ONE = new String[128];
	/** How long a character takes to roll over (ms). */
	private final long roll;
	private final char[] chars = new char[12];
	private final char[] old = new char[12];
	private final long[] since = new long[12];
	private int length;

	RollingText(long roll) {
		this.roll = roll;
	}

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

	/** Draws the text from x with the top of its line at top; colons take their own colour (a breathing one). */
	void render(DrawContext ctx, SdfFont font, float x, float top, float size, float digit, float travel, int color, int colon, long now) {
		for (int i = 0; i < length; i++) {
			char c = chars[i];
			float cw = cell(font, c, size, digit);
			int base = c == ':' ? colon : color;
			float t = since[i] == 0L ? 1f : Math.min(1f, (now - since[i]) / (float) roll);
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

	/** The width of a character's cell: one width for every digit. */
	static float cell(SdfFont font, char c, float size, float digit) {
		return c >= '0' && c <= '9' ? digit : font.width(one(c), size);
	}

	/** One character centred in its cell. */
	static void draw(DrawContext ctx, SdfFont font, char c, float x, float top, float size, float cell, int color) {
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
