package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

/**
 * The sidebar's tab icons, drawn from their pieces (Icons' piece glyphs, on Lucide's 24-unit grid) so that each piece
 * can move on its own. A tab just chosen plays its motion: the eye blinks and looks around, the swords lift and clash,
 * the sun's rays shine out one after another, the dashboard's tiles pop in turn, the sword slashes and glints, the shirt
 * swings on its hanger, the figure jumps and cheers, the paw stamps and its toes pop, the face winks and grins, the top
 * layer lifts off the stack and drops back, the gear turns a third of a turn. A tab the pointer comes over plays a
 * lighter one: a glance, a small clash, a wave of the hand, a twitch of the toes. Every motion starts and ends at the
 * resting icon, so nothing jumps when one begins or is over.
 */
final class TabIcons {
	/** How long a tab's motion lasts, seconds: when the tab is chosen, and when the pointer comes over it. */
	static final float CHOSEN = 1.1f;
	static final float HOVERED = 0.65f;
	private static final float DEG = (float) (Math.PI / 180.0);
	private static final Render2D.TextStyle STYLE = new Render2D.TextStyle().weight(Ui.ICON_WEIGHT);

	// Key frames {time, value, time, value, ...} joined by a smooth curve (see curve); the first and last values are
	// the resting ones. Times are seconds into the motion, distances grid units (the icon is 24 across).
	private static final float[] EYE_BLINK = {0f, 1f, 0.03f, 1f, 0.1f, 0.06f, 0.19f, 1f};
	private static final float[] EYE_GLANCE = {0.22f, 0f, 0.31f, -1.7f, 0.48f, -1.7f, 0.58f, 1.6f, 0.76f, 1.6f, 0.9f, 0f};
	/** Hovered, the eye looks at the pointer (to its right, over the tab's name) and back. */
	private static final float[] EYE_GLANCE_LIGHT = {0f, 0f, 0.09f, 1.5f, 0.32f, 1.5f, 0.44f, 0f};
	/** How far the swords turn up from crossed, degrees: up side by side, then down into each other. */
	private static final float[] SWORDS_LIFT = {0f, 0f, 0.13f, 38f, 0.25f, -9f, 0.36f, 3f, 0.48f, 0f};
	private static final float[] SWORDS_LIFT_LIGHT = {0f, 0f, 0.1f, 14f, 0.2f, -4f, 0.3f, 1.5f, 0.4f, 0f};
	private static final float[] RAY_POP = {0f, 1f, 0.06f, 0.8f, 0.2f, 1.2f, 0.34f, 1f};
	private static final float[] RAY_POP_LIGHT = {0f, 1f, 0.05f, 0.88f, 0.16f, 1.1f, 0.27f, 1f};
	private static final float[] SUN_PULSE = {0f, 1f, 0.1f, 0.9f, 0.28f, 1.07f, 0.44f, 1f};
	private static final float[] CLOUD_DRIFT = {0f, 0f, 0.28f, -1.3f, 0.62f, 0.35f, 0.9f, 0f};
	private static final float[] CLOUD_DRIFT_LIGHT = {0f, 0f, 0.2f, -0.6f, 0.45f, 0f};
	private static final float[] TILE_POP = {0f, 1f, 0.08f, 0.7f, 0.21f, 1.12f, 0.34f, 1f};
	private static final float[] TILE_POP_LIGHT = {0f, 1f, 0.06f, 0.84f, 0.16f, 1.06f, 0.26f, 1f};
	/** The sword's turn about its grip, degrees: back, a slash through, and still. */
	private static final float[] SLASH = {0f, 0f, 0.13f, -30f, 0.27f, 22f, 0.4f, -5f, 0.52f, 0f};
	private static final float[] SLASH_LIGHT = {0f, 0f, 0.1f, -12f, 0.23f, 8f, 0.35f, -2f, 0.46f, 0f};
	private static final float[] PERSON_HOP = {0f, 0f, 0.1f, 0.8f, 0.3f, -3.2f, 0.5f, 0f, 0.58f, 0.45f, 0.7f, 0f};
	private static final float[] PERSON_SQUASH = {0f, 1f, 0.1f, 0.86f, 0.22f, 1.08f, 0.42f, 1f, 0.52f, 0.9f, 0.66f, 1f};
	private static final float[] PERSON_ARMS = {0f, 0f, 0.1f, -10f, 0.3f, 40f, 0.52f, 30f, 0.75f, 0f};
	private static final float[] PERSON_WAVE = {0f, 0f, 0.1f, -40f, 0.19f, -24f, 0.28f, -40f, 0.37f, -24f, 0.5f, 0f};
	private static final float[] PAW_STAMP = {0f, 1f, 0.1f, 1.1f, 0.2f, 0.9f, 0.32f, 1.03f, 0.42f, 1f};
	private static final float[] TOE_POP = {0f, 1f, 0.05f, 0.55f, 0.16f, 1.2f, 0.27f, 1f};
	private static final float[] TOE_SPREAD = {0f, 0f, 0.08f, 0.9f, 0.2f, 0f};
	private static final float[] SMILE_TILT = {0f, 0f, 0.18f, -14f, 0.42f, 8f, 0.6f, -2f, 0.72f, 0f};
	private static final float[] SMILE_TILT_LIGHT = {0f, 0f, 0.15f, -7f, 0.32f, 3f, 0.45f, 0f};
	private static final float[] WINK = {0.1f, 1f, 0.18f, 0.15f, 0.38f, 0.15f, 0.46f, 1f};
	private static final float[] WINK_LIGHT = {0.04f, 1f, 0.1f, 0.15f, 0.24f, 0.15f, 0.3f, 1f};
	private static final float[] GRIN = {0f, 1f, 0.18f, 1.2f, 0.5f, 1.12f, 0.72f, 1f};
	private static final float[] GRIN_LIGHT = {0f, 1f, 0.12f, 1.1f, 0.4f, 1f};
	private static final float[] LAYER_TOP = {0f, 0f, 0.14f, -3.4f, 0.3f, 0.5f, 0.4f, 0f};
	private static final float[] LAYER_MIDDLE = {0f, 0f, 0.12f, -1.2f, 0.3f, 0.45f, 0.42f, 0f};
	private static final float[] LAYER_BOTTOM = {0f, 0f, 0.3f, 0.3f, 0.44f, 0f};
	private static final float[] LAYER_TOP_LIGHT = {0f, 0f, 0.1f, -1.6f, 0.22f, 0.3f, 0.3f, 0f};
	private static final float[] LAYER_MIDDLE_LIGHT = {0f, 0f, 0.1f, -0.7f, 0.24f, 0.15f, 0.32f, 0f};
	private static final float[] HUB_PULSE = {0f, 1f, 0.12f, 0.76f, 0.34f, 1.07f, 0.5f, 1f};

