package dev.v1zir.visuals.module;

import dev.v1zir.visuals.module.impl.visuals.WinterModule;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.module.impl.client.AntiCrashModule;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.module.impl.client.ControllerModule;
import dev.v1zir.visuals.module.impl.client.CustomUiModule;
import dev.v1zir.visuals.module.impl.client.MainMenuModule;
import dev.v1zir.visuals.module.impl.client.LooksModule;
import dev.v1zir.visuals.module.impl.client.DiscordModule;
import dev.v1zir.visuals.module.impl.client.FpsBoosterModule;
import dev.v1zir.visuals.module.impl.client.MessagesModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.module.impl.effects.BloodModule;
import dev.v1zir.visuals.module.impl.effects.ChamsModule;
import dev.v1zir.visuals.module.impl.effects.ChinaHatModule;
import dev.v1zir.visuals.module.impl.effects.CrosshairModule;
import dev.v1zir.visuals.module.impl.effects.CrystalChamsModule;
import dev.v1zir.visuals.module.impl.effects.DamageNumbersModule;
import dev.v1zir.visuals.module.impl.effects.EspModule;
import dev.v1zir.visuals.module.impl.effects.HitColorModule;
import dev.v1zir.visuals.module.impl.effects.HitMarkerModule;
import dev.v1zir.visuals.module.impl.effects.HealthIndicatorModule;
import dev.v1zir.visuals.module.impl.effects.HitParticlesModule;
import dev.v1zir.visuals.module.impl.effects.JumpCirclesModule;
import dev.v1zir.visuals.module.impl.effects.HitSoundModule;
import dev.v1zir.visuals.module.impl.effects.KillEffectsModule;
import dev.v1zir.visuals.module.impl.effects.PopChamsModule;
import dev.v1zir.visuals.module.impl.effects.TargetEspModule;
import dev.v1zir.visuals.module.impl.effects.TotemAnimationModule;
import dev.v1zir.visuals.module.impl.effects.TrailsModule;
import dev.v1zir.visuals.module.impl.hud.ArmorModule;
import dev.v1zir.visuals.module.impl.hud.ArrayListModule;
import dev.v1zir.visuals.module.impl.hud.ChatModule;
import dev.v1zir.visuals.module.impl.hud.ScoreboardModule;
import dev.v1zir.visuals.module.impl.hud.ClockModule;
import dev.v1zir.visuals.module.impl.hud.CompassModule;
import dev.v1zir.visuals.module.impl.hud.CooldownsModule;
import dev.v1zir.visuals.module.impl.hud.PlayerInfoModule;
import dev.v1zir.visuals.module.impl.hud.RadarModule;
import dev.v1zir.visuals.module.impl.hud.WorldInfoModule;
import dev.v1zir.visuals.module.impl.hud.CoordinatesModule;
import dev.v1zir.visuals.module.impl.hud.CustomIndicatorsModule;
import dev.v1zir.visuals.module.impl.hud.HudModule;
import dev.v1zir.visuals.module.impl.hud.InventoryModule;
import dev.v1zir.visuals.module.impl.hud.ItemCounterModule;
import dev.v1zir.visuals.module.impl.hud.KeybindsModule;
import dev.v1zir.visuals.module.impl.hud.KeystrokesModule;
import dev.v1zir.visuals.module.impl.hud.NotificationsModule;
import dev.v1zir.visuals.module.impl.hud.PerformanceModule;
import dev.v1zir.visuals.module.impl.hud.PotionsModule;
import dev.v1zir.visuals.module.impl.hud.ServerInfoModule;
import dev.v1zir.visuals.module.impl.hud.SpeedModule;
import dev.v1zir.visuals.module.impl.hud.BrowserModule;
import dev.v1zir.visuals.module.impl.hud.SpeedrunTimerModule;
import dev.v1zir.visuals.module.impl.hud.SpotifyLyricsModule;
import dev.v1zir.visuals.module.impl.hud.SpotifyModule;
import dev.v1zir.visuals.module.impl.hud.StaffListModule;
import dev.v1zir.visuals.module.impl.hud.VoiceChatMusicModule;
import dev.v1zir.visuals.module.impl.hud.TargetHudModule;
import dev.v1zir.visuals.module.impl.hud.WatermarkModule;
import dev.v1zir.visuals.module.impl.hud.WindowHudModule;
import dev.v1zir.visuals.module.impl.hud.WindowScreenModule;
import dev.v1zir.visuals.module.impl.cosmetics.CosmeticsModule;
import dev.v1zir.visuals.module.impl.knives.KnivesModule;
import dev.v1zir.visuals.module.impl.visuals.AmbienceModule;
import dev.v1zir.visuals.module.impl.visuals.AspectRatioModule;
import dev.v1zir.visuals.module.impl.visuals.BlockReflectionModule;
import dev.v1zir.visuals.module.impl.visuals.BloomModule;
import dev.v1zir.visuals.module.impl.visuals.ChunkAnimatorModule;
import dev.v1zir.visuals.module.impl.visuals.CinematicModule;
import dev.v1zir.visuals.module.impl.visuals.GodRaysModule;
import dev.v1zir.visuals.module.impl.visuals.MistModule;
import dev.v1zir.visuals.module.impl.visuals.VibeModule;
import dev.v1zir.visuals.module.impl.visuals.WetWorldModule;
import dev.v1zir.visuals.module.impl.visuals.CameraTweaksModule;
import dev.v1zir.visuals.module.impl.visuals.ColorGradingModule;
import dev.v1zir.visuals.module.impl.visuals.DamageTintModule;
import dev.v1zir.visuals.module.impl.visuals.EntityGlowModule;
import dev.v1zir.visuals.module.impl.visuals.FreeLookModule;
import dev.v1zir.visuals.module.impl.visuals.FullBrightModule;
import dev.v1zir.visuals.module.impl.visuals.GlintColorModule;
import dev.v1zir.visuals.module.impl.visuals.HandChamsModule;
import dev.v1zir.visuals.module.impl.visuals.MotionBlurModule;
import dev.v1zir.visuals.module.impl.visuals.NametagsModule;
import dev.v1zir.visuals.module.impl.visuals.EmotesModule;
import dev.v1zir.visuals.module.impl.visuals.CharactersModule;
import dev.v1zir.visuals.module.impl.visuals.PetsModule;
import dev.v1zir.visuals.module.impl.visuals.NoRenderModule;
import dev.v1zir.visuals.module.impl.visuals.RainEffectsModule;
import dev.v1zir.visuals.module.impl.visuals.ShaderSkyModule;
import dev.v1zir.visuals.module.impl.visuals.ShootingStarsModule;
import dev.v1zir.visuals.module.impl.visuals.SwingAnimationsModule;
import dev.v1zir.visuals.module.impl.visuals.ViewModelModule;
import dev.v1zir.visuals.module.impl.visuals.WorldParticlesModule;
import dev.v1zir.visuals.module.impl.visuals.ZoomModule;
import dev.v1zir.visuals.module.impl.world.BlockHighlightModule;
import dev.v1zir.visuals.module.impl.world.CobwebsModule;
import dev.v1zir.visuals.module.impl.world.TntTimerModule;
import dev.v1zir.visuals.module.impl.world.BreakEffectsModule;
import dev.v1zir.visuals.module.impl.world.ItemPhysicsModule;
import dev.v1zir.visuals.module.impl.world.SkyLanternsModule;
import dev.v1zir.visuals.module.impl.world.TrajectoriesModule;
import dev.v1zir.visuals.render.world.WorldEffect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every module, registered once at startup. Per-frame callers use the cached arrays (hud(),
 * worldEffects()) and version() instead of filtering the whole list every frame.
 */
