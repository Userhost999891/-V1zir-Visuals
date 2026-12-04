package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.render.ui.Render2D;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

/**
 * The sidebar's tab icons coming to life: the tab just chosen pops and plays a little motion of its own (the eye
 * blinks, the swords clash, the cloud bobs, the dashboard pulses, the knife swings, the shirt sways, the figure hops,
 * the paw stamps, the smile tilts, the layers spread, the gear turns), then keeps a quiet motion while it stays chosen;
 * a hovered one grows a little.
 */
final class TabIcons {
	private static final float DEG = (float) (Math.PI / 180.0);
	/** How long the motion of a tab just chosen lasts, seconds. */
	private static final float INTRO = 0.8f;
	private static final Render2D.TextStyle STYLE = new Render2D.TextStyle().weight(Ui.ICON_WEIGHT);

	private TabIcons() {
	}

	/**
	 * Draws a tab's icon at (cx, cy) in color flowing into colorEnd across it: since seconds after it was chosen, or below
	 * zero for a tab not chosen.
	 */
	static void draw(DrawContext ctx, Category category, int icon, float cx, float cy, float size, int color, int colorEnd, float since,
					 float hover) {
		STYLE.color = color;
		STYLE.colorEnd = colorEnd;
		if (since < 0f) {
			if (hover < 0.01f) {
				Render2D.icon(ctx, icon, cx, cy, size, STYLE);
				return;
			}
			transformed(ctx, icon, cx, cy, size, 0f, 1f + 0.1f * hover, 1f + 0.1f * hover, 0f);
			return;
		}
		float t = since;
		boolean intro = t < INTRO;
		// Every tab pops as it is chosen.
		float pop = t < 0.45f ? 0.22f * (float) Math.sin(Math.PI * t / 0.45f) : 0f;
		float rot = 0f;
		float sx = 1f;
		float sy = 1f;
		float oy = 0f;
		// The quiet motion that follows: a loop of a few seconds, with a short accent in it.
		float loop = intro ? 0f : t - INTRO;
		switch (category) {
			case VISUALS -> {
				// A blink, and another every few seconds.
				float b = intro ? bump(t, 0.15f, 0.22f) : bump(loop % 3.6f, 3.2f, 0.2f);
				sy = 1f - 0.85f * b;
			}
			case COMBAT -> rot = intro ? -32f * damped(t, 16f, 5f) : 4f * bump(loop % 4f, 3.5f, 0.4f) * (float) Math.sin(loop * 20f);
			case SHADERS -> oy = intro ? -3f * Math.abs(damped(t, 9f, 4f)) : -0.7f * (float) Math.sin(loop * 2f);
			case HUD -> {
				float s = intro ? 0f : 0.04f * (float) Math.sin(loop * 2.6f);
				sx += s;
				sy += s;
			}
			case KNIVES -> rot = intro ? -55f * (float) Math.pow(1f - t / INTRO, 2) * (float) Math.cos(t * 7f) : -10f * bump(loop % 4.5f, 4f, 0.45f);
			case COSMETICS -> rot = intro ? 15f * damped(t, 11f, 4f) : 3f * (float) Math.sin(loop * 1.6f);
			case CHARACTERS -> oy = intro ? -3.2f * Math.abs((float) Math.sin(t * Math.PI * 2.5f)) * (1f - t / INTRO)
				: -1.6f * bump(loop % 4f, 3.6f, 0.3f);
			case PETS -> {
				if (intro) {
					// A stamp: squashed, then up, then back.
					float squash = bump(t, 0f, 0.18f);
					float stretch = bump(t, 0.18f, 0.35f);
					sx += 0.18f * squash - 0.08f * stretch;
					sy += -0.25f * squash + 0.22f * stretch;
				} else {
					rot = 8f * bump(loop % 3.2f, 2.8f, 0.4f) * (float) Math.sin(loop * 18f);
				}
			}
			case EMOTES -> rot = intro ? 20f * damped(t, 12f, 4.5f) : 5f * (float) Math.sin(loop * 1.9f);
			case PACKS -> {
				if (intro) {
					float s = damped(t, 13f, 5f);
					sy += 0.28f * s;
					sx -= 0.12f * s;
				} else {
					oy = -0.6f * (float) Math.sin(loop * 2.2f);
				}
			}
			case SETTINGS -> rot = intro ? 180f * (1f - (float) Math.pow(1f - t / INTRO, 3)) : 180f + loop * 24f;
		}
		transformed(ctx, icon, cx, cy, size, rot, sx * (1f + pop), sy * (1f + pop), oy);
	}

	private static void transformed(DrawContext ctx, int icon, float cx, float cy, float size, float rot, float sx, float sy, float oy) {
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(cx, cy + oy);
		if (rot != 0f) m.rotate(rot * DEG);
		m.scale(sx, sy);
		m.translate(-cx, -cy);
		Render2D.icon(ctx, icon, cx, cy, size, STYLE);
		m.popMatrix();
	}

	/** A wobble dying away: sine of frequency (radians per second) under an exponential decay. */
	private static float damped(float t, float frequency, float decay) {
		return (float) (Math.exp(-decay * t) * Math.sin(frequency * t));
	}

	/** 0 outside [start, start + length], rising to 1 and back over it. */
	private static float bump(float t, float start, float length) {
		if (t < start || t > start + length) return 0f;
		return (float) Math.sin(Math.PI * (t - start) / length);
	}
}
