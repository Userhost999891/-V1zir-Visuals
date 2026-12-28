package dev.v1zir.visuals.render.winter;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.visuals.WinterModule;
import dev.v1zir.visuals.optimize.Optimizations;
import dev.v1zir.visuals.optimize.ScreenRate;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.ui.ShapeBlock;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * The Winter module's touches on screen: snow falling in the menus, snow lying on the top of panels, a string of
 * Christmas lights along the top of the screen, frost creeping in from its edges and a cold cast over the world.
 * Each draws only while the module (and its setting) is on. Render thread only.
 */
public final class WinterGui {
	private static final int[] BULBS = {0xFFFF3B3B, 0xFF2EE66B, 0xFFFFC23D, 0xFF3D8BFF, 0xFFFF6BD5};
	@Nullable
	private static TextureSetup frost;
	@Nullable
	private static CompletableFuture<NativeImage> frostJob;
	private static boolean frostBroken;
	/** How far the frost has thawed (0 to 1), following the warmth round the player. */
	private static float thaw;
	private static long thawAt;

	private WinterGui() {
	}

	@Nullable
	private static WinterModule module() {
		WinterModule m = ModuleManager.get(WinterModule.class);
		return m != null && m.isEnabled() ? m : null;
	}

	/** Whether menus get their snow (falling, and lying on panels). */
	public static boolean menus() {
		WinterModule m = module();
		return m != null && m.menuSnow.on();
	}

	// ------------------------------------------------------------------ menus

	/**
	 * Snow falling over a menu's background, in three layers: far flakes small, slow and faint, near ones larger,
	 * faster and soft, so it has depth. w and h are the screen's size; alpha fades it with the screen (on top of
	 * Render2D's own fade).
	 */
	public static void snow(DrawContext ctx, float w, float h, float alpha) {
		if (!menus() || alpha <= 0.01f) return;
		float t = V1zir.time();
		float wind = (float) Math.sin(t * 0.13f) * 6f + 4f;
		int[] counts = {80, 50, 22};
		float[] sizes = {0.55f, 0.95f, 1.6f};
		float[] speeds = {9f, 17f, 30f};
		float[] opacity = {0.35f, 0.6f, 0.82f};
		for (int layer = 0; layer < 3; layer++) {
			for (int i = 0; i < counts[layer]; i++) {
				float h1 = hash(i * 1.37f + layer * 31.1f), h2 = hash(i * 7.13f + layer * 13.7f), h3 = hash(i * 3.71f + layer * 5.3f);
				float span = h + 24f;
				float y = (h2 * span + t * speeds[layer] * (0.8f + 0.4f * h3)) % span - 12f;
				float x = (h1 * (w + 40f) + t * wind * (0.5f + layer * 0.35f) + (float) Math.sin(t * (0.6f + h3) + h1 * 40f) * (4f + layer * 3f))
					% (w + 40f);
				if (x < 0f) x += w + 40f;
				x -= 20f;
				float r = sizes[layer] * (0.7f + 0.6f * h3);
				int color = ColorUtil.fade(0xFFF4F8FF, opacity[layer] * alpha * (0.7f + 0.3f * h1));
				if (layer == 2) Render2D.shadow(ctx, x - r, y - r, r * 2f, r * 2f, r, r * 1.6f, ColorUtil.fade(0xFFF4F8FF, 0.3f * alpha));
				Render2D.circle(ctx, x, y, r, color);
			}
		}
	}

