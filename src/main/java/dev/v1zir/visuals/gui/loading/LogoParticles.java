package dev.v1zir.visuals.gui.loading;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

import java.util.Random;

/**
 * The game's first start: the logo forms out of specks of light. Each speck is one point of the logo, in the logo's
 * own colour there (a little brighter), and comes in from somewhere around the screen on a curve that winds in as it
 * nears, slowing into place; the specks set off one after another, so the logo gathers out of a swirl rather than
 * snapping together. Then the logo itself shows over them, sharp, and they fade into it; a few faint specks stay
 * drifting round it while the game loads. Before the first load there are no fonts or shaders, so a speck is a soft
 * white disc texture drawn in its colour (the Mojang logo's pipeline, as all of the loading screen). Render thread only.
 */
final class LogoParticles {
	/** When the logo is formed and shows sharp over the specks, seconds from the start. */
	static final float FORMED = 1.75f;
	/** When the specks are gone into the logo. */
	static final float DONE = 2.6f;
	/** Seconds over which the specks set off, nearest to the middle of the logo first. */
	private static final float SPREAD = 0.55f;
	private static final int DRIFTERS = 70;

	private final int count;
	// Where in the logo (0..1 of its box), the colour, the size (in the logo's height), when it sets off, how long it
	// flies, where it comes from (in screen sizes from the middle) and how far round it winds.
	private final float[] u;
	private final float[] v;
	private final int[] color;
	private final float[] size;
	private final float[] start;
	private final float[] flight;
	private final float[] fromX;
	private final float[] fromY;
	private final float[] swirl;
	private final float[] phase;
	// The drifting specks round the formed logo.
	private final float[] driftU = new float[DRIFTERS];
	private final float[] driftV = new float[DRIFTERS];
	private final float[] driftSpeed = new float[DRIFTERS];
	private final float[] driftSize = new float[DRIFTERS];
	private final float[] driftPhase = new float[DRIFTERS];

	private LogoParticles(int count) {
		this.count = count;
		u = new float[count];
		v = new float[count];
		color = new int[count];
		size = new float[count];
		start = new float[count];
		flight = new float[count];
		fromX = new float[count];
		fromY = new float[count];
		swirl = new float[count];
		phase = new float[count];
	}

	/**
	 * Specks for the logo image, as many as count, more where the logo is solid; each in the logo's colour there with a
	 * touch of the theme's two colours across the logo (tintA on the left, tintB on the right).
	 */
	static LogoParticles of(NativeImage logo, int count, int tintA, int tintB) {
		Random random = new Random(0x5EEDA11L);
		int w = logo.getWidth();
		int h = logo.getHeight();
		LogoParticles out = new LogoParticles(count);
		int placed = 0;
		int tries = 0;
		while (placed < count && tries < count * 60) {
			tries++;
			int x = random.nextInt(w);
			int y = random.nextInt(h);
			int argb = logo.getColorArgb(x, y);
			int alpha = argb >>> 24;
			if (alpha < 24 || random.nextInt(255) > alpha) continue;
			out.u[placed] = (x + random.nextFloat()) / w;
			out.v[placed] = (y + random.nextFloat()) / h;
			int tint = mix(tintA, tintB, out.u[placed]);
			out.color[placed] = mix(brighter(argb), tint, random.nextFloat() < 0.3f ? 0f : 0.15f + random.nextFloat() * 0.4f);
			placed++;
		}
		for (int i = 0; i < placed; i++) {
			// Small bright specks most of all, some softer, larger ones among them.
			float kind = random.nextFloat();
			out.size[i] = kind < 0.8f ? 0.012f + random.nextFloat() * 0.012f : 0.026f + random.nextFloat() * 0.02f;
			float du = out.u[i] - 0.5f, dv = out.v[i] - 0.5f;
			float fromMiddle = (float) Math.sqrt(du * du + dv * dv) / 0.71f;
			out.start[i] = SPREAD * (0.55f * fromMiddle + 0.45f * random.nextFloat());
			out.flight[i] = 0.95f + random.nextFloat() * 0.35f;
			// From all round the screen: further for the ones that set off later.
			double angle = random.nextDouble() * Math.PI * 2.0;
			float radius = 0.35f + random.nextFloat() * 0.5f;
			out.fromX[i] = (float) Math.cos(angle) * radius;
			out.fromY[i] = (float) Math.sin(angle) * radius * 0.8f;
			out.swirl[i] = 1.1f + random.nextFloat() * 1.3f;
			out.phase[i] = random.nextFloat() * 6.2832f;
		}
		for (int i = 0; i < DRIFTERS; i++) {
			out.driftU[i] = random.nextFloat() * 1.5f - 0.25f;
			out.driftV[i] = random.nextFloat() * 1.7f - 0.35f;
			out.driftSpeed[i] = 0.015f + random.nextFloat() * 0.03f;
			out.driftSize[i] = 0.01f + random.nextFloat() * 0.018f;
			out.driftPhase[i] = random.nextFloat() * 6.2832f;
		}
		return placed == count ? out : out.trimmed(placed);
	}

