package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;

/**
 * Shared metrics and small widgets of the click GUI. Two looks: liquid glass (the Glass style: the window and the dock
 * are panes of LiquidGlassMC's glass over the world) and plain dark (the Normal style: solid near black with a hairline
 * rim). What lies on them is the same in both: flat, soft cells of white over the pane, nothing else. The accent marks
 * state only: a switch that is on, a chosen option, a slider's value.
 */
public final class Ui {
	/** Corner radius of the window. */
	public static final float RADIUS = 14f;
	/** Corner radius of panels inside the window (previews, groups) and of what lies over it. */
	public static final float PANEL_RADIUS = 10f;
	/** Margin between the window's edge and what is in it. */
	public static final float PAD = 10f;
	/** A module's row. */
	public static final float ROW = 23f;
	public static final float ROW_GAP = 4f;
	public static final float CARD_RADIUS = 7f;
	/** Corner radius of chips, buttons, fields and other controls. */
	public static final float CELL_RADIUS = 4.5f;
	public static final float TEXT = 6.8f;
	public static final float SMALL = 6f;
	/** Size of setting labels. */
	public static final float LABEL = 6.4f;
	/** Size of descriptions and hints. */
	public static final float TINY = 5.6f;
	/** Size of interface icons. */
	public static final float ICON = 7.5f;
	/** A touch bolder than Lucide's thin strokes, so the small icons stay crisp. */
	public static final float ICON_WEIGHT = 0.02f;
	public static final float SWITCH_W = 17f;
	public static final float SWITCH_H = 10f;
	/** Hairline separators and quiet rims. */
	public static final int HAIRLINE = 0x14FFFFFF;
	/** No cursor light: the window's surfaces stay still under the pointer. */
	public static final int LIT = 0;

	private Ui() {
	}

	/** Whether the panes are liquid glass (the Glass style) instead of solid dark. */
	public static boolean glass() {
		return Theme.style() == Theme.Style.GLASS;
	}

	/**
	 * A pane: the window, the dock, the HUD editor's toolbar. Liquid glass, frosted in its middle and clear at its rim,
	 * where it bends the world; or solid dark with a hairline rim (also where there is no world to see through).
	 */
	public static void panel(DrawContext ctx, float x, float y, float w, float h, float radius) {
		if (glass() && Render2D.reglass(ctx, x, y, w, h, radius, 0, Theme.smoke(), 0f, 0f, 1f)) return;
		Render2D.round(ctx, x, y, w, h, radius, ColorUtil.withAlpha(0xFF141416, Math.round(255 * Math.max(0.96f, Theme.panelOpacity()))));
		Render2D.outline(ctx, x, y, w, h, radius, 1f, 0x1CFFFFFF);
	}

	/** The soft shadow under a panel(...) at (x, y, w, h): lighter under glass, which lets the light through. */
	public static void panelShadow(DrawContext ctx, float x, float y, float w, float h, float radius) {
		boolean glass = glass();
		Render2D.shadow(ctx, x, y + (glass ? 5f : 4f), w, h, radius, glass ? 20f : 18f, glass ? 0x34000000 : 0x58000000);
	}

	/**
	 * A drop of glass lying on a pane, over what is chosen (the dock's tab, the hotbar's slot): resting, a lighter frost;
	 * while it moves (motion to 1), it turns to clear glass that bends the world under it. In the dark look a plate a step
	 * lighter.
	 */
	public static void lens(DrawContext ctx, float x, float y, float w, float h, float radius, float motion) {
		if (glass()) {
			int tint = ColorUtil.lerp(0x24101016, 0x18FFFFFF, motion);
			if (Render2D.reglass(ctx, x, y, w, h, radius, 0, tint, 0.06f + 0.24f * motion, 0f, 1f - 0.72f * motion)) return;
		}
		Render2D.round(ctx, x, y, w, h, radius, ColorUtil.withAlpha(0xFFFFFF, Math.round(28 + 16 * motion)));
	}

	/** Something that lies over the window (menus): a step lighter than the pane and dense enough to read over anything. */
	static void popup(DrawContext ctx, float x, float y, float w, float h, float radius) {
		Render2D.shadow(ctx, x, y + 3f, w, h, radius, 14f, 0x60000000);
		if (glass() && Render2D.reglass(ctx, x, y, w, h, radius, 0, 0xD6121216, 0f, 0f, 1f)) return;
		Render2D.round(ctx, x, y, w, h, radius, 0xFA1D1D20);
		Render2D.outline(ctx, x, y, w, h, radius, 1f, 0x1CFFFFFF);
	}

	/** A cell on a pane (a row, a card, a button), light 0 to 1 as it is hovered. */
	static void cell(DrawContext ctx, float x, float y, float w, float h, float radius, float light) {
		Render2D.round(ctx, x, y, w, h, radius, cell(light));
	}

	/** The soft shadow of a figure on the ground it stands on, width wide, its middle at (cx, cy): a flat ellipse. */
	static void ground(DrawContext ctx, float cx, float cy, float width) {
		float r = width * 0.3f;
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(cx, cy);
		ctx.getMatrices().scale(1f, 0.2f);
		Render2D.shadow(ctx, -r, -r, 2f * r, 2f * r, r, width * 0.24f, 0x70000000);
		ctx.getMatrices().popMatrix();
	}