	/**
	 * Snow lying along the top edge of a panel (x, y, w; corner radius r), as a picture made for the panel's width
	 * (capTexture): an uneven layer of snow, thicker in drifts and thinning out at the ends, its front hanging a little
	 * over the edge, white on top and cool blue-grey in its shade, with a few glints, a soft shadow on the panel under
	 * it and here and there a thin icicle. Until the picture is made (a moment, off the render thread) none is drawn.
	 */
	public static void cap(DrawContext ctx, float x, float y, float w, float r) {
		if (!menus() || w < 30f) return;
		float left = x + r * 0.35f;
		float width = w - r * 0.7f;
		TextureSetup texture = capTexture(Math.round(width));
		if (texture == null) return;
		Render2D.image(ctx, texture, left, y - CAP_ABOVE, width, CAP_ABOVE + CAP_BELOW, 0f, 0xFFFFFFFF);
	}

	/** How far the snow's picture reaches above the panel's edge, and below it (its lip, shadow and icicles), GUI px. */
	private static final float CAP_ABOVE = 7f;
	private static final float CAP_BELOW = 9f;
	/** Pixels of the picture per GUI pixel. */
	private static final int CAP_DENSITY = 3;
	private static final Map<Integer, TextureSetup> CAPS = new HashMap<>();
	private static final Map<Integer, NativeImageBackedTexture> CAP_TEXTURES = new HashMap<>();
	private static final Map<Integer, CompletableFuture<NativeImage>> CAP_JOBS = new HashMap<>();

	@Nullable
	private static TextureSetup capTexture(int width) {
		TextureSetup made = CAPS.get(width);
		if (made != null) return made;
		CompletableFuture<NativeImage> job = CAP_JOBS.computeIfAbsent(width, w -> CompletableFuture.supplyAsync(() -> makeCap(w)));
		if (!job.isDone()) return null;
		CAP_JOBS.remove(width);
		try {
			// Keep the few widths in use (the window resized now and then); let older ones go.
			if (CAPS.size() >= 4) {
				for (NativeImageBackedTexture old : CAP_TEXTURES.values()) old.close();
				CAP_TEXTURES.clear();
				CAPS.clear();
			}
			NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "V1zir snow on a panel", job.join());
			CAP_TEXTURES.put(width, texture);
			made = TextureSetup.of(texture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
			CAPS.put(width, made);
		} catch (RuntimeException e) {
			V1zir.LOGGER.warn("Could not make the snow on the panel", e);
		}
		return made;
	}

