package dev.v1zir.visuals.render.font;

import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * CPU side of one single channel SDF atlas page with a simple shelf packer.
 * The GPU copy lives in {@link AtlasTexture}; {@link #dirty} tells it to re-upload.
 */
public final class GlyphAtlas {
	public static final int SIZE = 1024;
	private static final int GAP = 4;

	private final ByteBuffer pixels = MemoryUtil.memCalloc(SIZE * SIZE);
	private int shelfX;
	private int shelfY;
	private int shelfHeight;
	boolean dirty = true;
	AtlasTexture texture;

	/** Returns {x, y} of the reserved area or null when the page is full. */
	public int[] allocate(int width, int height) {
		if (width > SIZE || height > SIZE) return null;
		if (shelfX + width > SIZE) {
			shelfY += shelfHeight + GAP;
			shelfX = 0;
			shelfHeight = 0;
		}
		if (shelfY + height > SIZE) return null;
		int[] pos = {shelfX, shelfY};
		shelfX += width + GAP;
		shelfHeight = Math.max(shelfHeight, height);
		return pos;
	}

	/** Copies a glyph's distance field (width x height, row by row) to the reserved area. */
	public void blit(byte[] source, int x, int y, int width, int height) {
		for (int row = 0; row < height; row++) {
			pixels.put((y + row) * SIZE + x, source, row * width, width);
		}
		dirty = true;
	}

	public ByteBuffer pixels() {
		return pixels;
	}

	public boolean isDirty() {
		return dirty;
	}

	public void markClean() {
		dirty = false;
	}
}
