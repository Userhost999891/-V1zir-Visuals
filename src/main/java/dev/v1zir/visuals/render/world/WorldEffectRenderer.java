package dev.v1zir.visuals.render.world;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.AntiCrashModule;
import dev.v1zir.visuals.render.V1zirPipelines;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;

/**
 * Immediate renderer for the 3D effects. Geometry is built camera-relative into two batches
 * (additive glow and alpha blended) and drawn right after the world, depth tested against it, then
 * the same two kinds of batches that show through walls (ESP, chams), all of it over the places where
 * {@link WorldLens} bends the world; {@link WorldSprites} come next and {@link WorldText} strings queued by the effects last, on top.
 */
public final class WorldEffectRenderer {
	private static final int UBO_SIZE = new Std140SizeCalculator().putMat4f().putMat4f().putVec4().get();
	private static final Matrix4f VIEW = new Matrix4f();
	private static final Matrix4f PROJECTION = new Matrix4f();
	private static final Mesh GLOW = new Mesh();
	private static final Mesh TRANSLUCENT = new Mesh();
	private static final Mesh GLOW_THROUGH = new Mesh();
	private static final Mesh TRANSLUCENT_THROUGH = new Mesh();
	private static DynamicUniformStorage<WorldData> storage;
	/** Counts rendered world frames, so geometry collected while the world renders knows when a new frame began. */
	private static int frame;

	/** Camera position of the frame being rendered; vertices are relative to it. */
	public static double camX;
	public static double camY;
	public static double camZ;
	/** World-space camera right and up vectors, for billboards. */
	public static final Vector3f RIGHT = new Vector3f();
	public static final Vector3f UP = new Vector3f();
	private static final WorldData DATA = new WorldData();
	private static final float DEFAULT_TAN = (float) Math.tan(Math.toRadians(35.0));

	private WorldEffectRenderer() {
	}

	public static void flip() {
		if (storage != null) storage.clear();
	}

	public static void captureMatrices(Matrix4f view, Matrix4f projection) {
		VIEW.set(view);
		PROJECTION.set(projection);
		frame++;
	}

	public static int frame() {
		return frame;
	}

	/** View (camera rotation) and projection of the last world frame, for projecting points to the screen. */
	public static Matrix4fc view() {
		return VIEW;
	}

	public static Matrix4fc projection() {
		return PROJECTION;
	}

	/** How much narrower than the default 70 degrees this frame's field of view is (1 when wider). */
	public static float zoom() {
		return Math.max(1f, PROJECTION.m11() * DEFAULT_TAN);
	}

	public static Mesh glow() {
		return GLOW;
	}

	public static Mesh translucent() {
		return TRANSLUCENT;
	}

	/** Additive quads that are not hidden by the world (seen through walls). */
	public static Mesh glowThrough() {
		return GLOW_THROUGH;
	}

	/** Alpha blended quads that are not hidden by the world. */
	public static Mesh translucentThrough() {
		return TRANSLUCENT_THROUGH;
	}

	/** Called after the world has been rendered (WorldRendererMixin). */
	public static void render(float tickDelta) {
		MinecraftClient mc = V1zir.mc();
		if (mc.world == null || mc.player == null) return;
		Module[] effects = ModuleManager.worldEffects();
		boolean any = false;
		for (Module module : effects) {
			if (module.isEnabled()) {
				any = true;
				break;
			}
		}
		if (!any) return;

		Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
		camX = cam.x;
		camY = cam.y;
		camZ = cam.z;
		RIGHT.set(VIEW.m00(), VIEW.m10(), VIEW.m20()).normalize();
		UP.set(VIEW.m01(), VIEW.m11(), VIEW.m21()).normalize();

		GLOW.reset();
		TRANSLUCENT.reset();
		GLOW_THROUGH.reset();
		TRANSLUCENT_THROUGH.reset();
		WorldLens.begin();
		WorldText.begin();
		for (Module module : effects) {
			if (module.isEnabled()) {
				try {
					((WorldEffect) module).render3D(tickDelta);
				} catch (RuntimeException | LinkageError | StackOverflowError e) {
					AntiCrashModule.moduleFailed(module, "drawing", e);
					module.setEnabled(false, false);
				}
			}
		}
		if (GLOW.quads == 0 && TRANSLUCENT.quads == 0 && GLOW_THROUGH.quads == 0 && TRANSLUCENT_THROUGH.quads == 0
			&& WorldLens.isEmpty() && WorldSprites.isEmpty() && WorldText.isEmpty() && WorldImages.isEmpty()) return;

		if (storage == null) storage = new DynamicUniformStorage<>("V1zir world effects UBO", UBO_SIZE, 4);
		DATA.time = V1zir.time();
		DATA.cameraHeight = (float) (camY - Math.floor(camY / 64.0) * 64.0);
		DATA.frameHeight = mc.getFramebuffer().textureHeight;
		GpuBufferSlice params = storage.write(DATA);
		WorldLens.flush(params);
		draw(V1zirPipelines.WORLD_TRANSLUCENT, TRANSLUCENT, params);
		draw(V1zirPipelines.WORLD_GLOW, GLOW, params);
		draw(V1zirPipelines.WORLD_TRANSLUCENT_SEE_THROUGH, TRANSLUCENT_THROUGH, params);
		draw(V1zirPipelines.WORLD_GLOW_SEE_THROUGH, GLOW_THROUGH, params);
		WorldImages.flush(params);
		WorldSprites.flush(params);
		WorldText.flush(params);
	}

