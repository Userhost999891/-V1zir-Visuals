package dev.v1zir.visuals.render.sky;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.visuals.ShaderSkyModule;
import dev.v1zir.visuals.module.impl.visuals.WinterModule;
import dev.v1zir.visuals.optimize.GpuTimer;
import dev.v1zir.visuals.optimize.Optimizations;
import dev.v1zir.visuals.render.Fullscreen;
import dev.v1zir.visuals.render.V1zirPipelines;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

import java.util.OptionalInt;

/** Draws the shader sky from inside the vanilla sky pass (see SkyRenderingMixin). */
public final class SkyRenderer {
	/**
	 * Zoomed in further than this (the Zoom module, a spyglass), a texel of the cached panorama would cover several
	 * pixels and show as blur and streaks: the sky is then drawn per pixel (at the render scale) instead.
	 */
	private static final float CACHE_MAX_ZOOM = 1.6f;
	private static final Matrix4f VIEW = new Matrix4f();
	private static final Matrix4f PROJECTION = new Matrix4f();
	private static final Vector4f FOG = new Vector4f();
	// The inverse is taken in double: the float inverse of a perspective matrix is too imprecise.
	private static final Matrix4d INVERSE = new Matrix4d();
	private static final SkyUniforms.Data DATA = new SkyUniforms.Data();
	private static final SkyTarget TARGET = new SkyTarget("V1zir shader sky");
	private static boolean captured;

	private SkyRenderer() {
	}

	/** Called at the start of WorldRenderer#render with the matrices vanilla uses for the frame and its fog's colour. */
	public static void captureFrame(Matrix4f view, Matrix4f projection, Vector4f fogColor) {
		VIEW.set(view);
		PROJECTION.set(projection);
		FOG.set(fogColor);
		captured = true;
	}

	/** The Shader Sky module while the shader sky is drawn: while it is on, or while Winter's festive sky is (even with it off). */
	public static ShaderSkyModule module() {
		ShaderSkyModule sky = ModuleManager.get(ShaderSkyModule.class);
		return sky != null && (sky.isEnabled() || WinterModule.festiveSky()) ? sky : null;
	}

	public static boolean active() {
		return module() != null && captured;
	}

	public static boolean hideVanillaCelestials() {
		ShaderSkyModule sky = module();
		return sky != null && !sky.vanillaCelestial.on();
	}

	public static boolean hideVanillaClouds() {
		ShaderSkyModule sky = module();
		return sky != null && sky.hideVanillaClouds.on();
	}

	/** The one colour the drawn preset gives the fog, 0 when it gives none or its fog follows the time of day. */
	public static int presetFog() {
		ShaderSkyModule sky = module();
		return sky != null ? sky.fogColor() : 0;
	}

	/** The fog's colour under the sky that is drawn, 0 to keep the game's. */
	public static int fogOverride(ClientWorld world, Camera camera, float tickDelta) {
		ShaderSkyModule sky = module();
		if (sky == null) return 0;
		SkyPreset preset = sky.currentPreset();
		boolean follows = SkyHorizon.knows(preset) && (preset == SkyPreset.WINTER || sky.syncFog.on())
			&& world.getRegistryKey() == World.OVERWORLD;
		if (!follows) return sky.fogColor();
		ShaderSkyModule.fillSun(DATA, world.getTimeOfDay(), tickDelta);
		// As the game's own fog, warmer looking towards the sun low over the horizon.
		Vector3fc forward = camera.getHorizontalPlane();
		float flat = (float) Math.sqrt((forward.x() * forward.x() + forward.z() * forward.z()) * (DATA.sunDir.x * DATA.sunDir.x + DATA.sunDir.z * DATA.sunDir.z));
		float towards = flat < 1.0e-4f ? 0.5f : 0.5f + 0.5f * (forward.x() * DATA.sunDir.x + forward.z() * DATA.sunDir.z) / flat;
		return SkyHorizon.color(preset, DATA.sunDir.y, towards, world.getRainGradient(tickDelta), world.getThunderGradient(tickDelta));
	}

