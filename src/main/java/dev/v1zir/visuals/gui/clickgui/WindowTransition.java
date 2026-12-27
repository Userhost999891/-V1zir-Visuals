package dev.v1zir.visuals.gui.clickgui;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.render.Fullscreen;
import dev.v1zir.visuals.render.GuiCapture;
import dev.v1zir.visuals.render.V1zirPipelines;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;
import org.jetbrains.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

/**
 * The click GUI's close animations: it shrinks back and fades (the way it opened, reversed), or Shatter: the glass
 * cracks from the pointer and falls in shards that tumble in perspective. They play after the screen has closed, from a
 * snapshot of its last frame ({@link GuiCapture}, composited after the frame's GUI: GuiRendererMixin calls
 * {@link #afterGui}), so the game takes input again at once. Nothing runs while none plays; a failure turns the
 * animations off for the session instead of the GUI.
 */
public final class WindowTransition {
	private static final int FADE = 1;
	private static final int SHATTER = 2;
	/** Seconds the cracks take to run across the window before the shards let go. */
	private static final float CRACK_TIME = 0.13f;
	private static final float SHATTER_TIME = 1.6f;
	private static final int UBO_SIZE = new Std140SizeCalculator().putVec4().putVec4().putVec4().putVec4().putVec4().get();
	private static final Params PARAMS = new Params();
	private static final ShardMesh SHARDS = new ShardMesh();
	/** The window's rest rectangle (GUI coordinates) and its scale (ClickGuiScreen.windowRect). */
	private static final float[] RECT = new float[5];

	private static int kind;
	private static boolean broken;
	private static Anim progress;
	private static float speed = 1f;
	private static long startedAt;
	@Nullable
	private static ClickGuiScreen closing;
	private static boolean captured;
	private static int mouseX;
	private static int mouseY;
	private static float backdropDim;
	private static DynamicUniformStorage<Params> storage;

	private WindowTransition() {
	}

	public static void flip() {
		if (storage != null) storage.clear();
	}

	/** Plays a close animation of the screen that is closing now; dim is the colour it darkened the world with (0: not at all). */
	static void close(ClickGuiScreen screen, String animation, int mx, int my, float animationSpeed, int dim) {
		if (broken) return;
		finish();
		kind = ClickGuiModule.CLOSE_SHATTER.equals(animation) ? SHATTER : FADE;
		closing = screen;
		captured = false;
		speed = animationSpeed;
		mouseX = mx;
		mouseY = my;
		backdropDim = (dim >>> 24) / 255f;
		startedAt = System.nanoTime();
		progress = new Anim(0f, 12f * speed);
	}

	/** Stops whatever plays (a new GUI opening, or the end of an animation). */
	static void finish() {
		kind = 0;
		closing = null;
		SHARDS.close();
	}

	/** The snapshot's glass shows the world of the frame it is taken in, blurred before that frame's GUI is drawn. */
	public static boolean wantsBlur() {
		return kind != 0 && !captured;
	}

	/** Composites the running animation over the frame's GUI. */
	public static void afterGui(GpuBufferSlice fog) {
		if (kind == 0) return;
		try {
			afterClose(fog);
		} catch (RuntimeException | LinkageError e) {
			V1zir.LOGGER.error("Click GUI close animation failed, the animations are off until restart", e);
			broken = true;
			finish();
		}
	}

	private static void afterClose(GpuBufferSlice fog) {
		if (!captured) {
			// The snapshot: the closed screen draws its window one last time, into the capture.
			captured = true;
			ClickGuiScreen screen = closing;
			closing = null;
			DrawContext ctx = GuiCapture.begin(mouseX, mouseY);
			screen.drawWindow(ctx, mouseX, mouseY, 1f, 1f);
			Render2D.setAlpha(1f);
			GuiCapture.render(fog);
			setRect(screen);
			if (kind == SHATTER) {
				float s = scale();
				float ox = mouseX * s;
				float oy = mouseY * s;
				if (!(ox > PARAMS.rx && oy > PARAMS.ry && ox < PARAMS.rx + PARAMS.rw && oy < PARAMS.ry + PARAMS.rh)) {
					ox = PARAMS.rx + PARAMS.rw / 2f;
					oy = PARAMS.ry + PARAMS.rh / 2f;
				}
				PARAMS.origin(ox, oy);
				SHARDS.build(PARAMS.rx, PARAMS.ry, PARAMS.rw, PARAMS.rh, ox, oy, startedAt);
			}
		}
		float height = MinecraftClient.getInstance().getWindow().getFramebufferHeight();
		boolean done;
		if (kind == FADE) {
			float p = progress.target(1f).get();
			PARAMS.anim(p, 1f - p, 1f - 0.07f * p, true);
			PARAMS.dim = backdropDim * (1f - p);
			done = p >= 0.985f;
		} else {
			float t = (System.nanoTime() - startedAt) / 1.0e9f * speed;
			PARAMS.anim(t, 1f, 1f, false);
			PARAMS.dim = backdropDim * (1f - smoothstep(0.1f, 0.9f, t));
			PARAMS.gravity = height * 2.6f;
			done = t >= SHATTER_TIME;
		}
		PARAMS.focal = focal(height);
		composite(kind == SHATTER);
		if (done) finish();
	}

