package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.gui.hud.HudDrag;
import dev.v1zir.visuals.gui.hud.bk.BkIsland;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.hud.HudModule;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;

/** Placing the HUD's elements over the game: dragging moves one, a right click turns it on or off. */
final class HudEditor {
	/** The name tags: height, text size and the colour of a disabled element's. */
	private static final float TAG_H = 12f;
	private static final float TAG_TEXT = 6.2f;
	private static final int TAG_OFF = 0xFF75767C;
	/** The toolbar: height, and its top's distance from the screen's bottom. */
	private static final float BAR_H = 26f;
	private static final float BAR_BOTTOM = 70f;

	private final Anim doneHover = new Anim(0f, 22f);
	private final Label hintWidth = new Label();
	private final Label titleWidth = new Label();
	@Nullable
	private HudModule dragging;
	// This frame's places taken (x, y, w, h each: the enabled elements, the toolbar and the tags laid out so far), the
	// tags shown and their owners, the last tag place found and the toolbar's bounds.
	private float[] taken = new float[4 * 64];
	private int takenCount;
	private HudModule[] tagOwners = new HudModule[32];
	private float[] tagSpots = new float[4 * 32];
	/** Where the Dynamic Island is (BkIsland.bounds), refilled every frame. */
	private final float[] island = new float[4];
	private int tagCount;
	private float tagX;
	private float tagY;
	private float barX;
	private float barW;
	private float doneX;
	private float doneY;
	private float doneW;
	private int width;
	private int height;

	/**
	 * Every element's box; the disabled ones' name tags (with an "off" mark), each laid out where it is clear of the
	 * other tags, of what the enabled elements show and of the toolbar: above its box, in its top, below it or further
	 * down in it. A tag with no clear place left shows only while its element is under the pointer. The element under
	 * the pointer, or being dragged, is lit, and its tag is drawn last, over everything.
	 */
	void render(DrawContext ctx, int mouseX, int mouseY, int width, int height) {
		SdfFont font = Fonts.semibold();
		this.width = width;
		this.height = height;
		HudModule pointed = dragging != null ? dragging : at(mouseX, mouseY);
		takenCount = 0;
		for (Module module : ModuleManager.all()) {
			if (!(module instanceof HudModule hud)) continue;
			float x = hud.x(width) - 2f;
			float y = hud.y(height) - 2f;
			float w = hud.width() + 4f;
			float h = hud.height() + 4f;
			// Tested only to be a place the controller's D-pad goes to: what is under the pointer is at's to say.
			Ui.inside(mouseX, mouseY, x, y, w, h);
			boolean lit = hud == pointed;
			int color = hud.isEnabled() ? Theme.accent() : TAG_OFF;
			Render2D.round(ctx, x, y, w, h, 5f, ColorUtil.withAlpha(color, lit ? 40 : 16));
			Render2D.outline(ctx, x, y, w, h, 5f, 1f, ColorUtil.withAlpha(color, lit ? 220 : 110));
			// The one being dragged is left out, so the tags do not jump about under it.
			if (hud.isEnabled() && hud != dragging) take(x, y, w, h);
		}
		take(barX, height - BAR_BOTTOM, barW, BAR_H);
		// The Dynamic Island at the top centre, with its clock and connection.
		if (BkIsland.bounds(island)) take(island[0], island[1], island[2], island[3]);
		tagCount = 0;
		float pointedX = 0f;
		float pointedY = 0f;
		boolean pointedPlaced = false;
		for (Module module : ModuleManager.all()) {
			if (!(module instanceof HudModule hud) || hud.isEnabled() || hud == dragging) continue;
			float w = tagWidth(font, hud);
			if (!placeTag(hud, w)) continue;
			take(tagX, tagY, w, TAG_H);
			if (tagCount == tagOwners.length) {
				tagOwners = Arrays.copyOf(tagOwners, tagCount * 2);
				tagSpots = Arrays.copyOf(tagSpots, tagCount * 8);
			}
			tagOwners[tagCount] = hud;
			tagSpots[tagCount * 4] = tagX;
			tagSpots[tagCount * 4 + 1] = tagY;
			tagSpots[tagCount * 4 + 2] = w;
			tagSpots[tagCount * 4 + 3] = TAG_H;
			tagCount++;
			if (hud == pointed) {
				pointedX = tagX;
				pointedY = tagY;
				pointedPlaced = true;
			} else drawTag(ctx, font, hud, tagX, tagY, w, false);
		}
		if (pointed != null) {
			float w = tagWidth(font, pointed);
			if (!pointedPlaced) {
				// Enabled (its tag only shows now), dragged, or with no clear place: above its box, below it at the top.
				float x = pointed.x(width) - 2f;
				float y = pointed.y(height) - 2f;
				pointedX = Math.max(2f, Math.min(width - 2f - w, x));
				pointedY = y - TAG_H - 1f >= 2f ? y - TAG_H - 1f : y + pointed.height() + 6f;
			}
			drawTag(ctx, font, pointed, pointedX, pointedY, w, true);
		}
		HudDrag.renderEditor(ctx, mouseX, mouseY, width, height);
		renderToolbar(ctx, mouseX, mouseY);
	}

