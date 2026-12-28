package dev.v1zir.visuals.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.OptionalInt;

/**
 * Kill Effects' Frag scan: from each kill a shell of light grows over the world as far as the view reaches, a bright
 * front with the light falling off behind it and scan lines in it, followed by a faster second wave. Drawn over the
 * finished world from its depth buffer, added onto the frame.
 * <p>
 * Ported from bkclient's FragScanRenderer (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): its waves, their timing, growth, width, sharpness and colours. Changes: the shader is this
 * mod's own (bkclient's was not in its source), drawn through this mod's pipelines, and the waves come up as they grow.
 */
public final class FragScan {
	private static final int MAX_WAVES = 4;
	private static final float DURATION = 6.4f;
	private static final int SIZE = new Std140SizeCalculator().putMat4f().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().get();
	private static final ArrayDeque<Wave> WAVES = new ArrayDeque<>();
	private static final Data DATA = new Data();
	private static final Matrix4f INVERSE = new Matrix4f();
	private static DynamicUniformStorage<Data> storage;
	private static boolean broken;

	private FragScan() {
	}

	private record Wave(Vec3d center, long started, float speed, int accent) {
	}

	/** A new wave from the position (the dead body's eyes), at a speed (1 is bkclient's), in the accent colour. */
	public static void ping(Vec3d center, float speed, int accent) {
		if (broken) return;
		while (WAVES.size() >= MAX_WAVES) WAVES.removeFirst();
		WAVES.addLast(new Wave(center, System.nanoTime(), MathHelper.clamp(speed, 0.25f, 2f), accent));
	}

	public static void clear() {
		WAVES.clear();
	}

	public static void flip() {
		if (storage != null) storage.clear();
	}

	/** After the world is drawn, before the 3D effects (WorldRendererMixin). */
	public static void render() {
		if (WAVES.isEmpty() || broken || RenderSystem.outputColorTextureOverride != null) return;
		MinecraftClient mc = V1zir.mc();
		if (mc.world == null) {
			WAVES.clear();
			return;
		}
		long now = System.nanoTime();
		for (Iterator<Wave> it = WAVES.iterator(); it.hasNext(); ) {
			Wave wave = it.next();
			if ((now - wave.started) / 1.0e9f >= duration(wave)) it.remove();
		}
		if (WAVES.isEmpty()) return;
		try {
			Framebuffer fb = mc.getFramebuffer();
			if (storage == null) storage = new DynamicUniformStorage<>("V1zir frag scan UBO", SIZE, 8);
			INVERSE.set(WorldEffectRenderer.projection()).mul(WorldEffectRenderer.view()).invert();
			float view = Math.max(96f, (mc.options.getViewDistance().getValue() + 1) * 16f);
			for (Wave wave : WAVES) {
				float total = duration(wave);
				float seconds = (now - wave.started) / 1.0e9f;
				float progress = MathHelper.clamp(seconds / total, 0f, 1f);
				int a = wave.accent;
				float x = (float) (wave.center.x - WorldEffectRenderer.camX);
				float y = (float) (wave.center.y - WorldEffectRenderer.camY);
				float z = (float) (wave.center.z - WorldEffectRenderer.camZ);
				// The main wave: as wide as it is far, sharp, fading in and out.
				float radius = 1f + (view - 1f) * quintOut(progress);
				// Close to where it starts it would only be glare.
				float strength = Math.min(triangle(1f - progress) * 1.75f, 1f) * far(radius);
				draw(fb, x, y, z, radius, radius, 30f, 0f, lighten(a, 0.45f), lighten(a, 0.18f), darken(a, 0.18f), lighten(a, 0.6f),
					strength, strength, strength, strength);
				// The second, faster wave.
				float flickProgress = MathHelper.clamp(seconds / (total * 0.5f), 0f, 1f);
				if (flickProgress < 1f) {
					float flickRadius = 1f + (view - 1f) * expoInOut(flickProgress);
					float flickAlpha = 1f - flickProgress;
					float flickWave = Math.min(triangle(flickAlpha) * 2f, 1f);
					float near = far(flickRadius);
					draw(fb, x, y, z, flickRadius, flickRadius / 1.5f, 40f, 1f, lighten(a, 0.7f), mix(a, 0xFFFFFFFF, 0.28f), darken(a, 0.08f),
						darken(a, 0.35f), flickAlpha * near, flickWave * near, flickWave * near, flickWave * near);
				}
			}
		} catch (RuntimeException e) {
			V1zir.LOGGER.error("Frag scan failed, turning it off", e);
			broken = true;
			WAVES.clear();
		}
	}

