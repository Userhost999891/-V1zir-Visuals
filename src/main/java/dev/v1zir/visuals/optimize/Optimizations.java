package dev.v1zir.visuals.optimize;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.config.ConfigManager;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.hud.PerformanceModule;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.Setting;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;

import java.util.List;

/**
 * What makes the game faster without changing what it looks like: the parts of the FPS Booster module, each with a
 * switch there to rule it out if something looks wrong. Each one stands down when an installed mod already does the
 * same work or patches the same code.
 */
public final class Optimizations {
	public static final BoolSetting OCCLUSION = new BoolSetting("Entity culling", true);
	public static final BoolSetting DISTANCE = new BoolSetting("Distance culling", true);
	public static final BoolSetting PARTICLES = new BoolSetting("Particle limit", true);
	public static final BoolSetting BACKGROUND = new BoolSetting("Background FPS limit", true);
	public static final BoolSetting UPLOADS = new BoolSetting("Chunk upload pacing", true);
	/** A capped frame rate held to an even beat (FramePacer). */
	public static final BoolSetting PACING = new BoolSetting("Frame pacing", true);
	/** The render thread first, background workers a step lower (ThreadTuning). */
	public static final BoolSetting THREADS = new BoolSetting("Thread priorities", true);
	/** No sky panorama refresh while no sky light reaches the camera (deep underground). */
	public static final BoolSetting SKY_IDLE = new BoolSetting("Idle sky underground", true);
	/** The game's search for each GUI element's layer without going through all the elements before it (GuiLayersMixin). */
	public static final BoolSetting LAYERS = new BoolSetting("Fast GUI layers", true);
	/** The HUD drawn as often as the screen can show it, not anew in every frame (HudLayer). */
	public static final BoolSetting SCREEN_RATE = new BoolSetting("HUD at screen rate", true);
	/** Once: VSync off and no frame rate limit, the two settings that hold a fast computer at its screen's 60 Hz. */
	public static final BoolSetting UNLOCK = new BoolSetting("Unlock frame rate", true);
	private static final List<Setting<?>> SETTINGS = List.of(OCCLUSION, DISTANCE, PARTICLES, BACKGROUND, UPLOADS, PACING, THREADS, SKY_IDLE, SCREEN_RATE, LAYERS, UNLOCK);
	/** The highest Max Framerate the game offers, which it shows as Unlimited. */
	private static final int UNLIMITED = 260;
	/** The frame rate was unlocked once already: what the player sets after that is theirs. */
	private static boolean unlocked;
	/** The FPS Booster module is on. */
	private static boolean enabled;

	// Mods that already do a job, or patch the same code: the optimisation then stands down.
	private static final boolean ENTITY_CULLING_MOD = loaded("entityculling");
	/** Shader packs render the world again for shadows, where hidden entities still cast them. */
	private static final boolean IRIS = loaded("iris") || loaded("oculus");
	private static final boolean MORE_CULLING = loaded("moreculling");
	private static final boolean DYNAMIC_FPS = loaded("dynamic_fps");
	/** Exordium draws the HUD less often itself. */
	private static final boolean EXORDIUM = loaded("exordium");
	/** ThreadTweak sets the threads' priorities itself. */
	private static final boolean THREAD_TWEAK = loaded("threadtweak");
	/** Sodium replaces vanilla's chunk building and uploads with its own. */
	private static final boolean SODIUM = loaded("sodium") || loaded("embeddium");
	private static int frame;

	private Optimizations() {
	}

	private static boolean loaded(String id) {
		return FabricLoader.getInstance().isModLoaded(id);
	}

	public static List<Setting<?>> settings() {
		return SETTINGS;
	}

	/** The FPS Booster module turned on or off. */
	public static void enable(boolean on) {
		enabled = on;
	}

