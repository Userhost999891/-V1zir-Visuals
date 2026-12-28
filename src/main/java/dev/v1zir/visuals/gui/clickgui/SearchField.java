package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.ui.TypingText;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;

/** The search: a pill that grows while it is typed in. Typing anywhere in the window goes to it. */
final class SearchField {
	static final float HEIGHT = 18f;
	private static final float REST = 74f;
	private static final float WIDE = 118f;
	private static final float SIZE = 6.2f;
	private final Anim focus = new Anim(0f, 14f);
	private final Anim hover = new Anim(0f, 20f);
	private final TypingText typing = new TypingText();
	private String shown = "";
	private String shownFor = "";
	private float x;
	private float y;
	private float w;

	/** Draws it with its right end at right, centred on mid; returns its left end. */
	float render(DrawContext ctx, float right, float mid, String text, boolean focused, double mx, double my) {
		float f = focus.target(focused || !text.isEmpty() ? 1f : 0f).get();
		w = REST + (WIDE - REST) * f;
		x = right - w;
		y = mid - HEIGHT / 2f;
		float hv = hover.target(Ui.inside(mx, my, x, y, w, HEIGHT) ? 1f : 0f).get();
		Ui.field(ctx, x, y, w, HEIGHT, hv, 0.6f * f);
		Render2D.icon(ctx, Icons.SEARCH, x + 10f, mid, 7f, ColorUtil.lerp(Theme.textDim(), Theme.text(), Math.max(f, hv)));
		SdfFont font = Fonts.medium();
		float tx = x + 18f;
		if (text.isEmpty()) Render2D.textMiddle(ctx, font, "Search", tx, mid, SIZE, ColorUtil.fade(Theme.textDim(), 1f - 0.45f * f));
		if (!text.equals(shownFor)) {
			shownFor = text;
			shown = font.trim(text, SIZE, WIDE - 28f);
		}
		typing.draw(ctx, font, shown, tx, mid, SIZE, Theme.text());
		if (focused) {
			// A caret that breathes instead of blinking, gliding along as letters come and go.
			float pulse = 0.5f + 0.5f * (float) Math.cos(System.nanoTime() / 1.0e9 * Math.PI * 2.0);
			Render2D.round(ctx, typing.caret(tx) + 0.8f, mid - 4f, 1f, 8f, 0.5f, ColorUtil.withAlpha(Theme.accent(), Math.round(255 * pulse)));
		}
		return x;
	}

	boolean over(double mx, double my) {
		return mx >= x && mx <= x + w && my >= y && my <= y + HEIGHT;
	}
}
