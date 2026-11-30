package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * A library tab in the Knives tab's design (Characters, Pets, Emotes): a large live preview of the chosen item on the
 * left (it sways gently and turns when dragged), with the page's own buttons under it, a grid of cards on the right
 * (each a small live picture of an item with its name; the chosen one wears the accent), and the module's switch and
 * settings in the header. The pages say what the items are and how they are drawn.
 * <p>
 * The cards' pictures come in one after another (Appear), a few a frame, each growing into place, rather than all at
 * once.
 */
abstract class LibraryPage {
	static final float GAP = 10f;
	static final float PAD = 12f;
	static final float CARD_H = 78f;
	static final float CARD_GAP = 8f;
	static final float BUTTON_H = 18f;
	private static final float GEAR = 18f;

	private final Consumer<Module> openSettings;
	private final Scroller scroller = new Scroller();
	private Anim[] cardHover = new Anim[0];
	private Anim[] cardSelect = new Anim[0];
	private final Appear appear = new Appear();
	private final Anim power = new Anim(0f, 18f);
	private final Anim powerHover = new Anim(0f, 22f);
	private final Anim gearHover = new Anim(0f, 22f);
	/** 1 while the preview sways on its own; eases out while it is dragged. */
	private final Anim idle = new Anim(1f, 4f);
	private final Label stateWidth = new Label();
	private float viewX;
	private float viewY;
	private float viewW;
	private float viewH;
	private float gridX;
	private float gridY;
	private float gridW;
	private float gridH;
	private float cardW;
	private int cols = 2;
	private float scroll;
	private float contentHeight;
	private float previewX;
	private float previewY;
	private float previewW;
	private float previewH;
	private float powerX;
	private float powerY;
	private float powerW;
	private float gearX;
	private float gearY;
	private boolean dragging;
	private double dragX;
	private double dragY;
	private float userYaw;
	private float userPitch;
	/** Seconds the page has been on screen, for the pictures' animations. */
	protected float clock;
	private long lastFrame;
	private boolean seeded;

	LibraryPage(Consumer<Module> openSettings) {
		this.openSettings = openSettings;
	}

	/** The module the page's switch and settings are. */
	abstract Module module();

	/** The text next to the tab's title ("32 characters"). */
	abstract String subtitle();

	abstract int count();

	abstract String title(int index);

	/** The item chosen (shown large), or -1. */
	abstract int chosen();

	/** A click on a card. */
	abstract void choose(int index);

	/** The icon shown where a picture cannot be drawn (no world yet). */
	abstract int icon();

	/** Card index's live picture in (x, y, w, h), hover 0..1; false if it cannot be drawn. */
	abstract boolean drawCard(DrawContext ctx, int index, float x, float y, float w, float h, float hover);

	/** The chosen item large in (x, y, w, h), turned yaw and seen from pitch degrees; false if it cannot be drawn. */
	abstract boolean drawStage(DrawContext ctx, int index, float x, float y, float w, float h, float yaw, float pitch);

	/** The page's own controls under the preview, from y (their top); their height. */
	float renderControls(DrawContext ctx, float x, float y, float w, double mx, double my) {
		return 0f;
	}

	/** How tall the controls are, before they are drawn (to make room for them). */
	float controlsHeight() {
		return 0f;
	}

	/** A click on the page's own controls; true if it was used. */
	boolean clickControls(double mx, double my, int button) {
		return false;
	}

	void reset() {
		scroller.reset();
		appear.restart();
	}

	// ------------------------------------------------------------------ header