	/** The snow on a panel width GUI pixels wide (its picture, CAP_DENSITY pixels a GUI pixel). */
	private static NativeImage makeCap(int width) {
		int d = CAP_DENSITY;
		int w = Math.max(8, width * d);
		int h = Math.round((CAP_ABOVE + CAP_BELOW) * d);
		float edge = CAP_ABOVE;
		Random random = new Random(width * 7919L + 17L);
		int seed = random.nextInt(1 << 16);
		// The layer's top and the lip's bottom along the panel, GUI px from the picture's top.
		float[] top = new float[w];
		float[] lip = new float[w];
		for (int px = 0; px < w; px++) {
			float gx = (px + 0.5f) / d;
			float end = Math.min(gx, width - gx);
			// Thinning out over the last stretch at either end, a little unevenly.
			float taper = smooth(0f, 14f + 6f * line(gx * 0.11f, seed + 3), end);
			float drift = 2.0f * line(gx / 38f, seed) + 0.6f * line(gx / 11f, seed + 1) + 0.18f * line(gx / 3.2f, seed + 2);
			float thickness = (1.9f + drift) * (0.2f + 0.8f * taper);
			top[px] = edge - thickness;
			lip[px] = edge + (0.55f + 0.55f * line(gx / 7.5f, seed + 4)) * taper;
		}
		NativeImage image = new NativeImage(NativeImage.Format.RGBA, w, h, false);
		for (int py = 0; py < h; py++) {
			for (int px = 0; px < w; px++) image.setColorArgb(px, py, 0);
		}
		for (int px = 0; px < w; px++) {
			float gx = (px + 0.5f) / d;
			float slope = (top[Math.min(w - 1, px + d)] - top[Math.max(0, px - d)]) * 0.5f;
			for (int py = 0; py < h; py++) {
				float gy = (py + 0.5f) / d;
				// How much of this pixel the snow covers, from the top line and the lip's line.
				float cover = Math.clamp((gy - top[px]) * d + 0.5f, 0f, 1f) * Math.clamp((lip[px] - gy) * d + 0.5f, 0f, 1f);
				int color = 0;
				if (cover > 0f) {
					float depth = Math.clamp((gy - top[px]) / Math.max(0.6f, lip[px] - top[px]), 0f, 1f);
					// White on top, cooler down in its body, bluer still on the lip's face over the edge.
					float r0 = 1f, g0 = 1f, b0 = 1f;
					float shade = smooth(0.12f, 1f, depth) * 0.16f;
					if (gy > edge) shade += 0.1f + 0.06f * Math.clamp((gy - edge) / 1.2f, 0f, 1f);
					// Slopes facing the light (from the left) a touch brighter, the others a touch darker.
					shade = Math.clamp(shade + slope * 0.05f, 0f, 0.3f);
					float grain = (hash2(px * 13 + seed, py * 7) - 0.5f) * 0.035f;
					float rr = r0 - shade * 0.9f + grain;
					float gg = g0 - shade * 0.62f + grain;
					float bb = b0 - shade * 0.25f + grain;
					// The crust catches the light.
					if (gy - top[px] < 0.55f) {
						rr = gg = bb = 1f;
					}
					float alpha = cover * (gy > edge ? 0.96f : 1f);
					// A glint here and there near the top.
					if (gy - top[px] < 1.4f && hash2(px * 31 + seed, py * 17 + 5) > 0.9965f) {
						rr = gg = bb = 1f;
						alpha = 1f;
					}
					color = argb(alpha, rr, gg, bb);
				} else if (gy > lip[px] && gy < lip[px] + 2.6f) {
					// Its shadow on the panel, under the lip.
					float a = 0.3f * (1f - (gy - lip[px]) / 2.6f) * smooth(0f, 10f, Math.min(gx, width - gx));
					color = argb(a, 0.36f, 0.43f, 0.55f);
				}
				if (color != 0) image.setColorArgb(px, py, color);
			}
		}
		// Icicles: thin and clear, of every length, spread unevenly, none near the ends.
		int count = Math.max(1, Math.round(width / 70f * (0.6f + random.nextFloat() * 0.7f)));
		float last = -99f;
		for (int i = 0; i < count; i++) {
			float gx = 14f + random.nextFloat() * Math.max(1f, width - 28f);
			if (Math.abs(gx - last) < 6f) continue;
			last = gx;
			float length = 1.2f + 6.5f * random.nextFloat() * random.nextFloat();
			float root = 0.8f + random.nextFloat() * 1.1f;
			int column = Math.min(w - 1, Math.round(gx * d));
			icicle(image, w, h, gx, lip[column] - 0.3f, length, root);
			// Sometimes a short one beside it.
			if (random.nextFloat() < 0.3f) {
				float side = (random.nextBoolean() ? 1f : -1f) * (1.6f + random.nextFloat() * 1.4f);
				int c2 = Math.clamp(Math.round((gx + side) * d), 0, w - 1);
				icicle(image, w, h, gx + side, lip[c2] - 0.3f, length * (0.3f + random.nextFloat() * 0.3f), root * 0.7f);
			}
		}
		return image;
	}