	/**
	 * Finds a clear place for hud's tag, w wide (into tagX and tagY): above its box, in its top, below it, or further
	 * down in it, in that order; false if none is clear.
	 */
	private boolean placeTag(HudModule hud, float w) {
		float x = hud.x(width) - 2f;
		float y = hud.y(height) - 2f;
		float h = hud.height() + 4f;
		float left = Math.max(2f, Math.min(width - 2f - w, x));
		float inside = Math.max(2f, Math.min(width - 2f - w, x + 3f));
		if (clear(left, y - TAG_H - 1f, w)) return true;
		if (y + 3f + TAG_H <= y + h - 3f && clear(inside, y + 3f, w)) return true;
		if (clear(left, y + h + 2f, w)) return true;
		for (float ty = y + 3f + TAG_H + 2f; ty + TAG_H <= y + h - 3f; ty += TAG_H + 2f) {
			if (clear(inside, ty, w)) return true;
		}
		return false;
	}

	/** Whether a tag w wide at x, y is on the screen and a pixel clear of every place taken; if so it goes to tagX, tagY. */
	private boolean clear(float x, float y, float w) {
		if (y < 2f || y + TAG_H > height - 2f) return false;
		for (int i = 0; i < takenCount * 4; i += 4) {
			if (x < taken[i] + taken[i + 2] + 1f && x + w + 1f > taken[i] && y < taken[i + 1] + taken[i + 3] + 1f && y + TAG_H + 1f > taken[i + 1]) return false;
		}
		tagX = x;
		tagY = y;
		return true;
	}

	private void take(float x, float y, float w, float h) {
		if (takenCount * 4 == taken.length) taken = Arrays.copyOf(taken, taken.length * 2);
		int i = takenCount++ * 4;
		taken[i] = x;
		taken[i + 1] = y;
		taken[i + 2] = w;
		taken[i + 3] = h;
	}

	private static float tagWidth(SdfFont font, HudModule hud) {
		return font.width(hud.name(), TAG_TEXT) + 12f + (hud.isEnabled() ? 0f : 14f);
	}

	private static void drawTag(DrawContext ctx, SdfFont font, HudModule hud, float x, float y, float w, boolean lit) {
		int color = hud.isEnabled() ? Theme.accent() : TAG_OFF;
		float mid = y + TAG_H / 2f;
		Render2D.round(ctx, x, y, w, TAG_H, TAG_H / 2f, ColorUtil.withAlpha(color, lit ? 240 : 200));
		Render2D.textMiddle(ctx, font, hud.name(), x + 6f, mid, TAG_TEXT, hud.isEnabled() ? Theme.onAccent() : 0xFFFFFFFF);
		if (!hud.isEnabled()) Render2D.textMiddle(ctx, font, "off", x + 6f + font.width(hud.name(), TAG_TEXT) + 3f, mid, TAG_TEXT, 0x99FFFFFF);
	}

