package dev.v1zir.visuals.render.sky;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.v1zir.visuals.render.Fullscreen;
import dev.v1zir.visuals.render.V1zirPipelines;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gl.GpuSampler;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.OptionalInt;

/**
 * Caches the world sky in two hemispherical octahedral panoramas, one above and one below the
 * horizon. The sky shader no longer runs for every screen pixel every frame: the panoramas are
 * rebuilt a few rows at a time, a whole build every refresh period, and the screen pass only
 * samples them, crossfading between the last two complete builds so the slow sky animation stays
 * smooth. The cost no longer depends on the screen resolution or the preset's complexity per
 * frame, and the sky cannot shimmer while the camera turns because it lives in world directions.
 */
public final class SkyCache {
	/** Panorama sizes: about 0.06 degrees per texel above the horizon, where the detail is. */
	private static final int UPPER = 1536;
	private static final int LOWER = 512;
	private static final long TEXELS = (long) UPPER * UPPER + (long) LOWER * LOWER;
	private static final int UBO_SIZE = new Std140SizeCalculator().putVec4().get();
	/**
	 * At most this many texels per frame: at low frame rates the refresh slows down instead of each
	 * frame doing more work, so a slow frame never makes the next one slower.
	 */
	private static final float MAX_STEP = 110_000f / TEXELS;
	/**
	 * Weight of a new build against the previous one. Every build samples slightly different
	 * sub-texel directions, so blending them supersamples the sky and averages raymarch noise away.
	 */
	private static final float ACCUMULATE = 0.35f;
	/**
	 * Presets with volumetric clouds cost a few times more per texel than the others: they build
	 * this fraction of the texels per frame (a slower refresh, about a second and a half, instead of
	 * slower frames; the clouds drift slowly and the crossfade hides it).
	 */
	private static final float CLOUD_WEIGHT = 0.25f;
	private static final float AURORA_WEIGHT = 0.85f;
	/**
	 * A rebuild after a settings change or time jump runs this many times faster than a refresh,
	 * but only while frames are fast (under RUSH_DT): a slow machine has no headroom for it and
	 * rebuilds at the normal rate instead.
	 */
	private static final float RUSH = 4f;
	private static final float RUSH_DT = 1f / 45f;
	/** A build's rows are drawn no more often than this: 120 times a second. */
	private static final long BATCH_NANOS = 8_300_000L;
	/** A sun that moved more than this since the last frame (a /time set, a night slept through) rebuilds the cache at once. */
	private static final float JUMP_COS = (float) Math.cos(Math.toRadians(2.0));

	private static final Panorama[] upper = new Panorama[3];
	private static final Panorama[] lower = new Panorama[3];
	private static final SkyUniforms.Data building = new SkyUniforms.Data();
	private static final float[] signature = new float[17];
	private static final float[] built = new float[17];
	private static int previous = 0;
	private static int current = 1;
	private static int next = 2;
	private static boolean valid;
	private static boolean previousValid;
	/** How far the build under way should be by now, and how far its rows are really drawn (nothing shows them before its end). */
	private static float progress;
	private static float drawn;
	private static long drawnAt;
	private static int builds;
	private static float jitterX;
	private static float jitterY;
	private static float buildWeight = 1f;
	private static boolean rush;
	private static long lastNanos;
	private static DynamicUniformStorage<CacheData> storage;
	/** Counts the frames, and the frame the cache last drew the sky in. */
	private static long frame;
	private static long drawnFrame = -1L;
	/** The sun of the last frame the cache drew: a skip in time moves it far at once, its own course only a little. */
	private static float lastSunX, lastSunY, lastSunZ;

	private SkyCache() {
	}

	public static void flip() {
		if (storage != null) storage.clear();
		frame++;
	}

	/**
	 * The newest complete panorama of the sky above the horizon, when this frame's sky was drawn from the cache; null
	 * otherwise. Directions map to it as vHemiOctEncode does (sky_cache.glsl). Reflections look the sky up in it.
	 */
	public static GpuTextureView upperSky() {
		return drawnFrame == frame && valid && upper[current] != null ? upper[current].view : null;
	}

