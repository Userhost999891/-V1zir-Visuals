package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.KeyNames;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * One module as a card of the grid, flat and quiet: the module's icon, its name, a one-line description, a switch and
 * a key chip when it has a key. The switch and the icon take the accent while the module is on; hovering only lightens
 * the card. A search marks the matching letters of the name. A star beside the switch (shown on hover, in the accent
 * once starred) makes the module a favourite; keyboard focus draws a thin accent ring. The icon comes alive a little:
 * it lifts and wiggles as the pointer comes over the card, pops with a ring spreading from it when the module is
 * switched on, and gives a small shrug when it is switched off.
 */
final class ModuleCard {
	private static final float NAME = 6.8f;
	private static final float DESCRIPTION = 5.8f;
	private static final float PAD = 9f;
	/** Centre of the icon from the card's left edge, and where the name starts. */
	private static final float ICON_X = 13f;
	private static final float TEXT_X = 25f;
	private static final float DEG = (float) (Math.PI / 180.0);
	// The icon's motions as key frames (TabIcons.curve): its turn, degrees, as the pointer comes over the card, and
	// its size when the module is switched on and off.
	private static final float[] HOVER_TURN = {0f, 0f, 0.08f, -12f, 0.2f, 7f, 0.32f, -3f, 0.44f, 0f};
	private static final float[] ON_POP = {0f, 1f, 0.07f, 0.78f, 0.2f, 1.25f, 0.34f, 0.96f, 0.46f, 1f};
	private static final float[] OFF_POP = {0f, 1f, 0.08f, 0.8f, 0.22f, 1.05f, 0.34f, 1f};
	/** Seconds the longest motion lasts, and the ring spreading from the icon when the module is switched on. */
	private static final float MOTION = 0.5f;
	private static final float RIPPLE = 0.45f;
	private static final int HOVER = 0;
	private static final int ON = 1;
	private static final int OFF = 2;

	final Module module;
	/** Staggered appearance when the grid is shown. */
	final Anim appear = new Anim(0f, 13f);
	private final Anim hover = new Anim(0f, 22f);
	private final Anim press = new Anim(0f, 30f);
	private final Anim enabled;
	private final Anim star;
	private final Anim starHover = new Anim(0f, 22f);
	/** Snaps to 1 when the star is toggled and springs back: the star pops a little. */
	private final Anim starPop = new Anim(0f, 9f);
	private final Anim focus = new Anim(0f, 18f);
	/** How lit the search match in the name is. */
	private final Anim match = new Anim(0f, 16f);
	/** Keyboard focus, set by the grid before drawing. */
	boolean focused;
	/** The search the grid is showing ("" outside a search), set by the grid before drawing. */
	String highlight = "";
	/** Whether the GUI's animations are on, set by the grid before drawing. */
	boolean lively = true;
	/** The icon's motion playing (HOVER, ON or OFF) and since when (System.nanoTime, 0 for none). */
	private int motion;
	private long motionSince;
	/** How far the icon is lifted towards the pointer while the card is hovered. */
	private final Anim iconLift = new Anim(0f, 20f);
	/** Whether the module was on and the card hovered last frame, so that a change starts a motion. */
	private boolean wasOn;
	private boolean wasHovered;
	private final int icon;
	/** Where the search match sits in the name, measured again only when the search or the name changes. */
	private String matchFor = "";
	private String matchLabel = "";
	private float matchX;
	private float matchW;
	private boolean matched;
	private final Label nameWidth = new Label();
	private final Label keyWidth = new Label();
	private final boolean hasSettings;
	private boolean binding;
	private boolean pressed;
	private boolean hovered;
	// Layout of the last frame, for hit testing.
	private float x;
	private float y;
	private float w;
	private float starX;
	private float starY;
	/** Description cut to the card width, rebuilt only when the width changes. */
	private String shownDescription = "";
	private float descriptionWidth = -1f;
	private int shownKey = GLFW.GLFW_KEY_UNKNOWN;
	private String keyName = "";

	ModuleCard(Module module) {
		this.module = module;
		this.hasSettings = !module.settings().isEmpty();
		this.enabled = new Anim(module.isEnabled() ? 1f : 0f, 17f);
		this.star = new Anim(module.isFavourite() ? 1f : 0f, 16f);
		this.icon = ModuleIcons.of(module);
		this.wasOn = module.isEnabled() && module.canToggle();
	}

	boolean isBinding() {
		return binding;
	}

	boolean isHovered() {
		return hovered;
	}

