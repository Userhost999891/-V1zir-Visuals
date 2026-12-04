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
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * One module as a card of the grid: the module's icon on a small tile, its name, a one-line description, a toggle
 * switch and a faint key chip. Toggling takes about 0.2 s on a spring with no overshoot: the knob slides, the track,
 * the icon tile and the card's rim take the accent, the tile gives a little bounce and sends out a ring, and a faint
 * band of light runs across the card from the switch. Hovering brightens the card, lifts it by a pixel and lays a soft
 * glow of the accent under it. A search lights up the matching letters of the name. A star beside the switch (shown on
 * hover, lit in the accent once starred) makes the module a favourite; keyboard focus draws an accent ring.
 */
final class ModuleCard {
	private static final float NAME = 6.8f;
	private static final float PAD = 9f;
	private static final float BAND = 48f;
	/** The icon tile: its size, its inset from the card's left edge and the gap to the name. */
	private static final float TILE = 18f;
	private static final float TILE_INSET = 7f;
	private static final float TILE_GAP = 7f;
	/** The tile's glyph: a little bolder than the window's other icons, in a gradient, casting a soft shadow. */
	private static final Render2D.TextStyle GLYPH = new Render2D.TextStyle().weight(0.065f).shadow();

	final Module module;
	/** Staggered appearance when the grid is shown. */
	final Anim appear = new Anim(0f, 13f);
	private final Anim hover = new Anim(0f, 22f);
	private final Anim press = new Anim(0f, 30f);
	private final Anim enabled;
	private final Anim sweep = new Anim(1f, 11f);
	private final Anim star;
	private final Anim starHover = new Anim(0f, 22f);
	/** Snaps to 1 when the star is toggled and springs back: the star pops. */
	private final Anim starPop = new Anim(0f, 8f);
	private final Anim focus = new Anim(0f, 18f);
	/** Snaps to 1 when the module is toggled and springs back: the icon tile bounces. */
	private final Anim tilePop = new Anim(0f, 9f);
	/** Runs from 0 to 1 when the module turns on: a ring of the accent widens from the tile and fades. */
	private final Anim tileRing = new Anim(1f, 4.5f);
	/** How lit the search match in the name is. */
	private final Anim match = new Anim(0f, 16f);
	/** Keyboard focus, set by the grid before drawing. */
	boolean focused;
	/** The search the grid is showing ("" outside a search), set by the grid before drawing. */
	String highlight = "";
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
	private boolean shownOn;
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
		this.shownOn = module.isEnabled();
		this.enabled = new Anim(shownOn ? 1f : 0f, 17f);
		this.star = new Anim(module.isFavourite() ? 1f : 0f, 16f);
		this.icon = ModuleIcons.of(module);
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
		if (on != shownOn) {
			// Toggled (by a click or a key bind): the icon tile bounces; turning on also runs the light band and the ring.
			shownOn = on;
			if (module.canToggle()) {
				tilePop.snap(1f);
				if (on) {
					sweep.snap(0f);
					tileRing.snap(0f);
				}
			}
		}
		float h = hover.target(hovered ? 1f : 0f).get();
		float p = press.target(pressed && hovered ? 1f : 0f).get();
		float e = enabled.target(on && module.canToggle() ? 1f : 0f).get();
		float s = sweep.target(1f).get();
		int accent = Theme.accent();
		float cy = y - h;
		float ch = Ui.CARD_HEIGHT;
		float r = Ui.CARD_RADIUS;

		boolean scaled = p > 0.002f;
		if (scaled) {
			// Press feedback: the card sinks back a little under the cursor.
			float k = 1f - 0.02f * p;
			ctx.getMatrices().pushMatrix();
			ctx.getMatrices().translate(x + w / 2f, cy + ch / 2f);
			ctx.getMatrices().scale(k, k);
			ctx.getMatrices().translate(-(x + w / 2f), -(cy + ch / 2f));
		}
		float f = focus.target(focused ? 1f : 0f).get();
		if (f > 0.01f) Render2D.shadow(ctx, x, cy, w, ch, r, 7f, ColorUtil.withAlpha(accent, Math.round(70 * f)));
		// Hovered, the card floats on a soft glow of the accent.
		if (h > 0.01f) {
			int halo = ColorUtil.withAlpha(accent, Math.round(34 * h));
			Render2D.glowAround(ctx, x, cy, w, ch, r, 7f, halo, halo);
		}
		int fill = ColorUtil.lerp(ColorUtil.lerp(Theme.raised(), Theme.raisedLit(), 0.6f * h), ColorUtil.brighten(Theme.raisedLit(), 0.03f * h), e);
		Render2D.matte(ctx, x, cy, w, ch, r, fill, Ui.LIT);
		int idleRim = ColorUtil.withAlpha(0xFFFFFF, Math.round(18 + 18 * h));
		int rim = binding ? ColorUtil.withAlpha(accent, 220) : ColorUtil.lerp(idleRim, ColorUtil.withAlpha(accent, Math.round(110 + 40 * h)), e);
		Render2D.rim(ctx, x, cy, w, ch, r, rim, Ui.LIT);
		if (f > 0.01f) Render2D.outline(ctx, x - 1.5f, cy - 1.5f, w + 3f, ch + 3f, r + 1.5f, 1.2f, ColorUtil.withAlpha(accent, Math.round(210 * f)));
		if (e > 0.01f) {
			// An enabled card carries a faint wash of the accent from its edge across half of it.
			Render2D.gradientH(ctx, x, cy, w * 0.55f, ch, r, ColorUtil.withAlpha(accent, Math.round(24 * e)), ColorUtil.withAlpha(accent, 0));
		}
		if (s < 0.999f) {
			// A soft band of light runs from the switch across the card, fading as it goes.
			float bx = x + w - (w + BAND) * s;
			int glow = ColorUtil.withAlpha(ColorUtil.lerp(0xFFFFFF, accent, 0.4f), Math.round(26 * (1f - s)));
			ctx.enableScissor((int) Math.floor(x + 1f), (int) Math.floor(cy + 1f), (int) Math.ceil(x + w - 1f), (int) Math.ceil(cy + ch - 1f));
			Render2D.gradientH(ctx, bx, cy, BAND / 2f, ch, 0f, ColorUtil.withAlpha(glow, 0), glow);
			Render2D.gradientH(ctx, bx + BAND / 2f, cy, BAND / 2f, ch, 0f, glow, ColorUtil.withAlpha(glow, 0));
			ctx.disableScissor();
		}