	/**
	 * Advances the panorama build and draws the sky into the target.
	 *
	 * @param data   this frame's sky parameters (the build snapshots them at its start)
	 * @param params the same parameters already uploaded, for the screen pass
	 * @param period seconds one complete panorama build takes
	 * @param idle   the sky can hardly be seen (no sky light at the camera): the panorama is drawn but not refreshed
	 */
	public static void render(SkyUniforms.Data data, GpuBufferSlice params, GpuTextureView target, float period, boolean idle) {
		ensureTextures();
		sign(data, signature);
		// Not in use until now (the sky was off, or a preset that is drawn per pixel) and set to something else since: what
		// it holds is a sky from before, which must not flash up on the way to the new one.
		if (drawnFrame < frame - 1L && !Arrays.equals(signature, built)) valid = false;
		drawnFrame = frame;
		if (storage == null) storage = new DynamicUniformStorage<>("V1zir sky cache UBO", UBO_SIZE, 4);
		long now = System.nanoTime();
		float dt = lastNanos == 0 ? 0f : Math.min((now - lastNanos) / 1.0e9f, 0.25f);
		lastNanos = now;

		boolean skipped = valid && skipped(data);
		lastSunX = data.sunDir.x;
		lastSunY = data.sunDir.y;
		lastSunZ = data.sunDir.z;
		if (valid && !skipped && (!Arrays.equals(signature, built) || data.moonDir.w != building.moonDir.w)) {
			// Settings changed (or the moon's phase): start a fresh build (no history) that runs a few
			// times faster than a refresh, spread over frames instead of one long hitch, while the
			// old sky stays on screen; it then crossfades in like any other build.
			// The crossfade restarts too, so hold the newest complete build instead of jumping back.
			System.arraycopy(signature, 0, built, 0, built.length);
			startBuild(data);
			buildWeight = 1f;
			rush = true;
			previousValid = false;
		}
		if (!valid || skipped) {
			// Nothing is cached yet, or the time was set: the cached sky is of another time of day.
			// Build the current panorama in full right now and start the next one from here. A build
			// spread over frames would show the old sky meanwhile, at a low frame rate for many seconds,
			// and Wet World's puddles would mirror it.
			GpuBufferSlice snapshot = SkyUniforms.write(data);
			jitterX = 0f;
			jitterY = 0f;
			buildWeight = 1f;
			buildRows(current, previous, snapshot, 0f, 1f);
			System.arraycopy(signature, 0, built, 0, built.length);
			valid = true;
			previousValid = false;
			rush = false;
			startBuild(data);
		} else if (!idle) {
			boolean hurry = rush && dt < RUSH_DT;
			float maxStep = MAX_STEP * costWeight(data) * (hurry ? RUSH : 1f);
			float step = rush ? maxStep : Math.min(dt / Math.max(period, 0.05f), maxStep);
			progress = Math.min(1f, progress + step);
			// At hundreds of frames a second a row or two would be due in each: the rows of a few frames are drawn at once.
			if (progress > drawn && (progress >= 1f || rush || now - drawnAt >= BATCH_NANOS)) {
				buildRows(next, current, SkyUniforms.write(building), drawn, progress);
				drawn = progress;
				drawnAt = now;
			}
			if (progress >= 1f) {
				int oldPrevious = previous;
				previous = current;
				current = next;
				next = oldPrevious;
				previousValid = true;
				rush = false;
				startBuild(data);
			}
		}
		composite(target, params, previousValid ? progress : 1f);
	}

	/** Share of the per-frame texel budget for this preset (see CLOUD_WEIGHT); High quality costs more. */
	private static float costWeight(SkyUniforms.Data d) {
		int preset = Math.round(d.camera.w);
		boolean clouds = d.extra.y > 0.5f && (preset == SkyPreset.REALISTIC.index() || preset == SkyPreset.SUNSET.index()
			|| preset == SkyPreset.BLOOD_MOON.index() || preset == SkyPreset.CUSTOM.index() || preset == SkyPreset.WINTER.index());
		float weight = clouds ? CLOUD_WEIGHT : (preset == SkyPreset.AURORA.index() ? AURORA_WEIGHT : 1f);
		int quality = Math.round(d.settings.w);
		float scale = quality <= 0 ? 1.5f : (quality >= 2 ? 0.7f : 1f);
		return Math.min(1f, weight * scale);
	}

	/**
	 * Snapshots the parameters of the next build, which blends into the current panorama, and picks
	 * its sub-texel jitter (Halton 2, 3).
	 */
	private static void startBuild(SkyUniforms.Data data) {
		building.set(data);
		progress = 0f;
		drawn = 0f;
		builds++;
		jitterX = halton(builds, 2) - 0.5f;
		jitterY = halton(builds, 3) - 0.5f;
		buildWeight = ACCUMULATE;
	}

	private static float halton(int index, int base) {
		float result = 0f;
		float f = 1f;
		for (int i = index; i > 0; i /= base) {
			f /= base;
			result += f * (i % base);
		}
		return result;
	}

