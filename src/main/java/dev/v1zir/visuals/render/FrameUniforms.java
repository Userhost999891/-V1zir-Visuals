package dev.v1zir.visuals.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.controller.Controller;
import dev.v1zir.visuals.gui.clickgui.WindowTransition;
import dev.v1zir.visuals.optimize.Optimizations;
import dev.v1zir.visuals.render.cosmetic.CosmeticPreview;
import dev.v1zir.visuals.render.cosmetic.CosmeticRenderer;
import dev.v1zir.visuals.render.knife.KnifePreview;
import dev.v1zir.visuals.render.knife.KnifeRenderer;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.wallpaper.WallpaperRenderer;
import dev.v1zir.visuals.render.sky.SkyCache;
import dev.v1zir.visuals.render.sky.SkyUniforms;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.util.Window;

import java.nio.ByteBuffer;

/**
 * Per frame uniform buffers. Storages are rotated in RenderSystem#flipFrame (see RenderSystemMixin)
 * and slices are written lazily the first time they are needed in a frame.
 */
public final class FrameUniforms {
	private static final int GUI_SIZE = new Std140SizeCalculator().putVec4().putVec4().get();

	private static DynamicUniformStorage<GuiData> guiStorage;
	private static GpuBufferSlice guiSlice;
	/** Cursor in framebuffer pixels (bottom-left origin) for lit GUI shapes; negative while no screen sets it. */
	private static float cursorX = -1f;
	private static float cursorY = -1f;

	private FrameUniforms() {
	}

	public static void flip() {
		if (guiStorage != null) guiStorage.clear();
		guiSlice = null;
		cursorX = -1f;
		cursorY = -1f;
		SkyUniforms.flip();
		WallpaperRenderer.flip();
		SkyCache.flip();
		BackdropBlur.flip();
		ColorGrade.flip();
		MotionBlur.flip();
		Bloom.flip();
		FragScan.flip();
		PostFx.flip();
		HandFx.flip();
		Reflections.flip();
		WindowTransition.flip();
		WorldEffectRenderer.flip();
		KnifeRenderer.flip();
		KnifePreview.flip();
		CosmeticRenderer.flip();
		dev.v1zir.visuals.render.winter.SnowRenderer.flip();
		CosmeticPreview.flip();
		GuiCapture.flip();
		WorldPlane.flip();
		// Whatever was left half faded, the next frame begins whole: the game's own items take the opacity too.
		Render2D.setOuterAlpha(1f);
		Render2D.setAlpha(1f);
		Optimizations.endFrame();
		// A controller is read once a frame, so its sticks turn the view and move the pointer smoothly.
		Controller.frame(V1zir.mc());
	}

	/** Lights LIT shapes around this point (GUI coordinates) for the current frame. */
	public static void cursor(double guiX, double guiY) {
		Window window = V1zir.mc().getWindow();
		float scale = (float) window.getScaleFactor();
		cursorX = (float) guiX * scale;
		cursorY = window.getFramebufferHeight() - (float) guiY * scale;
	}

	public static GpuBufferSlice gui() {
		if (guiSlice == null) guiSlice = gui(cursorX, cursorY);
		return guiSlice;
	}

	/** The GUI's block for a pane of its own (WorldPlane), its pointer at these framebuffer pixels, negative for none. */
	static GpuBufferSlice gui(float pointerX, float pointerY) {
		if (guiStorage == null) guiStorage = new DynamicUniformStorage<>("V1zir GUI UBO", GUI_SIZE, 4);
		Window window = V1zir.mc().getWindow();
		return guiStorage.write(new GuiData(V1zir.time(), window.getScaleFactor(), pointerX, pointerY,
			Math.max(window.getFramebufferWidth(), 1), Math.max(window.getFramebufferHeight(), 1)));
	}

	private record GuiData(float time, float scale, float cursorX, float cursorY, int width, int height) implements DynamicUniformStorage.Uploadable {
		@Override
		public void write(ByteBuffer buffer) {
			Std140Builder.intoBuffer(buffer)
				.putVec4(time, scale, cursorX, cursorY)
				.putVec4(width, height, 1.0f / width, 1.0f / height);
		}

		@Override
		public boolean equals(Object o) {
			return false;
		}

		@Override
		public int hashCode() {
			return System.identityHashCode(this);
		}
	}
}