		renderTile(ctx, x + TILE_INSET, cy + (ch - TILE) / 2f, e, h, accent);
		float left = x + TILE_INSET + TILE + TILE_GAP;
		float right = x + w - PAD;
		float top = cy + ch * 0.36f;
		if (module.canToggle()) Ui.toggle(ctx, right - Ui.SWITCH_W, top - Ui.SWITCH_H / 2f, e, h);
		else Render2D.icon(ctx, Icons.SLIDERS_HORIZONTAL, right - 4f, top, 7f, ColorUtil.lerp(Theme.textDim(), Theme.text(), h));
		renderStar(module.canToggle() ? right - Ui.SWITCH_W - 10f : right - 18f, top, ctx, mx, my, h, accent);

		SdfFont font = Fonts.semibold();
		String label = binding ? "Press a key..." : module.name();
		int nameColor = binding ? ColorUtil.lerp(accent, 0xFFFFFFFF, 0.3f) : ColorUtil.lerp(Theme.text(), 0xFFFFFFFF, Math.max(e, h));
		renderMatch(ctx, font, label, left, top, accent);
		Render2D.textMiddle(ctx, font, label, left, top, NAME, nameColor);
		if (!binding && module.key() != GLFW.GLFW_KEY_UNKNOWN) {
			if (module.key() != shownKey) {
				shownKey = module.key();
				keyName = KeyNames.name(shownKey);
			}
			Ui.keyChip(ctx, keyWidth, keyName, left + nameWidth.width(font, label, NAME) + 6f, top, Theme.textDim());
		}