	/** Opens a pass on the world's colour and depth targets, or on the overrides vanilla sets while it renders into other targets. */
	public static RenderPass openPass(Supplier<String> label) {
		MinecraftClient mc = V1zir.mc();
		GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : mc.getFramebuffer().getColorAttachmentView();
		GpuTextureView depth = RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : mc.getFramebuffer().getDepthAttachmentView();
		return RenderSystem.getDevice().createCommandEncoder().createRenderPass(label, color, OptionalInt.empty(), depth, OptionalDouble.empty());
	}

	private static void draw(RenderPipeline pipeline, Mesh mesh, GpuBufferSlice params) {
		if (mesh.quads == 0) return;
		ByteBuffer data = mesh.buffer;
		data.position(0).limit(mesh.quads * 4 * Mesh.STRIDE);
		GpuBuffer vertices = pipeline.getVertexFormat().uploadImmediateVertexBuffer(data);
		data.clear();
		var indices = RenderSystem.getSequentialBuffer(VertexFormat.DrawMode.QUADS);
		int indexCount = mesh.quads * 6;
		GpuBuffer indexBuffer = indices.getIndexBuffer(indexCount);
		try (RenderPass pass = openPass(() -> "V1zir world effects")) {
			pass.setPipeline(pipeline);
			pass.setUniform("WorldParams", params);
			pass.setVertexBuffer(0, vertices);
			pass.setIndexBuffer(indexBuffer, indices.getIndexType());
			pass.drawIndexed(0, 0, indexCount, 1);
		}
	}

	/** Camera-relative quad builder (POSITION_TEXTURE_COLOR, 24 bytes per vertex). */
	public static final class Mesh {
		static final int STRIDE = 24;
		ByteBuffer buffer = MemoryUtil.memAlloc(STRIDE * 4 * 1024);
		int quads;
		private int vertices;

		void reset() {
			quads = 0;
			vertices = 0;
		}

		/** Adds one vertex at world position (x, y, z). Four vertices make a quad. */
		public Mesh vertex(double x, double y, double z, float u, float v, int argb) {
			return relative((float) (x - camX), (float) (y - camY), (float) (z - camZ), u, v, argb);
		}

		/** Adds one vertex at (x, y, z) relative to the camera, as entity models are rendered. */
		public Mesh relative(float x, float y, float z, float u, float v, int argb) {
			int needed = (vertices + 1) * STRIDE;
			if (needed > buffer.capacity()) {
				ByteBuffer bigger = MemoryUtil.memAlloc(buffer.capacity() * 2);
				MemoryUtil.memCopy(MemoryUtil.memAddress(buffer), MemoryUtil.memAddress(bigger), (long) vertices * STRIDE);
				MemoryUtil.memFree(buffer);
				buffer = bigger;
			}
			long p = MemoryUtil.memAddress(buffer) + (long) vertices * STRIDE;
			MemoryUtil.memPutFloat(p, x);
			MemoryUtil.memPutFloat(p + 4, y);
			MemoryUtil.memPutFloat(p + 8, z);
			MemoryUtil.memPutFloat(p + 12, u);
			MemoryUtil.memPutFloat(p + 16, v);
			MemoryUtil.memPutByte(p + 20, (byte) (argb >> 16 & 0xFF));
			MemoryUtil.memPutByte(p + 21, (byte) (argb >> 8 & 0xFF));
			MemoryUtil.memPutByte(p + 22, (byte) (argb & 0xFF));
			MemoryUtil.memPutByte(p + 23, (byte) (argb >>> 24));
			vertices++;
			if (vertices % 4 == 0) quads = vertices / 4;
			return this;
		}

		/** Camera facing glowing orb (radial falloff in the shader). */
		public void orb(double x, double y, double z, float size, int argb) {
			float rx = RIGHT.x * size;
			float ry = RIGHT.y * size;
			float rz = RIGHT.z * size;
			float ux = UP.x * size;
			float uy = UP.y * size;
			float uz = UP.z * size;
			vertex(x - rx + ux, y - ry + uy, z - rz + uz, -1f, 2f, argb);
			vertex(x - rx - ux, y - ry - uy, z - rz - uz, -1f, 4f, argb);
			vertex(x + rx - ux, y + ry - uy, z + rz - uz, 1f, 4f, argb);
			vertex(x + rx + ux, y + ry + uy, z + rz + uz, 1f, 2f, argb);
		}
	}

	/** One reused block: write() copies it into the buffer right away, so nothing is allocated per frame. */
	private static final class WorldData implements DynamicUniformStorage.Uploadable {
		float time;
		/** Camera height modulo 64 blocks (patterns fixed in the world) and the frame's height in pixels (patterns fixed on screen). */
		float cameraHeight;
		float frameHeight;

		@Override
		public void write(ByteBuffer buffer) {
			Std140Builder.intoBuffer(buffer).putMat4f(PROJECTION).putMat4f(VIEW).putVec4(time, cameraHeight, frameHeight, 0f);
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
