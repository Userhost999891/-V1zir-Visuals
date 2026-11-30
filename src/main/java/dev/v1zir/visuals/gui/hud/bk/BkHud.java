package dev.v1zir.visuals.gui.hud.bk;

import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.ui.ShapeElement;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;

/**
 * bkclient's HUD look, drawn with this mod's renderer: its panels (glass under a dark fill, or the dark fill alone),
 * the soft light of the accent colour from their left edge, the header tab melted into the panel under it, the list
 * rows with the value in an accent badge, and the timer rows with a ring that empties.
 * <p>
 * Ported from bkclient's HudTheme, HudList, HudHeaderOptions and HudValueRow (Copyright (c) 2026 bkclient, used under
 * its licence, see THIRD_PARTY_NOTICES.md): the sizes, spacing, fonts, colours and alphas. Changes: drawn through this
 * mod's SDF shapes and glass; the joined panel is a melted shape of this mod's own shaders (bkclient's were not in its
 * source), its tab always centred.
 */
public final class BkHud {
	/** Corner radius of the panels. */
	public static final float RADIUS = 7f;
	/** Height of a header (and of the tab of a joined panel). */
	public static final float TAB = 18f;
	/** Where the panel under a joined tab starts. */
	public static final float JOINED_TOP = 16f;
	/** Where the first row starts under a joined tab. */
	public static final float LIST_TOP = JOINED_TOP + 3f;
	/** Height of a list row. */
	public static final float ROW = 18f;
	/** Height of a timer row (cooldowns). */
	public static final float TIMER_ROW = 14f;
	public static final float TITLE = 7f;
	public static final float LABEL = 7f;
	public static final float VALUE = 6.5f;
	/** Effects running out (bkclient's warning colour). */
	public static final int EXPIRING = 0xFFF56950;
	/** bkclient's dark theme: the panels' fill. */
	private static final int BACKGROUND = 0x0C0C0C;
	/** Over glass the fill is half there (bkclient: 0.8 - 0.3 x glass, with glass at 1). */
	private static final int GLASS_FILL = 0x80000000 | BACKGROUND;
	/** Without glass it is nearly solid (bkclient's dark theme: 0.85). */
	private static final int SOLID_FILL = 0xD9000000 | BACKGROUND;
	/** The rim of the glass, lit from the top left. */
	private static final int RIM_LIT = 0x54FFFFFF;
	private static final int RIM_SIDE = 0x2CFFFFFF;
	private static final int RIM_SHADE = 0x10FFFFFF;

	private static ThemeModule theme;

	private BkHud() {
	}

	private static ThemeModule theme() {
		if (theme == null) theme = ModuleManager.get(ThemeModule.class);
		return theme;
	}

	private static boolean glow() {
		ThemeModule t = theme();
		return t == null || t.hudGlow.on();
	}

	private static boolean glass() {
		return Theme.style() == Theme.Style.GLASS;
	}

	/** White (bkclient's text in its dark theme) at an alpha. */
	public static int white(float alpha) {
		return ColorUtil.withAlpha(0xFFFFFF, Math.round(255f * Math.max(0f, Math.min(1f, alpha))));
	}

	/** A colour at a part of its own alpha. */
	public static int fade(int color, float alpha) {
		return ColorUtil.withAlpha(color, Math.round(ColorUtil.alpha(color) * Math.max(0f, Math.min(1f, alpha))));
	}

	// ------------------------------------------------------------------ panels

	public static void panel(DrawContext ctx, float x, float y, float w, float h) {
		panel(ctx, x, y, w, h, RADIUS, true);
	}

	/** A panel (HudTheme.drawPanel): glass under the dark fill in the Glass style, the fill alone otherwise. */
	public static void panel(DrawContext ctx, float x, float y, float w, float h, float radius, boolean accentGlow) {
		if (w <= 0f || h <= 0f) return;
		if (glass()) {
			Render2D.glass(ctx, x, y, w, h, radius, 0, ShapeElement.FILL | ShapeElement.MATTE | ShapeElement.FROSTED, GLASS_FILL);
			Render2D.outline(ctx, x, y, w, h, radius, 1f, RIM_LIT, RIM_SIDE, RIM_SHADE, RIM_SIDE);
		} else {
			Render2D.round(ctx, x, y, w, h, radius, SOLID_FILL);
		}
		if (accentGlow) accentGlow(ctx, x, y, w, h, radius);
	}

	/**
	 * A panel with its header tab (tabWidth wide, centred) melted into its top (HudTheme.drawJoinedPanel): the tab is
	 * TAB tall from y, the panel under it starts at JOINED_TOP.
	 */
	public static void joined(DrawContext ctx, float x, float y, float w, float h, float tabWidth) {
		if (w <= 0f || h <= 0f) return;
		if (tabWidth >= w - 0.5f) {
			panel(ctx, x, y, w, h);
			return;
		}
		int mask = ShapeElement.tabMask(TAB);
		if (glass()) {
			Render2D.meltedGlass(ctx, x, y, w, h, RADIUS, mask, tabWidth, GLASS_FILL);
			Render2D.meltedRim(ctx, x, y, w, h, RADIUS, mask, tabWidth, RIM_LIT, RIM_SIDE, RIM_SHADE, RIM_SIDE);
		} else {
			Render2D.melted(ctx, x, y, w, h, RADIUS, mask, tabWidth, SOLID_FILL);
		}
		accentGlow(ctx, x, y + JOINED_TOP, w, h - JOINED_TOP, RADIUS);
	}