	/** Draws the card at (x, y); mouse coordinates outside the scroll viewport arrive as -1000. */
	void render(DrawContext ctx, float x, float y, float w, double mx, double my, boolean drawerOpen) {
		this.x = x;
		this.y = y;
		this.w = w;
		hovered = Ui.inside(mx, my, x, y, w, Ui.CARD_HEIGHT);
		boolean on = module.isEnabled();
		float h = hover.target(hovered ? 1f : 0f).get();
		float p = press.target(pressed && hovered ? 1f : 0f).get();
		float e = enabled.target(on && module.canToggle() ? 1f : 0f).get();
		int accent = Theme.accent();
		float ch = Ui.CARD_HEIGHT;
		float r = Ui.CARD_RADIUS;

		boolean scaled = p > 0.002f;
		if (scaled) {
			// Press feedback: the card sinks back a little under the cursor.
			float k = 1f - 0.015f * p;
			ctx.getMatrices().pushMatrix();
			ctx.getMatrices().translate(x + w / 2f, y + ch / 2f);
			ctx.getMatrices().scale(k, k);
			ctx.getMatrices().translate(-(x + w / 2f), -(y + ch / 2f));
		}
		Render2D.matte(ctx, x, y, w, ch, r, ColorUtil.lerp(Theme.raised(), Theme.raisedLit(), h), 0);
		float f = focus.target(focused ? 1f : 0f).get();
		if (binding) Render2D.rim(ctx, x, y, w, ch, r, ColorUtil.withAlpha(accent, 200), 0);
		else if (f > 0.01f) Render2D.rim(ctx, x, y, w, ch, r, ColorUtil.withAlpha(accent, Math.round(180 * f)), 0);
		else Render2D.rim(ctx, x, y, w, ch, r, Theme.outline(), 0);

		float top = y + ch * 0.36f;
		int iconColor = ColorUtil.lerp(ColorUtil.lerp(Theme.textDim(), Theme.text(), h), accent, e);
		renderIcon(ctx, x + ICON_X, y + ch / 2f, on && module.canToggle(), iconColor, accent);
		float left = x + TEXT_X;
		float right = x + w - PAD;
		if (module.canToggle()) Ui.toggle(ctx, right - Ui.SWITCH_W, top - Ui.SWITCH_H / 2f, e, h);
		else Render2D.icon(ctx, Icons.SLIDERS_HORIZONTAL, right - 4f, top, 7f, ColorUtil.lerp(Theme.textDim(), Theme.text(), h));
		renderStar(module.canToggle() ? right - Ui.SWITCH_W - 10f : right - 18f, top, ctx, mx, my, h, accent);

		SdfFont font = Fonts.semibold();
		String label = binding ? "Press a key..." : module.name();
		int nameColor = binding ? accent : Theme.text();
		renderMatch(ctx, font, label, left, top, accent);
		Render2D.textMiddle(ctx, font, label, left, top, NAME, nameColor);
		if (!binding && module.key() != GLFW.GLFW_KEY_UNKNOWN) {
			if (module.key() != shownKey) {
				shownKey = module.key();
				keyName = KeyNames.name(shownKey);
			}
			Ui.keyChip(ctx, keyWidth, keyName, left + nameWidth.width(font, label, NAME) + 6f, top, Theme.textDim());
		}

		float descY = y + ch * 0.7f;
		float maxDesc = right - left - (hasSettings ? 12f : 0f);
		if (maxDesc != descriptionWidth) {
			descriptionWidth = maxDesc;
			shownDescription = Fonts.regular().trim(module.description(), DESCRIPTION, maxDesc);
		}
		Render2D.textMiddle(ctx, Fonts.regular(), shownDescription, left, descY, DESCRIPTION, Theme.textDim());
		if (hasSettings) {
			int chevron = drawerOpen ? Theme.text() : ColorUtil.lerp(Theme.textFaint(), Theme.textDim(), h);
			Render2D.icon(ctx, Icons.CHEVRON_RIGHT, right - 3f, descY, 6.5f, chevron);
		}
		if (scaled) ctx.getMatrices().popMatrix();
	}

	/**
	 * The module's icon at (cx, cy): lifted a little while the card is hovered, and playing its motion when the pointer
	 * comes over the card or the module is switched (by a click, its key or anything else).
	 */
	private void renderIcon(DrawContext ctx, float cx, float cy, boolean switchedOn, int color, int accent) {
		long now = System.nanoTime();
		if (switchedOn != wasOn) {
			wasOn = switchedOn;
			if (lively) startMotion(switchedOn ? ON : OFF, now);
		}
		if (hovered && !wasHovered && lively && motionTime(now) < 0f) startMotion(HOVER, now);
		wasHovered = hovered;
		float t = motionTime(now);
		if (motion == ON && t >= 0f && t < RIPPLE) {
			// A ring spreads from the icon and fades.
			float p = t / RIPPLE;
			float ease = 1f - (1f - p) * (1f - p);
			Render2D.ring(ctx, cx, cy, 5f + 7.5f * ease, 1.6f - 1.1f * p, ColorUtil.withAlpha(accent, Math.round(150 * (1f - p) * (1f - p))));
		}
		float turn = motion == HOVER ? TabIcons.curve(HOVER_TURN, t) : 0f;
		float pop = motion == ON ? TabIcons.curve(ON_POP, t) : motion == OFF ? TabIcons.curve(OFF_POP, t) : 1f;
		float scale = pop * (1f + 0.08f * iconLift.target(hovered && lively ? 1f : 0f).get());
		if (turn == 0f && scale == 1f) {
			Render2D.icon(ctx, icon, cx, cy, 8.5f, color);
			return;
		}
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(cx, cy);
		if (turn != 0f) m.rotate(turn * DEG);
		m.scale(scale, scale);
		m.translate(-cx, -cy);
		Render2D.icon(ctx, icon, cx, cy, 8.5f, color);
		m.popMatrix();
	}