	/** Whether the sky goes over into the fog at the horizon: with the presets that have a bright one. */
	private static boolean hazy(ShaderSkyModule sky) {
		return switch (sky.currentPreset()) {
			case WINTER, REALISTIC -> true;
			case SUNSET, CUSTOM -> sky.syncFog.on();
			default -> false;
		};
	}

	/** Overworld sky. Returns true when vanilla's sky disc should be skipped. */
	public static boolean renderWorldSky() {
		ShaderSkyModule sky = module();
		if (sky == null || !captured) return false;
		return timed(sky);
	}

	public static boolean renderEndSky() {
		ShaderSkyModule sky = module();
		if (sky == null || !captured || !sky.endSky.on()) return false;
		return timed(sky);
	}

	/** The sky, its time on the graphics card measured (GpuTimer). */
	private static boolean timed(ShaderSkyModule sky) {
		GpuTimer.begin(GpuTimer.SKY);
		try {
			return render(sky);
		} finally {
			GpuTimer.end(GpuTimer.SKY);
		}
	}

	/**
	 * No sky light reaches the camera (deep in a cave, a sealed room): the sky can hardly be seen, so its panorama stops
	 * refreshing (what is cached is still drawn, wherever it shows) until it can.
	 */
	private static boolean skyOutOfReach(MinecraftClient mc) {
		return mc.world != null && mc.world.getLightLevel(LightType.SKY, mc.gameRenderer.getCamera().getBlockPos()) == 0;
	}

	/** How far the frame's projection is zoomed in from the field of view set in the options. */
	private static float zoom(MinecraftClient mc) {
		double fov = Math.toRadians(mc.options.getFov().getValue());
		return (float) (PROJECTION.m11() * Math.tan(fov / 2.0));
	}

	private static boolean render(ShaderSkyModule sky) {
		MinecraftClient mc = V1zir.mc();
		if (mc.world == null) return false;
		try {
			float tickDelta = mc.getRenderTickCounter().getTickProgress(false);
			Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
			sky.fill(DATA, mc.world, tickDelta, cam.x, cam.y, cam.z);
			DATA.invViewProj.set(INVERSE.set(PROJECTION).mul(VIEW).invert());
			DATA.haze.set(FOG.x, FOG.y, FOG.z, mc.world.getRegistryKey() == World.OVERWORLD && hazy(sky) ? 1f : 0f);
			GpuBufferSlice params = SkyUniforms.write(DATA);
			GpuTextureView color = RenderSystem.outputColorTextureOverride != null
				? RenderSystem.outputColorTextureOverride
				: mc.getFramebuffer().getColorAttachmentView();
			if (sky.cache.on() && sky.currentPreset().cacheable() && RenderSystem.outputColorTextureOverride == null && zoom(mc) < CACHE_MAX_ZOOM) {
				SkyCache.render(DATA, params, color, sky.cacheRefresh.f(), Optimizations.skyIdle() && skyOutOfReach(mc));
				return true;
			}
			float scale = sky.renderScale.f();
			if (scale < 0.99f && RenderSystem.outputColorTextureOverride == null) {
				// Sky at a fraction of the resolution, then upsampled: the cost drops with the pixel count.
				Framebuffer fb = mc.getFramebuffer();
				TARGET.ensure(fb.textureWidth, fb.textureHeight, scale);
				TARGET.render(params);
				TARGET.upsampleTo(color);
				return true;
			}
			GpuTextureView noise = CloudNoise.view();
			try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "V1zir shader sky", color, OptionalInt.empty())) {
				pass.setPipeline(V1zirPipelines.SKY);
				pass.setUniform("SkyParams", params);
				CloudNoise.bind(pass, noise);
				pass.setVertexBuffer(0, Fullscreen.buffer());
				pass.draw(0, 3);
			}
			return true;
		} catch (RuntimeException e) {
			V1zir.LOGGER.error("Shader sky failed, disabling it", e);
			sky.setEnabled(false, false);
			return false;
		}
	}
}