	/** Window rectangle in framebuffer pixels. */
	private static void setRect(ClickGuiScreen screen) {
		screen.windowRect(RECT);
		float s = scale();
		PARAMS.rect(RECT[0] * s, RECT[1] * s, RECT[2] * s, RECT[3] * s);
	}

	private static float scale() {
		return (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
	}

	/** The game camera's focal length in pixels for a screen height pixels high: the shards fall in its perspective. */
	private static float focal(float height) {
		int fov = MinecraftClient.getInstance().options.getFov().getValue();
		double angle = Math.toRadians(Math.max(50, Math.min(90, fov)));
		return (float) (height / 2.0 / Math.tan(angle / 2.0));
	}

	private static float smoothstep(float a, float b, float x) {
		float t = Anim.clamp01((x - a) / (b - a));
		return t * t * (3f - 2f * t);
	}

	/** The fullscreen transition pass, then (shatter) the shards over it. */
	private static void composite(boolean shards) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Window window = mc.getWindow();
		PARAMS.screen(window.getFramebufferWidth(), window.getFramebufferHeight());
		if (storage == null) storage = new DynamicUniformStorage<>("V1zir GUI transition UBO", UBO_SIZE, 4);
		GpuBufferSlice params = storage.write(PARAMS);
		GpuTextureView capture = GuiCapture.view();
		GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "V1zir GUI transition",
			mc.getFramebuffer().getColorAttachmentView(), OptionalInt.empty())) {
			pass.setPipeline(V1zirPipelines.GUI_TRANSITION);
			pass.bindTexture("Sampler0", capture, sampler);
			pass.setUniform("TransitionParams", params);
			pass.setVertexBuffer(0, Fullscreen.buffer());
			pass.draw(0, 3);
			if (shards && SHARDS.vertices() > 0) {
				pass.setPipeline(V1zirPipelines.GUI_SHARDS);
				pass.bindTexture("Sampler0", capture, sampler);
				pass.setUniform("TransitionParams", params);
				pass.setVertexBuffer(0, SHARDS.buffer());
				pass.draw(0, SHARDS.vertices());
			}
		}
	}

	/** TransitionParams (transition.glsl), rewritten in place every frame of an animation. */
	private static final class Params implements DynamicUniformStorage.Uploadable {
		float rx;
		float ry;
		float rw;
		float rh;
		float width;
		float height;
		float progress;
		float alpha;
		float scale;
		boolean window;
		float focal;
		float dim;
		float ox;
		float oy;
		float gravity;

		void rect(float x, float y, float w, float h) {
			rx = x;
			ry = y;
			rw = w;
			rh = h;
		}

		void screen(float w, float h) {
			width = Math.max(1f, w);
			height = Math.max(1f, h);
		}

		void anim(float progress, float alpha, float scale, boolean window) {
			this.progress = progress;
			this.alpha = alpha;
			this.scale = scale;
			this.window = window;
		}

		void origin(float x, float y) {
			ox = x;
			oy = y;
		}

		@Override
		public void write(ByteBuffer buffer) {
			Std140Builder.intoBuffer(buffer)
				.putVec4(rx, ry, rw, rh)
				.putVec4(width, height, 1f / width, 1f / height)
				.putVec4(progress, alpha, scale, window ? 1f : 0f)
				.putVec4(focal, dim, 0f, 0f)
				.putVec4(ox, oy, gravity, CRACK_TIME);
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
