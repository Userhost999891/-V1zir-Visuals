package dev.v1zir.visuals.render.world;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.V1zirPipelines;
import net.minecraft.client.gl.Framebuffer;

import java.nio.ByteBuffer;

/**
 * Places where the light of the world is bent: round a black hole, along the front of a blast (world_lens.fsh). They
 * are queued from {@link WorldEffect#render3D} and drawn before all other effects, over a copy of the frame as the
 * world left it; the copy is only made in frames that have one.
 */
public final class WorldLens {
	/** A hole's radius on its quad, as the 8 bits of a colour hold it: the quad reaches this much further than the hole. */
	private static final int HOLE = 46;
	private static final float REACH = 255f / HOLE;
	/** Where the front of a blast is on its quad. */
	private static final int FRONT = 191;

	private static final WorldEffectRenderer.Mesh MESH = new WorldEffectRenderer.Mesh();
	private static GpuTexture copy;
	private static GpuTextureView view;
	private static int width = -1;
	private static int height = -1;

	private WorldLens() {
	}

	/** A black hole of this radius (blocks): black inside, and the world around it bent. */
	public static void hole(double x, double y, double z, float radius, float strength) {
		if (radius <= 0.002f) return;
		quad(x, y, z, radius * REACH, 255 << 16 | HOLE << 8, strength);
	}

	/** The front of a blast, turned to the camera: a ring of this radius and width (blocks) that pushes what is behind it outwards. */
	public static void wave(double x, double y, double z, float radius, float width, float strength) {
		if (radius <= 0.002f || strength <= 0.004f) return;
		float reach = radius * 255f / FRONT;
		quad(x, y, z, reach, FRONT << 8 | Math.clamp(Math.round(width / reach * 255f), 1, 255), strength);
	}

	private static void quad(double x, double y, double z, float half, int rgb, float strength) {
		int argb = Math.clamp(Math.round(strength * 255f), 0, 255) << 24 | rgb;
		var r = WorldEffectRenderer.RIGHT;
		var u = WorldEffectRenderer.UP;
		for (int i = 0; i < 4; i++) {
			float a = i < 2 ? -1f : 1f, b = i == 0 || i == 3 ? 1f : -1f;
			MESH.vertex(x + (r.x * a + u.x * b) * half, y + (r.y * a + u.y * b) * half, z + (r.z * a + u.z * b) * half, a, b, argb);
		}
	}

	static void begin() {
		MESH.reset();
	}

	static boolean isEmpty() {
		return MESH.quads == 0;
	}

	/** Draws the frame's lenses (WorldEffectRenderer). */
	static void flush(GpuBufferSlice params) {
		// Vanilla renders into other targets for special frames (panorama screenshots): those stay as they are.
		if (MESH.quads == 0 || RenderSystem.outputColorTextureOverride != null) return;
		Framebuffer fb = V1zir.mc().getFramebuffer();
		int w = fb.textureWidth, h = fb.textureHeight;
		if (w <= 0 || h <= 0 || fb.getColorAttachment() == null) return;
		if (copy == null || w != width || h != height) {
			if (view != null) view.close();
			if (copy != null) copy.close();
			copy = RenderSystem.getDevice().createTexture("V1zir lens source", 15, TextureFormat.RGBA8, w, h, 1, 1);
			view = RenderSystem.getDevice().createTextureView(copy);
			width = w;
			height = h;
		}
		RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(fb.getColorAttachment(), copy, 0, 0, 0, 0, 0, w, h);
		ByteBuffer data = MESH.buffer;
		data.position(0).limit(MESH.quads * 4 * WorldEffectRenderer.Mesh.STRIDE);
		GpuBuffer vertices = V1zirPipelines.WORLD_LENS.getVertexFormat().uploadImmediateVertexBuffer(data);
		data.clear();
		var indices = RenderSystem.getSequentialBuffer(VertexFormat.DrawMode.QUADS);
		int count = MESH.quads * 6;
		GpuBuffer indexBuffer = indices.getIndexBuffer(count);
		try (RenderPass pass = WorldEffectRenderer.openPass(() -> "V1zir world lens")) {
			pass.setPipeline(V1zirPipelines.WORLD_LENS);
			pass.setUniform("WorldParams", params);
			pass.bindTexture("Sampler0", view, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
			pass.setVertexBuffer(0, vertices);
			pass.setIndexBuffer(indexBuffer, indices.getIndexType());
			pass.drawIndexed(0, 0, count, 1);
		}
	}
}
