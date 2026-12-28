package dev.v1zir.visuals.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.render.RawProjectionMatrix;
import net.minecraft.client.util.Window;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector2f;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A flat pane of GUI hung in the world. What is on it are the same elements a screen is made of, drawn by a GuiRenderer
 * of its own under a projection that lays the GUI's pixels on a plane before the camera: not a picture of a GUI, so text
 * and edges are as crisp as on the screen from any side and distance, and glass shows what is really behind it. The
 * elements are tested against the world's depth and write none.
 * <p>
 * Each frame, once the world is drawn: draw into {@link #begin}'s context, {@link #place} the pane, then {@link #render}.
 * GuiRendererMixin asks here for what the game's renderer has to do differently.
 */
public final class WorldPlane implements AutoCloseable {
	private static final int CUT_SIZE = new Std140SizeCalculator().putVec4().get();
	/** Where nothing is cut. */
	private static final Cut WHOLE = new Cut(-1e6f, -1e6f, 1e6f, 1e6f);
	/** The pane whose elements are being drawn. */
	@Nullable
	private static WorldPlane drawing;
	private static DynamicUniformStorage<Cut> storage;

	private final GuiRenderState state = new GuiRenderState();
	private final GuiRenderer renderer;
	private final DrawContext context;
	private final RawProjectionMatrix projectionBuffer;
	/** From the pane's GUI pixels to the screen (clip space); its third column is empty: a pane has no depth of its own. */
	private final Matrix4f onScreen = new Matrix4f();
	private final Map<ScreenRect, GpuBufferSlice> cuts = new HashMap<>();
	private final int[] box = new int[4];
	private GpuBufferSlice projection;
	private GpuBufferSlice gui;

	public WorldPlane(String name) {
		MinecraftClient mc = V1zir.mc();
		renderer = new GuiRenderer(state, mc.getBufferBuilders().getEntityVertexConsumers(), mc.gameRenderer.getEntityRenderCommandQueue(),
			mc.gameRenderer.getEntityRenderDispatcher(), List.of());
		context = new DrawContext(mc, state, 0, 0);
		projectionBuffer = new RawProjectionMatrix("V1zir " + name);
	}

	/** Once per frame: the uniform blocks of the last frame are free again. */
	public static void flip() {
		if (storage != null) storage.clear();
	}

	/** An empty context for this frame's elements, in the pane's GUI pixels. */
	public DrawContext begin() {
		state.clear();
		return context;
	}

	/**
	 * Puts the pane into the world as this frame shows it.
	 *
	 * @param pane from the pane's GUI pixels (z 0) to blocks from the camera
	 */
	public void place(Matrix4fc pane) {
		onScreen.set(WorldEffectRenderer.projection()).mul(WorldEffectRenderer.view()).mul(pane);
	}

	/** The pane's point under the crosshair (the middle of the screen), in its GUI pixels; false where it has none. */
	public boolean pointed(Vector2f out) {
		float a = onScreen.m00();
		float b = onScreen.m10();
		float c = onScreen.m01();
		float d = onScreen.m11();
		float det = a * d - b * c;
		if (Math.abs(det) < 1e-12f) return false;
		float x = (onScreen.m31() * b - onScreen.m30() * d) / det;
		float y = (onScreen.m30() * c - onScreen.m31() * a) / det;
		// Behind the camera the plane goes on, but there is nothing to point at.
		if (onScreen.m03() * x + onScreen.m13() * y + onScreen.m33() < 0.05f) return false;
		out.set(x, y);
		return true;
	}

	/**
	 * The box a rectangle of the pane takes on the screen, in framebuffer pixels from the bottom left (left, bottom, right,
	 * top); the whole screen for one that reaches behind the camera. False if it is not on the screen at all.
	 */
	public boolean box(float left, float top, float right, float bottom, int[] out) {
		Window window = V1zir.mc().getWindow();
		int width = window.getFramebufferWidth();
		int height = window.getFramebufferHeight();
		float x0 = Float.MAX_VALUE;
		float y0 = Float.MAX_VALUE;
		float x1 = -Float.MAX_VALUE;
		float y1 = -Float.MAX_VALUE;
		for (int i = 0; i < 4; i++) {
			float x = (i & 1) == 0 ? left : right;
			float y = (i & 2) == 0 ? top : bottom;
			float w = onScreen.m03() * x + onScreen.m13() * y + onScreen.m33();
			if (w < 0.01f) {
				x0 = y0 = -1f;
				x1 = y1 = 1f;
				break;
			}
			float sx = (onScreen.m00() * x + onScreen.m10() * y + onScreen.m30()) / w;
			float sy = (onScreen.m01() * x + onScreen.m11() * y + onScreen.m31()) / w;
			x0 = Math.min(x0, sx);
			y0 = Math.min(y0, sy);
			x1 = Math.max(x1, sx);
			y1 = Math.max(y1, sy);
		}
		out[0] = Math.max(0, (int) Math.floor((x0 * 0.5f + 0.5f) * width) - 1);
		out[1] = Math.max(0, (int) Math.floor((y0 * 0.5f + 0.5f) * height) - 1);
		out[2] = Math.min(width, (int) Math.ceil((x1 * 0.5f + 0.5f) * width) + 1);
		out[3] = Math.min(height, (int) Math.ceil((y1 * 0.5f + 0.5f) * height) + 1);
		return out[2] > out[0] && out[3] > out[1];
	}

	/** Whether anything of a rectangle of the pane is before the camera: any of nine points spread over it. */
	public boolean seen(float left, float top, float right, float bottom) {
		for (int i = 0; i < 9; i++) {
			float x = left + (right - left) * (i % 3) / 2f;
			float y = top + (bottom - top) * (i / 3) / 2f;
			float w = onScreen.m03() * x + onScreen.m13() * y + onScreen.m33();
			if (w > 0.01f && Math.abs(onScreen.m00() * x + onScreen.m10() * y + onScreen.m30()) < w
				&& Math.abs(onScreen.m01() * x + onScreen.m11() * y + onScreen.m31()) < w) return true;
		}
		return false;
	}

	/** Draws what begin()'s context was given; lit says whether the pointer's light lies on the pane. */
	public void render(boolean lit) {
		Window window = V1zir.mc().getWindow();
		gui = FrameUniforms.gui(lit ? window.getFramebufferWidth() * 0.5f : -1f, lit ? window.getFramebufferHeight() * 0.5f : -1f);
		projection = projectionBuffer.set(onScreen);
		cuts.clear();
		RenderSystem.backupProjectionMatrix();
		drawing = this;
		try {
			renderer.render(RenderSystem.getShaderFog());
			renderer.incrementFrame();
		} finally {
			drawing = null;
			RenderSystem.restoreProjectionMatrix();
		}
	}

	@Override
	public void close() {
		renderer.close();
		projectionBuffer.close();
	}

	// ------------------------------------------------------------------ for GuiRendererMixin

	/** The pane this GuiRenderer is drawing right now, or null. */
	@Nullable
	public static WorldPlane drawing(Object guiRenderer) {
		return drawing != null && drawing.renderer == guiRenderer ? drawing : null;
	}

	/** Lays the GUI on the pane; the game's own model view, a shift in depth, comes to nothing under it. */
	public GpuBufferSlice projection() {
		return projection;
	}

	/** The V1zirGui block for the pane. */
	public GpuBufferSlice gui() {
		return gui;
	}

	/** Writes the clip rectangles of what is about to be drawn; before a pass is open, which allows no writing. */
	public void writeCuts(List<GuiRenderer.Draw> draws) {
		if (storage == null) storage = new DynamicUniformStorage<>("V1zir plane UBO", CUT_SIZE, 32);
		for (GuiRenderer.Draw draw : draws) {
			ScreenRect area = draw.scissorArea();
			if (cuts.containsKey(area)) continue;
			cuts.put(area, storage.write(area == null ? WHOLE : new Cut(area.getLeft(), area.getTop(), area.getRight(), area.getBottom())));
		}
	}

	/** The V1zirPlane block of a draw cut to this rectangle (null: not cut). */
	@Nullable
	public GpuBufferSlice cut(@Nullable ScreenRect area) {
		return cuts.get(area);
	}

	/** Cuts to the box round the rectangle; the shader cuts exactly. */
	public void scissor(ScreenRect area, RenderPass pass) {
		if (box(area.getLeft(), area.getTop(), area.getRight(), area.getBottom(), box)) {
			pass.enableScissor(box[0], box[1], box[2] - box[0], box[3] - box[1]);
		} else {
			pass.enableScissor(0, 0, 0, 0);
		}
	}

	/** V1zirPlane (plane.glsl). */
	private record Cut(float left, float top, float right, float bottom) implements DynamicUniformStorage.Uploadable {
		@Override
		public void write(ByteBuffer buffer) {
			Std140Builder.intoBuffer(buffer).putVec4(left, top, right, bottom);
		}
	}
}
