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
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.Fullscreen;
import dev.v1zir.visuals.render.GuiCapture;
import dev.v1zir.visuals.render.V1zirPipelines;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;
import org.jetbrains.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

/**
 * The click GUI window drawn in 3D, and its close animations. The window is drawn into {@link GuiCapture} and composited
 * after the frame's GUI (GuiRendererMixin calls {@link #afterGui}):
 * <ul>
 *   <li>3D window: while the GUI is open, the window is a pane of glass floating in the world in front of you
 *   ({@link FloatingWindow}). It flies in, hovers, swings as it is dragged, and flies off as the GUI closes.</li>
 *   <li>Fade out and Shatter (the glass cracks from the cursor, splits into shards that tumble and fall in
 *   perspective).</li>
 * </ul>
 * The close animations play after the screen has closed, from a snapshot of its last frame, so the game takes input
 * again at once. Nothing runs while no animation plays; a failure turns the animations off for the session instead of
 * the GUI.
 */
public final class WindowTransition {
	private static final int FLOAT = 1;
	private static final int FADE = 2;
	private static final int SHATTER = 3;
	private static final int FLY = 4;
	private static final int MODE_WARP = 0;
	private static final int MODE_FADE = 1;
	private static final int MODE_BACKDROP = 2;
	/** Seconds the cracks take to run across the window before the shards let go. */
	private static final float CRACK_TIME = 0.13f;
	private static final float SHATTER_TIME = 1.6f;
	/** Seconds the 3D window takes to fly off. */
	private static final float FLY_TIME = 0.42f;
	private static final int UBO_SIZE = new Std140SizeCalculator().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4()
		.putVec4().putVec4().putVec4().get();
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
	/** The pane of the open GUI (FLOAT) or of the one flying off (FLY). */
	@Nullable
	private static FloatingWindow body;
	private static boolean captured;
	private static boolean drawnThisFrame;
	private static int mouseX;
	private static int mouseY;
	private static float backdropDim;
	private static boolean backdropBlur;
	private static DynamicUniformStorage<Params> storage;

	private WindowTransition() {
	}

	public static void flip() {
		if (storage != null) storage.clear();
	}

	/** Whether the window can be drawn in 3D (false after a failure, for the rest of the session). */
	static boolean available() {
		return !broken;
	}

	/** The pane flying off as a GUI closes, if one is: a GUI opening now comes back from where it is. */
	@Nullable
	static FloatingWindow flying() {
		return kind == FLY ? body : null;
	}

	/**
	 * Where the open screen draws its window this frame to have it shown as the 3D pane, or null to draw it directly
	 * (the 3D window failed).
	 */
	@Nullable
	static DrawContext floatTarget(FloatingWindow window, int mx, int my) {
		if (broken) return null;
		try {
			if (kind != FLOAT) finish();
			kind = FLOAT;
			body = window;
			DrawContext ctx = GuiCapture.begin(mx, my);
			drawnThisFrame = true;
			return ctx;
		} catch (RuntimeException | LinkageError e) {
			fail(e);
			return null;
		}
	}

	/**
	 * Plays a close animation of the screen that is closing now. dim is the backdrop's darkening (0 when the
	 * GUI did not dim the world), blur whether the backdrop was the blurred world.
	 */
	static void close(ClickGuiScreen screen, String animation, int mx, int my, float animationSpeed, float dim, boolean blur) {
		if (broken) return;
		finish();
		kind = ClickGuiModule.CLOSE_SHATTER.equals(animation) ? SHATTER : ClickGuiModule.CLOSE_WINDOW.equals(animation) ? FLY : FADE;
		closing = screen;
		if (kind == FLY) {
			body = screen.body();
			if (!body.placed()) {
				// The GUI opened without the 3D window (the Normal open): the pane starts from where the window stands.
				screen.windowRect(RECT);
				float s = scale();
				body.update(RECT[0] * s, RECT[1] * s, RECT[2] * s, RECT[3] * s, mx * s, my * s, false, false, animationSpeed);
			}
			body.beginAway();
		}
		captured = false;
		speed = animationSpeed;
		mouseX = mx;
		mouseY = my;
		backdropDim = dim;
		backdropBlur = blur;
		startedAt = System.nanoTime();
		progress = new Anim(0f, 9f * speed);
	}

