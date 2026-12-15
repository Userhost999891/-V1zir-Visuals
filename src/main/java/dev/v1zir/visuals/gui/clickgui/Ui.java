package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;

/**
 * Shared metrics and small widgets of the click GUI: a compact, flat black window in the manner of bkclient's dark
 * one. Radii step down from the window (12) to panels (8), cards (6) and controls (4). Surfaces are flat layers of
 * white over the black, a little lighter for each level up; nothing glows, shines or follows the cursor. The accent
 * marks state only: the selected tab, enabled modules and focused or active controls. Everything else stays neutral.
 */
public final class Ui {
	/** Corner radius of the window. */
	public static final float RADIUS = 12f;
	/** Corner radius of panels inside the window (sidebar, settings column, groups). */
	public static final float PANEL_RADIUS = 8f;
	/** Margin between the window edge and its panels, and between panels. */
	public static final float PAD = 6f;
	public static final float CARD_HEIGHT = 30f;
	public static final float CARD_GAP = 5f;
	public static final float CARD_RADIUS = 6f;
	/** Corner radius of chips, buttons, fields and other controls. */
	public static final float CELL_RADIUS = 4f;
	public static final float TEXT = 6.5f;
	public static final float SMALL = 6f;
	/** Size of setting labels. */
	public static final float LABEL = 6.5f;
	/** Size of descriptions and hints. */
	public static final float TINY = 5.5f;
	/** Size of interface icons. */
	public static final float ICON = 7.5f;
	/** A touch bolder than Lucide's thin strokes, so the small icons stay crisp. */
	public static final float ICON_WEIGHT = 0.025f;
	public static final float SWITCH_W = 16f;
	public static final float SWITCH_H = 8f;
	/** Hairline separators and quiet rims. */
	public static final int HAIRLINE = 0x12FFFFFF;
	/** No cursor light: the window's surfaces stay still under the pointer. */
	public static final int LIT = 0;

	private Ui() {
	}

	/** Whether the panels are glass (the Glass style): the window is then a pane of glass instead of solid black. */
	static boolean glass() {
		return Theme.style() == Theme.Style.GLASS;
	}

	/**
	 * The window's own surface (also the HUD editor's toolbar): bkclient's soft black with a thin rim, flat; or in the
	 * Glass style a real pane of glass. The world shows through its frosted face in its own colours, richer than they
	 * are and darkened enough for the text on it (Panel opacity sets how dark), and its polished edge bends the world
	 * behind it like a lens, its rim catching the light (and the pointer's, as it nears).
	 */
	static void panel(DrawContext ctx, float x, float y, float w, float h, float radius) {
		float opacity = Theme.panelOpacity();
		if (glass()) {
			int tint = Theme.frostTint();
			Render2D.pane(ctx, x, y, w, h, radius, tint, tint);
			// Without the world behind it (no backdrop to see through) the pane is a plain fill: a rim keeps its edge.
			if (!BackdropBlur.available()) Render2D.outline(ctx, x, y, w, h, radius, 1f, 0x1CFFFFFF);
			return;
		}
		Render2D.round(ctx, x, y, w, h, radius, ColorUtil.withAlpha(0xFF1A1A1C, Math.round(255 * Math.max(0.96f, opacity))));
		Render2D.outline(ctx, x, y, w, h, radius, 1f, 0x17FFFFFF);
	}

	/**
	 * A surface that lies over the window (the settings column, menus, tooltips): one step lighter than the window's
	 * black, opaque so what is on it reads over anything, with a thin rim and a soft shadow.
	 */
	static void popup(DrawContext ctx, float x, float y, float w, float h, float radius) {
		Render2D.shadow(ctx, x, y + 2f, w, h, radius, 12f, 0x60000000);
		Render2D.round(ctx, x, y, w, h, radius, 0xF7202023);
		Render2D.outline(ctx, x, y, w, h, radius, 1f, 0x17FFFFFF);
	}

	/** The soft shadow under a panel(...) at (x, y, w, h): lighter under glass, which lets the light through. */
	static void panelShadow(DrawContext ctx, float x, float y, float w, float h, float radius) {
		Render2D.panelShadow(ctx, x, y + (glass() ? 4f : 3f), w, h, radius, glass() ? 16f : 14f, glass() ? 0x38000000 : 0x55000000,
			x, y, w, h);
	}

	/** A text field's plate (the search): a quiet plate with a rim that takes the accent while it has focus. */
	static void field(DrawContext ctx, float x, float y, float w, float h, float hover, float focus) {
		Render2D.round(ctx, x, y, w, h, CELL_RADIUS, ColorUtil.withAlpha(0xFFFFFF, Math.round(10 + 6 * hover)));
		int rim = ColorUtil.lerp(ColorUtil.withAlpha(0xFFFFFF, Math.round(14 + 10 * hover)), ColorUtil.withAlpha(Theme.accent(), 200), focus);
		Render2D.outline(ctx, x, y, w, h, CELL_RADIUS, 1f, rim);
	}

	/**
	 * Toggle switch: a grey track that fills with the accent as t goes from 0 (off) to 1 (on), a white knob sliding over
	 * and stretching a little on its way, as if pulled across.
	 */
	static void toggle(DrawContext ctx, float x, float y, float t, float hover) {
		float r = SWITCH_H / 2f;
		int off = ColorUtil.withAlpha(0xFFFFFF, Math.round(52 + 16 * hover));
		Render2D.round(ctx, x, y, SWITCH_W, SWITCH_H, r, ColorUtil.lerp(off, Theme.accent(), t));
		float kx = x + r + t * (SWITCH_W - SWITCH_H);
		float kr = r - 1.25f;
		float stretch = 12f * t * (1f - t);
		if (stretch < 0.05f) Render2D.circle(ctx, kx, y + r, kr, 0xFFFFFFFF);
		else Render2D.round(ctx, kx - kr - stretch / 2f, y + r - kr, 2f * kr + stretch, 2f * kr, kr, 0xFFFFFFFF);
	}

	/** Small key chip ("RShift") on a quiet plate; returns its width. */
	static float keyChip(DrawContext ctx, Label width, String key, float x, float centerY, int textColor) {
		SdfFont font = Fonts.medium();
		float size = 5.2f;
		float w = width.width(font, key, size) + 7f;
		float h = 9f;
		Render2D.round(ctx, x, centerY - h / 2f, w, h, 2.5f, 0x17FFFFFF);
		Render2D.textMiddle(ctx, font, key, x + 3.5f, centerY, size, textColor);
		return w;
	}

	/** Square icon button: a flat plate that lightens on hover; pressing scales the icon down a little. */
	static void iconButton(DrawContext ctx, float x, float y, float size, int icon, float hover, float press) {
		Render2D.round(ctx, x, y, size, size, CELL_RADIUS, ColorUtil.withAlpha(0xFFFFFF, Math.round(12 + 12 * hover)));
		Render2D.icon(ctx, icon, x + size / 2f, y + size / 2f, ICON * (1f - 0.12f * press), ColorUtil.lerp(Theme.textDim(), Theme.text(), hover));
	}

	/** A hairline separator of that colour. */
	static void separator(DrawContext ctx, float x, float y, float w, int color) {
		Render2D.rect(ctx, x, y, w, 1f, color);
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