	/** One icicle hanging from (x, y), GUI px: its root width tapering to a point, clear, lit down its left side. */
	private static void icicle(NativeImage image, int w, int h, float x, float y, float length, float root) {
		int d = CAP_DENSITY;
		int y0 = Math.max(0, (int) Math.floor(y * d));
		int y1 = Math.min(h - 1, (int) Math.ceil((y + length) * d));
		for (int py = y0; py <= y1; py++) {
			float gy = (py + 0.5f) / d;
			float u = Math.clamp((gy - y) / length, 0f, 1f);
			float half = root * 0.5f * (float) Math.pow(1f - u, 1.25f);
			if (half <= 0.02f) continue;
			int x0 = Math.max(0, (int) Math.floor((x - half - 1f) * d));
			int x1 = Math.min(w - 1, (int) Math.ceil((x + half + 1f) * d));
			for (int px = x0; px <= x1; px++) {
				float gx = (px + 0.5f) / d;
				float off = (gx - x) / half;
				float cover = Math.clamp((1f - Math.abs(off)) * half * d + 0.5f, 0f, 1f);
				if (cover <= 0f) continue;
				// Clear ice: brighter down its left side, a little blue on its right, fainter towards the tip.
				float light = off < -0.2f ? 1f : off > 0.35f ? 0.8f : 0.9f;
				float alpha = cover * (0.78f - 0.3f * u);
				int ice = argb(alpha, 0.84f * light + 0.12f, 0.9f * light + 0.08f, 1f);
				int under = image.getColorArgb(px, py);
				image.setColorArgb(px, py, over(ice, under));
			}
		}
	}

	/** 1D value noise along a line (0..1, smooth), one of a few seeded rows. */
	private static float line(float x, int seed) {
		int ix = (int) Math.floor(x);
		float f = x - ix;
		f = f * f * (3f - 2f * f);
		float a = hash2(ix, seed), b = hash2(ix + 1, seed);
		return a + (b - a) * f;
	}

	private static int argb(float a, float r, float g, float b) {
		return Math.round(Math.clamp(a, 0f, 1f) * 255f) << 24 | Math.round(Math.clamp(r, 0f, 1f) * 255f) << 16
			| Math.round(Math.clamp(g, 0f, 1f) * 255f) << 8 | Math.round(Math.clamp(b, 0f, 1f) * 255f);
	}

	/** top over bottom (both ARGB, straight alpha). */
	private static int over(int top, int bottom) {
		float ta = (top >>> 24) / 255f;
		float ba = (bottom >>> 24) / 255f;
		float a = ta + ba * (1f - ta);
		if (a <= 0f) return 0;
		float r = ((top >> 16 & 255) * ta + (bottom >> 16 & 255) * ba * (1f - ta)) / a / 255f;
		float g = ((top >> 8 & 255) * ta + (bottom >> 8 & 255) * ba * (1f - ta)) / a / 255f;
		float b = ((top & 255) * ta + (bottom & 255) * ba * (1f - ta)) / a / 255f;
		return argb(a, r, g, b);
	}

	// ------------------------------------------------------------------ in game

	/**
	 * The HUD's winter layer, under the hotbar and the client's HUD: the cold cast, the frost, the lights. Warmth thaws
	 * the frost: by a fire it melts back off the screen in a few seconds and a warm glow rises from below; in the cold it
	 * creeps back, slowly.
	 */
	public static void hud(DrawContext ctx, float w, float h) {
		WinterModule m = module();
		if (m == null || V1zir.mc().world == null) return;
		long now = System.nanoTime();
		float dt = thawAt == 0L ? 0f : Math.min(0.1f, (now - thawAt) / 1.0e9f);
		thawAt = now;
		float warmth = m.warmth();
		float rate = warmth > thaw ? 1.3f : 0.16f;
		thaw += (warmth - thaw) * (1f - (float) Math.exp(-rate * dt));
		if (m.coldTint.on()) Render2D.rect(ctx, 0, 0, w, h, ColorUtil.fade(0x10A8C8FF, 1f - thaw));
		if (thaw > 0.01f) {
			// The warmth of the fire, rising from below.
			Render2D.gradientV(ctx, 0, h * 0.45f, w, h * 0.55f, 0f, 0x00FF9A4A, ColorUtil.withAlpha(0xFF9A4A, Math.round(30 * thaw)));
		}
		if (m.frost.on() && thaw < 0.98f) {
			// Frost catches the light: bright by day, dim at night.
			float day = SnowRenderer.daylight(V1zir.mc().world, V1zir.mc().getRenderTickCounter().getTickProgress(false));
			frost(ctx, w, h, 0.8f * (0.32f + 0.68f * day) * (1f - 0.92f * thaw), thaw);
		}
		if (m.lights.on()) lights(ctx, w, 0f);
	}

