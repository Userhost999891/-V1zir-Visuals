package dev.v1zir.visuals.gui.hud.bk;

import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Tween;
import net.minecraft.client.gui.DrawContext;

/**
 * A two digit number whose digits roll when they change: the old one drops and fades as the new one drops in from
 * above (the seconds of Effects' times).
 * <p>
 * Ported from bkclient's AnimatedNumber (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md).
 */
public final class BkDigits {
	private final float offset;
	private final String[] digits = {"", ""};
	private final String[] previous = {"", ""};
	private final Tween[] rolls = {new Tween(500L, 1f, Tween.SNAPPY), new Tween(500L, 1f, Tween.SNAPPY)};
	private float previousX;

	/** offset: how far the digits travel. */
	public BkDigits(float offset) {
		this.offset = offset;
	}

	/** Shows the number (0 to 99; the tens shown as 0 too). */
	public void update(int value, SdfFont font, float size) {
		String tens = String.valueOf(Math.max(0, value) / 10 % 10);
		String ones = String.valueOf(Math.max(0, value) % 10);
		if (!ones.equals(digits[1])) {
			previousX = font.width(digits[0], size);
			previous[1] = digits[1];
			digits[1] = ones;
			rolls[1].snap(0f);
		}
		if (!tens.equals(digits[0])) {
			previous[0] = digits[0];
			digits[0] = tens;
			rolls[0].snap(0f);
		}
	}

	public float width(SdfFont font, float size) {
		return font.width(digits[0] + digits[1], size);
	}

	/** Draws the digits with their top-left at (x, y), in a colour whose alpha they fade within. */
	public void render(DrawContext ctx, SdfFont font, float x, float y, float size, int color) {
		float tens = rolls[0].update(1f);
		float ones = rolls[1].update(1f);
		int alpha = color >>> 24;
		Render2D.text(ctx, font, previous[0], x, y + offset * tens, size, withAlpha(color, alpha * (1f - Math.min(1f, tens))));
		Render2D.text(ctx, font, digits[0], x, y - offset + offset * tens, size, withAlpha(color, alpha * Math.min(1f, tens)));
		Render2D.text(ctx, font, previous[1], x + previousX, y + offset * ones, size, withAlpha(color, alpha * (1f - Math.min(1f, ones))));
		Render2D.text(ctx, font, digits[1], x + font.width(digits[0], size), y - offset + offset * ones, size, withAlpha(color, alpha * Math.min(1f, ones)));
	}

	private static int withAlpha(int color, float alpha) {
		return Math.round(Math.max(0f, Math.min(255f, alpha))) << 24 | color & 0xFFFFFF;
	}
}