	private static final int[] RAYS = {Icons.CLOUD_SUN_RAY_NW, Icons.CLOUD_SUN_RAY_N, Icons.CLOUD_SUN_RAY_NE, Icons.CLOUD_SUN_RAY_E};
	/** The dashboard's tiles clockwise from the top left, and their middles. */
	private static final int[] TILES = {Icons.DASHBOARD_TOP_LEFT, Icons.DASHBOARD_TOP_RIGHT, Icons.DASHBOARD_BOTTOM_RIGHT,
		Icons.DASHBOARD_BOTTOM_LEFT};
	private static final float[] TILE_X = {6.5f, 17.5f, 17.5f, 6.5f};
	private static final float[] TILE_Y = {7.5f, 5.5f, 16.5f, 18.5f};
	/** The paw's toes from the top, their middles and the way each points out from the pad. */
	private static final int[] TOES = {Icons.PAW_TOE_1, Icons.PAW_TOE_2, Icons.PAW_TOE_3};
	private static final float[] TOE_X = {11f, 18f, 20f};
	private static final float[] TOE_Y = {4f, 8f, 16f};
	private static final float[] TOE_OUT_X = {0.09f, 0.753f, 0.995f};
	private static final float[] TOE_OUT_Y = {-0.995f, -0.659f, 0.1f};

	// The icon being drawn: its middle, size, grid unit and colour.
	private static float ox;
	private static float oy;
	private static float size;
	private static float unit;
	private static int ink;

	private TabIcons() {
	}

	/**
	 * Draws a tab's icon centred at (cx, cy) in color. since is the seconds into its motion (below zero for none), light
	 * whether that is the lighter one of a tab the pointer came over.
	 */
	static void draw(DrawContext ctx, Category category, int icon, float cx, float cy, float size, int color, float since, boolean light) {
		ox = cx;
		oy = cy;
		TabIcons.size = size;
		unit = size / 24f;
		ink = color;
		// Past its end a motion rests: every curve below gives the resting pose for a time below zero.
		float t = since < 0f || since >= (light ? HOVERED : CHOSEN) ? -1f : since;
		switch (category) {
			case VISUALS -> eye(ctx, t, light);
			case COMBAT -> swords(ctx, t, light);
			case SHADERS -> cloudSun(ctx, t, light);
			case HUD -> dashboard(ctx, t, light);
			case KNIVES -> sword(ctx, t, light);
			case COSMETICS -> shirt(ctx, t, light);
			case CHARACTERS -> person(ctx, t, light);
			case PETS -> paw(ctx, t, light);
			case EMOTES -> smile(ctx, t, light);
			case PACKS -> layers(ctx, t, light);
			case SETTINGS -> gear(ctx, t, light);
			default -> {
				STYLE.color = color;
				Render2D.icon(ctx, icon, cx, cy, size, STYLE);
			}
		}
	}