	/** Stops whatever plays (a new GUI opening, or the end of an animation). */
	static void finish() {
		kind = 0;
		closing = null;
		body = null;
		drawnThisFrame = false;
		SHARDS.close();
	}

	/** Close animations show the blurred world behind the window, so the blur keeps running while they play. */
	public static boolean wantsBlur() {
		return kind > FLOAT && (backdropBlur || !captured);
	}

	/** Composites the running animation over the frame's GUI. */
	public static void afterGui(GpuBufferSlice fog) {
		if (kind == 0) return;
		try {
			if (kind == FLOAT) afterFloat(fog);
			else afterClose(fog);
		} catch (RuntimeException | LinkageError e) {
			fail(e);
		}
	}

	private static void fail(Throwable e) {
		V1zir.LOGGER.error("Click GUI 3D window failed, the animations are off until restart", e);
		broken = true;
		finish();
	}

	private static void afterFloat(GpuBufferSlice fog) {
		if (!drawnThisFrame) {
			// The screen went away (or was replaced) without drawing.
			finish();
			return;
		}
		drawnThisFrame = false;
		GuiCapture.render(fog);
		ClickGuiScreen screen = MinecraftClient.getInstance().currentScreen instanceof ClickGuiScreen s ? s : null;
		FloatingWindow window = body;
		if (screen == null || window == null) {
			finish();
			return;
		}
		setRect(screen);
		PARAMS.anim(0f, window.opacity * window.alpha, MODE_WARP, 1f);
		pane(window);
		PARAMS.backdrop(0f, false, 0f);
		composite(false);
	}