	/**
	 * Frost creeping in from the screen's edges: feathery crystals over a soft white rim. As it thaws (0 to 1) it fades
	 * and draws back towards the edges and off the screen.
	 */
	public static void frost(DrawContext ctx, float w, float h, float opacity, float thawed) {
		TextureSetup texture = frostTexture();
		if (texture == null) return;
		float breathe = 0.92f + 0.08f * (float) Math.sin(V1zir.time() * 0.35f);
		float grow = 1f + 0.3f * thawed;
		Render2D.image(ctx, texture, -w * (grow - 1f) / 2f, -h * (grow - 1f) / 2f, w * grow, h * grow, 0, ColorUtil.fade(0xFFFFFFFF, opacity * breathe));
	}

	/**
	 * A string of Christmas lights along the top of the screen: the wire hangs in shallow loops between hooks, bulbs
	 * hang from it in turn red, green, gold, blue and pink, each glowing and twinkling on its own, now and then a wave
	 * of light running along the string.
	 */
	public static void lights(DrawContext ctx, float w, float top) {
		float shows = Render2D.opacity();
		boolean moved = w != stringWidth || top != stringTop || shows != stringShows || !ctx.getMatrices().equals(stringPose, 0f);
		if (moved) {
			stringWidth = w;
			stringTop = top;
			stringShows = shows;
			stringPose.set(ctx.getMatrices());
			Render2D.gather(WIRE, () -> wire(ctx, w, top));
		}
		// Nobody sees the bulbs twinkle any faster than the screen shows them.
		long now = System.nanoTime();
		if (moved || !Optimizations.screenRate() || now - litAt >= ScreenRate.interval()) {
			litAt = now;
			Render2D.gather(LIGHTS, () -> bulbs(ctx, w, top));
		}
		Render2D.draw(ctx, WIRE);
		Render2D.draw(ctx, LIGHTS);
	}

	/** From one bulb to the next, one loop of the wire, and how far it hangs through. */
	private static final float SPACING = 24f;
	private static final float LOOP = SPACING * 3f;
	private static final float SAG = 7f;
	/** The string: its wire hangs still and is put together once, its bulbs twinkle. */
	private static final ShapeBlock WIRE = new ShapeBlock();
	private static final ShapeBlock LIGHTS = new ShapeBlock();
	/** What they were put together for, and when the bulbs were. */
	private static float stringWidth = -1f;
	private static float stringTop;
	private static float stringShows;
	private static final Matrix3x2f stringPose = new Matrix3x2f();
	private static long litAt;

	/** The wire: short straight pieces along the loops. */
	private static void wire(DrawContext ctx, float w, float top) {
		float prevX = 0f, prevY = wireY(0f) + top;
		for (float x = 2f; x <= w + 2f; x += 2f) {
			float y = wireY(x) + top;
			line(ctx, prevX, prevY, x, y, 0.9f, 0xFF1F2A22);
			prevX = x;
			prevY = y;
		}
	}