	/**
	 * The island's pill with its bubble melted to its right end (HudTheme.drawIslandPanel): the pill is pillWidth wide,
	 * the box (and the bubble's right edge) w wide.
	 */
	public static void bubble(DrawContext ctx, float x, float y, float w, float h, float pillWidth, float merge, boolean accentGlow) {
		if (w <= 0f || h <= 0f) return;
		int mask = ShapeElement.bubbleMask(merge);
		if (glass()) {
			Render2D.meltedGlass(ctx, x, y, w, h, RADIUS, mask, pillWidth, GLASS_FILL);
			Render2D.meltedRim(ctx, x, y, w, h, RADIUS, mask, pillWidth, RIM_LIT, RIM_SIDE, RIM_SHADE, RIM_SIDE);
		} else {
			Render2D.melted(ctx, x, y, w, h, RADIUS, mask, pillWidth, SOLID_FILL);
		}
		if (accentGlow) accentGlow(ctx, x, y, pillWidth, h, RADIUS);
	}

	/** The accent colour's soft light over the left 69% of a panel (HudTheme.drawAccentGlow). */
	public static void accentGlow(DrawContext ctx, float x, float y, float w, float h, float radius) {
		if (!glow() || w <= 0f || h <= 0f) return;
		float gw = w * 0.69f;
		float rounding = Math.min(radius, Math.min(h, gw) / 2f);
		int accent = Theme.accent();
		Render2D.gradientH(ctx, x, y, gw, h, rounding, ColorUtil.withAlpha(accent, 51), ColorUtil.withAlpha(accent, 0));
	}

	/** A thin divider (bkclient's 1 x 5 separators between parts of a pill). */
	public static void divider(DrawContext ctx, float x, float centerY, int color) {
		Render2D.round(ctx, x, centerY - 2.5f, 1f, 5f, 0.5f, color);
	}

	// ------------------------------------------------------------------ headers

	/** Width of a header tab for a title (with its icon). */
	public static float tabWidth(String title, boolean icon) {
		return Fonts.medium().width(title, TITLE) + (icon ? 24f : 12f);
	}

	/** The title (and its icon before it) centred in a header TAB tall over a panel w wide (HudHeaderOptions.draw). */
	public static void tab(DrawContext ctx, float x, float y, float w, String title, int icon, int color) {
		SdfFont font = Fonts.medium();
		float titleWidth = font.width(title, TITLE);
		float group = titleWidth + (icon != 0 ? 12f : 0f);
		float start = x + (w - group) / 2f;
		float cy = y + TAB / 2f;
		if (icon != 0) {
			Render2D.icon(ctx, icon, start + 4f, cy, 9f, color);
			start += 12f;
		}
		Render2D.textMiddle(ctx, font, title, start, cy, TITLE, color);
	}

	/** A plain header (HudList without a tab): the title at the left, its icon at the right edge. */
	public static void header(DrawContext ctx, float x, float y, float w, String title, int icon, int color) {
		float cy = y + TAB / 2f;
		Render2D.textMiddle(ctx, Fonts.medium(), title, x + 7f, cy, TITLE, color);
		if (icon != 0) Render2D.icon(ctx, icon, x + w - 11f, cy, 9f, color);
	}

	// ------------------------------------------------------------------ rows

	/** Draws a row's icon in a square box with its top-left at (x, y). */
	@FunctionalInterface
	public interface Icon {
		void draw(DrawContext ctx, float x, float y, float size);
	}

	/** An icon of the icon font as a row icon. */
	public static Icon glyph(int codepoint, int color) {
		return (ctx, x, y, size) -> Render2D.icon(ctx, codepoint, x + size / 2f, y + size / 2f, size * 0.82f, color);
	}

	public static float badgeWidth(String value) {
		return Fonts.medium().width(value, VALUE) + 7f;
	}

	/** Width a row needs for its label and value (HudValueRow.width). */
	public static float rowWidth(String label, String value) {
		return 39f + Fonts.regular().width(label, LABEL) + Fonts.medium().width(value, VALUE);
	}

	/** Width a row needs with a badge before its label too (HudValueRow.width with a prefix). */
	public static float rowWidth(String label, String value, String prefix) {
		return rowWidth(label, value) + badgeWidth(prefix) + 4f;
	}

	/** Width a timer row needs (HudValueRow.timerWidth). */
	public static float timerRowWidth(String label, String value) {
		return rowWidth(label, value) + 10f;
	}

	/**
	 * A list row ROW tall (HudValueRow.draw): the icon, the label fading out before the value, and the value in an
	 * accent badge at the right (or as plain text without the badge).
	 */
	public static void row(DrawContext ctx, float x, float y, float w, String label, String value, int labelColor, float alpha,
						   Icon icon, boolean badge) {
		row(ctx, x, y, w, label, value, labelColor, alpha, icon, null, 0, badge);
	}