public final class ModuleManager {
	private static final Map<Class<? extends Module>, Module> BY_CLASS = new LinkedHashMap<>();
	private static final List<Module> MODULES = new ArrayList<>();
	private static final List<Module> ALL = Collections.unmodifiableList(MODULES);
	private static HudModule[] hud = new HudModule[0];
	private static Module[] worldEffects = new Module[0];
	private static int version;

	private ModuleManager() {
	}

	public static void init() {
		if (!MODULES.isEmpty()) return;
		// Registered by package (render order of effects and HUD elements); the GUI tab is each module's category.
		// impl.visuals
		register(new ShaderSkyModule());
		register(new AmbienceModule());
		register(new ShootingStarsModule());
		register(new FullBrightModule());
		register(new ViewModelModule());
		register(new SwingAnimationsModule());
		register(new HandChamsModule());
		register(new GlintColorModule());
		register(new ZoomModule());
		register(new FreeLookModule());
		register(new CameraTweaksModule());
		register(new AspectRatioModule());
		register(new NoRenderModule());
		register(new DamageTintModule());
		register(new ColorGradingModule());
		register(new MotionBlurModule());
		register(new BloomModule());
		register(new GodRaysModule());
		register(new MistModule());
		register(new CinematicModule());
		register(new VibeModule());
		register(new BlockReflectionModule());
		register(new RainEffectsModule());
		register(new WetWorldModule());
		register(new ChunkAnimatorModule());
		register(new EntityGlowModule());
		register(new NametagsModule());
		register(new PetsModule());
		register(new EmotesModule());
		register(new CharactersModule());
		// impl.effects
		register(new ChamsModule());
		register(new EspModule());
		register(new TargetEspModule());
		register(new JumpCirclesModule());
		register(new ChinaHatModule());
		register(new TrailsModule());
		register(new HitParticlesModule());
		register(new BloodModule());
		register(new CrosshairModule());
		register(new HitColorModule());
		register(new DamageNumbersModule());
		register(new HealthIndicatorModule());
		register(new HitMarkerModule());
		register(new KillEffectsModule());
		register(new HitSoundModule());
		register(new PopChamsModule());
		register(new TotemAnimationModule());
		register(new CrystalChamsModule());
		// impl.world
		register(new WorldParticlesModule());
		register(new WinterModule());
		register(new BlockHighlightModule());
		register(new CobwebsModule());
		register(new TntTimerModule());
		register(new BreakEffectsModule());
		register(new TrajectoriesModule());
		register(new ItemPhysicsModule());
		register(new SkyLanternsModule());
		// impl.hud
		register(new WatermarkModule());
		register(new ArrayListModule());
		register(new KeybindsModule());
		register(new StaffListModule());
		register(new PotionsModule());
		register(new TargetHudModule());
		register(new CustomIndicatorsModule());
		register(new CoordinatesModule());
		register(new CompassModule());
		register(new ClockModule());
		register(new SpeedrunTimerModule());
		register(new SpeedModule());
		register(new ServerInfoModule());
		register(new PerformanceModule());
		register(new KeystrokesModule());
		register(new InventoryModule());
		register(new ArmorModule());
		register(new CooldownsModule());
		register(new WorldInfoModule());
		register(new PlayerInfoModule());
		register(new RadarModule());
		register(new ChatModule());
		register(new ScoreboardModule());
		register(new ItemCounterModule());
		register(new NotificationsModule());
		register(new SpotifyModule());
		register(new VoiceChatMusicModule());
		register(new SpotifyLyricsModule());
		register(new BrowserModule());
		register(new WindowScreenModule());
		register(new WindowHudModule());
		// impl.knives
		register(new KnivesModule());
		register(new CosmeticsModule());
		// impl.client
		register(new ClickGuiModule());
		register(new ThemeModule());
		register(new FpsBoosterModule());
		register(new ControllerModule());
		register(new MainMenuModule());
		register(new MessagesModule());
		register(new DiscordModule());
		register(new LooksModule());
		register(new CustomUiModule());
		register(new AntiCrashModule());
		List<HudModule> hudModules = new ArrayList<>();
		List<Module> effects = new ArrayList<>();
		for (Module module : MODULES) {
			if (module instanceof HudModule element) hudModules.add(element);
			if (module instanceof WorldEffect) effects.add(module);
		}
		hud = hudModules.toArray(new HudModule[0]);
		worldEffects = effects.toArray(new Module[0]);
		V1zir.LOGGER.info("Registered {} modules", MODULES.size());
	}

