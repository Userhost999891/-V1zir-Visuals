package dev.v1zir.visuals.optimize;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.FrameUniforms;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.ProfilerChartGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.ProfilerChartGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.Window;
import net.minecraft.client.world.ClientWorld;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

/**
 * The HUD drawn as often as the screen can show it (ScreenRate), not anew in every frame. At hundreds of frames a
 * second most of them are never seen whole, yet putting together, sorting and drawing the HUD's hundreds of elements
 * takes most of the time of each. So all that the game draws over the crosshair goes into a picture of its own, clear
 * where there is nothing, once for each picture the screen shows; the frames in between only lay it over the world.
 * What follows the world stays in every frame: the overlays under the HUD, names and boxes over entities, the crosshair.
 * <p>
 * The picture looks just as the HUD drawn into the frame does. Where it could not, or there is nothing to gain, the HUD
 * is drawn into the frame as ever: with a screen open, at frame rates near the screen's own, for elements that mix
 * with what is behind them in another way than by their opacity, under the game's menu blur, and beside a mod whose HUD
 * goes past the game's GUI. Render thread only.
 */
public final class HudLayer {
	/** The frame's HUD is drawn into the frame; it is being put together for the picture; the picture holds it already. */
	private static final int DIRECT = 0;
	private static final int GATHERING = 1;
	private static final int KEPT = 2;
	/** Frames take less than this share of one of the screen's pictures: worth it. And from this share on: not any more. */
	private static final float WORTH = 0.8f;
	private static final float NOT_WORTH = 0.95f;
	/** How long frames are counted for that, and how long the HUD goes into the frame once something in it has to. */
	private static final long COUNT_NANOS = 200_000_000L;
	private static final long RETRY_NANOS = 250_000_000L;
	/** The picture (as large as the window) is given back after this long without use. */
	private static final long IDLE_NANOS = 5_000_000_000L;

	/** How the frame being drawn has its HUD. */
	private static int phase;
	@Nullable
	private static GuiRenderState state;
	private static GuiRenderer renderer;
	private static SimpleFramebuffer target;
	/** The picture is being drawn: its GuiRenderer draws into it instead of the frame (GuiRendererMixin). */
	private static boolean drawing;
	/** The frame's own GUI while the HUD is gathered apart from it. */
	private static GuiRenderState frameState;
	/** Where the picture has something in it. */
	private static final Overlay OVERLAY = new Overlay();

	/** The picture holds the HUD of this world at this GUI scale, until it is due anew. */
	private static boolean held;
	@Nullable
	private static ClientWorld world;
	private static int scale;
	private static long due;
	private static long lastUse;
	/** Something in the HUD has to go into the frame itself: not tried again before this. */
	private static long directUntil;
	/** A HUD that draws past the game's GUI, straight into the frame, was met: it would be missing from the frames in between. */
	private static boolean foreign;

	private static int frames;
	private static long countedFrom;
	private static boolean worth;
	/** How often the picture was drawn anew, and the tests: at any frame rate. */
	private static long pictures;
	private static boolean always;

	private HudLayer() {
	}

	/**
	 * The game is about to draw all of the HUD that lies over the crosshair; true if it need not, as the picture holds it.
	 * Otherwise it draws, into the context as it is after this: the frame's GUI, or the picture's.
	 */
	public static boolean begin(DrawContext context) {
		phase = DIRECT;
		MinecraftClient client = V1zir.mc();
		if (foreign || !(worth || always) || !Optimizations.screenRate() || client.currentScreen != null || client.getOverlay() != null) {
			held = false;
			return false;
		}
		long now = System.nanoTime();
		Window window = client.getWindow();
		if (held && now < due && client.world == world && window.getScaleFactor() == scale
			&& target.textureWidth == window.getFramebufferWidth() && target.textureHeight == window.getFramebufferHeight()) {
			phase = KEPT;
			return true;
		}
		if (now < directUntil || window.getFramebufferWidth() <= 0 || window.getFramebufferHeight() <= 0) return false;
		// An even beat: from when it was due, not from this frame, unless that is long past.
		long interval = ScreenRate.interval();
		due = now - due < interval ? due + interval : now + interval;
		if (state == null) create(client);
		state.clear();
		world = client.world;
		scale = window.getScaleFactor();
		frameState = context.state;
		context.state = state;
		phase = GATHERING;
		return false;
	}

	private static void create(MinecraftClient client) {
		state = new GuiRenderState();
		VertexConsumerProvider.Immediate vertexConsumers = client.getBufferBuilders().getEntityVertexConsumers();
		// Entities on the HUD are drawn by the renderer's own pool (GuiRendererMixin); of the others only the profiler's chart is let in.
		renderer = new GuiRenderer(state, vertexConsumers, client.gameRenderer.getEntityRenderCommandQueue(), client.gameRenderer.getEntityRenderDispatcher(),
			List.of(new ProfilerChartGuiElementRenderer(vertexConsumers)));
	}

