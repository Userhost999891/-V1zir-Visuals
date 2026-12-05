package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.render.ui.Render2D;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

/**
 * The sidebar's tab icons: plain line icons in one colour. The tab just chosen plays a short motion of its own once
 * (the eye blinks, the swords clash, the cloud bobs, the dashboard pulses, the knife swings, the shirt sways, the
 * figure hops, the paw stamps, the smile tilts, the layers spread, the gear turns) and then rests.
 */
final class TabIcons {
	private static final float DEG = (float) (Math.PI / 180.0);
	/** How long the motion of a tab just chosen lasts, seconds. */
	private static final float INTRO = 0.8f;
	private static final Render2D.TextStyle STYLE = new Render2D.TextStyle().weight(Ui.ICON_WEIGHT);

	private TabIcons() {
	}

	/** Draws a tab's icon at (cx, cy) in color: since seconds after it was chosen, or below zero for a tab not chosen. */
	static void draw(DrawContext ctx, Category category, int icon, float cx, float cy, float size, int color, float since) {
		STYLE.color = color;
		if (since < 0f || since >= INTRO) {
			Render2D.icon(ctx, icon, cx, cy, size, STYLE);
			return;
		}
		float t = since;
		// Every tab pops a little as it is chosen.
		float pop = t < 0.4f ? 0.12f * (float) Math.sin(Math.PI * t / 0.4f) : 0f;
		float rot = 0f;
		float sx = 1f;
		float sy = 1f;
		float oy = 0f;
		switch (category) {
			case VISUALS -> sy = 1f - 0.85f * bump(t, 0.15f, 0.22f);
			case COMBAT -> rot = -24f * damped(t, 16f, 5f);
			case SHADERS -> oy = -2f * Math.abs(damped(t, 9f, 4f));
			case HUD -> {
				float s = 0.08f * damped(t, 12f, 5f);
				sx += s;
				sy += s;
			}
			case KNIVES -> rot = -36f * (float) Math.pow(1f - t / INTRO, 2) * (float) Math.cos(t * 7f);
			case COSMETICS -> rot = 12f * damped(t, 11f, 4f);
			case CHARACTERS -> oy = -2.4f * Math.abs((float) Math.sin(t * Math.PI * 2.5f)) * (1f - t / INTRO);
			case PETS -> {
				// A stamp: squashed, then up, then back.
				float squash = bump(t, 0f, 0.18f);
				float stretch = bump(t, 0.18f, 0.35f);
				sx += 0.14f * squash - 0.06f * stretch;
				sy += -0.2f * squash + 0.16f * stretch;
			}
			case EMOTES -> rot = 16f * damped(t, 12f, 4.5f);
			case PACKS -> {
				float s = damped(t, 13f, 5f);
				sy += 0.22f * s;
				sx -= 0.1f * s;
			}
			case SETTINGS -> rot = 90f * (1f - (float) Math.pow(1f - t / INTRO, 3));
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