	private static float duration(Wave wave) {
		return Math.max(0.28f, DURATION / wave.speed);
	}

	private static void draw(Framebuffer fb, float x, float y, float z, float radius, float width, float sharpness, float flick,
							 int outer, int mid, int inner, int scan, float outerK, float midK, float innerK, float scanK) {
		DATA.inverse.set(INVERSE);
		DATA.set(0, x, y, z, 0f);
		DATA.set(1, radius, width, sharpness, flick);
		DATA.color(2, outer, outerK);
		DATA.color(3, mid, midK);
		DATA.color(4, inner, innerK);
		DATA.color(5, scan, scanK);
		GpuBufferSlice params = storage.write(DATA);
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "V1zir frag scan", fb.getColorAttachmentView(), OptionalInt.empty())) {
			pass.setPipeline(V1zirPipelines.FRAG_SCAN);
			pass.bindTexture("Sampler0", fb.getDepthAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
			pass.setUniform("FragParams", params);
			pass.setVertexBuffer(0, Fullscreen.buffer());
			pass.draw(0, 3);
		}
	}

	/** How much of a wave shows at this radius: little at first, all of it 14 blocks out. */
	private static float far(float radius) {
		float f = MathHelper.clamp((radius - 1.5f) / 12.5f, 0f, 1f);
		return f * (2f - f);
	}

	private static float triangle(float value) {
		float f = MathHelper.clamp(value, 0f, 1f);
		return f > 0.5f ? (1f - f) * 2f : f * 2f;
	}

	private static float quintOut(float value) {
		float t = 1f - MathHelper.clamp(value, 0f, 1f);
		return 1f - t * t * t * t * t;
	}

	private static float expoInOut(float value) {
		float t = MathHelper.clamp(value, 0f, 1f);
		if (t <= 0f) return 0f;
		if (t >= 1f) return 1f;
		return t < 0.5f ? (float) Math.pow(2.0, 20.0 * t - 10.0) / 2f : (2f - (float) Math.pow(2.0, -20.0 * t + 10.0)) / 2f;
	}

	private static int lighten(int argb, float t) {
		int r = argb >> 16 & 0xFF, g = argb >> 8 & 0xFF, b = argb & 0xFF;
		return 0xFF000000 | Math.round(r + (255 - r) * t) << 16 | Math.round(g + (255 - g) * t) << 8 | Math.round(b + (255 - b) * t);
	}

	private static int darken(int argb, float amount) {
		float f = 1f - amount;
		return 0xFF000000 | Math.round((argb >> 16 & 0xFF) * f) << 16 | Math.round((argb >> 8 & 0xFF) * f) << 8 | Math.round((argb & 0xFF) * f);
	}

	private static int mix(int from, int to, float t) {
		int r = Math.round((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * t);
		int g = Math.round((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * t);
		int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	/** One reused block: write() copies it into the buffer right away. */
	private static final class Data implements DynamicUniformStorage.Uploadable {
		final Matrix4f inverse = new Matrix4f();
		final float[] v = new float[24];

		void set(int i, float x, float y, float z, float w) {
			v[i * 4] = x;
			v[i * 4 + 1] = y;
			v[i * 4 + 2] = z;
			v[i * 4 + 3] = w;
		}

		/** A colour as linear-ish 0 to 1 channels, times k (bkclient's scaleColor). */
		void color(int i, int argb, float k) {
			float f = MathHelper.clamp(k, 0f, 1f);
			set(i, (argb >> 16 & 0xFF) / 255f * f, (argb >> 8 & 0xFF) / 255f * f, (argb & 0xFF) / 255f * f, 1f);
		}

		@Override
		public void write(ByteBuffer buffer) {
			Std140Builder b = Std140Builder.intoBuffer(buffer).putMat4f(inverse);
			for (int i = 0; i < 6; i++) b.putVec4(v[i * 4], v[i * 4 + 1], v[i * 4 + 2], v[i * 4 + 3]);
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