	private static void eye(DrawContext ctx, float t, boolean light) {
		float lid = light ? 1f : curve(EYE_BLINK, t);
		float look = curve(light ? EYE_GLANCE_LIGHT : EYE_GLANCE, t);
		piece(ctx, Icons.EYE_LID, 12f, 12f, 0f, 1f, lid, 0f, 0f, 1f);
		// The pupil closes with the lid, then looks aside.
		piece(ctx, Icons.EYE_PUPIL, 12f, 12f, 0f, 1f, lid, look, 0f, 1f);
	}

	private static void swords(DrawContext ctx, float t, boolean light) {
		float lift = curve(light ? SWORDS_LIFT_LIGHT : SWORDS_LIFT, t);
		// A flash as the blades strike.
		float flash = light ? 0.3f * bump(t, 0.13f, 0.14f) : 0.55f * bump(t, 0.19f, 0.16f);
		if (flash > 0f) ink = ColorUtil.lerp(ink, 0xFFFFFFFF, flash);
		// Each sword turns about its grip: lifted they stand side by side, at rest they cross. Apart, the blade that
		// passes behind the other one shows whole.
		piece(ctx, Icons.SWORDS_LEFT, 18f, 18f, lift, 1f, 1f, 0f, 0f, 1f);
		piece(ctx, Icons.SWORDS_RIGHT, 6f, 18f, -lift, 1f, 1f, 0f, 0f, 1f);
		piece(ctx, Icons.SWORDS_RIGHT_MIDDLE, 6f, 18f, -lift, 1f, 1f, 0f, 0f, smooth(14f, 26f, lift));
	}

	private static void cloudSun(DrawContext ctx, float t, boolean light) {
		float[] pop = light ? RAY_POP_LIGHT : RAY_POP;
		float step = light ? 0.05f : 0.07f;
		// The rays shine out from the sun one after another, round from the left.
		for (int i = 0; i < RAYS.length; i++) {
			float s = curve(pop, t < 0f ? -1f : t - i * step);
			piece(ctx, RAYS[i], 12f, 12f, 0f, s, s, 0f, 0f, 1f);
		}
		float sun = light ? 1f : curve(SUN_PULSE, t);
		piece(ctx, Icons.CLOUD_SUN_SUN, 12f, 12f, 0f, sun, sun, 0f, 0f, 1f);
		piece(ctx, Icons.CLOUD_SUN_CLOUD, 12f, 12f, 0f, 1f, 1f, curve(light ? CLOUD_DRIFT_LIGHT : CLOUD_DRIFT, t), 0f, 1f);
	}

	private static void dashboard(DrawContext ctx, float t, boolean light) {
		float[] pop = light ? TILE_POP_LIGHT : TILE_POP;
		float step = light ? 0.05f : 0.08f;
		for (int i = 0; i < TILES.length; i++) {
			float s = curve(pop, t < 0f ? -1f : t - i * step);
			piece(ctx, TILES[i], TILE_X[i], TILE_Y[i], 0f, s, s, 0f, 0f, 1f);
		}
	}

	private static void sword(DrawContext ctx, float t, boolean light) {
		piece(ctx, Icons.SWORD_WHOLE, 6f, 18f, curve(light ? SLASH_LIGHT : SLASH, t), 1f, 1f, 0f, 0f, 1f);
		// After the slash a glint on the tip, turning as it comes and goes.
		float start = light ? 0.3f : 0.42f;
		float length = light ? 0.32f : 0.5f;
		float glint = bump(t, start, length) * (light ? 0.75f : 1f);
		if (glint < 0.02f) return;
		float gx = ox + (19.6f - 12f) * unit;
		float gy = oy + (4.4f - 12f) * unit;
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(gx, gy);
		m.rotate(90f * (t - start) / length * DEG);
		m.translate(-gx, -gy);
		STYLE.color = ColorUtil.lerp(ink, 0xFFFFFFFF, 0.6f);
		Render2D.icon(ctx, Icons.SPARKLE, gx, gy, size * 0.55f * glint, STYLE);
		m.popMatrix();
	}

