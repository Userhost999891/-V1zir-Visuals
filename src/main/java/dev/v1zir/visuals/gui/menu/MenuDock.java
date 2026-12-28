package dev.v1zir.visuals.gui.menu;

import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.gui.clickgui.Label;
import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The home screen's dock: a bar of glass (solid in the dark look) floating at the bottom, with the world or server played
 * last on a wide tile, a tile for each place to go and, past a line, the one that quits. The tiles swell under the
 * pointer and their neighbours with them, up out of the bar, which grows round them; the one under the pointer stays
 * under it. The name of the one pointed at glides along over it.
 * <p>
 * All lengths are for a screen 360 high and grow with it (u).
 */
final class MenuDock {
	private static final float TILE = 34f;
	private static final float GAP = 8f;
	private static final float PAD = 8f;
	private static final float MARGIN = 13f;
	/** A tile's corners, a share of its side; the bar's are round about the same middle. */
	private static final float ROUND = 0.27f;
	/** The space round a line between two tiles, in place of the gap. */
	private static final float APART = 17f;
	/** How much larger the tile under the pointer is, and how many tiles away the swell ends. */
	private static final float SWELL = 0.42f;
	private static final float REACH = 2.6f;

	/** One place to go. */
	static final class Item extends Spot {
		final boolean danger;
		/** The wide one: the world or server played last. */
		final boolean wide;
		/** Past a line from the one before it. */
		boolean apart;
		private final Anim hover = new Anim(0f, 18f);
		private final Anim press = new Anim(0f, 26f);
		/** Where it begins in the bar at rest, and its width there. */
		private float rest;
		private float size;

		Item(int icon, String name, Runnable action, boolean danger, boolean wide) {
			super(icon, name, action);
			this.danger = danger;
			this.wide = wide;
		}
	}

	private final List<Item> items = new ArrayList<>();
	private String caption = "";
	/** How much of the swell there is (0 none, 1 all of it), and what it is about, from the bar's left end at rest. */
	private final Anim swell = new Anim(0f, 11f);
	private final Anim centre = new Anim(0f, 16f);
	private final MenuBubble bubble = new MenuBubble(true);
	/** The caption's and the wide one's name's widths. */
	private final Label captionWidth = new Label();
	private final Label nameWidth = new Label();
	/** The wide one's name as it fits, and for which name and size that was worked out. */
	private String trimmedName = "";
	private String trimmedFrom;
	private float trimmedAt;
	/** How large each item is with the swell (scales). */
	private float[] scale = new float[0];
	private float u = 1f;
	private float width;
	private float barX;
	private float barY;
	private float barW;
	private float barH;
	private int screenW;
	private int screenH;
	/** The pointer's item in the last frame, or null. */
	@Nullable
	private Item over;

	/** Takes the places to go; caption stands over the name on the wide one. */
	void set(List<Item> places, String caption) {
		items.clear();
		items.addAll(places);
		this.caption = caption;
		over = null;
		swell.snap(0f);
		bubble.hide();
	}

	List<Item> items() {
		return items;
	}

	private void layout(int screenW, int screenH, float u) {
		this.u = u;
		this.screenW = screenW;
		this.screenH = screenH;
		float at = 0f;
		for (int i = 0; i < items.size(); i++) {
			Item item = items.get(i);
			if (i > 0) at += (item.apart ? APART : GAP) * u;
			item.rest = at;
			item.size = TILE * u;
			if (item.wide) {
				SdfFont bold = Fonts.semibold();
				float text = Math.max(nameWidth.width(bold, trimmed(item, bold), 7.4f * u), captionWidth.width(Fonts.medium(), caption, 5.7f * u));
				item.size = 32f * u + Math.max(38f * u, text) + 32f * u;
			}
			at += item.size;
		}
		width = at;
		barH = (TILE + 2f * PAD) * u;
		barY = screenH - MARGIN * u - barH;
	}

	/** The wide one's name cut to what it has room for. */
	private String trimmed(Item item, SdfFont font) {
		if (item.name != trimmedFrom || trimmedAt != u) {
			trimmedFrom = item.name;
			trimmedAt = u;
			trimmedName = font.trim(item.name, 7.4f * u, 92f * u);
		}
		return trimmedName;
	}

	/** The item whose place in the bar at rest covers this distance from its left end, half of the gaps beside it too. */
	@Nullable
	private Item find(float at) {
		for (int i = 0; i < items.size(); i++) {
			Item item = items.get(i);
			float before = i == 0 ? PAD * u : (item.apart ? APART : GAP) * u / 2f;
			float after = i == items.size() - 1 ? PAD * u : (items.get(i + 1).apart ? APART : GAP) * u / 2f;
			if (at >= item.rest - before && at < item.rest + item.size + after) return item;
		}
		return null;
	}

