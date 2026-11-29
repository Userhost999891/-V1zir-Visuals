package dev.v1zir.visuals.gui.hud.bk;

import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Tween;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

/**
 * How a bkclient HUD element comes and goes: it grows from half its size while it fades in, overshooting a little,
 * and pulls back before it shrinks away; its width and height follow what it holds with a small overshoot too.
 * <p>
 * Ported from bkclient's HudElement (Copyright (c) 2026 bkclient, used under its licence, see THIRD_PARTY_NOTICES.md):
 * its 300 ms animations, their curves and the scale from half size.
 */
public final class BkMotion {
	private final Tween shown = new Tween(300L, 0f, Tween.SNAPPY);
	private final Tween width = new Tween(300L, 0f, Tween.SIZE);
	private final Tween height = new Tween(300L, 0f, Tween.SIZE);
	private boolean sized;
	private boolean pushed;

	/** Moves towards shown or hidden and returns how far it is shown (0 to about 1.1 while it overshoots). */
	public float update(boolean show) {
		if (show != shown.target() > 0.5f) shown.curve(show ? Tween.SNAPPY : Tween.BACK);
		return shown.update(show);
	}

	public float value() {
		return shown.value();
	}

	/** Whether any of it is still on screen (it keeps drawing while it leaves). */
	public boolean visible() {
		return shown.value() > 0.001f || shown.target() > 0.5f;
	}

	/** The animated size for a size the contents want (the first one is taken as it is). */
	public float width(float target) {
		if (!sized) snap(target, height.target());
		return width.update(target);
	}

	public float height(float target) {
		if (!sized) snap(width.target(), target);
		return height.update(target);
	}

	/** Takes a size at once (an element that appears with new contents). */
	public void snap(float w, float h) {
		width.snap(w);
		height.snap(h);
		sized = true;
	}

	/**
	 * Scales the element about its middle as it comes and goes and fades what it draws (until pop()); extra is a
	 * further scale (the island's). Returns false (and pushes nothing) when nothing of it shows.
	 */
	public boolean push(DrawContext ctx, float x, float y, float w, float h, float extra) {
		float a = Math.max(0f, shown.value());
		if (a <= 0.001f) return false;
		float scale = (0.5f + 0.5f * a) * extra;
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		float cx = x + w / 2f;
		float cy = y + h / 2f;
		m.translate(cx, cy);
		m.scale(scale, scale);
		m.translate(-cx, -cy);
		Render2D.setAlpha(Math.min(1f, a));
		pushed = true;
		return true;
	}

	public void pop(DrawContext ctx) {
		if (!pushed) return;
		pushed = false;
		ctx.getMatrices().popMatrix();
		Render2D.setAlpha(1f);
	}
}
