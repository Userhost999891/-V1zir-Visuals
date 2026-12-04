package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.ui.ShapeElement;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;

/**
 * Shared metrics and small widgets of the click GUI: a slim, compact black window. Radii step down from the
 * window (12) to panels (8), cards (7) and controls (4.5); the shapes draw them as smooth corners, whose curve
 * eases in from the straight edge. The accent marks state only: the selected tab, enabled modules and focused or
 * active controls. Everything else stays neutral.
 */
public final class Ui {
	/** Corner radius of the window. */
	public static final float RADIUS = 12f;
	/** Corner radius of panels inside the window (sidebar, settings column, groups). */
	public static final float PANEL_RADIUS = 8f;
	/** Height of the top bar (logo, title, search). */
	public static final float BAR = 26f;
	/** Margin between the window edge and its panels, and between panels. */
	public static final float PAD = 6f;
	public static final float CARD_HEIGHT = 32f;
	public static final float CARD_GAP = 6f;
	public static final float CARD_RADIUS = 7f;
	/** Corner radius of chips, buttons, fields and other controls. */
	public static final float CELL_RADIUS = 4.5f;
	public static final float TEXT = 6.5f;
	public static final float SMALL = 6f;
	/** Size of setting labels. */
	public static final float LABEL = 6.5f;
	/** Size of descriptions and hints. */
	public static final float TINY = 5.5f;
	/** Size of interface icons. */
	public static final float ICON = 7.5f;
	/** How much bolder the window draws its icons than Lucide's thin strokes: firmer lines that read at a glance. */
	public static final float ICON_WEIGHT = 0.05f;
	public static final float SWITCH_W = 14f;
	public static final float SWITCH_H = 7f;
	/** Hairline separators and quiet rims. */
	public static final int HAIRLINE = 0x12FFFFFF;
	/** Shapes that catch the cursor light. */
	public static final int LIT = ShapeElement.LIT;

	private Ui() {
	}

	/**
	 * Toggle switch: as t goes from 0 (off) to 1 (on) the track fills with the accents, one flowing into the other, on a
	 * soft glow of them, and the knob slides over on a small shadow, stretching a little while it travels.
	 */
	static void toggle(DrawContext ctx, float x, float y, float t, float hover) {
		float r = SWITCH_H / 2f;
		int accent = Theme.accent();
		int accent2 = Theme.accent2();
		if (t > 0.01f) {
			Render2D.glowAround(ctx, x, y, SWITCH_W, SWITCH_H, r, 4f, ColorUtil.withAlpha(accent, Math.round(70 * t)),
				ColorUtil.withAlpha(accent2, Math.round(70 * t)));
		}
		Render2D.round(ctx, x, y, SWITCH_W, SWITCH_H, r, ColorUtil.withAlpha(0xFFFFFF, Math.round(26 + 14 * hover)));
		if (t > 0.01f) Render2D.gradientH(ctx, x, y, SWITCH_W, SWITCH_H, r, ColorUtil.fade(accent, t), ColorUtil.fade(accent2, t));
		float kr = r - 1f;
		// Widest halfway, round again at either end.
		float stretch = 2.4f * (1f - Math.abs(2f * t - 1f));
		float kx = x + 1f + kr + t * (SWITCH_W - 2f - kr * 2f);
		float kw = kr * 2f + stretch;
		float ky = y + r;
		Render2D.shadow(ctx, kx - kw / 2f, ky - kr + 0.6f, kw, kr * 2f, kr, 1.6f, 0x55000000);
		Render2D.round(ctx, kx - kw / 2f, ky - kr, kw, kr * 2f, kr, ColorUtil.lerp(0xFFC9CACF, 0xFFFFFFFF, Math.max(t, hover)));
	}

	/** Small key chip ("RShift") with a quiet rim; returns its width. */
	static float keyChip(DrawContext ctx, Label width, String key, float x, float centerY, int textColor) {
		SdfFont font = Fonts.semibold();
		float size = 5.5f;
		float w = width.width(font, key, size) + 8f;
		float h = 9f;
		Render2D.round(ctx, x, centerY - h / 2f, w, h, 3f, 0x0FFFFFFF);
		Render2D.outline(ctx, x, centerY - h / 2f, w, h, 3f, 1f, HAIRLINE);
		Render2D.textMiddle(ctx, font, key, x + 4f, centerY, size, textColor);
		return w;
	}

	/** Square icon button: a neutral plate that lights up on hover; pressing scales the icon down a little. */
	static void iconButton(DrawContext ctx, float x, float y, float size, int icon, float hover, float press) {
		Render2D.matte(ctx, x, y, size, size, CELL_RADIUS, ColorUtil.withAlpha(0xFFFFFF, Math.round(8 + 10 * hover)), LIT);
		Render2D.rim(ctx, x, y, size, size, CELL_RADIUS, ColorUtil.withAlpha(0xFFFFFF, Math.round(18 + 14 * hover)), LIT);
		Render2D.icon(ctx, icon, x + size / 2f, y + size / 2f, ICON * (1f - 0.12f * press), ColorUtil.lerp(Theme.textDim(), Theme.text(), hover));
	}

	/** A hairline separator of that colour that fades out towards both ends instead of stopping short. */
	static void separator(DrawContext ctx, float x, float y, float w, int color) {
		float fade = Math.min(w * 0.3f, 56f);
		int clear = ColorUtil.withAlpha(color, 0);
		Render2D.gradientH(ctx, x, y, fade, 1f, 0f, clear, color);
		Render2D.rect(ctx, x + fade, y, w - fade * 2f, 1f, color);
		Render2D.gradientH(ctx, x + w - fade, y, fade, 1f, 0f, color, clear);
	}

	/** Section heading: a muted icon and a semibold title, centred on y + 4. */
	static void heading(DrawContext ctx, float x, float y, int icon, String title) {
		Render2D.icon(ctx, icon, x + 4f, y + 4f, 7f, Theme.textDim());
		Render2D.textMiddle(ctx, Fonts.semibold(), title, x + 12f, y + 4f, 7.5f, Theme.text());
	}

	/**
	 * Opacity of an item that scrolls inside a viewport: it fades out over its own height as it
	 * leaves through the top or bottom edge, which gives scroll areas their soft edges.
	 */
	static float edgeFade(float top, float bottom, float viewTop, float viewBottom) {
		float span = Math.max(8f, Math.min(bottom - top, 28f));
		float a = Math.min((bottom - viewTop) / span, (viewBottom - top) / span);
		return Math.max(0f, Math.min(1f, a));
	}

	/** Whether the pointer is over the area; while a screen draws, the area is also a place a controller's D-pad goes to. */
	public static boolean inside(double mx, double my, float x, float y, float w, float h) {
		Targets.add(x, y, w, h);
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}
}