	private static void bulbs(DrawContext ctx, float w, float top) {
		float t = V1zir.time();
		int n = (int) (w / SPACING) + 1;
		float wave = (t * 0.6f) % 4f;
		for (int i = 0; i < n; i++) {
			float bx = SPACING * 0.5f + i * SPACING;
			float by = wireY(bx) + top;
			int color = BULBS[i % BULBS.length];
			float h1 = hash(i * 3.17f + 0.5f);
			float twinkle = 0.62f + 0.38f * (float) Math.sin(t * (1.4f + h1 * 2.2f) + h1 * 20f);
			// The wave: a band of extra light running along the string every few seconds.
			float run = Math.max(0f, 1f - Math.abs(bx / Math.max(1f, w) * 4f - wave * 1.4f) * 2.5f);
			float glow = Math.min(1f, twinkle + run * 0.6f);
			float cx = bx;
			float cy = by + 5.2f;
			Render2D.shadow(ctx, cx - 4f, cy - 4f, 8f, 8f, 4f, 7f, ColorUtil.fade(color, 0.55f * glow));
			// The socket, then the bulb: an oval, brighter at its heart.
			Render2D.round(ctx, cx - 1.3f, by + 0.6f, 2.6f, 2.4f, 0.6f, 0xFF2B2E2A);
			Render2D.round(ctx, cx - 2.1f, by + 2.6f, 4.2f, 5.8f, 2.1f, ColorUtil.lerp(ColorUtil.darken(color, 0.35f), color, glow));
			Render2D.round(ctx, cx - 1.1f, by + 3.6f, 2.2f, 3.2f, 1.1f, ColorUtil.fade(ColorUtil.lerp(color, 0xFFFFFFFF, 0.6f), glow));
			Render2D.circle(ctx, cx - 0.8f, by + 3.9f, 0.55f, ColorUtil.fade(0xFFFFFFFF, 0.8f * glow));
		}
	}

	private static float wireY(float x) {
		float f = (x % LOOP) / LOOP;
		// A shallow hanging curve between hooks.
		return 1.5f + SAG * 4f * f * (1f - f);
	}

