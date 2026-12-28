package dev.v1zir.visuals.gui.hud;

import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.hud.HudModule;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

/**
 * Moving the HUD with the chat open: press on an element and drag it. The one under the pointer shows a faint white
 * outline; the one dragged lifts off the screen (a shadow under it, a soft glass light round it) and its edges and
 * middle snap to the screen's edges and middle and to the other elements' edges, with the line it snapped to drawn
 * across the screen. The HUD editor of the click GUI does the same with every element, enabled or not.
 */
public final class HudDrag {
	/** How near (HUD pixels) an edge comes to a line before it snaps to it. */
	private static final float SNAP = 5f;
	private static final float MARGIN = 2f;

	private static HudModule dragging;
	private static HudModule lifted;
	private static double offsetX;
	private static double offsetY;
	private static float guideX = Float.NaN;
	private static float guideY = Float.NaN;
	private static final Anim lift = new Anim(0f, 16f);
	private static final Anim guideXAnim = new Anim(0f, 18f);
	private static final Anim guideYAnim = new Anim(0f, 18f);
	private static float shownGuideX;
	private static float shownGuideY;

	private HudDrag() {
	}

	/** A press with the chat open: starts dragging the visible element under it (left button); true if one is. */
	public static boolean press(double mx, double my, int button, int width, int height) {
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
		HudModule hud = under(mx, my, width, height);
		if (hud == null) return false;
		dragging = hud;
		lifted = hud;
		offsetX = mx - hud.x(width);
		offsetY = my - hud.y(height);
		return true;
	}

	/** Starts dragging hud, held at (mx, my) (the HUD editor, where any element can be moved). */
	public static void begin(HudModule hud, double mx, double my, int width, int height) {
		dragging = hud;
		lifted = hud;
		offsetX = mx - hud.x(width);
		offsetY = my - hud.y(height);
	}

