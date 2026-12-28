package dev.v1zir.visuals.gui.custom;

import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * The windows the game draws from pictures of its own, as Custom UI's "Lists" shows them: the advancements (a pane with
 * the tree on a darker page, its places round tiles that fill with the accent once reached, the tabs tiles beside it) and
 * the players of a server (a pane behind the list). The game lays everything out and draws the items and the words.
 */
public final class GameWindows {
	/** The advancements' page in their window (AdvancementsScreen). */
	private static final int PAGE_X = 9;
	private static final int PAGE_Y = 18;
	private static final int PAGE_W = 234;
	private static final int PAGE_H = 113;
	private static final float PAGE_RADIUS = 7f;
	private static final float FRAME = 26f;
	private static final float TAB = 23f;

	private GameWindows() {
	}

	// ------------------------------------------------------------------ advancements

	/** The window at (x, y) with the page under the tree. */
	public static void advancements(DrawContext ctx, int x, int y) {
		CustomUi.containerPanel(ctx, x, y, 252, 140);
		Render2D.round(ctx, x + PAGE_X, y + PAGE_Y, PAGE_W, PAGE_H, PAGE_RADIUS, 0x5C000000);
		Render2D.outline(ctx, x + PAGE_X, y + PAGE_Y, PAGE_W, PAGE_H, PAGE_RADIUS, 1f, 0x14FFFFFF);
	}

	/** The window's title, at the place of the game's. */
	public static void title(DrawContext ctx, Text title, int x, int y) {
		Render2D.textMiddle(ctx, Fonts.semibold(), CustomUi.label(title), x + 1f, y + 3.5f, 8f, 0xFFFFFFFF);
	}

	/** The page darkens a little behind the open tooltip (in the page's own coordinates). */
	public static void dim(DrawContext ctx, int color) {
		if (color >>> 24 != 0) Render2D.round(ctx, 0f, 0f, PAGE_W, PAGE_H, PAGE_RADIUS, color);
	}

	/** A line of the tree: bright once the advancement it leads to is reached. */
	public static int line(boolean obtained) {
		return obtained ? ColorUtil.withAlpha(Theme.accent(), 210) : 0x46FFFFFF;
	}

	/**
	 * An advancement's tile (the game's frame, 26 pixels wide): a rounded square, round for a goal, on its corner for a
	 * challenge; filled with the accent once reached.
	 */
	public static void frame(DrawContext ctx, String sprite, float x, float y) {
		boolean obtained = !sprite.endsWith("_unobtained");
		boolean goal = sprite.contains("goal");
		boolean challenge = sprite.contains("challenge");
		float s = challenge ? 19.5f : 24f;
		float r = goal ? s / 2f : challenge ? 5f : 7f;
		float cx = x + FRAME / 2f;
		float cy = y + FRAME / 2f;
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(cx, cy);
		if (challenge) ctx.getMatrices().rotate((float) Math.PI / 4f);
		int accent = Theme.accent();
		if (obtained) {
			Render2D.shadow(ctx, -s / 2f, -s / 2f, s, s, r, 5f, ColorUtil.withAlpha(accent, 90));
			Render2D.gradientV(ctx, -s / 2f, -s / 2f, s, s, r, ColorUtil.brighten(accent, 0.14f), ColorUtil.darken(accent, 0.16f));
			Render2D.outline(ctx, -s / 2f, -s / 2f, s, s, r, 1f, 0x5CFFFFFF, 0x5CFFFFFF, 0x1CFFFFFF, 0x1CFFFFFF);
		} else {
			// Opaque: the lines of the tree run under it.
			Render2D.round(ctx, -s / 2f, -s / 2f, s, s, r, 0xFF2B2B31);
			Render2D.outline(ctx, -s / 2f, -s / 2f, s, s, r, 1f, 0x2EFFFFFF, 0x2EFFFFFF, 0x14FFFFFF, 0x14FFFFFF);
		}
		ctx.getMatrices().popMatrix();
	}

