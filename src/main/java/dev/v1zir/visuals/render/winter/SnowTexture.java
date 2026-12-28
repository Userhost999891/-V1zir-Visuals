package dev.v1zir.visuals.render.winter;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import dev.v1zir.visuals.V1zir;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.util.Atlases;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;

/**
 * The texture of the lying snow, a sprite in the game's block atlas. In the rain the snow soaks through and turns to
 * slush: its pixels in the atlas are painted anew as it does, so all of the snow in the world changes at once without
 * building a single chunk.
 */
final class SnowTexture {
	private static final Identifier SPRITE = V1zir.id("block/winter_snow");
	private static final Identifier FILE = V1zir.id("textures/block/winter_snow.png");
	/** Steps the way from snow to slush is painted in. */
	private static final int STEPS = 24;

	/** The sprite the pixels were painted into and how wet; a resource reload makes a new, dry one. */
	private static Sprite painted;
	private static int wet;
	private static int[] dry;
	private static boolean broken;

	private SnowTexture() {
	}

	/** The sprite, null while the atlas is not there or a pack left it out; any thread. */
	@Nullable
	static Sprite sprite() {
		MinecraftClient mc = V1zir.mc();
		if (mc == null || mc.getAtlasManager() == null) return null;
		SpriteAtlasTexture atlas = mc.getAtlasManager().getAtlasTexture(Atlases.BLOCKS);
		Sprite sprite = atlas.getSprite(SPRITE);
		return sprite == atlas.getMissingSprite() ? null : sprite;
	}

	/** Paints the snow as wet as it is (0 dry to 1 slush). Render thread. */
	static void wet(float slush) {
		int step = Math.round(slush * STEPS);
		if (broken || step == wet && step == 0) return;
		Sprite sprite = sprite();
		if (sprite == null || sprite == painted && step == wet) return;
		if (sprite != painted && step == 0) {
			painted = sprite;
			wet = 0;
			return;
		}
		try {
			paint(sprite, step / (float) STEPS);
			painted = sprite;
			wet = step;
		} catch (Exception e) {
			// The snow then simply stays dry.
			broken = true;
			V1zir.LOGGER.warn("Winter's slush could not be painted", e);
		}
	}

	private static void paint(Sprite sprite, float slush) throws Exception {
		int width = sprite.getContents().getWidth();
		int height = sprite.getContents().getHeight();
		if (dry == null || dry.length != width * height) {
			try (InputStream in = V1zir.mc().getResourceManager().open(FILE); NativeImage image = NativeImage.read(in)) {
				if (image.getWidth() != width || image.getHeight() != height) throw new IllegalStateException("the sprite is not the file's size");
				dry = new int[width * height];
				for (int y = 0; y < height; y++) {
					for (int x = 0; x < width; x++) dry[x + y * width] = image.getColorArgb(x, y);
				}
			}
		}
		float mean = 0f;
		for (int argb : dry) mean += (argb >> 8 & 0xFF) / (float) dry.length;
		float[] level = new float[width * height * 3];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int argb = dry[x + y * width];
				// Wet snow is a darker, bluish grey, and the light goes into it: its grain shows more, its crystals do not
				// sparkle. The patches are faint, or from far off they would show as a pattern.
				float patch = patch(x, y, width) - 0.5f;
				float grain = (argb >> 8 & 0xFF) - mean;
				float wet = slush * (0.2f + 0.05f * patch) - slush * Math.min(0f, grain) * 0.006f + slush * Math.max(0f, grain) * 0.004f;
				int i = (x + y * width) * 3;
				level[i] = (argb >> 16 & 0xFF) * (1f - wet * 1.15f);
				level[i + 1] = (argb >> 8 & 0xFF) * (1f - wet);
				level[i + 2] = (argb & 0xFF) * (1f - wet * 0.78f);
			}
		}
		GpuTexture atlas = V1zir.mc().getAtlasManager().getAtlasTexture(Atlases.BLOCKS).getGlTexture();
		int border = Math.round(sprite.getMinU() * atlas.getWidth(0)) - sprite.getX();
		int w = width, h = height;
		for (int mip = 0; mip < atlas.getMipLevels() && w > 0 && h > 0; mip++) {
			int edge = border >> mip;
			try (NativeImage image = new NativeImage(w + edge * 2, h + edge * 2, false)) {
				for (int y = 0; y < h + edge * 2; y++) {
					for (int x = 0; x < w + edge * 2; x++) {
						int i = (Math.min(w - 1, Math.max(0, x - edge)) + Math.min(h - 1, Math.max(0, y - edge)) * w) * 3;
						image.setColorArgb(x, y, 0xFF000000 | Math.round(level[i]) << 16 | Math.round(level[i + 1]) << 8 | Math.round(level[i + 2]));
					}
				}
				RenderSystem.getDevice().createCommandEncoder().writeToTexture(atlas, image, mip, 0, sprite.getX() >> mip, sprite.getY() >> mip,
					w + edge * 2, h + edge * 2, 0, 0);
			}
			if (w == 1 || h == 1) break;
			level = half(level, w, h);
			w /= 2;
			h /= 2;
		}
	}

	/** The next smaller mip: the mean of four pixels each. */
	private static float[] half(float[] from, int w, int h) {
		float[] to = new float[w / 2 * (h / 2) * 3];
		for (int y = 0; y < h / 2; y++) {
			for (int x = 0; x < w / 2; x++) {
				for (int c = 0; c < 3; c++) {
					int i = (x * 2 + y * 2 * w) * 3 + c;
					to[(x + y * (w / 2)) * 3 + c] = (from[i] + from[i + 3] + from[i + w * 3] + from[i + w * 3 + 3]) / 4f;
				}
			}
		}
		return to;
	}

	/** Where the snow soaks through first (0) and last (1): soft patches that repeat with the texture. */
	private static float patch(int x, int y, int size) {
		double a = Math.PI * 2 * x / size;
		double b = Math.PI * 2 * y / size;
		double wave = Math.sin(a * 2 + b + 0.4) + Math.sin(b * 3 - a + 1.9) * 0.8 + Math.sin(a * 5 + b * 4 + 3.1) * 0.5 + Math.sin(a * 7 - b * 6 + 0.7) * 0.35;
		return (float) (0.5 + 0.5 * wave / 2.65);
	}
}
