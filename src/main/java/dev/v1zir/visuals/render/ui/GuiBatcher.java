package dev.v1zir.visuals.render.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.V1zir;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.Window;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;

/**
 * Hands Render2D's elements to the game's GUI state in batches. The game puts every element it is given into a layer
 * above the highest one it overlaps, and finds that by going through the elements already there one by one: for the
 * thousands of elements of a frame of the click GUI that search grew with the square of their number and took most of
 * the frame. Here the elements wait instead and are placed the same way, above the highest one they overlap, found
 * through a grid over the screen that holds which elements cover each of its cells; the elements of one layer that
 * share pipeline, texture and scissor then go to the game as one element, layer by layer. Where elements overlap they
 * are still drawn in the order they were given; elsewhere the order does not show.
 * <p>
 * The waiting elements go to the game before anything else reaches its GUI state (the game's own elements, items,
 * text, pictures, a new layer, the blur; GuiRenderStateMixin) and before the GUI is drawn (GuiRendererMixin), so they
 * keep their place among the game's. Render thread only.
 */
public final class GuiBatcher {
	/** Grid cells are this many GUI pixels square. */
	private static final int CELL = 16;

	/** The state the waiting elements are for. */
	@Nullable
	private static GuiRenderState state;
	private static SimpleGuiElementRenderState[] elements = new SimpleGuiElementRenderState[512];
	/** Each element's area (left, top, right, bottom) and the layer it goes in. */
	private static int[] areas = new int[512 * 4];
	private static int[] layers = new int[512];
	private static int count;
	private static int topLayer = -1;
	/** The grid: for each cell the first of its entries; each entry an element and the next entry of the cell (-1 ends). */
	private static int cols;
	private static int rows;
	private static int[] heads = new int[0];
	private static int[] entryElement = new int[2048];
	private static int[] entryNext = new int[2048];
	private static int entries;
	/** The elements sorted by layer while they go to the game, and where each layer starts in that order. */
	private static int[] order = new int[512];
	private static int[] layerStart = new int[64];
	/** One group per pipeline, texture and scissor in the layer being handed over: its first element and the next of each. */
	private static int[] groupFirst = new int[16];
	private static int[] groupLast = new int[16];
	private static int[] nextInGroup = new int[512];
	/** True while the batch goes to the game (its own additions must not hand it over again). */
	private static boolean flushing;
	/** Elements handed to the game so far, batches counted once (the game test compares it with Render2D.submitted). */
	private static long handed;

	private GuiBatcher() {
	}

	/** Takes an element for the state; bounds is its area on screen (its bounds()); one without is not drawn, as in the game. */
	static void add(GuiRenderState target, SimpleGuiElementRenderState element, @Nullable ScreenRect bounds) {
		if (bounds == null) return;
		if (flushing) {
			target.addSimpleElement(element);
			return;
		}
		if (state != target) {
			flush();
			state = target;
		}
		if (count == 0) startGrid();
		int x0 = bounds.getLeft();
		int y0 = bounds.getTop();
		int x1 = bounds.getRight();
		int y1 = bounds.getBottom();
		int c0 = col(x0);
		int c1 = col(x1 - 1);
		int r0 = row(y0);
		int r1 = row(y1 - 1);
		// The highest layer holding an element this one overlaps; it goes right above it.
		int below = -1;
		for (int r = r0; r <= r1; r++) {
			for (int c = c0; c <= c1; c++) {
				for (int e = heads[r * cols + c]; e >= 0; e = entryNext[e]) {
					int other = entryElement[e];
					if (layers[other] <= below) continue;
					int a = other * 4;
					if (areas[a] < x1 && areas[a + 2] > x0 && areas[a + 1] < y1 && areas[a + 3] > y0) below = layers[other];
				}
			}
		}
		int i = count++;
		if (i == elements.length) grow();
		elements[i] = element;
		int a = i * 4;
		areas[a] = x0;
		areas[a + 1] = y0;
		areas[a + 2] = x1;
		areas[a + 3] = y1;
		layers[i] = below + 1;
		topLayer = Math.max(topLayer, below + 1);
		int cells = (r1 - r0 + 1) * (c1 - c0 + 1);
		if (entries + cells > entryElement.length) {
			int size = Math.max(entryElement.length * 2, entries + cells);
			entryElement = Arrays.copyOf(entryElement, size);
			entryNext = Arrays.copyOf(entryNext, size);
		}
		for (int r = r0; r <= r1; r++) {
			for (int c = c0; c <= c1; c++) {
				int cell = r * cols + c;
				entryElement[entries] = i;
				entryNext[entries] = heads[cell];
				heads[cell] = entries++;
			}
		}
	}

	/** Hands the waiting elements to the game before anything else is added to this state (GuiRenderStateMixin). */
	public static void before(GuiRenderState target) {
		if (!flushing && target == state) flush();
	}

	/** Forgets the waiting elements of a state that is cleared without being drawn. */
	public static void cleared(GuiRenderState target) {
		if (!flushing && target == state) reset();
	}