	/**
	 * Draws it; the pointer at (mx, my), focus the item the keys are on (null for none), pressed the one held down, in
	 * how far the dock has come in (0 to 1).
	 */
	void render(DrawContext ctx, int screenW, int screenH, float u, float in, int mx, int my, @Nullable Item focus, @Nullable Spot pressed) {
		if (items.isEmpty()) return;
		layout(screenW, screenH, u);
		float left = (screenW - width) / 2f;
		float at = mx - left;
		over = in > 0.6f ? at(mx, my) : null;
		Item lead = over != null ? over : focus;
		boolean swells = lead != null && !lead.wide;
		if (over != null) centre.snap(at);
		else if (focus != null) centre.target(focus.rest + focus.size / 2f);
		float amount = swell.target(swells ? 1f : 0f).get() * SWELL;
		float about = centre.get();

		// The swollen widths, then everything moved so that the point under the pointer stays where it is.
		float[] scale = scales(about, amount);
		float fixed = moved(about, scale);
		float shift = about - fixed;
		float barLeft = left + shift + moved(0f, scale) - PAD * u;
		float barRight = left + shift + moved(width, scale) + PAD * u;
		barX = barLeft;
		barW = barRight - barLeft;

		float slide = (1f - Anim.easeOutCubic(Anim.clamp01(in / 0.75f))) * (barH + MARGIN * u) * 0.55f;
		float y = barY + slide;
		float alpha = Render2D.alpha();
		float shown = Anim.clamp01(in / 0.45f);
		Render2D.setAlpha(alpha * shown);
		float round = (TILE * ROUND + PAD) * u;
		Ui.panelShadow(ctx, barX, y, barW, barH, round);
		Ui.panel(ctx, barX, y, barW, barH, round);

		float x = left + shift;
		float bottom = y + barH - PAD * u;
		for (int i = 0; i < items.size(); i++) {
			Item item = items.get(i);
			if (i > 0) {
				float gap = (item.apart ? APART : GAP) * u;
				if (item.apart) {
					float line = TILE * 0.62f * u;
					Render2D.round(ctx, x + gap / 2f - 0.5f, bottom - (TILE * u + line) / 2f, 1f, line, 0.5f, 0x2EFFFFFF);
				}
				x += gap;
			}
			float w = item.size * scale[i];
			float h = TILE * u * scale[i];
			// They pop up one after another as the bar comes in.
			float come = Anim.clamp01((in - 0.2f - 0.055f * i) / 0.42f);
			float pop = 0.6f + 0.4f * Anim.easeOutBack(come);
			float hover = item.hover.target(item == over || item == focus ? 1f : 0f).get();
			float press = item.press.target(item == pressed && item == over ? 1f : 0f).get();
			float s = pop * (1f - 0.07f * press);
			item.place(x, bottom - h, w, h, h * ROUND);
			if (come > 0f) {
				Render2D.setAlpha(alpha * shown * Math.min(1f, come * 2f));
				float cx = x + w / 2f;
				float cy = bottom - h / 2f;
				float dw = w * s;
				float dh = h * s;
				if (item.wide) wide(ctx, item, cx - dw / 2f, cy - dh / 2f, dw, dh, hover, press);
				else tile(ctx, item, cx - dw / 2f, cy - dh / 2f, dw, hover, press);
				Render2D.setAlpha(alpha * shown);
			}
			Targets.add(item.x, item.y, item.w, item.h);
			x += w;
		}
		bubble.render(ctx, screenW, u, swells && in > 0.9f ? lead : null);
		Render2D.setAlpha(alpha);
	}

	/** How large each item is with the swell about a point of the bar at rest. */
	private float[] scales(float about, float amount) {
		if (scale.length != items.size()) scale = new float[items.size()];
		float reach = REACH * (TILE + GAP) * u;
		for (int i = 0; i < items.size(); i++) {
			Item item = items.get(i);
			float d = Math.abs(item.rest + item.size / 2f - about) / reach;
			scale[i] = item.wide || d >= 1f ? 1f : 1f + amount * (0.5f + 0.5f * (float) Math.cos(Math.PI * d));
		}
		return scale;
	}

	/** Where a point of the bar at rest is once its items have swollen (both from the bar's left end). */
	private float moved(float at, float[] scale) {
		float to = 0f;
		float from = 0f;
		for (int i = 0; i < items.size(); i++) {
			Item item = items.get(i);
			if (at < item.rest) return to + (at - from);
			to += item.rest - from;
			if (at < item.rest + item.size) return to + (at - item.rest) * scale[i];
			to += item.size * scale[i];
			from = item.rest + item.size;
		}
		return to + (at - from);
	}

