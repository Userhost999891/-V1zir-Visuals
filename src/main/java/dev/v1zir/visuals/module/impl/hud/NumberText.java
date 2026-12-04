package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.render.font.SdfFont;

/**
 * A number shown by a HUD element. The string is built only when the shown value changes and
 * measured only when the string, font or size changes, so drawing it every frame allocates nothing.
 * Its steady width counts every digit as wide as the widest (the fonts' digits are not all as wide),
 * so whatever follows the number stays put while it counts.
 */
final class NumberText {
	private static final String[] SMALL = new String[1000];
	private static final int[] SCALE = {1, 10, 100};
	private static final String[] DIGITS = {"0", "1", "2", "3", "4", "5", "6", "7", "8", "9"};

	private final int decimals;
	private final String suffix;
	private long shown = Long.MIN_VALUE;
	private String text = "";
	private SdfFont font;
	private float size;
	private float width;
	private SdfFont steadyFont;
	private float steadySize;
	private String steadyText;
	private float steady;
	private char widest = '0';

	NumberText(int decimals, String suffix) {
		this.decimals = decimals;
		this.suffix = suffix;
	}

	/** Small non-negative integers as text, built once per value for the whole session. */
	static String of(int n) {
		if (n < 0 || n >= SMALL.length) return Integer.toString(n);
		String s = SMALL[n];
		if (s == null) SMALL[n] = s = Integer.toString(n);
		return s;
	}

	/** Sets the value and returns its text. */
	String set(double value) {
		long scaled = Math.round(value * SCALE[decimals]);
		if (scaled != shown) {
			shown = scaled;
			text = format(scaled);
			font = null;
		}
		return text;
	}

	String text() {
		return text;
	}

	float width(SdfFont font, float size) {
		if (font != this.font || size != this.size) {
			this.font = font;
			this.size = size;
			width = font.width(text, size);
		}
		return width;
	}

	/** The width with every digit as wide as the font's widest: the same for every value with as many digits. */
	float steadyWidth(SdfFont font, float size) {
		if (font != steadyFont || size != steadySize || text != steadyText) {
			if (font != steadyFont) widest = widest(font);
			steadyFont = font;
			steadySize = size;
			steadyText = text;
			char[] chars = text.toCharArray();
			for (int i = 0; i < chars.length; i++) if (chars[i] >= '0' && chars[i] <= '9') chars[i] = widest;
			steady = font.width(new String(chars), size);
		}
		return steady;
	}

	private static char widest(SdfFont font) {
		char best = '0';
		float most = -1f;
		for (int d = 0; d < DIGITS.length; d++) {
			float w = font.width(DIGITS[d], 10f);
			if (w > most) {
				most = w;
				best = (char) ('0' + d);
			}
		}
		return best;
	}

	private String format(long scaled) {
		StringBuilder sb = new StringBuilder(12);
		if (scaled < 0) sb.append('-');
		long abs = Math.abs(scaled);
		sb.append(abs / SCALE[decimals]);
		if (decimals > 0) {
			String fraction = Long.toString(abs % SCALE[decimals]);
			sb.append('.');
			for (int i = fraction.length(); i < decimals; i++) sb.append('0');
			sb.append(fraction);
		}
		return sb.append(suffix).toString();
	}
}