		float descY = cy + ch * 0.7f;
		float maxDesc = right - left - (hasSettings ? 12f : 0f);
		if (maxDesc != descriptionWidth) {
			descriptionWidth = maxDesc;
			shownDescription = Fonts.regular().trim(module.description(), Ui.TINY, maxDesc);
		}
		Render2D.textMiddle(ctx, Fonts.regular(), shownDescription, left, descY, Ui.TINY, ColorUtil.lerp(Theme.textDim(), Theme.text(), 0.25f * h));
		if (hasSettings) {
			int chevron = drawerOpen ? Theme.text() : ColorUtil.lerp(Theme.textFaint(), Theme.textDim(), h);
			Render2D.icon(ctx, Icons.CHEVRON_RIGHT, right - 3f + h, descY, 6.5f, chevron);
		}
		if (scaled) ctx.getMatrices().popMatrix();
	}

	/**
	 * The module's icon on a tile at (tx, ty): a faint well while the module is off; on, the tile fills with the accents
	 * on a soft glow of them, with a sheen on its top half, and the icon turns white. Toggling bounces the tile; turning
	 * on also sends a ring of the accent out from it.
	 */
	/**
	 * The module's icon on its tile. Off, the tile is a pane of frosted white with a breath of the theme's colours, lit
	 * from the top left, and the glyph a pale tint of them; on, the tile fills with the accents, glossy at the top and
	 * shaded at the foot like a small lens, on a glow of them, and the glyph turns white. The glyph casts a soft shadow
	 * either way, so it sits on the tile instead of being printed on it.
	 */
	private void renderTile(DrawContext ctx, float tx, float ty, float e, float h, int accent) {
		float pop = tilePop.target(0f).get();
		float ring = tileRing.target(1f).get();
		int accent2 = Theme.accent2();
		int mid = ColorUtil.lerp(accent, accent2, 0.5f);
		float r = 5.5f;
		float cx = tx + TILE / 2f;
		float cy = ty + TILE / 2f;
		if (ring < 0.999f) {
			// The ring eases out as it widens, so it leaves quickly and settles softly.
			float grow = 1f - (1f - ring) * (1f - ring);
			float g = 9f * grow;
			Render2D.outline(ctx, tx - g, ty - g, TILE + g * 2f, TILE + g * 2f, r + g, 1.2f,
				ColorUtil.withAlpha(ColorUtil.lerp(accent, accent2, ring), Math.round(170 * (1f - ring))));
		}
		float k = 1f + 0.14f * pop * (1f - pop) * 4f;
		float size = TILE * k;
		float x0 = cx - size / 2f;
		float y0 = cy - size / 2f;
		if (e > 0.01f) {
			Render2D.glow(ctx, x0, y0 + 1.5f, size, size, r, 6f, ColorUtil.withAlpha(accent, Math.round(100 * e)),
				ColorUtil.withAlpha(accent2, Math.round(100 * e)));
		}
		float off = 1f - e;
		if (off > 0.01f) {
			int a = Math.round((15 + 11 * h) * off);
			Render2D.round(ctx, x0, y0, size, size, r,
				ColorUtil.withAlpha(ColorUtil.lerp(0xFFFFFFFF, accent, 0.3f), Math.round(a * 1.6f)),
				ColorUtil.withAlpha(ColorUtil.lerp(0xFFFFFFFF, mid, 0.2f), a),
				ColorUtil.withAlpha(ColorUtil.lerp(0xFFFFFFFF, accent2, 0.3f), Math.round(a * 0.55f)),
				ColorUtil.withAlpha(ColorUtil.lerp(0xFFFFFFFF, mid, 0.2f), a));
		}
		if (e > 0.01f) {
			Render2D.round(ctx, x0, y0, size, size, r, ColorUtil.fade(accent, e), ColorUtil.fade(mid, e), ColorUtil.fade(accent2, e),
				ColorUtil.fade(mid, e));
			// The gloss over its upper part and a shade at its foot: it bulges a little, like a lens.
			Render2D.gradientV(ctx, x0, y0, size, size * 0.6f, r, ColorUtil.withAlpha(0xFFFFFF, Math.round(70 * e)),
				ColorUtil.withAlpha(0xFFFFFF, 0));
			Render2D.gradientV(ctx, x0, y0 + size * 0.45f, size, size * 0.55f, r, 0, ColorUtil.withAlpha(0x000000, Math.round(46 * e)));
		}
		int top = ColorUtil.withAlpha(0xFFFFFF, Math.round(30 + 16 * h + 46 * e));
		int side = ColorUtil.withAlpha(0xFFFFFF, Math.round(16 + 10 * h + 22 * e));
		int bottom = ColorUtil.withAlpha(0xFFFFFF, Math.round(7 + 5 * h + 12 * e));
		Render2D.outline(ctx, x0, y0, size, size, r, 0.8f, top, side, bottom, side);
		int pale = ColorUtil.lerp(Theme.textDim(), Theme.text(), 0.35f + 0.65f * h);
		GLYPH.color = ColorUtil.lerp(ColorUtil.lerp(pale, accent, 0.16f), 0xFFFFFFFF, e);
		GLYPH.colorEnd = ColorUtil.lerp(ColorUtil.lerp(pale, accent2, 0.3f), 0xFFFFFFFF, e);
		GLYPH.shadowColor = ColorUtil.lerp(0x50000000, ColorUtil.withAlpha(ColorUtil.darken(accent, 0.55f), 150), e);
		Render2D.icon(ctx, icon, cx, cy, 8.5f * k * (1f + 0.06f * h), GLYPH);
	}

	/**
	 * Lights up the part of the name a search matched: a soft plate of the accent behind those letters, fading in as the
	 * card shows the search and out when it no longer matches.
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
		Render2D.round(ctx, left + matchX - 1.5f, top - hh / 2f, matchW + 3f, hh, 2.5f, ColorUtil.withAlpha(accent, Math.round(80 * m)));
		Render2D.rect(ctx, left + matchX, top + hh / 2f - 0.6f, matchW * m, 0.8f, ColorUtil.withAlpha(accent, Math.round(230 * m)));
	}

	/** The favourite star at (sx, sy): faint while the card is hovered, lit in the accent with a soft glow once starred. */
	private void renderStar(float sx, float sy, DrawContext ctx, double mx, double my, float hover, int accent) {
		starX = sx;
		starY = sy;
		boolean favourite = module.isFavourite();
		float over = starHover.target(Ui.inside(mx, my, sx - 6f, sy - 6f, 12f, 12f) ? 1f : 0f).get();
		float shown = star.target(favourite ? 1f : 0.55f * hover).get();
		if (shown < 0.01f) return;
		float size = 7f * (1f + 0.45f * starPop.get() + 0.12f * over);
		if (favourite) Render2D.glow(ctx, sx - 4f, sy - 4f, 8f, 8f, 4f, 5f, ColorUtil.withAlpha(accent, Math.round(80 * shown)), ColorUtil.withAlpha(accent, 0));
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
		starPop.target(0f);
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