	/** Whether this frame's HUD is already in the picture: what the game draws after it (F3, toasts) is as well. */
	public static boolean kept() {
		return phase == KEPT;
	}

	/** The frame's GUI is put together and about to be drawn: what was gathered goes into the picture, the picture over the GUI. */
	public static void finish(DrawContext context, GpuBufferSlice fog) {
		int done = phase;
		phase = DIRECT;
		if (done == DIRECT) return;
		if (done == GATHERING) {
			context.state = frameState;
			frameState = null;
			if (foreign || !measure()) {
				((GuiLayers) context.state).v1zir$take(state);
				held = false;
				directUntil = System.nanoTime() + RETRY_NANOS;
				return;
			}
			draw(fog);
			held = true;
			pictures++;
		}
		lastUse = System.nanoTime();
		if (OVERLAY.count == 0) return;
		context.state.createNewRootLayer();
		context.state.addSimpleElement(OVERLAY);
	}

	/** Finds where the gathered HUD has something; false if something in it cannot go into a picture. */
	private static boolean measure() {
		GuiLayers layers = (GuiLayers) state;
		if (layers.v1zir$blurs()) return false;
		Window window = V1zir.mc().getWindow();
		OVERLAY.clear(window.getFramebufferWidth(), window.getFramebufferHeight(), scale);
		for (GuiRenderState.Layer root : layers.v1zir$roots()) {
			for (GuiRenderState.Layer layer = root; layer != null; layer = layer.up) {
				if (!coverPlain(layer.simpleElementRenderStates) || !coverPlain(layer.preparedTextElementRenderStates)) return false;
				cover(layer.itemElementRenderStates);
				cover(layer.textElementRenderStates);
				if (layer.specialElementRenderStates != null) {
					for (SpecialGuiElementRenderState element : layer.specialElementRenderStates) {
						if (!(element instanceof EntityGuiElementRenderState || element instanceof ProfilerChartGuiElementRenderState)) return false;
						OVERLAY.cover(element.bounds());
					}
				}
			}
		}
		OVERLAY.pack();
		return true;
	}

	private static void cover(@Nullable List<? extends GuiElementRenderState> elements) {
		if (elements == null) return;
		for (GuiElementRenderState element : elements) OVERLAY.cover(element.bounds());
	}

	private static boolean coverPlain(@Nullable List<SimpleGuiElementRenderState> elements) {
		if (elements == null) return true;
		for (SimpleGuiElementRenderState element : elements) {
			if (!keeps(element.pipeline())) return false;
			// The box another mod gives its element need not hold all that it draws.
			OVERLAY.cover(KNOWN.get(element.getClass()) ? element.bounds() : null);
		}
		return true;
	}