	private static void shirt(DrawContext ctx, float t, boolean light) {
		// Hung by its collar, it swings and comes to rest.
		float swing = light ? 8f * damped(t, 11f, 5f) * (1f - smooth(0.42f, HOVERED, t))
			: 15f * damped(t, 9.5f, 3.6f) * (1f - smooth(0.8f, CHOSEN, t));
		piece(ctx, Icons.SHIRT_WHOLE, 12f, 2f, swing, 1f, 1f, 0f, 0f, 1f);
	}

	private static void person(DrawContext ctx, float t, boolean light) {
		if (light) {
			// A wave hello with the arm on the right.
			piece(ctx, Icons.PERSON_HEAD);
			piece(ctx, Icons.PERSON_BODY);
			piece(ctx, Icons.PERSON_LEGS);
			piece(ctx, Icons.PERSON_ARM_LEFT);
			piece(ctx, Icons.PERSON_ARM_RIGHT, 12f, 10f, curve(PERSON_WAVE, t), 1f, 1f, 0f, 0f, 1f);
			return;
		}
		// Crouch, jump with the arms up, land with a little squash.
		float squash = curve(PERSON_SQUASH, t);
		float arms = curve(PERSON_ARMS, t);
		begin(ctx, 12f, 21f, 0f, 2f - squash, squash, 0f, curve(PERSON_HOP, t));
		piece(ctx, Icons.PERSON_HEAD);
		piece(ctx, Icons.PERSON_BODY);
		piece(ctx, Icons.PERSON_LEGS);
		piece(ctx, Icons.PERSON_ARM_LEFT, 12f, 10f, arms, 1f, 1f, 0f, 0f, 1f);
		piece(ctx, Icons.PERSON_ARM_RIGHT, 12f, 10f, -arms, 1f, 1f, 0f, 0f, 1f);
		end(ctx);
	}

	private static void paw(DrawContext ctx, float t, boolean light) {
		if (light) {
			// The toes twitch outwards one after another.
			for (int i = 0; i < TOES.length; i++) {
				float d = curve(TOE_SPREAD, t < 0f ? -1f : t - i * 0.06f);
				piece(ctx, TOES[i], TOE_X[i], TOE_Y[i], 0f, 1f, 1f, d * TOE_OUT_X[i], d * TOE_OUT_Y[i], 1f);
			}
			piece(ctx, Icons.PAW_PAD);
			return;
		}
		// A stamp: the paw comes up and presses down, then the toes pop one after another.
		float press = curve(PAW_STAMP, t);
		begin(ctx, 10f, 15f, 0f, press, press, 0f, 0f);
		for (int i = 0; i < TOES.length; i++) {
			float s = curve(TOE_POP, t < 0f ? -1f : t - 0.2f - i * 0.07f);
			piece(ctx, TOES[i], TOE_X[i], TOE_Y[i], 0f, s, s, 0f, 0f, 1f);
		}
		piece(ctx, Icons.PAW_PAD);
		end(ctx);
	}

	private static void smile(DrawContext ctx, float t, boolean light) {
		float grin = curve(light ? GRIN_LIGHT : GRIN, t);
		begin(ctx, 12f, 12f, curve(light ? SMILE_TILT_LIGHT : SMILE_TILT, t), 1f, 1f, 0f, 0f);
		piece(ctx, Icons.SMILE_FACE);
		// A wink of the eye on the left, and a grin.
		piece(ctx, Icons.SMILE_EYE_LEFT, 9f, 9.5f, 0f, 1f, curve(light ? WINK_LIGHT : WINK, t), 0f, 0f, 1f);
		piece(ctx, Icons.SMILE_EYE_RIGHT);
		piece(ctx, Icons.SMILE_MOUTH, 12f, 16f, 0f, grin, 1f + (grin - 1f) * 0.8f, 0f, 0f, 1f);
		end(ctx);
	}

	private static void layers(DrawContext ctx, float t, boolean light) {
		// The top layer lifts off the stack and drops back on it, the ones below giving a little.
		piece(ctx, Icons.LAYERS_BOTTOM, 12f, 12f, 0f, 1f, 1f, 0f, light ? 0f : curve(LAYER_BOTTOM, t), 1f);
		piece(ctx, Icons.LAYERS_MIDDLE, 12f, 12f, 0f, 1f, 1f, 0f, curve(light ? LAYER_MIDDLE_LIGHT : LAYER_MIDDLE, t), 1f);
		piece(ctx, Icons.LAYERS_TOP, 12f, 12f, 0f, 1f, 1f, 0f, curve(light ? LAYER_TOP_LIGHT : LAYER_TOP, t), 1f);
	}

