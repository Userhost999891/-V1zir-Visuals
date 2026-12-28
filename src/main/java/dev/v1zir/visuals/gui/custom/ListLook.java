package dev.v1zir.visuals.gui.custom;

import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * One of the game's lists (worlds, servers, options, keys, packs) as Custom UI's "Lists" shows it: a rounded card round its
 * rows in place of the dark band across the screen, a plate that glides to the row under the pointer and to the chosen one,
 * soft shades where more rows wait past an edge. The slim scroll bar and the gliding scroll are every scrolling part's
 * (ScrollableWidgetMixin). A list keeps its look for as long as it lives (EntryListWidgetMixin).
 */
public final class ListLook {
	private static final float RADIUS = 12f;
	private static final float ROW_RADIUS = 7f;
	/** The card reaches this far past the rows, which leaves room for the scroll bar beside them. */
	private static final int MARGIN = 18;
	/** Room over the first row and under the last one. */
	public static final int ROOM = 8;
	/** Height of the shades at the edges. */
	private static final float SHADE = 14f;
	/** Width of the scroll bar, and while the pointer is on it. */
	private static final float BAR = 2.5f;
	private static final float BAR_HELD = 4f;

	private final Plate chosen = new Plate(18f);
	private final Plate pointed = new Plate(24f);

	/** The lines and bands the game draws across its menus, which the cards do without. */
	public static boolean hides(Identifier texture) {
		return (texture == Screen.HEADER_SEPARATOR_TEXTURE || texture == Screen.FOOTER_SEPARATOR_TEXTURE
			|| texture == Screen.INWORLD_HEADER_SEPARATOR_TEXTURE || texture == Screen.INWORLD_FOOTER_SEPARATOR_TEXTURE
			|| texture == CreateWorldScreen.TAB_HEADER_BACKGROUND_TEXTURE) && CustomUi.lists();
	}

	/** The card of a list at (left, top) to (right, bottom) whose rows go from rowLeft to rowRight. */
	public static void card(DrawContext ctx, int left, int top, int right, int bottom, int rowLeft, int rowRight) {
		int x = Math.max(left, rowLeft - MARGIN);
		int w = Math.min(right, rowRight + MARGIN) - x;
		int h = bottom - top;
		if (w <= 0 || h <= 0) return;
		// Over a world the game has only blurred it; the menus' pane outside one is dark already.
		if (MinecraftClient.getInstance().world != null) Render2D.round(ctx, x, top, w, h, RADIUS, 0x66050507);
		Render2D.round(ctx, x, top, w, h, RADIUS, 0x0EFFFFFF);
		Render2D.outline(ctx, x, top, w, h, RADIUS, 1f, 0x12FFFFFF);
	}

	/** The shades at the card's edges, over the rows: above and below say how much is hidden past each (GUI pixels). */
	public static void edges(DrawContext ctx, int left, int top, int right, int bottom, int rowLeft, int rowRight, double above, double below) {
		int x = Math.max(left, rowLeft - MARGIN);
		int w = Math.min(right, rowRight + MARGIN) - x;
		if (w <= 0 || bottom - top < 2f * SHADE) return;
		int over = shade(above);
		int under = shade(below);
		if (over != 0) Render2D.round(ctx, x, top, w, SHADE, RADIUS, Render2D.CORNERS_TOP, over, over, 0, 0);
		if (under != 0) Render2D.round(ctx, x, bottom - SHADE, w, SHADE, RADIUS, Render2D.CORNERS_BOTTOM, 0, 0, under, under);
	}

	private static int shade(double hidden) {
		return Math.round(120 * Anim.clamp01((float) hidden / 16f)) << 24 | 0x050507;
	}

	/** The plates under the rows: the pointed one's, then the chosen one's. A row is its box; null where there is none. */
	public void plates(DrawContext ctx, @Nullable Row chosenRow, boolean focused, @Nullable Row pointedRow, float scroll) {
		pointed.go(pointedRow != null && (chosenRow == null || pointedRow.key() != chosenRow.key()) ? pointedRow : null, scroll);
		pointed.draw(ctx, scroll, 0x0F, 0);
		chosen.go(chosenRow, scroll);
		chosen.draw(ctx, scroll, focused ? 0x26 : 0x1A, focused ? 0xD8 : 0x60);
	}

	/** A row's box, and what tells it from the others. */
	public record Row(Object key, int x, int y, int w, int h) {
	}

	/** A plate that fades in under a row and glides on to the next. */
	private static final class Plate {
		private final Anim y;
		private final Anim h;
		private final Anim light = new Anim(0f, 16f);
		private @Nullable Object key;
		private int x;
		private int w;

		private Plate(float speed) {
			y = new Anim(0f, speed);
			h = new Anim(0f, speed);
		}

		private void go(@Nullable Row row, float scroll) {
			if (row == null) {
				light.target(0f);
				key = null;
				return;
			}
			// Where it lies among the rows, however far they are scrolled: scrolling moves it with them.
			float at = row.y() + scroll;
			if (light.value() < 0.02f) {
				y.snap(at);
				h.snap(row.h());
			} else {
				y.target(at);
				h.target(row.h());
			}
			key = row.key();
			x = row.x();
			w = row.w();
			light.target(1f);
		}

		private void draw(DrawContext ctx, float scroll, int fill, int ring) {
			float a = light.value();
			if (a < 0.004f) return;
			float top = y.value() - scroll;
			float height = h.value();
			Render2D.round(ctx, x, top, w, height, ROW_RADIUS, ColorUtil.withAlpha(0xFFFFFF, Math.round(fill * a)));
			if (ring > 0) Render2D.outline(ctx, x, top, w, height, ROW_RADIUS, 1f, ColorUtil.withAlpha(Theme.accent(), Math.round(ring * a)));
		}
	}

	/** The scroll bar whose place is the game's (x, top, 6 by height): a slim pill, thicker and brighter as held goes to 1. */
	public static void bar(DrawContext ctx, int x, int top, int height, float thumb, float at, float held) {
		float w = BAR + (BAR_HELD - BAR) * held;
		float inset = 4f;
		float length = Math.max(18f, thumb - 2f * inset);
		float y = top + inset + (height - 2f * inset - length) * Anim.clamp01(at);
		Render2D.round(ctx, x + 3f - w / 2f, y, w, length, w / 2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(70 + 80 * held)));
	}
}
