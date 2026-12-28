package dev.v1zir.visuals.optimize;

import net.minecraft.client.gui.ScreenRect;

import java.util.Arrays;

/**
 * A coarse grid over the screen that knows, for every cell, the highest GUI layer with an element in it (GuiLayersMixin).
 * Two rectangles that overlap share a cell, so an element can overlap nothing above the highest layer of its cells. What
 * lies outside the grid counts to the cells along its edge.
 */
public final class GuiGrid {
	private static final int COLUMNS = 64;
	private static final int ROWS = 48;
	/** A cell is 16 GUI pixels: 1024x768 of them have cells of their own, more than most screens have. */
	private static final int SHIFT = 4;
	/** Layer + 1 in the low half, the round it was marked in above: a new round empties the grid without touching it. */
	private final int[] cells = new int[COLUMNS * ROWS];
	private int round = 1;

	/** Empties the grid. */
	public void clear() {
		if (++round > 0x7FFF) {
			Arrays.fill(cells, 0);
			round = 1;
		}
	}

	private static int column(int x) {
		return Math.max(0, Math.min(COLUMNS - 1, x >> SHIFT));
	}

	private static int row(int y) {
		return Math.max(0, Math.min(ROWS - 1, y >> SHIFT));
	}

	/** The highest layer with an element in a cell the bounds touch, -1 for none. */
	public int highest(ScreenRect bounds) {
		int left = column(bounds.getLeft());
		int right = column(Math.max(bounds.getLeft(), bounds.getRight() - 1));
		int bottom = row(Math.max(bounds.getTop(), bounds.getBottom() - 1));
		int highest = round << 16;
		for (int y = row(bounds.getTop()); y <= bottom; y++) {
			for (int i = y * COLUMNS + left, end = y * COLUMNS + right; i <= end; i++) highest = Math.max(highest, cells[i]);
		}
		return (highest & 0xFFFF) - 1;
	}

	/** An element with these bounds is in the layer. */
	public void mark(ScreenRect bounds, int layer) {
		int left = column(bounds.getLeft());
		int right = column(Math.max(bounds.getLeft(), bounds.getRight() - 1));
		int bottom = row(Math.max(bounds.getTop(), bounds.getBottom() - 1));
		int value = round << 16 | Math.min(0xFFFF, layer + 1);
		for (int y = row(bounds.getTop()); y <= bottom; y++) {
			for (int i = y * COLUMNS + left, end = y * COLUMNS + right; i <= end; i++) cells[i] = Math.max(cells[i], value);
		}
	}
}
