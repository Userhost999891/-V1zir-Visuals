package dev.v1zir.visuals.gui.menu;

import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

/**
 * The name of what is pointed at, in a pill of glass over it (or under it, for the bar at the top): it glides along from
 * one to the next while one name melts into the other.
 */
final class MenuBubble {
	private static final float SIZE = 6.8f;
	private static final float HEIGHT = 16f;
	private static final float AWAY = 6f;
	private static final long CHANGE = 160_000_000L;

	private final boolean above;
	private final Anim x = new Anim(0f, 20f);
	private final Anim y = new Anim(0f, 20f);
	private final Anim w = new Anim(0f, 20f);
	private final Anim shown = new Anim(0f, 15f);
	private String name = "";
	private String before = "";
	private long changed;

	MenuBubble(boolean above) {
		this.above = above;
	}

	void hide() {
		shown.snap(0f);
		name = "";
		before = "";
	}

	/** Draws it for the spot (null: it fades out where it was), inside the screen's width. */
	void render(DrawContext ctx, int screenW, float u, @Nullable Spot spot) {
		SdfFont font = Fonts.semibold();
		float size = SIZE * u;
		float h = HEIGHT * u;
		if (spot != null) {
			float width = font.width(spot.name, size) + 16f * u;
			float half = width / 2f + 5f * u;
			float cx = Math.max(half, Math.min(screenW - half, spot.x + spot.w / 2f));
			float cy = above ? spot.y - AWAY * u - h / 2f : spot.y + spot.h + AWAY * u + h / 2f;
			if (name.isEmpty() || shown.value() < 0.02f) {
				x.snap(cx);
				y.snap(cy);
				w.snap(width);
				name = spot.name;
				before = "";
			} else {
				if (!name.equals(spot.name)) {
					before = name;
					name = spot.name;
					changed = System.nanoTime();
				}
				x.target(cx);
				y.target(cy);
				w.target(width);
			}
		}
		float show = shown.target(spot != null ? 1f : 0f).get();
		if (show <= 0.01f || name.isEmpty()) return;
		float alpha = Render2D.alpha();
		float s = 0.86f + 0.14f * show;
		float bw = w.get() * s;
		float bh = h * s;
		float cx = x.get();
		float cy = y.get() + (1f - show) * (above ? 5f : -5f) * u;
		Render2D.setAlpha(alpha * show);
		Ui.panelShadow(ctx, cx - bw / 2f, cy - bh / 2f, bw, bh, bh / 2f);
		Ui.panel(ctx, cx - bw / 2f, cy - bh / 2f, bw, bh, bh / 2f);
		float to = before.isEmpty() ? 1f : Anim.clamp01((System.nanoTime() - changed) / (float) CHANGE);
		float ty = Render2D.middle(font, cy, size * s);
		if (to < 1f) {
			Render2D.setAlpha(alpha * show * (1f - to));
			Render2D.textCentered(ctx, font, before, cx, ty, size * s, 0xFFFFFFFF);
		}
		Render2D.setAlpha(alpha * show * to);
		Render2D.textCentered(ctx, font, name, cx, ty, size * s, 0xFFFFFFFF);
		Render2D.setAlpha(alpha);
	}
}