	/** A card of a library: a cell, ringed with the accent while its item is the chosen one. */
	static void card(DrawContext ctx, float x, float y, float w, float h, float hover, float chosen) {
		cell(ctx, x, y, w, h, CARD_RADIUS, Math.max(0.8f * hover, chosen));
		if (chosen > 0.01f) Render2D.outline(ctx, x, y, w, h, CARD_RADIUS, 1.3f, ColorUtil.withAlpha(Theme.accent(), Math.round(235 * chosen)));
	}

	/** A cell's colour. */
	static int cell(float light) {
		return glass() ? ColorUtil.withAlpha(0xFFFFFF, Math.round(20 + 17 * light)) : ColorUtil.withAlpha(0xFFFFFF, Math.round(13 + 12 * light));
	}

	/** A text field's plate: a pill that lightens while it is hovered and has focus. */
	static void field(DrawContext ctx, float x, float y, float w, float h, float hover, float focus) {
		cell(ctx, x, y, w, h, h / 2f, Math.min(1.3f, 0.7f * hover + focus));
	}

	/**
	 * Toggle switch: a track that fills with the accent as t goes from 0 (off) to 1 (on), a white knob gliding over and
	 * stretching a little on its way, as if pulled across.
	 */
	static void toggle(DrawContext ctx, float x, float y, float t, float hover) {
		float r = SWITCH_H / 2f;
		int off = ColorUtil.withAlpha(0xFFFFFF, Math.round((glass() ? 58 : 44) + 16 * hover));
		Render2D.round(ctx, x, y, SWITCH_W, SWITCH_H, r, ColorUtil.lerp(off, Theme.accent(), t));
		float kr = r - 1.4f;
		float stretch = 13f * t * (1f - t);
		float kx = x + r + t * (SWITCH_W - SWITCH_H);
		float kw = 2f * kr + stretch;
		Render2D.shadow(ctx, kx - kw / 2f, y + r - kr + 0.6f, kw, 2f * kr, kr, 2f, 0x48000000);
		Render2D.round(ctx, kx - kw / 2f, y + r - kr, kw, 2f * kr, kr, 0xFFFFFFFF);
	}

	/**
	 * An option (a chip): a quiet plate that fills with the accent as it is chosen (chosen 0 to 1), its label turning to
	 * whatever reads on the accent. Returns nothing; the label is drawn centred.
	 */
	static void chip(DrawContext ctx, float x, float y, float w, float h, String label, float size, float hover, float chosen) {
		int accent = Theme.accent();
		Render2D.round(ctx, x, y, w, h, Math.min(CELL_RADIUS, h / 2f), ColorUtil.lerp(cell(0.35f + 0.9f * hover), accent, chosen));
		SdfFont font = Fonts.medium();
		int ink = ColorUtil.lerp(ColorUtil.lerp(Theme.textDim(), Theme.text(), hover), onAccent(), chosen);
		Render2D.textCentered(ctx, font, label, x + w / 2f, Render2D.middle(font, y + h / 2f, size), size, ink);
	}

	/** The colour of a label on the accent: near black on a light accent, white on a dark one. */
	public static int onAccent() {
		int accent = Theme.accent();
		float l = (0.299f * (accent >> 16 & 0xFF) + 0.587f * (accent >> 8 & 0xFF) + 0.114f * (accent & 0xFF)) / 255f;
		return l > 0.58f ? 0xFF17130E : 0xFFFFFFFF;
	}

	/** Small key chip ("RShift") on a quiet plate; returns its width. */
	static float keyChip(DrawContext ctx, Label width, String key, float x, float centerY, int textColor) {
		SdfFont font = Fonts.medium();
		float size = 5.4f;
		float w = width.width(font, key, size) + 8f;
		float h = 10f;
		Render2D.round(ctx, x, centerY - h / 2f, w, h, 3f, cell(0.2f));
		Render2D.textMiddle(ctx, font, key, x + 4f, centerY, size, textColor);
		return w;
	}

	/** Round icon button: a cell that lightens on hover; pressing scales the icon down a little. */
	static void iconButton(DrawContext ctx, float x, float y, float size, int icon, float hover, float press) {
		cell(ctx, x, y, size, size, size / 2f, hover);
		Render2D.icon(ctx, icon, x + size / 2f, y + size / 2f, ICON * (1f - 0.12f * press), ColorUtil.lerp(Theme.textDim(), Theme.text(), hover));
	}

	/** A hairline separator of that colour. */
	static void separator(DrawContext ctx, float x, float y, float w, int color) {
		Render2D.rect(ctx, x, y, w, 1f, color);
	}

	/**
	 * Opacity of an item that scrolls inside a viewport: it fades out over its own height as it
	 * leaves through the top or bottom edge, which gives scroll areas their soft edges.
	 */
	static float edgeFade(float top, float bottom, float viewTop, float viewBottom) {
		float span = Math.max(8f, Math.min(bottom - top, 28f));
		return Anim.clamp01(Math.min((bottom - viewTop) / span, (viewBottom - top) / span));
	}

	/** Whether the pointer is over the area; while a screen draws, the area is also a place a controller's D-pad goes to. */
	public static boolean inside(double mx, double my, float x, float y, float w, float h) {
		Targets.add(x, y, w, h);
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}
}
