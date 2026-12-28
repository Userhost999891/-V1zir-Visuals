package dev.v1zir.visuals;

import dev.v1zir.visuals.browser.BrowserCheck;
import dev.v1zir.visuals.render.cosmetic.CosmeticsFeature;
import dev.v1zir.visuals.render.model.ModelPets;
import dev.v1zir.visuals.render.model.ModelWarmup;
import dev.v1zir.visuals.render.model.WearablesFeature;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.entity.EntityType;
import dev.v1zir.visuals.config.ConfigManager;
import dev.v1zir.visuals.gui.clickgui.ClickGuiScreen;
import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.chat.Messages;
import dev.v1zir.visuals.look.Looks;
import dev.v1zir.visuals.command.AvCommand;
import dev.v1zir.visuals.gui.emote.EmoteWheelScreen;
import dev.v1zir.visuals.gui.hud.HudRenderer;
import dev.v1zir.visuals.gui.menu.PauseMenu;
import dev.v1zir.visuals.gui.menu.WorldMenus;
import dev.v1zir.visuals.gui.messages.MessagesUi;
import dev.v1zir.visuals.gui.menu.MainMenus;
import dev.v1zir.visuals.gui.menu.MenuShots;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.pack.PackMixer;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.module.impl.client.MainMenuModule;
import dev.v1zir.visuals.module.impl.hud.VoiceChatMusicModule;
import dev.v1zir.visuals.optimize.GpuCheck;
import dev.v1zir.visuals.optimize.GpuOption;
import dev.v1zir.visuals.optimize.HitchMonitor;
import dev.v1zir.visuals.optimize.Optimizations;
import dev.v1zir.visuals.optimize.ThreadTuning;
import dev.v1zir.visuals.render.Reflections;
import dev.v1zir.visuals.render.SurfaceMap;
import dev.v1zir.visuals.render.font.GlyphWarmup;
import dev.v1zir.visuals.render.winter.SnowCover;
import dev.v1zir.visuals.render.V1zirPipelines;
import dev.v1zir.visuals.render.world.CobwebModel;
import dev.v1zir.visuals.render.world.Effects;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import org.lwjgl.glfw.GLFW;

public final class V1zirClient implements ClientModInitializer {
	private static int threadTicks;
	@Override
	public void onInitializeClient() {
		// Faster loading: what each step of the start costs is logged once, so a slow one shows.
		long started = System.nanoTime();
		V1zirPipelines.register();
		ModuleManager.init();
		long modules = System.nanoTime();
		ConfigManager.load();
		long config = System.nanoTime();
		// The library tabs' and the cosmetics' models, read on a thread of their own while the game loads.
		ModelWarmup.start();
		// Before the first resource load, so the textures picked in the Packs tab show from the start.
		PackMixer.load();
		long packs = System.nanoTime();
		Optimizations.logCompatibility();
		HudRenderer.register();
		// /av: the Speedrun Timer's start, stop and restart.
		AvCommand.register();
		// A chunk that arrives is written into the surface maps at once.
		ClientChunkEvents.CHUNK_LOAD.register(SurfaceMap::chunkLoaded);
		// Winter's lying snow, built into the chunks.
		SnowCover.register();
		MessagesUi.register();
		WorldMenus.register();
		PauseMenu.register();
		EmoteWheelScreen.register();
		// The cobweb's model, wrapped so Cobwebs can draw it translucent (it stays vanilla's while the module is off).
		ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake().register((model, context) ->
			context.state().isOf(Blocks.COBWEB) ? new CobwebModel(model) : model));
		// Cosmetics and the model pets ride on the player model as more features of the player renderers.
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
			if (entityType == EntityType.PLAYER && renderer instanceof PlayerEntityRenderer<?> players) {
				helper.register(new CosmeticsFeature(players));
				helper.register(new ModelPets.Feature(players));
				helper.register(new WearablesFeature(players));
			}
		});

		HitchMonitor.start();
		// Only in CI's run of the built jar (-Dv1zir.prodcheck): the browser checked in a real game.
		BrowserCheck.register();
		ClientTickEvents.END_CLIENT_TICK.register(ModelWarmup::tick);
		// The interface's letters and icons, made on a thread of their own once the game has loaded.
		ClientTickEvents.END_CLIENT_TICK.register(GlyphWarmup::tick);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			long begun = HitchMonitor.begin();
			// Safety net for any code path that shows the vanilla title screen without setScreen.
			if (client.currentScreen instanceof TitleScreen && MainMenuModule.active()) {
				client.setScreen(MainMenus.create());
			}
			ModuleManager.tick();
			SnowCover.tick(client);
			// New background threads (pools start them as needed) get their priority every ten seconds.
			if (++threadTicks % 200 == 0) ThreadTuning.apply();
			Reflections.tick(client);
			Effects.tick(client);
			HudRenderer.tick(client);
			Messages.tick(client);
			Looks.tick(client);
			MenuShots.tick(client);
			VoiceChatMusicModule.idleTick();
			HitchMonitor.end(HitchMonitor.TICK, begun);
		});
		// Once the game has started (its options are loaded): Unlock frame rate, a single time.
		ClientLifecycleEvents.CLIENT_STARTED.register(Optimizations::unlockFrameRate);
		// The render thread first: raised once, background workers lowered a step.
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> ThreadTuning.apply());
		// Laptops: a dedicated graphics card the game does not use is worth saying at once.
		ClientLifecycleEvents.CLIENT_STARTED.register(GpuCheck::check);
		GpuOption.register();
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			ConfigManager.save();
			ConfigManager.flush();
			// Contacts see this account go offline now, not when the relay notices the dropped connection.
			Messages.stop();
			// Your look leaves the relay with you.
			Looks.stop();
		});
		long end = System.nanoTime();
		V1zir.LOGGER.info("{} {} loaded in {} ms (modules {} ms, settings {} ms, packs {} ms, the rest {} ms)", V1zir.NAME, V1zir.version(),
			(end - started) / 1_000_000, (modules - started) / 1_000_000, (config - modules) / 1_000_000, (packs - config) / 1_000_000,
			(end - packs) / 1_000_000);
	}

	/** Global key handler (KeyboardMixin). Returns true to swallow the key. */
	public static boolean onKey(int key, int action) {
		if (action != GLFW.GLFW_PRESS || key == GLFW.GLFW_KEY_UNKNOWN) return false;
		MinecraftClient mc = V1zir.mc();
		if (mc.currentScreen != null || mc.world == null) return false;
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		if (gui != null && key == gui.key()) {
			if (WorldGui.chosen()) WorldGui.open();
			else mc.setScreen(new ClickGuiScreen());
			return true;
		}
		ModuleManager.onKey(key);
		return false;
	}
}