	/**
	 * The element a click there takes: a tag shown last frame first (they lie over the boxes), then a box, an enabled
	 * element's before a disabled one's under it, and of two alike the smaller, so one lying in a larger one's box can
	 * be taken too.
	 */
	@Nullable
	private HudModule at(double mx, double my) {
		for (int i = tagCount - 1; i >= 0; i--) {
			int k = i * 4;
			if (mx >= tagSpots[k] && mx <= tagSpots[k] + tagSpots[k + 2] && my >= tagSpots[k + 1] && my <= tagSpots[k + 1] + tagSpots[k + 3]) return tagOwners[i];
		}
		HudModule found = null;
		float foundArea = 0f;
		for (Module module : ModuleManager.all()) {
			if (!(module instanceof HudModule hud)) continue;
			float x = hud.x(width);
			float y = hud.y(height);
			if (mx < x - 2f || mx > x + hud.width() + 2f || my < y - 2f || my > y + hud.height() + 2f) continue;
			float area = hud.width() * hud.height();
			boolean better = found == null
				|| hud.isEnabled() && !found.isEnabled()
				|| hud.isEnabled() == found.isEnabled() && area < foundArea;
			if (better) {
				found = hud;
				foundArea = area;
			}
		}
		return found;
	}

	/** A bar low on the screen: what the editor does, and the button back to the window. */
	private void renderToolbar(DrawContext ctx, int mouseX, int mouseY) {
		SdfFont font = Fonts.semibold();
		String title = "HUD layout";
		String hint = "Drag to move, right click to turn on or off";
		float tw = titleWidth.width(font, title, 7.5f);
		float hw = hintWidth.width(Fonts.regular(), hint, Ui.SMALL);
		doneW = 44f;
		float w = 14f + tw + 10f + hw + 14f + doneW + 4f;
		float x = width / 2f - w / 2f;
		barX = x;
		barW = w;
		// Low in the screen, above the hotbar: the top centre usually holds the compass.
		float y = height - BAR_BOTTOM;
		float mid = y + BAR_H / 2f;
		Ui.panelShadow(ctx, x, y, w, BAR_H, BAR_H / 2f);
		Ui.panel(ctx, x, y, w, BAR_H, BAR_H / 2f);
		Render2D.textMiddle(ctx, font, title, x + 14f, mid, 7.5f, Theme.text());
		Render2D.textMiddle(ctx, Fonts.regular(), hint, x + 24f + tw, mid, Ui.SMALL, Theme.textDim());
		doneX = x + w - 4f - doneW;
		doneY = y + 4f;
		float h = BAR_H - 8f;
		// The one primary action here, so it carries the accent.
		float hv = doneHover.target(Ui.inside(mouseX, mouseY, doneX, doneY, doneW, h) ? 1f : 0f).get();
		Render2D.round(ctx, doneX, doneY, doneW, h, h / 2f, ColorUtil.lerp(Theme.accent(), 0xFFFFFFFF, 0.16f * hv));
		Render2D.textCentered(ctx, font, "Done", doneX + doneW / 2f, Render2D.middle(font, mid, 6.6f), 6.6f, Theme.onAccent());
	}

	/** A click; done says whether it was the Done button. */
	boolean mouseClicked(double mx, double my, int button, Runnable done) {
		if (Ui.inside(mx, my, doneX, doneY, doneW, BAR_H - 8f)) {
			done.run();
			return true;
		}
		HudModule hud = at(mx, my);
		if (hud == null) return false;
		// Buttons inside an element (Spotify controls) work here too.
		if (hud.isEnabled() && hud.mouseClicked(mx, my, button)) return true;
		if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) hud.toggle();
		else {
			dragging = hud;
			HudDrag.begin(hud, mx, my, width, height);
		}
		return true;
	}

	/** Whether an element is being dragged; it then follows the pointer, snapping to the screen's lines and the others (HudDrag). */
	boolean mouseDragged(double mx, double my) {
		if (dragging == null) return false;
		HudDrag.follow(mx, my, width, height);
		return true;
	}

	void mouseReleased() {
		dragging = null;
		HudDrag.release();
	}
}
