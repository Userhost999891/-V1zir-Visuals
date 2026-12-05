package dev.v1zir.visuals.render.world;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.v1zir.visuals.render.V1zirPipelines;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Whole images on quads in the world (Window Screen's app window), smooth and with rounded corners (world_image.fsh).
 * Queue them from {@link WorldEffect#render3D}; WorldEffectRenderer draws them after the translucent and glowing
 * meshes (a frame behind an image shows round it), depth tested, one draw each.
 */
public final class WorldImages {
	/** POSITION_TEXTURE_COLOR, as the world meshes: position, UV0, colour. */
	private static final int STRIDE = 24;
	private static final List<GpuTextureView> VIEWS = new ArrayList<>();
	private static ByteBuffer buffer = MemoryUtil.memAlloc(STRIDE * 4 * 4);
	private static int count;

	private WorldImages() {
	}

	/**
	 * Queues an image on the quad of its four world corners (top left, bottom left, bottom right, top right), alpha
	 * its strength.
	 */
	public static void draw(GpuTextureView view, double[] corners, float alpha) {
		if (view == null || alpha <= 0f) return;
		if ((count + 1) * 4 * STRIDE > buffer.capacity()) buffer = MemoryUtil.memRealloc(buffer, buffer.capacity() * 2);
		int a = Math.min(255, Math.round(alpha * 255f));
		long p = MemoryUtil.memAddress(buffer) + (long) count * 4 * STRIDE;
		float[][] uv = {{0f, 0f}, {0f, 1f}, {1f, 1f}, {1f, 0f}};
		for (int i = 0; i < 4; i++) {
			long q = p + (long) i * STRIDE;
			MemoryUtil.memPutFloat(q, (float) (corners[i * 3] - WorldEffectRenderer.camX));
			MemoryUtil.memPutFloat(q + 4, (float) (corners[i * 3 + 1] - WorldEffectRenderer.camY));
			MemoryUtil.memPutFloat(q + 8, (float) (corners[i * 3 + 2] - WorldEffectRenderer.camZ));
			MemoryUtil.memPutFloat(q + 12, uv[i][0]);
			MemoryUtil.memPutFloat(q + 16, uv[i][1]);
			MemoryUtil.memPutByte(q + 20, (byte) 0xFF);
			MemoryUtil.memPutByte(q + 21, (byte) 0xFF);
			MemoryUtil.memPutByte(q + 22, (byte) 0xFF);
			MemoryUtil.memPutByte(q + 23, (byte) a);
		}
		VIEWS.add(view);
		count++;
	}

	static boolean isEmpty() {
		return count == 0;
	}

	/** Draws the frame's images (WorldEffectRenderer). */
	static void flush(GpuBufferSlice params) {
		if (count == 0) return;
		var indices = RenderSystem.getSequentialBuffer(VertexFormat.DrawMode.QUADS);
		GpuBuffer indexBuffer = indices.getIndexBuffer(6);
		for (int i = 0; i < count; i++) {
			buffer.position(i * 4 * STRIDE).limit((i + 1) * 4 * STRIDE);
			GpuBuffer vertices = V1zirPipelines.WORLD_IMAGE.getVertexFormat().uploadImmediateVertexBuffer(buffer.slice());
			try (RenderPass pass = WorldEffectRenderer.openPass(() -> "V1zir world images")) {
				pass.setPipeline(V1zirPipelines.WORLD_IMAGE);
				pass.setUniform("WorldParams", params);
				pass.bindTexture("Sampler0", VIEWS.get(i), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
				pass.setVertexBuffer(0, vertices);
				pass.setIndexBuffer(indexBuffer, indices.getIndexType());
				pass.drawIndexed(0, 0, 6, 1);
			}
		}
		buffer.clear();
		VIEWS.clear();
		count = 0;
	}
}