	/** The box under a tooltip's words. */
	public static void tooltip(DrawContext ctx, float x, float y, float w, float h) {
		Render2D.shadow(ctx, x, y + 2f, w, h, 8f, 12f, 0x80000000);
		Render2D.round(ctx, x, y, w, h, 8f, 0xF6191A1E);
		Render2D.outline(ctx, x, y, w, h, 8f, 1f, 0x1EFFFFFF);
	}

	/** The bar with an advancement's name; shown the part of it that lies from one pixel to another (its progress). */
	public static void bar(DrawContext ctx, String sprite, float x, float y, float w, float h, float from, float to) {
		boolean obtained = !sprite.endsWith("_unobtained");
		boolean part = from > x || to < x + w;
		if (part) ctx.enableScissor(Math.round(from), (int) Math.floor(y), Math.round(to), (int) Math.ceil(y + h));
		// The game writes on it in white.
		int plate = ColorUtil.underWhite(Theme.accent());
		if (obtained) Render2D.gradientV(ctx, x, y, w, h, 8f, ColorUtil.brighten(plate, 0.06f), ColorUtil.darken(plate, 0.18f));
		else Render2D.round(ctx, x, y, w, h, 8f, 0xFF2E2E35);
		if (part) ctx.disableScissor();
	}

	/** A tab (its place 28 by 32 above and below the window, 32 by 28 beside it): a tile a little away from the window. */
	public static void tab(DrawContext ctx, String side, int x, int y, int w, int h, boolean chosen) {
		float cx = x + w / 2f + tabShift(side, true);
		float cy = y + h / 2f + tabShift(side, false);
		float left = cx - TAB / 2f;
		float top = cy - TAB / 2f;
		CustomUi.toastPanel(ctx, left, top, TAB, TAB, 7f);
		if (!chosen) return;
		Render2D.round(ctx, left, top, TAB, TAB, 7f, 0x3CFFFFFF);
		Render2D.outline(ctx, left, top, TAB, TAB, 7f, 1.2f, ColorUtil.withAlpha(Theme.accent(), 230));
	}

	/** How far a tab's tile is from the middle of the game's tab, which reaches into the window. */
	public static float tabShift(String side, boolean across) {
		return switch (side) {
			case "LEFT" -> across ? -3.5f : 0f;
			case "RIGHT" -> across ? 3.5f : 0f;
			case "ABOVE" -> across ? 0f : -3.5f;
			default -> across ? 0f : 3.5f;
		};
	}

	/** Where the item of a tab goes so that it lies in the middle of its tile (the game has it off to the window's side). */
	public static float itemShift(String side, boolean across) {
		return switch (side) {
			case "LEFT" -> across ? -5.5f : 1f;
			case "RIGHT" -> across ? 5.5f : 1f;
			case "ABOVE" -> across ? 0f : -4.5f;
			default -> across ? 0f : 5.5f;
		};
	}

	// ------------------------------------------------------------------ the players of a server

	/** A row of the list; the ones that cannot be reached are quieter. */
	public static boolean playerFill(DrawContext ctx, int x0, int y0, int x1, int y1, int color) {
		if (color >>> 24 == 0) return false;
		// The veil over the head of someone who has left.
		boolean head = x1 - x0 == 24 && y1 - y0 == 24;
		Render2D.round(ctx, x0, y0, x1 - x0, y1 - y0, head ? 5f : 8f, head ? 0x96000000 : 0x14FFFFFF);
		return true;
	}

	/** Whether the windows are drawn here: Custom UI's lists. */
	public static boolean on() {
		return CustomUi.lists();
	}

	/** The players' pane behind the list. */
	public static void players(DrawContext ctx, int x, int y, int w, int h) {
		CustomUi.containerPanel(ctx, x, y, w, h);
		if (MinecraftClient.getInstance().world != null) Render2D.round(ctx, x + 6f, y + 28f, w - 12f, h - 34f, 8f, 0x38000000);
	}
}