	private LogoParticles trimmed(int placed) {
		LogoParticles out = new LogoParticles(placed);
		System.arraycopy(u, 0, out.u, 0, placed);
		System.arraycopy(v, 0, out.v, 0, placed);
		System.arraycopy(color, 0, out.color, 0, placed);
		System.arraycopy(size, 0, out.size, 0, placed);
		System.arraycopy(start, 0, out.start, 0, placed);
		System.arraycopy(flight, 0, out.flight, 0, placed);
		System.arraycopy(fromX, 0, out.fromX, 0, placed);
		System.arraycopy(fromY, 0, out.fromY, 0, placed);
		System.arraycopy(swirl, 0, out.swirl, 0, placed);
		System.arraycopy(phase, 0, out.phase, 0, placed);
		System.arraycopy(driftU, 0, out.driftU, 0, DRIFTERS);
		System.arraycopy(driftV, 0, out.driftV, 0, DRIFTERS);
		System.arraycopy(driftSpeed, 0, out.driftSpeed, 0, DRIFTERS);
		System.arraycopy(driftSize, 0, out.driftSize, 0, DRIFTERS);
		System.arraycopy(driftPhase, 0, out.driftPhase, 0, DRIFTERS);
		return out;
	}

	/** The logo's colour made a little lighter, as light catches a speck. */
	private static int brighter(int argb) {
		int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
		r = r + (255 - r) * 2 / 5;
		g = g + (255 - g) * 2 / 5;
		b = b + (255 - b) * 2 / 5;
		return r << 16 | g << 8 | b;
	}

	/**
	 * The specks at time t (seconds from the start) for the logo drawn in the box (x, y, w, h) of a screen sw x sh
	 * pixels. alpha is how much of the screen the loading screen covers.
	 */
	void draw(DrawContext ctx, Identifier dot, int dotSize, float t, float x, float y, float w, float h, int sw, int sh, float alpha) {
		if (alpha <= 0.01f) return;
		float cx = sw / 2f, cy = sh / 2f;
		float screen = Math.max(sw, sh);
		// The specks give way to the sharp logo as it shows.
		float leave = 1f - smooth((t - FORMED) / (DONE - FORMED));
		if (leave > 0.002f) {
			for (int i = 0; i < count; i++) {
				float p = (t - start[i]) / flight[i];
				if (p <= 0f) continue;
				float arrive = p >= 1f ? 1f : p;
				float e = easeInOut(arrive);
				float left = 1f - e;
				// Where it is: on its way from where it came from to its point, winding in as it nears.
				float tx = x + u[i] * w, ty = y + v[i] * h;
				float ox = cx + fromX[i] * screen - tx, oy = cy + fromY[i] * screen - ty;
				float angle = swirl[i] * left * left;
				float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
				float px = tx + (ox * cos - oy * sin) * left;
				float py = ty + (ox * sin + oy * cos) * left;
				// Faint while it is far, full as it lands, a flash of light just as it does, then its own colour.
				float glow = 0.25f + 0.75f * smooth(arrive * 1.4f);
				float flash = arrive >= 1f ? Math.max(0f, 1f - (p - 1f) * 3f) : 0f;
				float twinkle = 0.82f + 0.18f * (float) Math.sin(t * 9f + phase[i]);
				float a = alpha * leave * glow * twinkle;
				float s = size[i] * h * (1f + 0.6f * left + 0.5f * flash);
				speck(ctx, dot, dotSize, px, py, s, mix(color[i], 0xFFFFFF, 0.35f * left + 0.5f * flash), a);
			}
		}
		// A few faint specks drift round the formed logo while the game loads.
		float drift = smooth((t - FORMED + 0.2f) / 1.2f);
		if (drift > 0.002f) {
			for (int i = 0; i < DRIFTERS; i++) {
				float px = x + driftU[i] * w + (float) Math.sin(t * driftSpeed[i] * 6f + driftPhase[i]) * w * 0.04f;
				float py = y + driftV[i] * h - ((t * driftSpeed[i] + driftPhase[i]) % 1.2f) * h * 0.25f;
				float twinkle = 0.5f + 0.5f * (float) Math.sin(t * 2.3f + driftPhase[i] * 3f);
				speck(ctx, dot, dotSize, px, py, driftSize[i] * h, 0xFFFFFF, alpha * drift * twinkle * 0.35f);
			}
		}
	}

	/** One speck: the soft disc, size pixels across, its middle at (x, y). */
	private static void speck(DrawContext ctx, Identifier dot, int dotSize, float x, float y, float size, int rgb, float alpha) {
		if (alpha <= 0.004f || size <= 0.2f) return;
		int a = Math.min(255, Math.round(alpha * 255f));
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(x - size / 2f, y - size / 2f);
		m.scale(size / dotSize, size / dotSize);
		ctx.drawTexture(RenderPipelines.MOJANG_LOGO, dot, 0, 0, 0f, 0f, dotSize, dotSize, dotSize, dotSize, dotSize, dotSize, a << 24 | rgb);
		m.popMatrix();
	}

	private static int mix(int a, int b, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
		int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
		int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
		return r << 16 | g << 8 | bl;
	}

	private static float smooth(float t) {
		t = Math.max(0f, Math.min(1f, t));
		return t * t * (3f - 2f * t);
	}

	/** Slow off, fast in the middle, slowing right into place. */
	private static float easeInOut(float t) {
		return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
	}

	/** A soft white disc of size x size pixels: full in the middle, fading to nothing at the edge. */
	static NativeImage dot(int size) {
		NativeImage out = new NativeImage(NativeImage.Format.RGBA, size, size, false);
		float r = size / 2f;
		for (int py = 0; py < size; py++) {
			for (int px = 0; px < size; px++) {
				float dx = (px + 0.5f - r) / r, dy = (py + 0.5f - r) / r;
				float d = (float) Math.sqrt(dx * dx + dy * dy);
				float core = Math.max(0f, 1f - d);
				float a = core * core * (0.55f + 0.45f * core);
				out.setColorArgb(px, py, Math.round(255f * Math.min(1f, a * 1.25f)) << 24 | 0xFFFFFF);
			}
		}
		return out;
	}
}