	/** A place's tile: a drop of glass (a plate a step lighter in the dark look) with its symbol. */
	private void tile(DrawContext ctx, Item item, float x, float y, float s, float hover, float press) {
		plate(ctx, x, y, s, s, s * ROUND, hover, press);
		int ink = item.danger ? ColorUtil.lerp(0xF2FFFFFF, 0xFFFF6B75, hover) : ColorUtil.lerp(0xF2FFFFFF, 0xFFFFFFFF, hover);
		Render2D.icon(ctx, item.icon, x + s / 2f, y + s / 2f, s * 0.5f, ink);
	}

	/** The tiles' plate. */
	private static void plate(DrawContext ctx, float x, float y, float w, float h, float radius, float hover, float press) {
		if (Ui.glass()) {
			int tint = ColorUtil.withAlpha(0xFFFFFF, Math.round(30 + 26 * hover - 18 * press));
			if (Render2D.reglass(ctx, x, y, w, h, radius, 0, tint, 0.10f + 0.10f * hover, 0f, 0.72f)) return;
		}
		int top = ColorUtil.lerp(0xFF2C2C31, 0xFF3D3D44, hover);
		int bottom = ColorUtil.lerp(0xFF212125, 0xFF2E2E34, hover);
		if (press > 0f) {
			top = ColorUtil.lerp(top, 0xFF1A1A1D, 0.6f * press);
			bottom = ColorUtil.lerp(bottom, 0xFF151517, 0.6f * press);
		}
		Render2D.gradientV(ctx, x, y, w, h, radius, top, bottom);
		Render2D.outline(ctx, x, y, w, h, radius, 1f, 0x30FFFFFF, 0x30FFFFFF, 0x10FFFFFF, 0x10FFFFFF);
	}

	/** The world or server played last: its picture, "Continue" over its name and a play button that fills as it is hovered. */
	private void wide(DrawContext ctx, Item item, float x, float y, float w, float h, float hover, float press) {
		plate(ctx, x, y, w, h, h * ROUND, 0.7f * hover, press);
		content(ctx, item.icon, caption, trimmedName, x, y, w, h, h / TILE, 1f, hover);
	}

	/**
	 * What is on a wide tile: the picture of the world or server (its symbol where there is none), the caption over the
	 * name and a play button. k is the size of a pixel of it, text how much larger the words are than on the dock.
	 */
	static void content(DrawContext ctx, int icon, String caption, String name, float x, float y, float w, float h, float k, float text, float hover) {
		float inset = 4f * k;
		float side = h - 2f * inset;
		float round = h * ROUND - inset * 0.7f;
		TextureSetup picture = LastPlayedIcon.get();
		if (picture != null) {
			Render2D.image(ctx, picture, x + inset, y + inset, side, side, round, 0xFFFFFFFF);
		} else {
			Render2D.gradientV(ctx, x + inset, y + inset, side, side, round, ColorUtil.brighten(Theme.accent(), 0.12f), ColorUtil.darken(Theme.accent(), 0.12f));
			Render2D.icon(ctx, icon, x + inset + side / 2f, y + inset + side / 2f, side * 0.5f, Theme.onAccent());
		}
		float tx = x + inset + side + 7f * k;
		float cy = y + h / 2f;
		Render2D.textMiddle(ctx, Fonts.medium(), caption, tx, cy - 5.2f * k * text, 5.7f * k * text, 0xB0FFFFFF);
		Render2D.textMiddle(ctx, Fonts.semibold(), name, tx, cy + 4.6f * k * text, 7.4f * k * text, 0xFFFFFFFF);
		float r = 8.6f * k;
		float px = x + w - 8f * k - r;
		Render2D.circle(ctx, px, cy, r, ColorUtil.withAlpha(0xFFFFFF, Math.round(36 + 219 * hover)));
		Render2D.icon(ctx, Icons.PLAY, px + r * 0.08f, cy, r * 0.95f, ColorUtil.lerp(0xFFFFFFFF, 0xFF17171B, hover));
	}

	/**
	 * The item at a point, null for none. It reaches down to the screen's edge, so that a pointer thrown to the bottom
	 * still points at a tile, and up over the bar as far as a swollen tile stands out of it.
	 */
	@Nullable
	Item at(double mx, double my) {
		if (items.isEmpty() || my > screenH) return null;
		float at = (float) mx - (screenW - width) / 2f;
		if (at < -PAD * u || at >= width + PAD * u) return null;
		Item item = find(at);
		if (item == null) return null;
		return my >= (item == over && !item.wide ? Math.min(item.y, barY) : barY) ? item : null;
	}

	/** Whether the point is on the dock (between its tiles too). */
	boolean covers(double mx, double my) {
		return mx >= barX && mx <= barX + barW && my >= barY;
	}
}