	/**
	 * A mouse button as the game gets it (MouseMixin, whatever screen is open): the left one let go ends the dragging.
	 * Taken from the game's input rather than asked of the window, so a release over another screen is not missed.
	 */
	public static void mouseButton(int button, int action) {
		if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && action == GLFW.GLFW_RELEASE) release();
	}

	/** The button let go: the element stays where it is. */
	public static void release() {
		dragging = null;
		guideX = Float.NaN;
		guideY = Float.NaN;
	}

	public static boolean dragging() {
		return dragging != null;
	}

	/** The visible element under (mx, my), topmost first. */
	private static HudModule under(double mx, double my, int width, int height) {
		HudModule found = null;
		for (HudModule hud : ModuleManager.hud()) {
			if (!hud.isEnabled() || !hud.hasContent()) continue;
			float x = hud.x(width), y = hud.y(height);
			if (mx >= x - 2 && mx <= x + hud.width() + 2 && my >= y - 2 && my <= y + hud.height() + 2) found = hud;
		}
		return found;
	}

	/**
	 * The element dragged follows the pointer (every frame), its left, middle or right snapped to the nearest line in
	 * reach: the screen's edges and middle, the other elements' edges and middles.
	 */
	public static void follow(double mx, double my, int width, int height) {
		if (dragging == null) return;
		float w = dragging.width(), h = dragging.height();
		float x = (float) (mx - offsetX), y = (float) (my - offsetY);
		// The lines it can snap to: the screen's edges and middle, the other elements' edges and middles.
		java.util.List<Float> linesX = new java.util.ArrayList<>(java.util.List.of(MARGIN, width / 2f, width - MARGIN));
		java.util.List<Float> linesY = new java.util.ArrayList<>(java.util.List.of(MARGIN, height / 2f, height - MARGIN));
		for (HudModule other : ModuleManager.hud()) {
			if (other == dragging || !other.isEnabled() || !other.hasContent()) continue;
			float ox = other.x(width), oy = other.y(height);
			linesX.add(ox);
			linesX.add(ox + other.width() / 2f);
			linesX.add(ox + other.width());
			linesY.add(oy);
			linesY.add(oy + other.height() / 2f);
			linesY.add(oy + other.height());
		}
		float[] snappedX = snap(x, w, linesX);
		float[] snappedY = snap(y, h, linesY);
		float toX = snappedX[0], toY = snappedY[0];
		float snapX = snappedX[1], snapY = snappedY[1];
		guideX = snapX;
		guideY = snapY;
		dragging.moveTo(toX, toY, width, height);
	}

	/** {where the element goes, the line it snapped to or NaN}: its start, middle or end on the nearest line in reach. */
	private static float[] snap(float at, float size, java.util.List<Float> lines) {
		float best = SNAP, to = at, line = Float.NaN;
		for (float l : lines) {
			for (int edge = 0; edge < 3; edge++) {
				float d = Math.abs(at + size * edge / 2f - l);
				if (d < best) {
					best = d;
					line = l;
					to = l - size * edge / 2f;
				}
			}
		}
		return new float[]{to, line};
	}

	/** Draws the dragging over the chat (after it): the outlines, the lifted element and the guides. */
	public static void render(DrawContext ctx, int mouseX, int mouseY, int width, int height) {
		render(ctx, mouseX, mouseY, width, height, false);
	}

	/** As render, in the HUD editor: it outlines and names the elements itself, so only the lift and the guides. */
	public static void renderEditor(DrawContext ctx, int mouseX, int mouseY, int width, int height) {
		render(ctx, mouseX, mouseY, width, height, true);
	}

	private static void render(DrawContext ctx, int mouseX, int mouseY, int width, int height, boolean editor) {
		follow(mouseX, mouseY, width, height);
		float up = lift.target(dragging != null ? 1f : 0f).get();
		HudModule hover = dragging == null && !editor ? under(mouseX, mouseY, width, height) : null;
		if (hover != null) {
			float x = hover.x(width), y = hover.y(height);
			Render2D.outline(ctx, x - 3f, y - 3f, hover.width() + 6f, hover.height() + 6f, 8f, 1f, ColorUtil.withAlpha(0xFFFFFF, 110));
			label(ctx, hover, x, y, 0.85f);
		}
		if (lifted != null && up > 0.01f) {
			float x = lifted.x(width), y = lifted.y(height);
			float w = lifted.width(), h = lifted.height();
			// Lifted: a shadow dropped under it, a soft light of glass round it.
			Render2D.shadow(ctx, x, y + 4f * up, w, h, 8f, 14f * up, ColorUtil.withAlpha(0x000000, Math.round(110 * up)));
			Render2D.round(ctx, x - 3f, y - 3f, w + 6f, h + 6f, 9f, ColorUtil.withAlpha(0xFFFFFF, Math.round(18 * up)));
			Render2D.outline(ctx, x - 3f, y - 3f, w + 6f, h + 6f, 9f, 1.2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(200 * up)),
				ColorUtil.withAlpha(0xFFFFFF, Math.round(120 * up)), ColorUtil.withAlpha(0xFFFFFF, Math.round(70 * up)),
				ColorUtil.withAlpha(0xFFFFFF, Math.round(120 * up)));
			if (!editor) label(ctx, lifted, x, y, up);
			if (dragging == null && up < 0.02f) lifted = null;
		}
		// The lines snapped to, across the screen, fading in and out.
		if (!Float.isNaN(guideX)) shownGuideX = guideX;
		if (!Float.isNaN(guideY)) shownGuideY = guideY;
		float gx = guideXAnim.target(!Float.isNaN(guideX) ? 1f : 0f).get();
		float gy = guideYAnim.target(!Float.isNaN(guideY) ? 1f : 0f).get();
		int accent = Theme.accent();
		if (gx > 0.01f) Render2D.rect(ctx, shownGuideX - 0.5f, 0f, 1f, height, ColorUtil.withAlpha(accent, Math.round(170 * gx)));
		if (gy > 0.01f) Render2D.rect(ctx, 0f, shownGuideY - 0.5f, width, 1f, ColorUtil.withAlpha(accent, Math.round(170 * gy)));
	}

	/** The element's name in a small dark pill above it (below it near the top). */
	private static void label(DrawContext ctx, HudModule hud, float x, float y, float alpha) {
		SdfFont font = Fonts.semibold();
		String name = hud.name();
		float lw = font.width(name, 6.5f) + 10f;
		float ly = y - 15f < 4f ? y + hud.height() + 5f : y - 15f;
		Render2D.round(ctx, x - 3f, ly, lw, 11f, 5.5f, ColorUtil.withAlpha(0x101014, Math.round(200 * alpha)));
		Render2D.textMiddle(ctx, font, name, x + 2f, ly + 5.5f, 6.5f, ColorUtil.withAlpha(0xFFFFFF, Math.round(235 * alpha)));
	}
}