	/** Renders the rows of the build that fall between two progress values, blending into history. */
	private static void buildRows(int slot, int historySlot, GpuBufferSlice snapshot, float from, float to) {
		long t0 = (long) (from * TEXELS);
		long t1 = to >= 1f ? TEXELS : (long) (to * TEXELS);
		long upperTexels = (long) UPPER * UPPER;
		int u0 = (int) Math.min(UPPER, t0 / UPPER);
		int u1 = (int) Math.min(UPPER, t1 / UPPER);
		if (u1 > u0) upper[slot].render(upper[historySlot], snapshot, 1f, u0, u1);
		int l0 = (int) Math.max(0, Math.min(LOWER, (t0 - upperTexels) / LOWER));
		int l1 = (int) Math.max(0, Math.min(LOWER, (t1 - upperTexels) / LOWER));
		if (l1 > l0) lower[slot].render(lower[historySlot], snapshot, -1f, l0, l1);
	}

	private static void composite(GpuTextureView target, GpuBufferSlice params, float blend) {
		GpuBufferSlice cache = storage.write(new CacheData(blend, 0f, 0f, 0f));
		GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
		Panorama prevUpper = previousValid ? upper[previous] : upper[current];
		Panorama prevLower = previousValid ? lower[previous] : lower[current];
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "V1zir cached sky", target, OptionalInt.empty())) {
			pass.setPipeline(V1zirPipelines.SKY_CACHED);
			pass.setUniform("SkyParams", params);
			pass.setUniform("SkyCache", cache);
			pass.bindTexture("Sampler0", upper[current].view, sampler);
			pass.bindTexture("Sampler1", prevUpper.view, sampler);
			pass.bindTexture("Sampler2", lower[current].view, sampler);
			pass.bindTexture("Sampler3", prevLower.view, sampler);
			pass.setVertexBuffer(0, Fullscreen.buffer());
			pass.draw(0, 3);
		}
	}

	/** Everything that changes the look of the sky apart from the slow animation and the camera. */
	private static void sign(SkyUniforms.Data d, float[] out) {
		out[0] = d.camera.w;
		out[1] = d.settings.x;
		out[2] = d.settings.y;
		out[3] = d.settings.z;
		out[4] = d.settings.w;
		out[5] = d.colorA.x;
		out[6] = d.colorA.y;
		out[7] = d.colorA.z;
		out[8] = d.colorA.w;
		out[9] = d.colorB.x;
		out[10] = d.colorB.y;
		out[11] = d.colorB.z;
		out[12] = d.colorB.w;
		out[13] = d.extra.x;
		out[14] = d.extra.y;
		out[15] = d.extra.z;
		out[16] = d.timing.w;
	}

	/** Whether the sun moved too far since the last frame the cache drew to be its own course: the time was set. */
	private static boolean skipped(SkyUniforms.Data d) {
		return d.sunDir.x * lastSunX + d.sunDir.y * lastSunY + d.sunDir.z * lastSunZ < JUMP_COS;
	}

	private static void ensureTextures() {
		if (upper[0] != null) return;
		for (int i = 0; i < 3; i++) {
			upper[i] = new Panorama("V1zir sky cache upper " + i, UPPER);
			lower[i] = new Panorama("V1zir sky cache lower " + i, LOWER);
		}
	}

	private static final class Panorama {
		private final GpuTexture texture;
		private final GpuTextureView view;
		private final int size;

		Panorama(String label, int size) {
			this.size = size;
			texture = RenderSystem.getDevice().createTexture(label, 15, TextureFormat.RGBA8, size, size, 1, 1);
			view = RenderSystem.getDevice().createTextureView(texture);
		}

		/** Runs the sky shader over rows [from, to) of this panorama, blended into the history panorama. */
		void render(Panorama history, GpuBufferSlice snapshot, float hemisphere, int from, int to) {
			GpuBufferSlice cache = storage.write(new CacheData(buildWeight, hemisphere, jitterX, jitterY));
			GpuTextureView noise = CloudNoise.view();
			try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "V1zir sky cache build", view, OptionalInt.empty())) {
				pass.setPipeline(V1zirPipelines.SKY_PANORAMA);
				pass.setUniform("SkyParams", snapshot);
				pass.setUniform("SkyCache", cache);
				pass.bindTexture("Sampler0", history.view, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
				CloudNoise.bind(pass, noise);
				pass.enableScissor(0, from, size, to - from);
				pass.setVertexBuffer(0, Fullscreen.buffer());
				pass.draw(0, 3);
			}
		}
	}

	private record CacheData(float weight, float hemisphere, float jitterX, float jitterY) implements DynamicUniformStorage.Uploadable {
		@Override
		public void write(ByteBuffer buffer) {
			Std140Builder.intoBuffer(buffer).putVec4(weight, hemisphere, jitterX, jitterY);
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