	/** A short straight piece of line, as a thin rounded rectangle turned to it. */
	private static void line(DrawContext ctx, float x0, float y0, float x1, float y1, float width, int color) {
		float dx = x1 - x0, dy = y1 - y0;
		float len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len < 0.01f) return;
		var m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(x0, y0);
		m.rotate((float) Math.atan2(dy, dx));
		Render2D.round(ctx, 0f, -width / 2f, len + 0.4f, width, width / 2f, color);
		m.popMatrix();
	}

	// ------------------------------------------------------------------ frost texture

	@Nullable
	private static TextureSetup frostTexture() {
		if (frost != null || frostBroken) return frost;
		// Made on another thread the first time (a few tens of milliseconds), shown once it is ready.
		if (frostJob == null) frostJob = CompletableFuture.supplyAsync(WinterGui::makeFrost);
		if (!frostJob.isDone()) return null;
		try {
			NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "V1zir frost", frostJob.join());
			frost = TextureSetup.of(texture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
		} catch (RuntimeException e) {
			V1zir.LOGGER.warn("Could not make the frost", e);
			frostBroken = true;
		}
		return frost;
	}

	/** The frost's picture: a soft uneven rim round the edges and fine feathery crystals growing in from them. */
	private static NativeImage makeFrost() {
		int w = 768, h = 432;
		float[] alpha = new float[w * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				float u = x / (float) w, v = y / (float) h;
				float edge = Math.min(Math.min(u, 1f - u) * (w / (float) h), Math.min(v, 1f - v));
				float n = fbm(u * 7f, v * 7f);
				float d = edge - 0.05f * n;
				alpha[y * w + x] = smooth(0.15f, 0.0f, d) * (0.3f + 0.42f * n);
			}
		}
		Random random = new Random(0xF0057L);
		for (int i = 0; i < 320; i++) {
			int side = random.nextInt(4);
			float sx, sy, dir;
			float along = random.nextFloat();
			float inset = random.nextFloat() * 0.045f;
			switch (side) {
				case 0 -> {
					sx = along * w;
					sy = inset * h;
					dir = 90f;
				}
				case 1 -> {
					sx = along * w;
					sy = h - inset * h;
					dir = -90f;
				}
				case 2 -> {
					sx = inset * h;
					sy = along * h;
					dir = 0f;
				}
				default -> {
					sx = w - inset * h;
					sy = along * h;
					dir = 180f;
				}
			}
			// Fewer towards the middle of the long edges, more round the corners.
			float corner = Math.min(along, 1f - along);
			if (random.nextFloat() < corner * 1.2f) continue;
			branch(alpha, w, h, sx, sy, dir + (random.nextFloat() - 0.5f) * 70f, 14f + random.nextFloat() * 50f, 0.95f, random, 0);
		}
		NativeImage image = new NativeImage(NativeImage.Format.RGBA, w, h, false);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				float a = Math.min(1f, alpha[y * w + x]);
				image.setColorArgb(x, y, Math.round(a * 215f) << 24 | 0xE6F3FF);
			}
		}
		return image;
	}

	/**
	 * A crystal branch: a straight arm, thinning and fading towards its tip, with smaller arms off it at sixty degrees,
	 * each again with smaller ones. Drawn in half-pixel steps, so the lines are whole.
	 */
	private static void branch(float[] alpha, int w, int h, float x, float y, float dir, float length, float width, Random random, int depth) {
		double a = Math.toRadians(dir);
		float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
		int steps = Math.max(4, Math.round(length * 2f));
		for (int s = 0; s <= steps; s++) {
			float along = s * 0.5f;
			float px = x + dx * along, py = y + dy * along;
			float fall = 1f - s / (float) steps * 0.7f;
			stamp(alpha, w, h, px, py, width * fall, 0.8f * fall);
			if (depth < 2 && s > 5 && s % 7 == 0 && random.nextFloat() < 0.75f) {
				float side = random.nextBoolean() ? 60f : -60f;
				branch(alpha, w, h, px, py, dir + side, length * (0.26f + random.nextFloat() * 0.2f) * fall, width * 0.72f, random, depth + 1);
			}
		}
	}

	private static void stamp(float[] alpha, int w, int h, float x, float y, float radius, float strength) {
		int x0 = (int) Math.floor(x - radius - 1), x1 = (int) Math.ceil(x + radius + 1);
		int y0 = (int) Math.floor(y - radius - 1), y1 = (int) Math.ceil(y + radius + 1);
		for (int py = Math.max(0, y0); py <= Math.min(h - 1, y1); py++) {
			for (int px = Math.max(0, x0); px <= Math.min(w - 1, x1); px++) {
				float d = (float) Math.hypot(px + 0.5f - x, py + 0.5f - y);
				float a = Math.max(0f, Math.min(1f, radius + 0.5f - d)) * strength;
				int i = py * w + px;
				alpha[i] = Math.max(alpha[i], a);
			}
		}
	}

	private static float fbm(float x, float y) {
		float s = 0f, amp = 0.5f;
		for (int i = 0; i < 4; i++) {
			s += amp * noise(x, y);
			x = x * 2.03f + 1.7f;
			y = y * 2.03f + 9.2f;
			amp *= 0.5f;
		}
		return s;
	}

	private static float noise(float x, float y) {
		int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
		float fx = x - ix, fy = y - iy;
		fx = fx * fx * (3f - 2f * fx);
		fy = fy * fy * (3f - 2f * fy);
		float a = hash2(ix, iy), b = hash2(ix + 1, iy), c = hash2(ix, iy + 1), d = hash2(ix + 1, iy + 1);
		return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
	}

	private static float hash2(int x, int y) {
		int h = x * 374761393 + y * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0xFFFFFF) / (float) 0xFFFFFF;
	}

	private static float smooth(float e0, float e1, float x) {
		float t = Math.max(0f, Math.min(1f, (x - e0) / (e1 - e0)));
		return t * t * (3f - 2f * t);
	}

	private static float hash(float v) {
		float n = (float) (Math.sin(v * 12.9898) * 43758.5453);
		return n - (float) Math.floor(n);
	}
}
