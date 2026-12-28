package dev.v1zir.visuals.render.ui;

import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.util.Anim;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Text being typed, alive: a letter typed comes in from a little below as it brightens, a letter deleted rises a
 * little as it fades away, and the caret glides to where the text ends instead of jumping. One per field (it remembers
 * what the field showed last). What a field holds when it is first drawn shows at once. Render thread only.
 */
public final class TypingText {
	/** Seconds a typed letter takes to come in, and a deleted one to go. */
	private static final float IN = 0.17f;
	private static final float OUT = 0.15f;

	private String text = "";
	/** When each letter came (System.nanoTime), 0 for ones there from the start. */
	private long[] born = new long[0];
	/** Where each letter starts (and, last, where the text ends) at the size drawn. */
	private float[] prefix = {0f};
	private SdfFont font;
	private float size;
	private boolean seeded;
	private final List<Ghost> ghosts = new ArrayList<>();
	private final Anim caret = new Anim(0f, 26f);

	/** Draws value with its left at x, its middle at mid; returns its width. */
	public float draw(DrawContext ctx, SdfFont font, String value, float x, float mid, float size, int color) {
		long now = System.nanoTime();
		update(font, value, size, now);
		float alpha = Render2D.alpha();
		boolean settled = ghosts.isEmpty();
		for (long b : born) {
			if (b != 0L && (now - b) / 1.0e9f < IN) {
				settled = false;
				break;
			}
		}
		if (settled) {
			Render2D.textMiddle(ctx, font, text, x, mid, size, color);
		} else {
			for (int i = 0; i < text.length(); ) {
				int cp = text.codePointAt(i);
				int next = i + Character.charCount(cp);
				float t = born[i] == 0L ? 1f : Math.min(1f, (now - born[i]) / 1.0e9f / IN);
				float e = 1f - (1f - t) * (1f - t) * (1f - t);
				Render2D.setAlpha(alpha * (0.15f + 0.85f * e));
				Render2D.textMiddle(ctx, font, text.substring(i, next), x + prefix[i], mid + (1f - e) * size * 0.38f, size, color);
				i = next;
			}
			for (int g = ghosts.size() - 1; g >= 0; g--) {
				Ghost ghost = ghosts.get(g);
				float t = (now - ghost.since) / 1.0e9f / OUT;
				if (t >= 1f) {
					ghosts.remove(g);
					continue;
				}
				Render2D.setAlpha(alpha * (1f - t) * 0.85f);
				Render2D.textMiddle(ctx, font, ghost.letter, x + ghost.x, mid - t * size * 0.35f, size, color);
			}
			Render2D.setAlpha(alpha);
		}
		return prefix[text.length()];
	}

	/** Where the caret stands, gliding to the text's end at x. */
	public float caret(float x) {
		return x + caret.target(prefix[text.length()]).get();
	}

	private void update(SdfFont font, String value, float size, long now) {
		boolean relaid = font != this.font || size != this.size;
		if (!seeded) {
			seeded = true;
			this.font = font;
			this.size = size;
			text = value;
			born = new long[value.length()];
			prefix = prefixes(font, value, size);
			caret.snap(prefix[value.length()]);
			return;
		}
		if (value.equals(text)) {
			if (relaid) {
				this.font = font;
				this.size = size;
				prefix = prefixes(font, value, size);
			}
			return;
		}
		// What stayed (the same start and end), what came in between, and what went.
		int p = 0;
		int limit = Math.min(text.length(), value.length());
		while (p < limit && text.charAt(p) == value.charAt(p)) p++;
		int q = 0;
		while (q < limit - p && text.charAt(text.length() - 1 - q) == value.charAt(value.length() - 1 - q)) q++;
		if (!relaid) {
			for (int i = p; i < text.length() - q; ) {
				int cp = text.codePointAt(i);
				int next = Math.min(text.length(), i + Character.charCount(cp));
				ghosts.add(new Ghost(text.substring(i, next), prefix[i], now));
				i = next;
			}
		}
		long[] next = new long[value.length()];
		for (int i = 0; i < p; i++) next[i] = born[i];
		for (int i = p; i < value.length() - q; i++) next[i] = now;
		for (int i = value.length() - q; i < value.length(); i++) next[i] = born[i - value.length() + text.length()];
		born = next;
		text = value;
		this.font = font;
		this.size = size;
		prefix = prefixes(font, value, size);
		// Many letters at once (pasted, or the field filled for you): they come in together.
		if (ghosts.size() > 24) ghosts.subList(0, ghosts.size() - 24).clear();
	}

	private static float[] prefixes(SdfFont font, String text, float size) {
		float[] out = new float[text.length() + 1];
		for (int i = 1; i <= text.length(); i++) out[i] = font.width(text.substring(0, i), size);
		return out;
	}

	private record Ghost(String letter, float x, long since) {
	}
}