	private static void gear(DrawContext ctx, float t, boolean light) {
		// The gear has six teeth: a turn of 60 or 120 degrees ends where it began.
		float turn = t < 0f ? 0f : light ? 60f * cubicOut(Math.min(1f, t / 0.5f)) : 120f * backOut(Math.min(1f, t / 0.75f));
		piece(ctx, Icons.SETTINGS_GEAR, 12f, 12f, turn, 1f, 1f, 0f, 0f, 1f);
		float hub = light ? 1f : curve(HUB_PULSE, t);
		piece(ctx, Icons.SETTINGS_HUB, 12f, 12f, 0f, hub, hub, 0f, 0f, 1f);
	}

	private static void piece(DrawContext ctx, int glyph) {
		piece(ctx, glyph, 12f, 12f, 0f, 1f, 1f, 0f, 0f, 1f);
	}

	/**
	 * Draws a piece turned by deg (clockwise) and scaled by (sx, sy) about the grid point (px, py), then moved by
	 * (dx, dy) grid units, at alpha.
	 */
	private static void piece(DrawContext ctx, int glyph, float px, float py, float deg, float sx, float sy, float dx, float dy, float alpha) {
		if (alpha <= 0.004f) return;
		STYLE.color = alpha >= 0.996f ? ink : ColorUtil.fade(ink, alpha);
		if (deg == 0f && sx == 1f && sy == 1f && dx == 0f && dy == 0f) {
			Render2D.iconPiece(ctx, glyph, ox, oy, size, STYLE);
			return;
		}
		begin(ctx, px, py, deg, sx, sy, dx, dy);
		Render2D.iconPiece(ctx, glyph, ox, oy, size, STYLE);
		end(ctx);
	}

	/** Starts drawing turned, scaled and moved as piece(...) does; end(...) puts it back. */
	private static void begin(DrawContext ctx, float px, float py, float deg, float sx, float sy, float dx, float dy) {
		float x = ox + (px - 12f) * unit;
		float y = oy + (py - 12f) * unit;
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(x + dx * unit, y + dy * unit);
		if (deg != 0f) m.rotate(deg * DEG);
		if (sx != 1f || sy != 1f) m.scale(sx, sy);
		m.translate(-x, -y);
	}

	private static void end(DrawContext ctx) {
		ctx.getMatrices().popMatrix();
	}

	/**
	 * The value at time t of the curve through the key frames {t0, v0, t1, v1, ...} (cubic, each key's slope pointing
	 * from the key before it to the one after, flat at both ends); the first value before the first key, the last after.
	 */
	static float curve(float[] k, float t) {
		int n = k.length;
		if (t <= k[0]) return k[1];
		if (t >= k[n - 2]) return k[n - 1];
		int i = 2;
		while (k[i] < t) i += 2;
		float t0 = k[i - 2];
		float v0 = k[i - 1];
		float t1 = k[i];
		float v1 = k[i + 1];
		float m0 = i >= 4 ? (v1 - k[i - 3]) / (t1 - k[i - 4]) : 0f;
		float m1 = i + 2 < n ? (k[i + 3] - v0) / (k[i + 2] - t0) : 0f;
		float h = t1 - t0;
		float s = (t - t0) / h;
		float s2 = s * s;
		float s3 = s2 * s;
		return (2f * s3 - 3f * s2 + 1f) * v0 + (s3 - 2f * s2 + s) * h * m0 + (3f * s2 - 2f * s3) * v1 + (s3 - s2) * h * m1;
	}

	/** 0 outside [start, start + length], rising to 1 and back over it. */
	private static float bump(float t, float start, float length) {
		if (t < start || t > start + length) return 0f;
		return (float) Math.sin(Math.PI * (t - start) / length);
	}

	/** A swing dying away: sine of frequency (radians per second) under an exponential decay; 0 before it starts. */
	private static float damped(float t, float frequency, float decay) {
		if (t < 0f) return 0f;
		return (float) (Math.exp(-decay * t) * Math.sin(frequency * t));
	}

	/** 0 below a, 1 above b, smooth between. */
	private static float smooth(float a, float b, float x) {
		float f = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
		return f * f * (3f - 2f * f);
	}

	private static float cubicOut(float x) {
		float f = 1f - x;
		return 1f - f * f * f;
	}

	/** Eases out a little past the end and back. */
	private static float backOut(float x) {
		float c = 1.70158f;
		float f = x - 1f;
		return 1f + (c + 1f) * f * f * f + c * f * f;
	}
}