	/** A list row with a badge of its own colour before the label (HudValueRow.draw with a prefix), as staff ranks are. */
	public static void row(DrawContext ctx, float x, float y, float w, String label, String value, int labelColor, float alpha,
						   Icon icon, String prefix, int prefixColor, boolean badge) {
		if (icon != null) icon.draw(ctx, x + 6f, y + (ROW - 11.5f) / 2f, 11.5f);
		float badgeX = x + w - (value.isEmpty() ? 0f : badgeWidth(value)) - 6f;
		float labelX = x + (icon == null ? 6f : 22f);
		if (prefix != null && !prefix.isEmpty()) {
			badge(ctx, labelX, y + 4f, prefix, prefixColor, alpha);
			labelX += badgeWidth(prefix) + 4f;
		}
		fadeText(ctx, Fonts.regular(), label, labelX, y + ROW / 2f, LABEL, fade(labelColor, alpha), Math.max(1f, badgeX - labelX - 4f));
		if (value.isEmpty()) return;
		if (badge) {
			badge(ctx, badgeX, y + 4f, value, Theme.accent(), alpha);
		} else {
			SdfFont font = Fonts.medium();
			Render2D.textMiddle(ctx, font, value, x + w - 6f - font.width(value, VALUE), y + ROW / 2f, VALUE, fade(labelColor, alpha));
		}
	}

	/** A value badge 10 tall (HudValueRow.drawBadge): the colour at 190 of 255, the value white in it. */
	public static void badge(DrawContext ctx, float x, float y, String value, int color, float alpha) {
		float w = badgeWidth(value);
		Render2D.round(ctx, x, y, w, 10f, 4f, ColorUtil.withAlpha(color, Math.round(190f * alpha)));
		centred(ctx, Fonts.medium(), value, x + w / 2f, y + 5f, VALUE, white(alpha));
	}

	/**
	 * A timer row TIMER_ROW tall (HudValueRow.drawTimer): the item, the label, and the time in a dark badge with a ring
	 * that empties as it runs out.
	 */
	public static void timerRow(DrawContext ctx, float x, float y, float w, String label, String value, float remaining, float alpha,
								Icon icon, boolean showIcon, boolean showRing, boolean showBadge) {
		float badgeWidth = badgeWidth(value) + (showRing ? 10f : 0f);
		float badgeX = x + w - badgeWidth - 6f;
		float badgeY = y + (TIMER_ROW - 10f) / 2f;
		if (showIcon && icon != null) icon.draw(ctx, x + 6f, y + (TIMER_ROW - 10f) / 2f, 10f);
		if (showBadge) Render2D.round(ctx, badgeX, badgeY, badgeWidth, 10f, 4f, ColorUtil.withAlpha(BACKGROUND, Math.round(190f * 0.7f * alpha)));
		float labelX = x + (showIcon ? 21f : 6f);
		fadeText(ctx, Fonts.regular(), label, labelX, y + TIMER_ROW / 2f, LABEL, white(alpha), Math.max(1f, badgeX - labelX - 4f));
		centred(ctx, Fonts.medium(), value, badgeX + (badgeWidth - (showRing ? 9f : 0f)) / 2f, y + TIMER_ROW / 2f, VALUE, white(0.7f * alpha));
		if (showRing) ring(ctx, badgeX + badgeWidth - 5f, y + TIMER_ROW / 2f, 2.8f, 0.85f, remaining, white(0.12f * alpha), fade(Theme.accent(), alpha));
	}

	/** A ring (RingRenderer.progress): the track all round and the part left from twelve o'clock, clockwise. */
	public static void ring(DrawContext ctx, float cx, float cy, float radius, float thickness, float progress, int track, int fill) {
		Render2D.ring(ctx, cx, cy, radius, thickness, track);
		float p = Math.max(0f, Math.min(1f, progress));
		if (p > 0f) Render2D.arc(ctx, cx, cy, radius, thickness, p, fill);
	}

	// ------------------------------------------------------------------ text

	/** Text centred on (centerX, centerY). */
	public static void centred(DrawContext ctx, SdfFont font, String text, float centerX, float centerY, float size, int color) {
		Render2D.textMiddle(ctx, font, text, centerX - font.width(text, size) / 2f, centerY, size, color);
	}

	private static final Render2D.TextStyle FADING = new Render2D.TextStyle();

	/** Text vertically centred on centerY that fades out over the last tenth of maxWidth (drawFadeoutText). */
	public static void fadeText(DrawContext ctx, SdfFont font, String text, float x, float centerY, float size, int color, float maxWidth) {
		if (font.width(text, size) <= maxWidth) {
			Render2D.textMiddle(ctx, font, text, x, centerY, size, color);
			return;
		}
		FADING.color = color;
		FADING.fadeEdges(-10000f, x + maxWidth, Math.max(2f, maxWidth * 0.1f));
		Render2D.textMiddle(ctx, font, text, x, centerY, size, FADING);
	}
}