	private static void register(Module module) {
		BY_CLASS.put(module.getClass(), module);
		MODULES.add(module);
	}

	@SuppressWarnings("unchecked")
	public static <T extends Module> T get(Class<T> type) {
		return (T) BY_CLASS.get(type);
	}

	public static boolean isEnabled(Class<? extends Module> type) {
		Module module = BY_CLASS.get(type);
		return module != null && module.isEnabled();
	}

	public static List<Module> all() {
		return ALL;
	}

	/** HUD elements in render order. */
	public static HudModule[] hud() {
		return hud;
	}

	/** Modules that draw 3D effects after the world (WorldEffect), in render order. */
	public static Module[] worldEffects() {
		return worldEffects;
	}

	/** Changes whenever a module is switched on or off or rebound, so per-frame views rebuild only then. */
	public static int version() {
		return version;
	}

	static void changed() {
		version++;
	}

	public static List<Module> byCategory(Category category) {
		List<Module> list = new ArrayList<>();
		for (Module module : MODULES) if (module.category() == category) list.add(module);
		return list;
	}

	public static Module byName(String name) {
		for (Module module : MODULES) if (module.name().equalsIgnoreCase(name)) return module;
		return null;
	}

	public static void tick() {
		for (Module module : MODULES) {
			if (!module.isEnabled()) continue;
			try {
				module.onTick();
			} catch (RuntimeException | LinkageError | StackOverflowError e) {
				// Turned off with a notification (Anti Crash), or only logged once.
				AntiCrashModule.moduleFailed(module, "ticking", e);
			}
		}
	}

	/** Toggles modules bound to the key. Returns true if something was toggled. */
	public static boolean onKey(int key) {
		boolean handled = false;
		for (Module module : MODULES) {
			if (module.key() == key && module.canToggle()) {
				module.toggle();
				handled = true;
			}
			if (module.isEnabled()) module.onKeyPressed(key);
		}
		return handled;
	}
}