	/** Hands the waiting elements to the game: layer by layer, one element per pipeline, texture and scissor in each. */
	public static void flush() {
		if (count == 0 || state == null || flushing) return;
		flushing = true;
		try {
			sortByLayer();
			GuiRenderState target = state;
			for (int layer = 0; layer <= topLayer; layer++) {
				int groups = 0;
				for (int k = layerStart[layer]; k < layerStart[layer + 1]; k++) {
					int i = order[k];
					nextInGroup[i] = -1;
					int g = 0;
					while (g < groups && !sameDraw(elements[groupFirst[g]], elements[i])) g++;
					if (g == groups) {
						if (groups == groupFirst.length) {
							groupFirst = Arrays.copyOf(groupFirst, groups * 2);
							groupLast = Arrays.copyOf(groupLast, groups * 2);
						}
						groupFirst[g] = i;
						groups++;
					} else {
						nextInGroup[groupLast[g]] = i;
					}
					groupLast[g] = i;
				}
				for (int g = 0; g < groups; g++) submit(target, groupFirst[g]);
			}
		} finally {
			flushing = false;
			reset();
		}
	}

	/** One group to the game: the element itself when it is alone, else one element drawing all of them in order. */
	private static void submit(GuiRenderState target, int first) {
		handed++;
		if (nextInGroup[first] < 0) {
			target.addSimpleElement(elements[first]);
			return;
		}
		int size = 0;
		for (int i = first; i >= 0; i = nextInGroup[i]) size++;
		SimpleGuiElementRenderState[] parts = new SimpleGuiElementRenderState[size];
		int left = Integer.MAX_VALUE;
		int top = Integer.MAX_VALUE;
		int right = Integer.MIN_VALUE;
		int bottom = Integer.MIN_VALUE;
		int n = 0;
		for (int i = first; i >= 0; i = nextInGroup[i]) {
			parts[n++] = elements[i];
			int a = i * 4;
			left = Math.min(left, areas[a]);
			top = Math.min(top, areas[a + 1]);
			right = Math.max(right, areas[a + 2]);
			bottom = Math.max(bottom, areas[a + 3]);
		}
		SimpleGuiElementRenderState head = elements[first];
		target.addSimpleElement(new Batch(head.pipeline(), head.textureSetup(), head.scissorArea(),
			new ScreenRect(left, top, right - left, bottom - top), parts));
	}

	/** Elements handed to the game so far, all frames together, a batch as one. */
	public static long handed() {
		return handed;
	}

	private static boolean sameDraw(SimpleGuiElementRenderState a, SimpleGuiElementRenderState b) {
		return a.pipeline() == b.pipeline() && Objects.equals(a.textureSetup(), b.textureSetup()) && Objects.equals(a.scissorArea(), b.scissorArea());
	}

	/** Orders the elements by layer, keeping their order within each (a counting sort). */
	private static void sortByLayer() {
		if (layerStart.length < topLayer + 2) layerStart = new int[Math.max(layerStart.length * 2, topLayer + 2)];
		if (order.length < count) order = new int[elements.length];
		if (nextInGroup.length < count) nextInGroup = new int[elements.length];
		Arrays.fill(layerStart, 0, topLayer + 2, 0);
		for (int i = 0; i < count; i++) layerStart[layers[i] + 1]++;
		for (int l = 0; l <= topLayer; l++) layerStart[l + 1] += layerStart[l];
		int[] next = Arrays.copyOf(layerStart, topLayer + 1);
		for (int i = 0; i < count; i++) order[next[layers[i]]++] = i;
	}

	private static void startGrid() {
		Window window = V1zir.mc().getWindow();
		int c = Math.max(1, (window.getScaledWidth() + CELL - 1) / CELL);
		int r = Math.max(1, (window.getScaledHeight() + CELL - 1) / CELL);
		if (c != cols || r != rows) {
			cols = c;
			rows = r;
			heads = new int[c * r];
		}
		Arrays.fill(heads, -1);
		entries = 0;
	}

	/** The cell column of a GUI x, those off screen in the edge column (overlapping areas still share a cell). */
	private static int col(int x) {
		return Math.max(0, Math.min(cols - 1, Math.floorDiv(x, CELL)));
	}

	private static int row(int y) {
		return Math.max(0, Math.min(rows - 1, Math.floorDiv(y, CELL)));
	}

	private static void grow() {
		int size = elements.length * 2;
		elements = Arrays.copyOf(elements, size);
		areas = Arrays.copyOf(areas, size * 4);
		layers = Arrays.copyOf(layers, size);
	}

	private static void reset() {
		Arrays.fill(elements, 0, count, null);
		count = 0;
		topLayer = -1;
		entries = 0;
		state = null;
	}

	/** Several elements of one layer drawn as one, each in the order given. */
	private record Batch(RenderPipeline pipeline, TextureSetup textureSetup, @Nullable ScreenRect scissorArea, ScreenRect bounds,
						 SimpleGuiElementRenderState[] parts) implements SimpleGuiElementRenderState {
		@Override
		public void setupVertices(VertexConsumer vertices) {
			for (SimpleGuiElementRenderState part : parts) part.setupVertices(vertices);
		}
	}
}