	private void startMotion(int kind, long now) {
		motion = kind;
		motionSince = now;
	}

	/** Seconds into the icon's motion, or -1 when none plays. */
	private float motionTime(long now) {
		if (motionSince == 0L) return -1f;
		float t = (now - motionSince) / 1.0e9f;
		if (t < MOTION) return t;
		motionSince = 0L;
		return -1f;
	}

	/**
	 * Marks the part of the name a search matched with a faint plate of the accent behind those letters, fading in as
	 * the card shows the search and out when it no longer matches.
	 */
	private void renderMatch(DrawContext ctx, SdfFont font, String label, float left, float top, int accent) {
		if (!highlight.equals(matchFor) || !label.equals(matchLabel)) {
			matchFor = highlight;
			matchLabel = label;
			int at = highlight.isEmpty() ? -1 : label.toLowerCase(Locale.ROOT).indexOf(highlight.toLowerCase(Locale.ROOT));
			matched = at >= 0;
			if (matched) {
				int end = Math.min(label.length(), at + highlight.length());
				matchX = font.width(label.substring(0, at), NAME);
				matchW = font.width(label.substring(at, end), NAME);
			}
		}
		float m = match.target(matched && !binding ? 1f : 0f).get();
		if (m < 0.01f) return;
		float hh = NAME + 2.5f;
		Render2D.round(ctx, left + matchX - 1.5f, top - hh / 2f, matchW + 3f, hh, 2f, ColorUtil.withAlpha(accent, Math.round(64 * m)));
	}

	/** The favourite star at (sx, sy): faint while the card is hovered, in the accent once starred. */
	private void renderStar(float sx, float sy, DrawContext ctx, double mx, double my, float hover, int accent) {
		starX = sx;
		starY = sy;
		boolean favourite = module.isFavourite();
		float over = starHover.target(Ui.inside(mx, my, sx - 6f, sy - 6f, 12f, 12f) ? 1f : 0f).get();
		float shown = star.target(favourite ? 1f : 0.55f * hover).get();
		if (shown < 0.01f) return;
		float size = 7f * (1f + 0.25f * starPop.target(0f).get() + 0.1f * over);
		int color = favourite ? accent : ColorUtil.lerp(Theme.textFaint(), Theme.text(), over);
		Render2D.icon(ctx, Icons.STAR, sx, sy, size, ColorUtil.fade(color, Math.min(1f, shown + 0.4f * over)));
	}

	/** Over the favourite star (it shows while the card is hovered). */
	boolean overStar(double mx, double my) {
		return Ui.inside(mx, my, starX - 6f, starY - 6f, 12f, 12f);
	}

	void toggleFavourite() {
		module.setFavourite(!module.isFavourite());
		starPop.snap(1f);
	}

	/** Not drawn this frame (scrolled away): no hit area, no hover. */
	void hide() {
		y = -10000f;
		starY = -10000f;
		hovered = false;
	}

	/** Hit test against the last frame's layout. */
	boolean over(double mx, double my) {
		return Ui.inside(mx, my, x, y - 1f, w, Ui.CARD_HEIGHT + 1f);
	}

	/** The settings chevron at the end of the description line (a left click there opens the settings). */
	boolean overChevron(double mx, double my) {
		return hasSettings && Ui.inside(mx, my, x + w - 22f, y + Ui.CARD_HEIGHT * 0.5f, 22f, Ui.CARD_HEIGHT * 0.5f);
	}

	void press() {
		pressed = true;
	}

	/** Mouse released anywhere; returns whether it ended a press on this card (a click). */
	boolean release(double mx, double my) {
		boolean click = pressed && over(mx, my);
		pressed = false;
		return click;
	}

	boolean hasSettings() {
		return hasSettings;
	}

	void toggleBinding() {
		binding = !binding;
	}

	/** Returns true when the key was consumed by bind mode. */
	boolean keyPressed(int key) {
		if (!binding) return false;
		if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) module.setKey(GLFW.GLFW_KEY_UNKNOWN);
		else module.setKey(key);
		binding = false;
		return true;
	}
}
