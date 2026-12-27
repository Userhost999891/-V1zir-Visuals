package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import net.minecraft.client.gui.DrawContext;

/** A line of text that changes softly: the old one rises and fades as the new one comes up in its place. */
final class SwapText {
	private final Anim swap;
	private final Label width = new Label();
	private String shown = "";
	private String old = "";
	/** The line as it was given, before it was cut to fit. */
	private String given;
	private float givenMax;

	SwapText(float speed) {
		swap = new Anim(1f, speed);
	}

	/** The line to show, cut to fit into max. */
	void set(SdfFont font, String text, float size, float max) {
		if (text.equals(given) && Math.abs(max - givenMax) < 1f) return;
		boolean same = text.equals(given);
		given = text;
		givenMax = max;
		String cut = font.trim(text, size, max);
		if (same) shown = cut;
		else set(cut);
	}

	void set(String text) {
		if (text.equals(shown)) return;
		// Changed again before the last change is over: what shows most now is what leaves.
		if (swap.get() > 0.5f) old = shown;
		shown = text;
		swap.snap(0f);
		swap.target(1f);
	}

	/** Draws it with its left edge at x, centred on mid; returns the new text's width. */
	float draw(DrawContext ctx, SdfFont font, float x, float mid, float size, int color) {
		float t = swap.get();
		float alpha = Render2D.alpha();
		if (t < 0.99f && !old.isEmpty()) {
			// Gone before the new one is half in, so the two never read over each other.
			Render2D.setAlpha(alpha * Anim.clamp01(1f - 2.4f * t));
			Render2D.textMiddle(ctx, font, old, x, mid - 1.1f * size * t, size, color);
		}
		if (!shown.isEmpty()) {
			Render2D.setAlpha(alpha * Anim.clamp01((t - 0.25f) / 0.75f));
			Render2D.textMiddle(ctx, font, shown, x, mid + 0.75f * size * (1f - t), size, color);
		}
		Render2D.setAlpha(alpha);
		return shown.isEmpty() ? 0f : width.width(font, shown, size);
	}
}