	void renderHeader(DrawContext ctx, float subtitleX, float right, float mid, double mx, double my) {
		Render2D.textMiddle(ctx, Fonts.medium(), subtitle(), subtitleX, mid + 1f, Ui.TINY, Theme.textFaint());
		Module module = module();
		if (module == null) return;
		gearX = right - GEAR;
		gearY = mid - GEAR / 2f;
		float gh = gearHover.target(Ui.inside(mx, my, gearX, gearY, GEAR, GEAR) ? 1f : 0f).get();
		Ui.iconButton(ctx, gearX, gearY, GEAR, Icons.SETTINGS, gh, 0f);
		boolean on = module.isEnabled();
		String state = on ? "Enabled" : "Disabled";
		float textW = stateWidth.width(Fonts.medium(), state, Ui.SMALL);
		powerW = textW + 8f + Ui.SWITCH_W + 16f;
		powerX = gearX - 8f - powerW;
		powerY = mid - 10f;
		float ph = powerHover.target(Ui.inside(mx, my, powerX, powerY, powerW, 20f) ? 1f : 0f).get();
		float t = power.target(on ? 1f : 0f).get();
		Render2D.matte(ctx, powerX, powerY, powerW, 20f, Ui.CELL_RADIUS + 2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(10 + 10 * ph)), Ui.LIT);
		Render2D.rim(ctx, powerX, powerY, powerW, 20f, Ui.CELL_RADIUS + 2f, ColorUtil.lerp(ColorUtil.withAlpha(0xFFFFFF, Math.round(20 + 16 * ph)),
			ColorUtil.withAlpha(Theme.accent(), 150), t), Ui.LIT);
		Render2D.textMiddle(ctx, Fonts.medium(), state, powerX + 8f, mid, Ui.SMALL, ColorUtil.lerp(Theme.textDim(), Theme.text(), t));
		Ui.toggle(ctx, powerX + powerW - 8f - Ui.SWITCH_W, mid - Ui.SWITCH_H / 2f, t, ph);
	}

	// ------------------------------------------------------------------ page

	void render(DrawContext ctx, float x, float y, float w, float h, double mx, double my, boolean mouseFree) {
		viewX = x;
		viewY = y;
		viewW = w;
		viewH = h;
		long now = System.nanoTime();
		float dt = lastFrame == 0L ? 0f : Math.min(0.1f, (now - lastFrame) / 1.0e9f);
		lastFrame = now;
		clock += dt;
		ensureAnims();
		appear.frame(count(), dt);
		double hx = mouseFree ? mx : -1000;
		double hy = mouseFree ? my : -1000;
		float panelW = Math.max(170f, Math.min(270f, w * 0.42f));
		renderPreview(ctx, x, y, panelW, h, hx, hy);
		gridX = x + panelW + GAP;
		gridY = y;
		gridW = w - panelW - GAP;
		gridH = h;
		renderGrid(ctx, hx, hy);
	}

	private void ensureAnims() {
		int n = count();
		if (cardHover.length == n) return;
		cardHover = new Anim[n];
		cardSelect = new Anim[n];
		int chosen = chosen();
		for (int i = 0; i < n; i++) {
			cardHover[i] = new Anim(0f, 20f);
			cardSelect[i] = new Anim(i == chosen ? 1f : 0f, 14f);
		}
		if (!seeded && module() != null) {
			seeded = true;
			power.snap(module().isEnabled() ? 1f : 0f);
		}
	}

	/** The chosen item large: its name, the live view (swaying, turned by dragging) and the page's controls under it. */
	private void renderPreview(DrawContext ctx, float x, float y, float w, float h, double mx, double my) {
		Render2D.matte(ctx, x, y, w, h, Ui.PANEL_RADIUS, Theme.raised(), Ui.LIT);
		Render2D.rim(ctx, x, y, w, h, Ui.PANEL_RADIUS, Ui.HAIRLINE, Ui.LIT);
		int chosen = chosen();
		String name = chosen >= 0 ? title(chosen) : "";
		Render2D.textMiddle(ctx, Fonts.bold(), name, x + PAD, y + PAD + 4f, 10f, Theme.text());
		float controls = controlsHeight();
		float controlsY = y + h - PAD - controls;
		previewX = x + 4f;
		previewY = y + PAD + 16f;
		previewW = w - 8f;
		previewH = Math.max(20f, controlsY - 6f - previewY);
		float sway = idle.target(dragging ? 0f : 1f).get();
		float yaw = -18f + userYaw + 24f * (float) Math.sin(clock * 0.55f) * sway;
		float pitch = 6f + userPitch + 4f * (float) Math.sin(clock * 0.42f + 1f) * sway;
		float cx = previewX + previewW / 2f;
		// A soft pool of the accent behind it, and its shadow below.
		Render2D.glow(ctx, cx - previewW * 0.3f, previewY + previewH * 0.18f, previewW * 0.6f, previewH * 0.6f, previewH * 0.2f, previewH * 0.35f,
			ColorUtil.withAlpha(Theme.accent(), 26), ColorUtil.withAlpha(Theme.accent2(), 18));
		Render2D.shadow(ctx, cx - previewW * 0.24f, previewY + previewH * 0.9f, previewW * 0.48f, 3f, 1.5f, 10f, 0x55000000);
		if (chosen < 0 || !drawStage(ctx, chosen, previewX, previewY, previewW, previewH, yaw, pitch)) {
			Render2D.icon(ctx, icon(), cx, previewY + previewH / 2f, 22f, Theme.textFaint());
		}
		if (Ui.inside(mx, my, previewX, previewY, previewW, previewH) && !dragging) {
			Render2D.icon(ctx, Icons.ROTATE_CCW, previewX + previewW - 10f, previewY + 8f, 7f, ColorUtil.withAlpha(Theme.textDim(), 160));
		}
		if (controls > 0f) renderControls(ctx, x + PAD, controlsY, w - PAD * 2f, mx, my);
	}

	/** The library: a card per item, scrolling when they do not fit. */
	private void renderGrid(DrawContext ctx, double mx, double my) {
		int n = count();
		cols = gridW >= 420f ? 4 : gridW >= 300f ? 3 : 2;
		cardW = (gridW - CARD_GAP * (cols - 1)) / cols;
		int rows = (n + cols - 1) / cols;
		contentHeight = rows * (CARD_H + CARD_GAP) - CARD_GAP;
		scroll = scroller.update(contentHeight, gridH);
		boolean inView = Ui.inside(mx, my, gridX, gridY, gridW, gridH);
		double cmx = inView ? mx : -1000;
		double cmy = inView ? my : -1000;
		int chosen = chosen();
		ctx.enableScissor((int) Math.floor(gridX - 4f), (int) Math.floor(gridY), (int) Math.ceil(gridX + gridW + 4f), (int) Math.ceil(gridY + gridH));
		float alpha = Render2D.alpha();
		for (int i = 0; i < n; i++) {
			float cx = gridX + (i % cols) * (cardW + CARD_GAP);
			float cy = gridY + (i / cols) * (CARD_H + CARD_GAP) - scroll;
			boolean hovered = Ui.inside(cmx, cmy, cx, cy, cardW, CARD_H);
			float hv = cardHover[i].target(hovered ? 1f : 0f).get();
			float sel = cardSelect[i].target(i == chosen ? 1f : 0f).get();
			if (cy + CARD_H < gridY || cy > gridY + gridH) continue;
			Render2D.setAlpha(alpha * Ui.edgeFade(cy, cy + CARD_H, gridY, gridY + gridH));
			float top = cy - hv * 1.5f;
			if (sel > 0.01f) Render2D.shadow(ctx, cx, top, cardW, CARD_H, Ui.CARD_RADIUS, 10f, ColorUtil.withAlpha(Theme.accent(), Math.round(40 * sel)));
			Render2D.matte(ctx, cx, top, cardW, CARD_H, Ui.CARD_RADIUS, ColorUtil.lerp(Theme.raised(), Theme.raisedLit(), Math.max(hv, sel * 0.6f)), Ui.LIT);
			Render2D.rim(ctx, cx, top, cardW, CARD_H, Ui.CARD_RADIUS, ColorUtil.lerp(ColorUtil.withAlpha(0xFFFFFF, Math.round(18 + 22 * hv)),
				ColorUtil.withAlpha(Theme.accent(), 210), sel), Ui.LIT);
			float iw = cardW - 8f;
			float ih = CARD_H - 22f;
			// The pictures are clipped to the grid as the cards are (they do not fade at its edges); each grows in.
			float in = appear.of(i);
			if (in <= 0f || !drawCard(ctx, i, cx + 4f + Appear.inset(iw, in), top + 4f + Appear.inset(ih, in) + Appear.rise(in),
				iw - 2f * Appear.inset(iw, in), ih - 2f * Appear.inset(ih, in), hv)) {
				Render2D.icon(ctx, icon(), cx + cardW / 2f, top + 4f + ih / 2f, 12f, ColorUtil.fade(Theme.textFaint(), 1f - 0.6f * in));
			}
			Render2D.textMiddle(ctx, Fonts.semibold(), fit(title(i), cardW - 26f), cx + 8f, top + CARD_H - 10f, Ui.SMALL,
				ColorUtil.lerp(Theme.textDim(), Theme.text(), Math.max(hv, sel)));
			if (sel > 0.01f) Render2D.icon(ctx, Icons.CHECK, cx + cardW - 10f, top + CARD_H - 10f, 6.5f, ColorUtil.fade(Theme.accent(), sel));
		}
		Render2D.setAlpha(alpha);
		ctx.disableScissor();
		scroller.drawBar(ctx, gridX + gridW + 3f, gridY, gridH, contentHeight, inView);
	}

	/** The name cut to fit the card, with an ellipsis. */
	private static String fit(String text, float width) {
		if (Fonts.semibold().width(text, Ui.SMALL) <= width) return text;
		String cut = text;
		while (cut.length() > 1 && Fonts.semibold().width(cut + "…", Ui.SMALL) > width) cut = cut.substring(0, cut.length() - 1);
		return cut.stripTrailing() + "…";
	}

	/** The yaw a card's picture turns to while hovered (still otherwise). */
	float cardTurn(float hover) {
		return -20f + 25f * (float) Math.sin(clock * 1.3f) * hover;
	}

	// ------------------------------------------------------------------ input

	boolean mouseClicked(double mx, double my, int button) {
		Module module = module();
		if (module == null) return false;
		if (Ui.inside(mx, my, powerX, powerY, powerW, 20f)) {
			module.toggle();
			return true;
		}
		if (Ui.inside(mx, my, gearX, gearY, GEAR, GEAR)) {
			openSettings.accept(module);
			return true;
		}
		if (!Ui.inside(mx, my, viewX, viewY, viewW, viewH)) return false;
		if (clickControls(mx, my, button)) return true;
		if (Ui.inside(mx, my, previewX, previewY, previewW, previewH)) {
			dragging = true;
			dragX = mx;
			dragY = my;
			return true;
		}
		if (Ui.inside(mx, my, gridX, gridY, gridW, gridH)) {
			for (int i = 0; i < count(); i++) {
				float cx = gridX + (i % cols) * (cardW + CARD_GAP);
				float cy = gridY + (i / cols) * (CARD_H + CARD_GAP) - scroll;
				if (!Ui.inside(mx, my, cx, cy, cardW, CARD_H)) continue;
				choose(i);
				if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) openSettings.accept(module);
				return true;
			}
		}
		return false;
	}

	void mouseDragged(double mx, double my) {
		if (!dragging) return;
		userYaw += (float) (mx - dragX) * 1.4f;
		userPitch = Math.max(-40f, Math.min(60f, userPitch + (float) (my - dragY) * 1.1f));
		dragX = mx;
		dragY = my;
	}

	void mouseReleased() {
		dragging = false;
	}

	void scroll(double amount) {
		scroller.scroll(amount);
	}

	// ------------------------------------------------------------------ controls

	/** A row of chips (labels), the chosen one in the accent; their hit boxes are written into hits (x, w per chip). */
	static void chips(DrawContext ctx, String[] labels, int chosen, float x, float y, float w, double mx, double my, float[] hits, Anim[] hover) {
		float gap = 5f;
		float chipW = (w - gap * (labels.length - 1)) / labels.length;
		for (int i = 0; i < labels.length; i++) {
			float cx = x + i * (chipW + gap);
			hits[i * 2] = cx;
			hits[i * 2 + 1] = chipW;
			float hv = hover[i].target(Ui.inside(mx, my, cx, y, chipW, BUTTON_H) ? 1f : 0f).get();
			boolean on = i == chosen;
			Render2D.matte(ctx, cx, y, chipW, BUTTON_H, Ui.CELL_RADIUS + 2f, on ? ColorUtil.withAlpha(Theme.accent(), 60)
				: ColorUtil.withAlpha(0xFFFFFF, Math.round(10 + 10 * hv)), Ui.LIT);
			Render2D.rim(ctx, cx, y, chipW, BUTTON_H, Ui.CELL_RADIUS + 2f, on ? ColorUtil.withAlpha(Theme.accent(), 180)
				: ColorUtil.withAlpha(0xFFFFFF, Math.round(20 + 16 * hv)), Ui.LIT);
			float tw = Fonts.semibold().width(labels[i], Ui.SMALL);
			Render2D.textMiddle(ctx, Fonts.semibold(), labels[i], cx + (chipW - tw) / 2f, y + BUTTON_H / 2f, Ui.SMALL, on ? Theme.text() : Theme.textDim());
		}
	}

	/** The chip under (mx, my) in a row drawn by chips, or -1. */
	static int chipAt(float[] hits, int count, float y, double mx, double my) {
		for (int i = 0; i < count; i++) {
			if (Ui.inside(mx, my, hits[i * 2], y, hits[i * 2 + 1], BUTTON_H)) return i;
		}
		return -1;
	}
}