	/** Render thread, once per finished frame (FrameUniforms.flip). */
	public static void endFrame() {
		frame++;
		OcclusionCuller.endFrame();
		GpuTimer.endFrame();
		HitchMonitor.endFrame();
		HudLayer.endFrame();
		PerformanceModule performance = ModuleManager.get(PerformanceModule.class);
		if (performance != null && performance.isEnabled()) performance.frame();
	}

	/** Counts finished frames, for per-frame budgets. */
	public static int frame() {
		return frame;
	}

	public static boolean occlusion() {
		return enabled && OCCLUSION.on() && !ENTITY_CULLING_MOD && !IRIS;
	}

	public static boolean distance() {
		return enabled && DISTANCE.on() && !MORE_CULLING;
	}

	public static boolean particles() {
		return enabled && PARTICLES.on();
	}

	public static boolean background() {
		return enabled && BACKGROUND.on() && !DYNAMIC_FPS;
	}

	public static boolean uploads() {
		return enabled && UPLOADS.on() && !SODIUM;
	}

	public static boolean pacing() {
		return enabled && PACING.on() && !DYNAMIC_FPS;
	}

	public static boolean threads() {
		return enabled && THREADS.on() && !THREAD_TWEAK;
	}

	public static boolean skyIdle() {
		return enabled && SKY_IDLE.on();
	}

	public static boolean screenRate() {
		return enabled && SCREEN_RATE.on() && !EXORDIUM;
	}

	public static boolean layers() {
		return enabled && LAYERS.on();
	}

	public static void logCompatibility() {
		if (ENTITY_CULLING_MOD || IRIS) V1zir.LOGGER.info("Entity culling stands down: {} is installed", ENTITY_CULLING_MOD ? "Entity Culling" : "a shader mod");
		if (MORE_CULLING) V1zir.LOGGER.info("Distance culling stands down: More Culling is installed");
		if (DYNAMIC_FPS) V1zir.LOGGER.info("Background FPS limit stands down: Dynamic FPS is installed");
		if (SODIUM) V1zir.LOGGER.info("Chunk upload pacing stands down: Sodium renders the chunks");
		if (DYNAMIC_FPS) V1zir.LOGGER.info("Frame pacing stands down: Dynamic FPS paces the frames");
		if (EXORDIUM) V1zir.LOGGER.info("HUD at screen rate stands down: Exordium is installed");
		if (THREAD_TWEAK) V1zir.LOGGER.info("Thread priorities stand down: ThreadTweak sets them");
	}

	/**
	 * Unlock frame rate, once (the client has started and loaded its options): VSync off, which holds the frame rate
	 * at the screen's refresh rate (60 on most), and Max Framerate at Unlimited. Nothing looks different. Afterwards the
	 * player's own choice of either setting stays.
	 */
	public static void unlockFrameRate(MinecraftClient client) {
		if (unlocked || !enabled || !UNLOCK.on()) return;
		unlocked = true;
		GameOptions options = client.options;
		boolean changed = false;
		if (options.getEnableVsync().getValue()) {
			options.getEnableVsync().setValue(false);
			changed = true;
		}
		if (options.getMaxFps().getValue() < UNLIMITED) {
			options.getMaxFps().setValue(UNLIMITED);
			changed = true;
		}
		if (changed) {
			options.write();
			V1zir.LOGGER.info("Unlock frame rate: VSync off, Max Framerate Unlimited (once; change them in Video Settings)");
		}
		ConfigManager.save();
	}

	/** What the module does not save itself. */
	public static JsonObject toJson() {
		JsonObject json = new JsonObject();
		json.addProperty("frameRateUnlocked", unlocked);
		return json;
	}

	/** Reads it back, and the switches where they were saved before the module had them. */
	public static void fromJson(JsonObject json) {
		for (Setting<?> setting : SETTINGS) {
			JsonElement value = json.get(setting.name());
			if (value != null) setting.fromJson(value);
		}
		JsonElement done = json.get("frameRateUnlocked");
		if (done != null && done.isJsonPrimitive()) unlocked = done.getAsBoolean();
	}
}