	private static void afterClose(GpuBufferSlice fog) {
		if (!captured) {
			// The snapshot: the closed screen draws its window one last time, into the capture (without its shadow when
			// the pane's own is drawn).
			captured = true;
			ClickGuiScreen screen = closing;
			closing = null;
			DrawContext ctx = GuiCapture.begin(mouseX, mouseY);
			screen.drawWindow(ctx, mouseX, mouseY, 1f, 1f, 0f, kind != FLY);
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
		PARAMS.shape(PARAMS.radius, focal(height));
		PARAMS.noPane();
		boolean done;
		switch (kind) {
			case FADE -> {
				float p = progress.target(1f).get();
				PARAMS.anim(p, 1f - p, MODE_FADE, 1f - 0.035f * p);
				PARAMS.backdrop(1f - p, backdropBlur, backdropDim);
				done = p >= 0.98f;
			}
			case FLY -> {
				float p = Math.min(1f, (System.nanoTime() - startedAt) / 1.0e9f * speed / FLY_TIME);
				FloatingWindow window = body;
				window.away(p);
				PARAMS.anim(p, window.opacity * window.alpha, MODE_WARP, 1f);
				pane(window);
				PARAMS.backdrop(1f - smoothstep(0f, 1f, p), backdropBlur, backdropDim);
				done = p >= 1f;
			}
			default -> {
				float t = (System.nanoTime() - startedAt) / 1.0e9f * speed;
				PARAMS.anim(t, 1f, MODE_BACKDROP, 1f);
				PARAMS.backdrop(1f - smoothstep(0.1f, 0.9f, t), backdropBlur, backdropDim);
				PARAMS.gravity = height * 2.6f;
				done = t >= SHATTER_TIME;
			}
		}
		composite(kind == SHATTER);
		if (done) finish();
	}

	/** The pane's pose, edge, sheen and shadow for the shader. */
	private static void pane(FloatingWindow window) {
		PARAMS.shape(PARAMS.radius, (float) window.focal);
		PARAMS.center((float) window.center[0], (float) window.center[1], (float) window.center[2], (float) window.thickness);
		PARAMS.axes(window.across, window.down);
		boolean glass = Ui.glass();
		float s = scale();
		float lift = (float) window.lift();
		PARAMS.sheen = glass ? 0.07f : 0.045f;
		PARAMS.sharp = true;
		PARAMS.drop((6f + 9f * lift) * s, (11f + 10f * lift) * s, (glass ? 0.24f : 0.34f) + 0.1f * lift);
		int edge = glass ? ColorUtil.lerp(0xFF9AA1B2, Theme.accent(), 0.3f) : ColorUtil.lerp(0xFF2C2D34, Theme.accent(), 0.22f);
		PARAMS.edge(edge, 0.96f);
	}

	/** Window rectangle in framebuffer pixels, and its corner radius. */
	private static void setRect(ClickGuiScreen screen) {
		screen.windowRect(RECT);
		float s = scale();
		PARAMS.rect(RECT[0] * s, RECT[1] * s, RECT[2] * s, RECT[3] * s);
		PARAMS.radius = Ui.RADIUS * RECT[4] * s;
	}

	private static float scale() {
		return (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
	}

	/** The game camera's focal length in pixels for a screen height pixels high, as FloatingWindow takes it. */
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
		GpuTextureView blur = PARAMS.blur && BackdropBlur.view() != null ? BackdropBlur.view() : capture;
		GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "V1zir GUI transition",
			mc.getFramebuffer().getColorAttachmentView(), OptionalInt.empty())) {
			pass.setPipeline(V1zirPipelines.GUI_TRANSITION);
			pass.bindTexture("Sampler0", capture, sampler);
			pass.bindTexture("Sampler1", blur, sampler);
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
		float mode;
		float scale;
		float radius;
		float focal;
		float backdrop;
		boolean blur;
		float dim;
		float ox;
		float oy;
		float gravity;
		float cx;
		float cy;
		float cz;
		float thickness;
		final float[] across = {1f, 0f, 0f};
		final float[] down = {0f, 1f, 0f};
		float sheen;
		boolean sharp;
		float drop;
		float soft;
		float shade;
		float edgeR;
		float edgeG;
		float edgeB;
		float edgeA;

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

		void anim(float progress, float alpha, int mode, float scale) {
			this.progress = progress;
			this.alpha = alpha;
			this.mode = mode;
			this.scale = scale;
		}

		void shape(float radius, float focal) {
			this.radius = radius;
			this.focal = focal;
		}

		void backdrop(float opacity, boolean blur, float dim) {
			this.backdrop = opacity;
			this.blur = blur;
			this.dim = dim;
		}

		void origin(float x, float y) {
			ox = x;
			oy = y;
		}

		void center(float x, float y, float z, float thickness) {
			cx = x;
			cy = y;
			cz = z;
			this.thickness = thickness;
		}

		void axes(double[] across, double[] down) {
			for (int i = 0; i < 3; i++) {
				this.across[i] = (float) across[i];
				this.down[i] = (float) down[i];
			}
		}

		void drop(float drop, float soft, float shade) {
			this.drop = drop;
			this.soft = soft;
			this.shade = shade;
		}

		void edge(int color, float opacity) {
			edgeR = (color >> 16 & 0xFF) / 255f;
			edgeG = (color >> 8 & 0xFF) / 255f;
			edgeB = (color & 0xFF) / 255f;
			edgeA = opacity;
		}

		/** No 3D pane this frame (fade and shatter). */
		void noPane() {
			center(0f, 0f, focal, 0f);
			for (int i = 0; i < 3; i++) {
				across[i] = i == 0 ? 1f : 0f;
				down[i] = i == 1 ? 1f : 0f;
			}
			sheen = 0f;
			sharp = false;
			drop(0f, 1f, 0f);
			edgeA = 0f;
		}

		@Override
		public void write(ByteBuffer buffer) {
			Std140Builder.intoBuffer(buffer)
				.putVec4(rx, ry, rw, rh)
				.putVec4(width, height, 1f / width, 1f / height)
				.putVec4(progress, alpha, mode, scale)
				.putVec4(radius, focal, 0f, 0f)
				.putVec4(backdrop, blur ? 1f : 0f, dim, 0f)
				.putVec4(ox, oy, gravity, CRACK_TIME)
				.putVec4(cx, cy, cz, thickness)
				.putVec4(across[0], across[1], across[2], sheen)
				.putVec4(down[0], down[1], down[2], sharp ? 1f : 0f)
				.putVec4(drop, soft, shade, 0f)
				.putVec4(edgeR, edgeG, edgeB, edgeA);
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
