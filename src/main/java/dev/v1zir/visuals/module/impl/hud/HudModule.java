package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.clickgui.ClickGuiScreen;
import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.gui.hud.EffectIcons;
import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import org.joml.Matrix3x2fStack;

/**
 * A movable HUD element. The position is stored as a fraction of the screen: when the element
 * sits on the right half, fx describes its right edge so it grows towards the centre. Centred
 * elements (see {@link #centered()}) store their middle instead.
 */
public abstract class HudModule extends Module {
	private float fx;
	private float fy;
	protected float width = 40;
	protected float height = 14;
	/** How far the element is let down out from under the game's status effect icons (EffectIcons), eased. */
	private final Anim underEffects = new Anim(0f, 14f);
	/** Fades while the element would cover the click GUI in the world, as long as that is pointed at. */
	private final Anim shown = new Anim(1f, 16f);

	protected HudModule(String name, String description, float fx, float fy) {
		super(name, description, Category.HUD);
		this.fx = fx;
		this.fy = fy;
	}

	public float fx() {
		return fx;
	}

	public float fy() {
		return fy;
	}

	public void setPosition(float fx, float fy) {
		this.fx = Math.max(0f, Math.min(1f, fx));
		this.fy = Math.max(0f, Math.min(1f, fy));
	}

	public float width() {
		return width;
	}

	public float height() {
		return height;
	}

	public boolean anchoredRight() {
		return fx > 0.5f;
	}

	/** Elements that grow evenly to both sides, such as the compass ribbon. */
	protected boolean centered() {
		return false;
	}

	public boolean anchoredBottom() {
		return fy > 0.5f;
	}

	public float x(int screenWidth) {
		float anchor = fx * screenWidth;
		float x = centered() ? anchor - width / 2f : anchoredRight() ? anchor - width : anchor;
		return Math.max(2f, Math.min(screenWidth - width - 2f, x));
	}

	public float y(int screenHeight) {
		return Math.max(2f, Math.min(screenHeight - height - 2f, placedY(screenHeight) + underEffects.get()));
	}

	/** The top where the element was put, before it makes room for anything. */
	private float placedY(int screenHeight) {
		float anchor = fy * screenHeight;
		return anchoredBottom() ? anchor - height : anchor;
	}

	/**
	 * Once a frame before it is drawn: an element at the top under the game's status effect icons slides down just
	 * clear of them, and back up when they are gone.
	 */
	public void keepClearOfEffects(int screenWidth, int screenHeight) {
		float drop = 0f;
		if (!anchoredBottom()) {
			float x = x(screenWidth);
			float bottom = EffectIcons.bottom(x, x + width);
			float placed = Math.max(2f, placedY(screenHeight));
			if (bottom > 0f && placed < bottom + 3f) drop = bottom + 3f - placed;
		}
		underEffects.target(drop);
	}

	/** How much of the element shows now: it makes way for the click GUI in the world where that is seen behind it. */
	public float shown(int screenWidth, int screenHeight) {
		boolean covers = WorldGui.aimed() && WorldGui.behind(x(screenWidth), y(screenHeight), width, height);
		return shown.target(covers ? 0f : 1f).get();
	}

	/** Moves the element so its top-left lands at (x, y). */
	public void moveTo(float x, float y, int screenWidth, int screenHeight) {
		float cx = x + width / 2f;
		float cy = y + height / 2f;
		float nfx;
		if (centered()) {
			// Snaps to the middle of the screen, so a nudged element is easy to centre again.
			nfx = Math.abs(cx - screenWidth / 2f) < 4f ? 0.5f : cx / screenWidth;
		} else {
			nfx = cx > screenWidth / 2f ? (x + width) / screenWidth : x / screenWidth;
		}
		float nfy = cy > screenHeight / 2f ? (y + height) / screenHeight : y / screenHeight;
		setPosition(nfx, nfy);
	}

	public void renderAt(DrawContext ctx, float tickDelta, int screenWidth, int screenHeight) {
		render(ctx, tickDelta, x(screenWidth), y(screenHeight));
	}

	/** Draws the element at (x, y) and updates width/height. */
	protected abstract void render(DrawContext ctx, float tickDelta, float x, float y);

	/** A click on the screen while the chat or the HUD editor is open (HUD coordinates); true if the element used it. */
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		return false;
	}

	/** The mouse wheel turned over the screen while the chat is open (HUD coordinates); true if the element used it. */
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		return false;
	}

	/**
	 * True while the element is up over the open chat and takes every click and the wheel there (Window HUD enlarged):
	 * then nothing under it gets them.
	 */
	public boolean modal() {
		return false;
	}

	/**
	 * Draws over the open chat, after it and above everything else (Window HUD enlarged); true if it drew something
	 * there (the HUD's dragging outlines are then left out).
	 */
	public boolean renderOver(DrawContext ctx, int screenWidth, int screenHeight) {
		return false;
	}

	/** Whether there is something to show right now (TargetHud hides without a target). */
	public boolean hasContent() {
		return true;
	}

	/** True while the HUD editor is open: elements then show a preview instead of hiding. */
	protected static boolean editing() {
		return mc.currentScreen instanceof ClickGuiScreen screen && screen.isHudEditor();
	}

	// ------------------------------------------------------------------ shared drawing helpers

	protected static final float RADIUS = 5f;
	private static final int GOOD = 0xFF5BE38A;
	private static final int WARN = 0xFFFFC94D;
	private static final int BAD = 0xFFFF5A5A;

	protected static void panel(DrawContext ctx, float x, float y, float w, float h) {
		BkHud.panel(ctx, x, y, w, h);
	}

	/** A panel in bkclient's design (BkHud.panel); the radius is its own. */
	protected static void panel(DrawContext ctx, float x, float y, float w, float h, float radius) {
		BkHud.panel(ctx, x, y, w, h);
	}

	/** This mod's own earlier panel, with its shadow (the Spotify widgets keep it). */
	protected static void legacyPanel(DrawContext ctx, float x, float y, float w, float h, float radius) {
		Render2D.panelShadow(ctx, x, y + 1f, w, h, radius, 8f, 0x55000000, x, y, w, h);
		Render2D.panel(ctx, x, y, w, h, radius);
	}

	/** A panel with bkclient's plain header: the title at the left, its icon at the right edge. Returns where content starts. */
	protected static float headerPanel(DrawContext ctx, float x, float y, float w, float h, int icon, String title) {
		BkHud.panel(ctx, x, y, w, h);
		BkHud.header(ctx, x, y, w, title, icon, BkHud.white(1f));
		return y + 19f;
	}

	/** Green when t is 0 (good), through yellow, to red at 1: ping, tick rate, durability. */
	protected static int quality(float t) {
		t = Anim.clamp01(t);
		return t < 0.5f ? ColorUtil.lerp(GOOD, WARN, t * 2f) : ColorUtil.lerp(WARN, BAD, t * 2f - 1f);
	}

	/** Draws a 16x16 item icon with its top-left at (x, y), scaled around its centre; it cannot fade, so it goes halfway. */
	protected static void item(DrawContext ctx, ItemStack stack, float x, float y, float scale) {
		if (Render2D.opacity() < 0.5f) return;
		Matrix3x2fStack matrices = ctx.getMatrices();
		matrices.pushMatrix();
		matrices.translate(x + 8f, y + 8f);
		if (scale != 1f) matrices.scale(scale, scale);
		ctx.drawItem(stack, -8, -8);
		matrices.popMatrix();
	}
}