	/** Whether the element comes from the game or from this mod. */
	private static final ClassValue<Boolean> KNOWN = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> type) {
			return type.getName().startsWith("net.minecraft.") || type.getName().startsWith("dev.v1zir.");
		}
	};

	/** Whether a picture can hold what the pipeline draws: only what covers what is behind it by its opacity. */
	private static boolean keeps(RenderPipeline pipeline) {
		if (!pipeline.isWriteColor() || !pipeline.isWriteAlpha()) return false;
		BlendFunction blend = pipeline.getBlendFunction().orElse(null);
		return BlendFunction.TRANSLUCENT.equals(blend) || BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA.equals(blend);
	}

	private static void draw(GpuBufferSlice fog) {
		long begun = HitchMonitor.begin();
		Window window = V1zir.mc().getWindow();
		int width = window.getFramebufferWidth();
		int height = window.getFramebufferHeight();
		if (target == null) target = new SimpleFramebuffer("V1zir HUD", width, height, true);
		else if (target.textureWidth != width || target.textureHeight != height) target.resize(width, height);
		// As before the frame's own GUI (GuiRendererMixin), and for the glass in it too: the world as it is behind both.
		FrameUniforms.gui();
		GpuTimer.begin(GpuTimer.BLUR);
		BackdropBlur.copySharpIfRequested();
		BackdropBlur.runIfRequested();
		GpuTimer.end(GpuTimer.BLUR);
		GpuTimer.begin(GpuTimer.GUI);
		RenderSystem.getDevice().createCommandEncoder().clearColorTexture(target.getColorAttachment(), 0);
		drawing = true;
		try {
			renderer.render(fog);
			renderer.incrementFrame();
		} finally {
			drawing = false;
		}
		GpuTimer.end(GpuTimer.GUI);
		OVERLAY.show(target.getColorAttachmentView());
		HitchMonitor.end(HitchMonitor.DRAW, begun);
	}

	/** Whether this GuiRenderer is the picture's own and is drawing right now. */
	public static boolean drawing(Object guiRenderer) {
		return drawing && guiRenderer == renderer;
	}

	public static Framebuffer target() {
		return target;
	}

	/** Something begins to draw into this picture (GlCommandEncoder): while the HUD is gathered, never into the frame, or it is a HUD of its own way. */
	public static void pass(GpuTextureView view) {
		if (phase != GATHERING || foreign || view.texture() != V1zir.mc().getFramebuffer().getColorAttachment()) return;
		foreign = true;
		V1zir.LOGGER.info("HUD at screen rate stands down: another mod's HUD draws straight into the frame");
	}

	/** Once per finished frame. */
	static void endFrame() {
		// Left over from a frame that broke off.
		phase = DIRECT;
		frames++;
		long now = System.nanoTime();
		long passed = now - countedFrom;
		if (passed >= COUNT_NANOS) {
			float share = (float) passed / frames / ScreenRate.interval();
			worth = share < (worth ? NOT_WORTH : WORTH);
			frames = 0;
			countedFrom = now;
		}
		if (target != null && now - lastUse > IDLE_NANOS) {
			target.delete();
			target = null;
			held = false;
		}
	}

	/** How often the picture has been drawn anew since the game started. */
	public static long pictures() {
		return pictures;
	}

	/** The tests: the picture at any frame rate, or as ever. */
	public static void always(boolean on) {
		always = on;
	}

	/** The picture laid over the frame where there is something in it: one element, however many rectangles it takes. */
	private static final class Overlay implements SimpleGuiElementRenderState {
		/** A cell of the grid is 8 GUI pixels, and an element counts this much larger than its box (soft edges, slanted letters). */
		private static final int SHIFT = 3;
		private static final int MARGIN = 6;

		private final BitSet cells = new BitSet();
		private int columns;
		private int rows;
		/** Left, top, right and bottom of each rectangle, in cells. */
		private int[] rects = new int[64 * 4];
		private int count;
		/** What a GUI pixel is of the picture's width and height. */
		private float stepX;
		private float stepY;
		private ScreenRect bounds;
		private TextureSetup setup;
		private GpuTextureView view;

		void clear(int width, int height, int scale) {
			columns = Math.ceilDiv(width, scale << SHIFT);
			rows = Math.ceilDiv(height, scale << SHIFT);
			stepX = (float) scale / width;
			stepY = (float) scale / height;
			bounds = new ScreenRect(0, 0, columns << SHIFT, rows << SHIFT);
			cells.clear();
			count = 0;
		}

		/** Something was drawn in these bounds (null: anywhere). */
		void cover(@Nullable ScreenRect box) {
			if (box == null) box = bounds;
			int left = Math.max(0, box.getLeft() - MARGIN >> SHIFT);
			int right = Math.min(columns, (box.getRight() + MARGIN - 1 >> SHIFT) + 1);
			if (left >= right) return;
			int bottom = Math.min(rows, (box.getBottom() + MARGIN - 1 >> SHIFT) + 1);
			for (int row = Math.max(0, box.getTop() - MARGIN >> SHIFT); row < bottom; row++) cells.set(row * columns + left, row * columns + right);
		}

		/** The covered cells as rectangles that do not overlap (nothing may be laid over the frame twice). */
		void pack() {
			for (int cell = cells.nextSetBit(0); cell >= 0; cell = cells.nextSetBit(cell)) {
				int row = cell / columns;
				int end = Math.min(cells.nextClearBit(cell), (row + 1) * columns);
				int bottom = row;
				for (int down = 0; bottom < rows && cells.nextClearBit(cell + down) >= end + down; down += columns, bottom++) cells.clear(cell + down, end + down);
				if (count * 4 == rects.length) rects = Arrays.copyOf(rects, rects.length * 2);
				int i = count++ * 4;
				rects[i] = cell - row * columns;
				rects[i + 1] = row;
				rects[i + 2] = end - row * columns;
				rects[i + 3] = bottom;
			}
		}

		void show(GpuTextureView picture) {
			if (picture == view) return;
			view = picture;
			setup = TextureSetup.of(picture, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
		}

		@Override
		public void setupVertices(VertexConsumer vertices) {
			for (int i = 0; i < count * 4; i += 4) {
				float left = rects[i] << SHIFT;
				float top = rects[i + 1] << SHIFT;
				float right = rects[i + 2] << SHIFT;
				float bottom = rects[i + 3] << SHIFT;
				corner(vertices, left, top);
				corner(vertices, left, bottom);
				corner(vertices, right, bottom);
				corner(vertices, right, top);
			}
		}

		/** Texel upon pixel: the picture is as large as the frame, its first row the frame's lowest. */
		private void corner(VertexConsumer vertices, float x, float y) {
			vertices.vertex(x, y, 0f).texture(x * stepX, 1f - y * stepY).color(-1);
		}

		@Override
		public RenderPipeline pipeline() {
			return RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA;
		}

		@Override
		public TextureSetup textureSetup() {
			return setup;
		}

		@Override
		@Nullable
		public ScreenRect scissorArea() {
			return null;
		}

		@Override
		public ScreenRect bounds() {
			return bounds;
		}
	}
}
