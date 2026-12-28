package dev.v1zir.visuals.test;

import dev.v1zir.visuals.account.Accounts;
import dev.v1zir.visuals.audio.AudioFiles;
import dev.v1zir.visuals.audio.Pcm;
import com.mojang.authlib.GameProfile;
import dev.v1zir.visuals.chat.ChatService;
import dev.v1zir.visuals.chat.ChatTransport;
import dev.v1zir.visuals.chat.Conversation;
import dev.v1zir.visuals.chat.LoopbackTransport;
import dev.v1zir.visuals.chat.Message;
import dev.v1zir.visuals.chat.Messages;
import dev.v1zir.visuals.chat.MqttTransport;
import dev.v1zir.visuals.compat.voicechat.MusicFeed;
import dev.v1zir.visuals.controller.Controller;
import dev.v1zir.visuals.gui.hud.ScoreboardHud;
import dev.v1zir.visuals.gui.EntityPicture;
import dev.v1zir.visuals.gui.clickgui.ClickGuiScreen;
import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.gui.menu.AddAccountScreen;
import dev.v1zir.visuals.gui.menu.BootScreen;
import dev.v1zir.visuals.gui.loading.LoadingScreen;
import dev.v1zir.visuals.render.wallpaper.Wallpapers;
import dev.v1zir.visuals.render.wallpaper.WallpaperStyle;
import dev.v1zir.visuals.render.wallpaper.Wallpaper;
import dev.v1zir.visuals.render.wallpaper.FFmpeg;
import dev.v1zir.visuals.mixin.ChatHudAccessor;
import dev.v1zir.visuals.render.window.WindowCapture;
import dev.v1zir.visuals.render.world.ChunkAnimation;
import dev.v1zir.visuals.module.impl.visuals.ChunkAnimatorModule;
import dev.v1zir.visuals.gui.menu.ConsoleMenu;
import dev.v1zir.visuals.gui.menu.LockScreen;
import dev.v1zir.visuals.gui.menu.MainMenus;
import dev.v1zir.visuals.gui.menu.MenuShots;
import dev.v1zir.visuals.gui.menu.V1zirMainMenu;
import dev.v1zir.visuals.gui.discord.DiscordGuideScreen;
import dev.v1zir.visuals.gui.messages.MessageBanners;
import dev.v1zir.visuals.gui.messages.MessagesScreen;
import dev.v1zir.visuals.gui.messages.MessagesUi;
import dev.v1zir.visuals.look.Look;
import dev.v1zir.visuals.look.Looks;
import dev.v1zir.visuals.media.LyricsService;
import dev.v1zir.visuals.media.Media;
import dev.v1zir.visuals.media.NowPlaying;
import dev.v1zir.visuals.media.Track;
import dev.v1zir.visuals.mixin.HandledScreenAccessor;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.world.CobwebsModule;
import dev.v1zir.visuals.module.impl.world.TntTimerModule;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.module.impl.client.CustomUiModule;
import dev.v1zir.visuals.module.impl.client.LooksModule;
import dev.v1zir.visuals.module.impl.client.MainMenuModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.module.impl.cosmetics.CosmeticsModule;
import dev.v1zir.visuals.render.cosmetic.CustomCapes;
import dev.v1zir.visuals.module.impl.visuals.WinterModule;
import dev.v1zir.visuals.module.impl.effects.ChamsModule;
import dev.v1zir.visuals.module.impl.effects.ChinaHatModule;
import dev.v1zir.visuals.module.impl.effects.CrosshairModule;
import dev.v1zir.visuals.module.impl.effects.EspModule;
import dev.v1zir.visuals.module.impl.effects.HealthIndicatorModule;
import dev.v1zir.visuals.module.impl.effects.HitSoundModule;
import dev.v1zir.visuals.module.impl.effects.JumpCirclesModule;
import dev.v1zir.visuals.module.impl.effects.KillEffectsModule;
import dev.v1zir.visuals.module.impl.effects.PopChamsModule;
import dev.v1zir.visuals.module.impl.effects.TargetEspModule;
import dev.v1zir.visuals.module.impl.effects.HitParticlesModule;
import dev.v1zir.visuals.module.impl.hud.ArmorModule;
import dev.v1zir.visuals.module.impl.hud.ArrayListModule;
import dev.v1zir.visuals.module.impl.hud.ClockModule;
import dev.v1zir.visuals.module.impl.hud.SpeedrunTimerModule;
import dev.v1zir.visuals.module.impl.hud.ScoreboardModule;
import dev.v1zir.visuals.module.impl.hud.CompassModule;
import dev.v1zir.visuals.module.impl.hud.CoordinatesModule;
import dev.v1zir.visuals.module.impl.hud.CustomIndicatorsModule;
import dev.v1zir.visuals.module.impl.hud.HudModule;
import dev.v1zir.visuals.module.impl.hud.InventoryModule;
import dev.v1zir.visuals.module.impl.hud.ItemCounterModule;
import dev.v1zir.visuals.module.impl.hud.KeybindsModule;
import dev.v1zir.visuals.module.impl.hud.StaffListModule;
import dev.v1zir.visuals.module.impl.hud.WindowHudModule;
import dev.v1zir.visuals.module.impl.hud.PlayerInfoModule;
import dev.v1zir.visuals.module.impl.hud.RadarModule;
import dev.v1zir.visuals.module.impl.hud.WorldInfoModule;
import dev.v1zir.visuals.module.impl.hud.CooldownsModule;
import dev.v1zir.visuals.module.impl.hud.KeystrokesModule;
import dev.v1zir.visuals.module.impl.hud.NotificationsModule;
import dev.v1zir.visuals.module.impl.hud.PerformanceModule;
import dev.v1zir.visuals.module.impl.hud.PotionsModule;
import dev.v1zir.visuals.module.impl.hud.ServerInfoModule;
import dev.v1zir.visuals.module.impl.hud.SpeedModule;
import dev.v1zir.visuals.module.impl.hud.SpotifyLyricsModule;
import dev.v1zir.visuals.module.impl.hud.SpotifyModule;
import dev.v1zir.visuals.module.impl.hud.TargetHudModule;
import dev.v1zir.visuals.module.impl.hud.WatermarkModule;
import dev.v1zir.visuals.module.impl.knives.KnivesModule;
import dev.v1zir.visuals.module.impl.visuals.BlockReflectionModule;
import dev.v1zir.visuals.module.impl.visuals.CinematicModule;
import dev.v1zir.visuals.module.impl.visuals.ColorGradingModule;
import dev.v1zir.visuals.module.impl.visuals.FreeLookModule;
import dev.v1zir.visuals.module.impl.visuals.GodRaysModule;
import dev.v1zir.visuals.module.impl.visuals.HandChamsModule;
import dev.v1zir.visuals.module.impl.visuals.MistModule;
import dev.v1zir.visuals.module.impl.visuals.MotionBlurModule;
import dev.v1zir.visuals.module.impl.visuals.NametagsModule;
import dev.v1zir.visuals.module.impl.visuals.EmotesModule;
import dev.v1zir.visuals.module.impl.visuals.CharactersModule;
import dev.v1zir.visuals.module.impl.visuals.PetsModule;
import dev.v1zir.visuals.module.impl.visuals.RainEffectsModule;
import dev.v1zir.visuals.module.impl.visuals.ShaderSkyModule;
import dev.v1zir.visuals.module.impl.visuals.ShootingStarsModule;
import dev.v1zir.visuals.module.impl.visuals.VibeModule;
import dev.v1zir.visuals.module.impl.visuals.WetWorldModule;
import dev.v1zir.visuals.module.impl.visuals.WorldParticlesModule;
import dev.v1zir.visuals.module.impl.visuals.ZoomModule;
import dev.v1zir.visuals.module.setting.Setting;
import dev.v1zir.visuals.optimize.GpuOption;
import dev.v1zir.visuals.optimize.GpuTimer;
import dev.v1zir.visuals.optimize.HitchMonitor;
import dev.v1zir.visuals.optimize.HudLayer;
import dev.v1zir.visuals.optimize.Optimizations;
import dev.v1zir.visuals.pack.PackMixer;
import dev.v1zir.visuals.gui.emote.EmoteWheelScreen;
import dev.v1zir.visuals.render.emote.Emote;
import dev.v1zir.visuals.render.emote.EmotePlayer;
import dev.v1zir.visuals.render.finisher.Finishers;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.knife.KnifeViewModel;
import dev.v1zir.visuals.render.sky.SkyPreset;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.world.Effects;
import dev.v1zir.visuals.util.Theme;
import dev.v1zir.visuals.util.Spring;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screen.CreditsScreen;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.hud.DebugHud;
import net.minecraft.client.gui.screen.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.toast.NowPlayingToast;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.client.toast.ToastManager;
import net.minecraft.client.toast.TutorialToast;
import net.minecraft.text.Text;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.option.VideoOptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Identifier;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.session.ProfileKeys;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.util.Hand;
import net.minecraft.util.Uuids;
import net.minecraft.util.profiler.log.MultiValueDebugSampleLog;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import jdk.jfr.Recording;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntConsumer;

/**
 * Starts the real client and walks through everything the mod draws: the main menu, every sky
 * preset, the HUD, the 3D effects and the Click GUI tabs. Each step is saved as a screenshot to
 * build/run/clientGameTest/screenshots.
 */
public class V1zirClientGameTest implements FabricClientGameTest {
	private static final int BENCH_TICKS = 40;

	@Override
	public void runTest(ClientGameTestContext context) {
		// CI's second client run has Sodium in it, for its Video Settings only.
		if (System.getenv("V1ZIR_SODIUM") != null) {
			sodium(context);
			return;
		}
		// Pictures for the PS5 style menu are taken when the test asks, not at whatever moment comes.
		context.runOnClient(client -> MenuShots.auto = false);
		resize(context, 1280, 720);
		mainMenu(context);
		vanillaMenuNeverShows(context);
		loadingAndPs5(context);
		videoWallpaper(context);
		audio(context);

		// Software rendering in CI is slow: load the world in a small window so the integrated
		// server gets enough CPU, then go back to a large window for the screenshots.
		resize(context, 854, 480);
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getClientWorld().waitForChunksRender();
			resize(context, 1280, 720);
			singleplayer.getServer().runCommand("effect give @a minecraft:speed 9999 1 true");
			singleplayer.getServer().runCommand("effect give @a minecraft:night_vision 9999 0 true");
			// The weather cycle runs: rain that starts by chance halfway through darkens every later shot.
			singleplayer.getServer().runCommand("weather clear 1000000");

			sky(context, singleplayer);
			walk(context, singleplayer);
			hud(context, singleplayer);
			dynamicIsland(context);
			islandKaraoke(context, singleplayer);
			hudElements(context, singleplayer);
			speedrunTimer(context, singleplayer);
			hudBk(context, singleplayer);
			hudAtScreenRate(context, singleplayer);
			scoreboard(context, singleplayer);
			bossBars(context, singleplayer);
			toasts(context, singleplayer);
			spotify(context);
			targetHud(context, singleplayer);
			tntTimer(context, singleplayer);
			targetEsp(context, singleplayer);
			customIndicators(context, singleplayer);
			healthIndicator(context, singleplayer);
			chamsAndEsp(context, singleplayer);
			killEffects(context, singleplayer);
			shootingStars(context, singleplayer);
			motionBlur(context, singleplayer);
			atmosphere(context, singleplayer);
			vibe(context, singleplayer);
			nametags(context, singleplayer);
			ps5InGame(context);
			wetWorld(context, singleplayer);
			handChams(context, singleplayer);
			knives(context, singleplayer);
			cosmetics(context, singleplayer);
			wearables(context, singleplayer);
			pets(context, singleplayer);
			characters(context, singleplayer);
			popChams(context);
			emotes(context, singleplayer);
			sharedLooks(context, singleplayer);
			winter(context, singleplayer);
			lyingSnow(context, singleplayer, "winter-");
			cobwebs(context, singleplayer, "");
			packs(context, singleplayer);
			reflections(context, singleplayer);
			farWater(context, singleplayer);
			clickGui(context);
			messages(context);
			controllerGui(context, singleplayer);
			antiCrash(context, singleplayer);
			// Last in the world: it jumps far away to ground not yet loaded.
			chunkAnimator(context, singleplayer, "");

			// The test runner expects to end on the vanilla title screen.
			context.runOnClient(client -> MainMenuModule.suspended = true);
		}
		lastPlayed(context);
	}

	/**
	 * Discord Overlay's one-time hint, as the game shows it when Discord runs but something is off: a Discord banner
	 * that opens the guide, whose top says how the profile status is (here without the mod's Discord application ID,
	 * so what it needs and the Developer Portal button), above what the messages need.
	 */
	private static void discordHint(ClientGameTestContext context) {
		MessageBanners.Banner hint = context.computeOnClient(client -> {
			MessageBanners.Banner banner = MessageBanners.pushDiscord("Discord Overlay",
				"Profile status: no application ID – click for the guide");
			banner.opensGuide();
			return banner;
		});
		context.waitTicks(20);
		context.takeScreenshot("discord-hint");
		context.runOnClient(client -> MessageBanners.openDiscord(hint));
		context.waitTicks(20);
		context.takeScreenshot("discord-guide");
		boolean guide = context.computeOnClient(client -> client.currentScreen instanceof DiscordGuideScreen);
		if (!guide) throw new AssertionError("The hint's banner should open Discord Overlay's guide");
		context.runOnClient(client -> client.currentScreen.close());
		context.waitTicks(20);
	}

	/**
	 * Back from the world, the lock screen's widget and the dock's wide tile offer it again, with its picture and its
	 * name; the test then ends on the vanilla title screen, as the runner expects.
	 */
	private static void lastPlayed(ClientGameTestContext context) {
		context.runOnClient(client -> {
			MainMenuModule.suspended = false;
			LockScreen.lock();
			client.setScreen(new V1zirMainMenu());
		});
		context.waitTicks(40);
		context.takeScreenshot("lock-screen-last-played");
		context.getInput().pressKey(GLFW.GLFW_KEY_SPACE);
		context.waitTicks(40);
		context.takeScreenshot("main-menu-continue");
		// A message while the menu is open: its banner, and the count on the Messages symbol in the corner.
		context.runOnClient(client -> {
			if (bot != null) bot.send(bot.open(client.getSession().getUsername()), "Jestem na serwerze, wbijaj!");
		});
		context.waitTicks(20);
		context.takeScreenshot("main-menu-messages");
		discordHint(context);
		// The PS5 style menu now that a world was played: its tile comes after home, and home offers to continue it.
		context.runOnClient(client -> {
			ModuleManager.get(ThemeModule.class).styleTheme.set("PS5");
			client.setScreen(MainMenus.create());
		});
		context.waitTicks(20);
		// The menu remembers the tab shown last (Multiplayer, from the start of the test): back to the worlds.
		if (context.computeOnClient(client -> client.currentScreen instanceof ConsoleMenu menu && menu.tab() == 1)) {
			context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
		}
		context.waitTicks(20);
		context.takeScreenshot("main-menu-ps5-worlds");
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		// Its picture, taken in the world, read and faded in behind it.
		context.waitTicks(40);
		context.takeScreenshot("main-menu-ps5-world");
		context.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		context.waitTicks(10);
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(15);
		context.takeScreenshot("main-menu-ps5-popup");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		ps5TopBar(context);
		context.runOnClient(client -> ModuleManager.get(ThemeModule.class).styleTheme.reset());
		context.runOnClient(client -> {
			if (bot != null) bot.stop();
			if (kuba != null) kuba.stop();
			Messages.useTransport(null);
		});
		context.runOnClient(client -> {
			MainMenuModule.suspended = true;
			client.setScreen(new TitleScreen());
		});
		context.waitForScreen(TitleScreen.class);
	}

	/** A small picture for a profile: a ring on a gradient, as a PNG. */
	private static byte[] testPicture() {
		try (NativeImage image = new NativeImage(NativeImage.Format.RGBA, 64, 64, false)) {
			for (int y = 0; y < 64; y++) {
				for (int x = 0; x < 64; x++) {
					double d = Math.hypot(x - 31.5, y - 31.5);
					int argb = Math.abs(d - 17.0) < 4.0 ? 0xFFFFFFFF : 0xFF000000 | (90 + x * 2) << 16 | (50 + y * 2) << 8 | 230 - x;
					image.setColorArgb(x, y, argb);
				}
			}
			Path temp = Files.createTempFile("v1zir-picture", ".png");
			image.writeTo(temp);
			byte[] bytes = Files.readAllBytes(temp);
			Files.delete(temp);
			return bytes;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** The in-game relay of the Messages steps and the two players on it besides this one. */
	private static final LoopbackTransport.Bus BUS = new LoopbackTransport.Bus();
	private static ChatService bot;
	private static ChatService kuba;

	/**
	 * Messages over an in-game relay, with two more players on it: Kuba_PL's message and V1zirBot's come as banners in
	 * game, then over the pause menu with its Messages button; a click on V1zirBot's banner opens that conversation at the
	 * message; a reply goes out and comes back delivered, then read; V1zirBot types; the field for a new conversation.
	 * Then the real relay is tried once (the result is logged, it does not fail the test).
	 */
	private static void messages(ClientGameTestContext context) {
		Path dir = context.computeOnClient(client -> client.runDirectory.toPath().resolve("v1zir-test-messages"));
		context.runOnClient(client -> Messages.useTransport(() -> new LoopbackTransport(BUS)));
		context.waitTicks(5);
		String me = context.computeOnClient(client -> client.getSession().getUsername());
		context.runOnClient(client -> {
			bot = Messages.peer("V1zirBot", new LoopbackTransport(BUS), dir, (conversation, message) -> {});
			bot.start(true);
			kuba = Messages.peer("Kuba_PL", new LoopbackTransport(BUS), dir, (conversation, message) -> {});
			kuba.start(true);
		});
		context.waitTicks(10);
		// Kuba_PL has a name and a picture of his own for Messages: they go with his message, sealed like it.
		byte[] picture = context.computeOnClient(client -> testPicture());
		context.runOnClient(client -> kuba.setProfile("Kuba", picture));
		context.runOnClient(client -> kuba.send(kuba.open(me), "gg wp, rewanż jutro o 18?"));
		context.waitTicks(10);
		context.runOnClient(client -> bot.send(bot.open(me), "Hej! Wbijasz dziś na serwer? Mam nowy preset nieba"));
		context.waitTicks(20);
		context.takeScreenshot("messages-banner");

		// The pause menu: the Messages tile with the unread count, the banners over the menu. The mouse goes onto
		// the newest banner (top right) as soon as the menu is open: a banner the mouse is on stays, so it is still there
		// for the click however slowly the frames come (it goes 5.5 seconds after it came otherwise).
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(1);
		context.getInput().setCursorPos(1060, 56);
		context.waitTicks(11);
		context.takeScreenshot("messages-pause");

		// A click on the newest banner opens its conversation at that message.
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(15);
		context.takeScreenshot("messages-from-banner");
		String opened = context.computeOnClient(client -> client.currentScreen instanceof MessagesScreen screen && screen.selected() != null
			? screen.selected().contact().name() : String.valueOf(client.currentScreen));
		if (!"V1zirBot".equals(opened)) throw new AssertionError("The banner opened " + opened + " instead of V1zirBot's conversation");

		context.runOnClient(client -> ((MessagesScreen) client.currentScreen).sendText("Jasne, za 5 minut jestem. Który serwer?"));
		context.waitTicks(10);
		context.runOnClient(client -> bot.viewing(bot.find(me)));
		context.waitTicks(10);
		context.runOnClient(client -> bot.typing(bot.find(me)));
		context.waitTicks(6);
		context.takeScreenshot("messages-conversation");

		// Emoji, as on Discord: ":so" lists the emoji over the field (:sob: first), Tab puts it in, ":fire:" turns into
		// its emoji as its colon is typed; sent, the bubble shows them in colour and the text carries the real emoji.
		context.getInput().typeChars(":so");
		context.waitTicks(4);
		context.takeScreenshot("messages-emoji-suggestions");
		context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
		context.getInput().typeChars("haha :fire: :heart: :skull:");
		context.waitTicks(4);
		context.takeScreenshot("messages-emoji-typed");
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(10);
		context.takeScreenshot("messages-emoji");
		String sentText = context.computeOnClient(client -> {
			Conversation conversation = Messages.service().find("V1zirBot");
			Message last = conversation == null ? null : conversation.last();
			return last == null ? "" : last.text();
		});
		System.out.println("V1ZIR-MESSAGES emoji sent: " + sentText);
		if (!sentText.startsWith(Character.toString(0x1F62D)) || !sentText.contains(Character.toString(0x1F525))) {
			throw new AssertionError("The message should start with the sob emoji and carry the fire one, it is: " + sentText);
		}
		int state = context.computeOnClient(client -> {
			Conversation conversation = Messages.service().find("V1zirBot");
			Message last = conversation == null ? null : conversation.last();
			return last == null ? -1 : last.state();
		});
		if (state != Message.READ) throw new AssertionError("The reply should show as read, its state is " + state);
		String kubaShown = context.computeOnClient(client -> {
			Conversation conversation = Messages.service().find("Kuba_PL");
			return conversation == null ? "none" : conversation.contact().displayName() + (conversation.contact().avatar() != null ? " +picture" : "");
		});
		if (!"Kuba +picture".equals(kubaShown)) throw new AssertionError("Kuba_PL's name and picture should have come, they are " + kubaShown);

		// This account's own profile: the editor, a name typed and saved; Kuba_PL's game gets it.
		context.runOnClient(client -> ((MessagesScreen) client.currentScreen).editProfile());
		context.waitTicks(4);
		context.getInput().typeChars("Tester 01");
		context.waitTicks(10);
		context.takeScreenshot("messages-profile");
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(10);
		String mine = context.computeOnClient(client -> {
			Conversation conversation = kuba.find(me);
			return conversation == null ? "none" : conversation.contact().displayName();
		});
		if (!"Tester 01".equals(mine)) throw new AssertionError("Kuba_PL's game should show this account as Tester 01, it shows " + mine);

		context.runOnClient(client -> bot.send(bot.find(me), "Play.v1zir.pl, czekam przy spawnie"));
		context.waitTicks(10);
		context.runOnClient(client -> ((MessagesScreen) client.currentScreen).newConversation());
		context.getInput().typeChars("Steve_");
		context.waitTicks(6);
		context.takeScreenshot("messages-new");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(3);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(5);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		relayCheck(context);
	}

	/**
	 * Two throwaway players on the real relay (EMQX, over TLS): one writes, the other must get it. Logged as
	 * V1ZIR-RELAY-CHECK; the network of a CI runner is not the mod's to fail the test over.
	 */
	private static void relayCheck(ClientGameTestContext context) {
		Path dir = context.computeOnClient(client -> client.runDirectory.toPath().resolve("v1zir-relay-check"));
		String tag = Long.toHexString(System.nanoTime() & 0xFFFFFFFL);
		List<Message> received = new java.util.concurrent.CopyOnWriteArrayList<>();
		ChatService[] pair = context.computeOnClient(client -> new ChatService[]{
			Messages.peer("cia" + tag, new MqttTransport("broker.emqx.io", 8883, true), dir, (conversation, message) -> {}),
			Messages.peer("cib" + tag, new MqttTransport("broker.emqx.io", 8883, true), dir, (conversation, message) -> received.add(message))});
		context.runOnClient(client -> {
			pair[0].start(false);
			pair[1].start(false);
		});
		long started = System.currentTimeMillis();
		int ticks = 0;
		while (ticks < 400 && !context.computeOnClient(client -> pair[0].status() == ChatService.Status.ONLINE && pair[1].status() == ChatService.Status.ONLINE)) {
			context.waitTick();
			ticks++;
		}
		String result;
		if (ticks >= 400) {
			result = "failed: no connection (" + context.computeOnClient(client -> pair[0].status() + " " + pair[0].error()) + ")";
		} else {
			long connected = System.currentTimeMillis() - started;
			context.waitTicks(10);
			context.runOnClient(client -> pair[0].send(pair[0].open("cib" + tag), "relay check " + tag));
			ticks = 0;
			while (ticks < 400 && received.isEmpty()) {
				context.waitTick();
				ticks++;
			}
			result = received.isEmpty() ? "failed: nothing arrived" : "ok, connected in " + connected + " ms, message in " + ticks * 50 + " ms";
		}
		System.out.println("V1ZIR-RELAY-CHECK " + result);
		context.runOnClient(client -> {
			pair[0].stop();
			pair[1].stop();
		});
	}

	private static void resize(ClientGameTestContext context, int width, int height) {
		context.getInput().resizeWindow(width, height);
		context.runOnClient(client -> {
			client.options.getGuiScale().setValue(2);
			client.onResolutionChanged();
		});
		context.waitTick();
	}

	private static void mainMenu(ClientGameTestContext context) {
		context.waitForScreen(V1zirMainMenu.class);
		// The menu opens on the lock screen. Drag it part of the way up and hold it there, let go below the
		// threshold so it springs back, then open it with a key.
		context.waitTicks(40);
		context.takeScreenshot("lock-screen");
		context.getInput().setCursorPos(640, 600);
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		for (int step = 0; step < 4; step++) {
			context.getInput().moveCursor(0, -30);
			context.waitTick();
		}
		context.takeScreenshot("lock-screen-drag");
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(20);

		// Holding the mouse button still on an empty spot opens the lock screen's wallpaper picker; the right arrow
		// moves to the next card (the test input has no mouse wheel) and Escape cancels.
		openWallpaperPicker(context, 200, 200, "wallpaper-edit-lock");
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		context.waitTicks(15);
		context.takeScreenshot("wallpaper-edit-lock-next");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(20);
		context.getInput().pressKey(GLFW.GLFW_KEY_SPACE);

		// Intro: the lock screen slides away and the menu comes up from below.
		for (int frame = 0; frame < 4; frame++) {
			context.waitTicks(frame == 0 ? 1 : 3);
			context.takeScreenshot("main-menu-intro-" + frame);
		}
		context.waitTicks(40);
		context.takeScreenshot("main-menu");
		bench(context, "main-menu");

		// Hover the dock's Multiplayer tile: the tiles swell under the pointer and its name comes up over it.
		double[] cursor = context.computeOnClient(client -> {
			Object dock = field(client.currentScreen, V1zirMainMenu.class, "dock");
			for (Object item : (List<?>) field(dock, dock.getClass(), "items")) {
				if ((int) field(item, item.getClass().getSuperclass(), "icon") == Icons.USERS) return center(client, item);
			}
			throw new AssertionError("The dock has no Multiplayer tile");
		});
		context.getInput().setCursorPos(cursor[0], cursor[1]);
		context.waitTicks(10);
		context.takeScreenshot("main-menu-hover");
		// A click opens its place on a pane that grows out of the tile and, on the way back, goes into it again.
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitForScreen(MultiplayerScreen.class);
		context.waitTicks(3);
		context.takeScreenshot("main-menu-opening");
		context.waitTicks(20);
		context.takeScreenshot("main-menu-opened");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(V1zirMainMenu.class);
		context.waitTicks(3);
		context.takeScreenshot("main-menu-closing");
		context.waitTicks(17);

		// The same on the home screen, beside the dock.
		openWallpaperPicker(context, 200, 560, "wallpaper-edit-home");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(20);

		// A swipe up from an empty spot brings the lock screen back: it rises from the bottom with the cursor.
		context.getInput().setCursorPos(200, 660);
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		for (int step = 0; step < 4; step++) {
			context.getInput().moveCursor(0, -45);
			context.waitTick();
		}
		context.takeScreenshot("main-menu-swipe-up");
		for (int step = 0; step < 4; step++) {
			context.getInput().moveCursor(0, -45);
			context.waitTick();
		}
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(30);
		context.takeScreenshot("main-menu-relocked");

		// Locked again: hovering the multiplayer quick action shows its name, and a click unlocks straight into
		// the multiplayer screen, which goes back to the home screen.
		context.runOnClient(client -> {
			LockScreen.lock();
			client.setScreen(new V1zirMainMenu());
		});
		context.waitTicks(40);
		double[] multiplayer = context.computeOnClient(client -> {
			Object lock = field(client.currentScreen, V1zirMainMenu.class, "lock");
			Object widgets = field(lock, LockScreen.class, "widgets");
			float[] box = (float[]) field(widgets, widgets.getClass(), "box");
			int i = (int) field(null, widgets.getClass(), "MULTI") * 4;
			double scale = client.getWindow().getScaleFactor();
			return new double[]{(box[i] + box[i + 2] / 2f) * scale, (box[i + 1] + box[i + 3] / 2f) * scale};
		});
		context.getInput().setCursorPos(multiplayer[0], multiplayer[1]);
		context.waitTicks(10);
		context.takeScreenshot("lock-screen-action");
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitForScreen(MultiplayerScreen.class);
		context.waitTicks(2);
		context.takeScreenshot("lock-screen-multiplayer-entering");
		context.waitTicks(25);
		context.takeScreenshot("lock-screen-multiplayer");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(V1zirMainMenu.class);
		context.waitTicks(10);
		context.getInput().setCursorPos(640, 360);
		accounts(context);
	}

	/**
	 * The name pill opens the accounts panel. A nickname typed into it becomes an offline account the game plays as (its
	 * name, the UUID offline servers give it, no chat keys), and the cross on its row forgets it and goes back to the
	 * launcher's account.
	 */
	private static void accounts(ClientGameTestContext context) {
		String launcher = context.computeOnClient(client -> client.getSession().getUsername());
		double[] pill = context.computeOnClient(client -> {
			Object bar = field(client.currentScreen, V1zirMainMenu.class, "bar");
			return center(client, field(bar, bar.getClass(), "account"));
		});
		context.getInput().setCursorPos(pill[0], pill[1]);
		context.waitTicks(8);
		context.takeScreenshot("main-menu-pill-hover");
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		// Caught while it unrolls from the pill, then open.
		context.waitTicks(1);
		context.takeScreenshot("main-menu-accounts-opening");
		context.waitTicks(14);
		context.takeScreenshot("main-menu-accounts");

		context.getInput().typeChars("V1zirTester");
		context.waitTicks(5);
		context.takeScreenshot("main-menu-accounts-typing");
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		// Caught as the new row comes in, the pill glides down to it, its tick pops in and the name pill's head turns over.
		context.waitTicks(2);
		context.takeScreenshot("main-menu-accounts-adding");
		context.waitTicks(13);
		context.runOnClient(client -> {
			String name = client.getSession().getUsername();
			if (!"V1zirTester".equals(name)) throw new AssertionError("Playing as " + name + " after adding V1zirTester");
			if (!Uuids.getOfflinePlayerUuid("V1zirTester").equals(client.getSession().getUuidOrNull())) {
				throw new AssertionError("The offline account does not have its offline UUID");
			}
			if (client.getProfileKeys() != ProfileKeys.MISSING) throw new AssertionError("The offline account kept the launcher's chat keys");
			if (client.getGameProfile() == null) throw new AssertionError("No game profile for the offline account");
		});
		context.takeScreenshot("main-menu-accounts-added");

		// Back to the launcher's account (the first row): the pill glides up to it. (The panel's lengths are for a screen
		// 360 high, which this one is.)
		double[] firstRow = context.computeOnClient(client -> {
			Object panel = field(client.currentScreen, V1zirMainMenu.class, "accounts");
			Class<?> type = panel.getClass();
			float x = (float) field(panel, type, "x");
			float listY = (float) field(panel, type, "listY");
			float width = (float) field(null, type, "WIDTH");
			float row = (float) field(null, type, "ROW");
			double scale = client.getWindow().getScaleFactor();
			return new double[]{(x + width / 2f) * scale, (listY + (row - 2f) / 2f) * scale};
		});
		context.getInput().setCursorPos(firstRow[0], firstRow[1]);
		context.waitTicks(4);
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(1);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.takeScreenshot("main-menu-accounts-switching");
		context.waitTicks(12);
		context.takeScreenshot("main-menu-accounts-switched");
		context.runOnClient(client -> {
			String name = client.getSession().getUsername();
			if (!launcher.equals(name)) throw new AssertionError("Playing as " + name + " after picking " + launcher);
		});

		// V1zirTester's row is the second: hovered, the cross shows at its right end, and a click there forgets it.
		double[] cross = context.computeOnClient(client -> {
			Object panel = field(client.currentScreen, V1zirMainMenu.class, "accounts");
			Class<?> type = panel.getClass();
			float x = (float) field(panel, type, "x");
			float listY = (float) field(panel, type, "listY");
			float width = (float) field(null, type, "WIDTH");
			float row = (float) field(null, type, "ROW");
			double scale = client.getWindow().getScaleFactor();
			return new double[]{(x + width - 15f) * scale, (listY + row + (row - 2f) / 2f) * scale};
		});
		context.getInput().setCursorPos(cross[0], cross[1]);
		context.waitTicks(8);
		context.takeScreenshot("main-menu-accounts-remove");
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		// Caught as its row closes up and the panel shrinks round the one left.
		context.waitTicks(1);
		context.takeScreenshot("main-menu-accounts-removing");
		context.waitTicks(4);
		context.runOnClient(client -> {
			String name = client.getSession().getUsername();
			if (!launcher.equals(name)) throw new AssertionError("Playing as " + name + " after forgetting V1zirTester, not as " + launcher);
			if (Accounts.all().size() != 1) throw new AssertionError("Accounts left after forgetting V1zirTester: " + Accounts.all());
		});
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		context.getInput().setCursorPos(640, 360);
	}

	/** The middle of something on the home screen that can be clicked (a Spot of the dock or the bar), in window pixels. */
	private static double[] center(MinecraftClient client, Object spot) {
		Class<?> type = spot.getClass();
		while (!type.getSimpleName().equals("Spot")) type = type.getSuperclass();
		double scale = client.getWindow().getScaleFactor();
		return new double[]{((float) field(spot, type, "x") + (float) field(spot, type, "w") / 2f) * scale,
			((float) field(spot, type, "y") + (float) field(spot, type, "h") / 2f) * scale};
	}

	/** Holds the left mouse button still at (x, y) in window pixels past the three seconds and shoots the picker. */
	private static void openWallpaperPicker(ClientGameTestContext context, double x, double y, String name) {
		context.getInput().setCursorPos(x, y);
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		// Ticks follow real time, at most one per frame, so this is at least 3.3 seconds.
		context.waitTicks(66);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(20);
		context.takeScreenshot(name);
	}

	/** Every way back to the title screen must land on our menu, never on the vanilla one. */
	private static void vanillaMenuNeverShows(ClientGameTestContext context) {
		context.setScreen(() -> {
			MinecraftClient client = MinecraftClient.getInstance();
			return new OptionsScreen(client.currentScreen, client.options);
		});
		context.waitTicks(10);
		context.takeScreenshot("options-from-menu");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(2);
		assertMainMenu(context, "closing Options with Escape");

		context.setScreen(() -> null);
		context.waitTicks(2);
		assertMainMenu(context, "setScreen(null) outside a world");

		context.setScreen(TitleScreen::new);
		context.waitTicks(2);
		assertMainMenu(context, "opening the vanilla TitleScreen");

		// First launch: vanilla opens the accessibility onboarding screen before the title screen.
		context.setScreen(() -> new AccessibilityOnboardingScreen(MinecraftClient.getInstance().options, () -> {}));
		context.waitTicks(2);
		assertMainMenu(context, "the first-launch accessibility onboarding screen");
	}

	/**
	 * The loading screen while the resource packs reload, in the client's style and then in the PS5 style, and the PS5
	 * style menu: home picked, then the next tile, then the Multiplayer tab with two servers in the list.
	 */
	/**
	 * The PS5 style's start, as a console's (BootScreen; it plays only when the game starts, so here it is opened as it
	 * is, after checking it would not play again): its clock stood at each moment
	 * for a picture (the mark, the notice over the teal glow, the glow alone, the warm discs, the pull of focus, the
	 * specks sharp, the dust on black, the stage, "Welcome back" with the accounts), then Enter picks the account in focus and the home comes in from it, its row spreading over
	 * the stage; last the picked tile's shine half way across it.
	 */
	private static void ps5Boot(ClientGameTestContext context) {
		// Only when the game starts: the Normal style's menu has shown already, so the PS5 style's menu is the home.
		boolean due = context.computeOnClient(client -> BootScreen.due());
		System.out.println("V1ZIR-BOOT due after a main menu showed: " + due);
		if (due) throw new AssertionError("The start would play again after a main menu showed");
		context.runOnClient(client -> BootScreen.testTime = 0.1f);
		context.setScreen(BootScreen::new);
		context.waitTicks(5);
		float[] moments = {0.5f, 4.6f, 8.05f, 8.75f, 8.95f, 9.12f, 9.33f, 10.4f, 12.5f};
		String[] names = {"mark", "notice", "glow", "bokeh", "focus", "specks", "dust", "stage", "welcome"};
		for (int i = 0; i < moments.length; i++) {
			float at = moments[i];
			context.runOnClient(client -> BootScreen.testTime = at);
			context.waitTicks(i == moments.length - 1 ? 10 : 3);
			context.takeScreenshot("ps5-boot-" + names[i]);
		}
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.runOnClient(client -> BootScreen.testTime = 12.62f);
		context.waitTicks(3);
		context.takeScreenshot("ps5-boot-picked");
		// On past the pick: the start opens the home.
		context.runOnClient(client -> BootScreen.testTime = 13.4f);
		context.waitTicks(6);
		context.runOnClient(client -> BootScreen.testTime = Float.NaN);
		String home = context.computeOnClient(client -> client.currentScreen == null ? "null" : client.currentScreen.getClass().getName());
		System.out.println("V1ZIR-BOOT after the pick: " + home);
		context.takeScreenshot("ps5-boot-home-coming");
		context.waitTicks(50);
		context.runOnClient(client -> ConsoleMenu.shineTest = 0.45f);
		context.waitTicks(2);
		context.takeScreenshot("ps5-home-shine");
		context.runOnClient(client -> ConsoleMenu.shineTest = Float.NaN);
		context.waitTicks(2);
		context.takeScreenshot("ps5-home");
		ps5Accounts(context);
	}

	/**
	 * The PS5 style's accounts card and its Add Account page, with the keys as a controller's D-pad works them: up onto
	 * the top bar, along it to the head, Enter opens the card on the account in use; down to Add Account, Enter opens
	 * its page with the focus on the keyboard. A name is typed, one more letter with the keyboard on the screen, and
	 * Add (under the keys) makes the account, which plays; the card then lists it, and it is forgotten again.
	 */
	private static void ps5Accounts(ClientGameTestContext context) {
		String launcher = context.computeOnClient(client -> client.getSession().getUsername());
		context.getInput().pressKey(GLFW.GLFW_KEY_UP);
		context.getInput().pressKey(GLFW.GLFW_KEY_UP);
		for (int i = 0; i < 12; i++) context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(12);
		context.takeScreenshot("ps5-accounts");
		context.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		context.waitTicks(4);
		context.takeScreenshot("ps5-accounts-add");
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitForScreen(AddAccountScreen.class);
		context.getInput().typeChars("V1zirPad");
		context.waitTicks(10);
		context.takeScreenshot("ps5-add-account");
		// The keys start on q: up to 1, right to 2, Cross types it.
		context.getInput().pressKey(GLFW.GLFW_KEY_UP);
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		context.waitTicks(4);
		context.takeScreenshot("ps5-add-account-keys");
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		for (int i = 0; i < 4; i++) context.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		context.waitTicks(4);
		context.takeScreenshot("ps5-add-account-ready");
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitForScreen(ConsoleMenu.class);
		context.waitTicks(20);
		String playing = context.computeOnClient(client -> client.getSession().getUsername());
		if (!"V1zirPad2".equals(playing)) throw new AssertionError("Playing as " + playing + " after adding V1zirPad2 on its page");
		// The keys are still on the head: Enter shows the card with the new account in it.
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(12);
		context.takeScreenshot("ps5-accounts-added");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(6);
		context.runOnClient(client -> {
			for (Accounts.Account account : Accounts.all()) {
				if (account.name().equals("V1zirPad2")) Accounts.remove(client, account);
			}
			String name = client.getSession().getUsername();
			if (!launcher.equals(name)) throw new AssertionError("Playing as " + name + " after forgetting V1zirPad2, not as " + launcher);
		});
	}

	private static void loadingAndPs5(ClientGameTestContext context) {
		intro(context);
		reloadShot(context, "loading-screen");
		context.runOnClient(client -> {
			ServerList list = new ServerList(client);
			list.loadFile();
			// A real server first: its icon comes with its ping, and the menu shows it enlarged.
			list.add(new ServerInfo("CraftCube", "craftcube.pl", ServerInfo.ServerType.OTHER), false);
			list.add(new ServerInfo("V1zir Test", "play.example.net", ServerInfo.ServerType.OTHER), false);
			list.add(new ServerInfo("Lobby", "lobby.example.net:25566", ServerInfo.ServerType.OTHER), false);
			list.saveFile();
			ModuleManager.get(ThemeModule.class).styleTheme.set("PS5");
		});
		ps5Boot(context);
		context.setScreen(MainMenus::create);
		context.waitTicks(40);
		String screen = context.computeOnClient(client -> client.currentScreen == null ? "null" : client.currentScreen.getClass().getName());
		if (!screen.equals(ConsoleMenu.class.getName())) throw new AssertionError("With the PS5 style theme the menu is " + screen);
		context.takeScreenshot("main-menu-ps5");
		bench(context, "main-menu-ps5");
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		context.waitTicks(15);
		context.takeScreenshot("main-menu-ps5-next");
		context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
		context.waitTicks(10);
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		context.waitTicks(15);
		context.takeScreenshot("main-menu-ps5-multiplayer");
		serverIcon(context);
		reloadShot(context, "loading-screen-ps5");
		context.runOnClient(client -> {
			ServerList list = new ServerList(client);
			list.loadFile();
			while (list.size() > 0) list.remove(list.get(0));
			list.saveFile();
			ModuleManager.get(ThemeModule.class).styleTheme.reset();
		});
		context.setScreen(MainMenus::create);
		context.waitTicks(10);
		assertMainMenu(context, "going back to the Normal style theme");
	}

	/**
	 * The first server's icon as its ping brings it: the menu saves it to the list (so this waits for it there, half a
	 * minute at most, as the server may be slow or away), the log gets the icon itself (V1ZIR-FAVICON, Base64 PNG) and a
	 * picture shows its tile and the large icon of the picked tile, enlarged. Not a failure when the server is away.
	 */
	private static void serverIcon(ClientGameTestContext context) {
		boolean came = false;
		for (int i = 0; i < 30 && !came; i++) {
			context.waitTicks(20);
			came = context.computeOnClient(client -> {
				ServerList list = new ServerList(client);
				list.loadFile();
				return list.size() > 0 && list.get(0).getFavicon() != null;
			});
		}
		String favicon = context.computeOnClient(client -> {
			ServerList list = new ServerList(client);
			list.loadFile();
			byte[] bytes = list.size() > 0 ? list.get(0).getFavicon() : null;
			return bytes == null ? "none" : java.util.Base64.getEncoder().encodeToString(bytes);
		});
		System.out.println("V1ZIR-FAVICON " + favicon);
		// Enlarged off the render thread, then faded in.
		context.waitTicks(30);
		context.takeScreenshot("main-menu-ps5-server-icon");
		bench(context, "main-menu-ps5-server");
	}

	/**
	 * The audio of Hit Sound and Voice Chat Music decodes: a built-in sample whole and streamed as voice chat audio
	 * (48 kHz mono), then the same as a WAV file; and a hit sound plays without an error, sound device or not.
	 */
	private static void audio(ClientGameTestContext context) {
		String result = context.computeOnClient(client -> {
			try (InputStream in = V1zirClientGameTest.class.getResourceAsStream("/assets/v1zir/sounds/hit/bubble.ogg")) {
				byte[] bytes = in.readAllBytes();
				Pcm pcm = AudioFiles.decode(bytes, "bubble.ogg");
				Path ogg = Files.createTempFile("v1zir-audio", ".ogg");
				Files.write(ogg, bytes);
				int streamed = streamed(ogg);
				// The same sound as a WAV file, through Java's own audio.
				Path wav = Files.createTempFile("v1zir-audio", ".wav");
				byte[] raw = new byte[pcm.samples().length * 2];
				for (int i = 0; i < pcm.samples().length; i++) {
					raw[i * 2] = (byte) pcm.samples()[i];
					raw[i * 2 + 1] = (byte) (pcm.samples()[i] >> 8);
				}
				javax.sound.sampled.AudioFormat format = new javax.sound.sampled.AudioFormat(pcm.rate(), 16, pcm.channels(), true, false);
				try (javax.sound.sampled.AudioInputStream stream = new javax.sound.sampled.AudioInputStream(new java.io.ByteArrayInputStream(raw), format,
					pcm.samples().length / pcm.channels())) {
					javax.sound.sampled.AudioSystem.write(stream, javax.sound.sampled.AudioFileFormat.Type.WAVE, wav.toFile());
				}
				Pcm fromWav = AudioFiles.decode(wav);
				int streamedWav = streamed(wav);
				Files.deleteIfExists(ogg);
				Files.deleteIfExists(wav);
				// An MP3 file (a short tone made for the test): whole, and streamed.
				Path mp3 = Files.createTempFile("v1zir-audio", ".mp3");
				try (InputStream tone = V1zirClientGameTest.class.getResourceAsStream("/v1zir-test-tone.mp3")) {
					Files.write(mp3, tone.readAllBytes());
				}
				Pcm fromMp3 = AudioFiles.decode(mp3);
				int streamedMp3 = streamed(mp3);
				Files.deleteIfExists(mp3);
				return pcm.samples().length + " " + pcm.rate() + " " + pcm.channels() + " " + streamed + " " + fromWav.samples().length + " " + streamedWav
					+ " " + fromMp3.samples().length + " " + fromMp3.rate() + " " + fromMp3.channels() + " " + streamedMp3;
			} catch (IOException | RuntimeException e) {
				return "failed " + e;
			}
		});
		System.out.println("V1ZIR-AUDIO samples, rate, channels, streamed at 48 kHz, WAV samples, WAV streamed, MP3 samples, rate, channels, streamed: " + result);
		if (result.startsWith("failed")) throw new AssertionError("The audio did not decode: " + result);
		String[] parts = result.split(" ");
		int samples = Integer.parseInt(parts[0]);
		int rate = Integer.parseInt(parts[1]);
		int streamed = Integer.parseInt(parts[3]);
		int expected = Math.round(samples / (float) Integer.parseInt(parts[2]) * MusicFeed.RATE / rate);
		if (samples < 5000 || Math.abs(streamed - expected) > 64 || Integer.parseInt(parts[4]) != samples || Math.abs(Integer.parseInt(parts[5]) - expected) > 64) {
			throw new AssertionError("The audio decoded wrong: " + result + " (streamed should be about " + expected + ")");
		}
		// The tone is half a second at 44.1 kHz, mono; the encoder adds a little silence at the ends.
		int mp3 = Integer.parseInt(parts[6]);
		int mp3Streamed = Integer.parseInt(parts[9]);
		if (Integer.parseInt(parts[7]) != 44100 || Integer.parseInt(parts[8]) != 1 || mp3 < 21000 || mp3 > 28000
			|| Math.abs(mp3Streamed - Math.round(mp3 * (float) MusicFeed.RATE / 44100)) > 64) {
			throw new AssertionError("The MP3 decoded wrong: " + result);
		}
		context.runOnClient(client -> {
			HitSoundModule hit = ModuleManager.get(HitSoundModule.class);
			boolean was = hit.isEnabled();
			hit.setEnabled(true, false);
			hit.onHit();
			hit.sound.set("Custom");
			hit.onHit();
			hit.sound.reset();
			hit.setEnabled(was, false);
		});
	}

	private static int streamed(Path file) throws IOException {
		int total = 0;
		short[] buffer = new short[MusicFeed.FRAME];
		try (AudioFiles.MonoStream stream = AudioFiles.open(file, MusicFeed.RATE)) {
			for (int n; (n = stream.read(buffer, 0, buffer.length)) >= 0; ) total += n;
		}
		return total;
	}

	/** Reloads the resource packs, shoots the loading screen once it has come in, then waits for the load to end. */
	/**
	 * A video as the lock screen's wallpaper (CI puts a short test video in the wallpapers folder, and an ffmpeg on the
	 * PATH as Linux has no bundled one): it plays, two pictures a second and a half apart show different frames
	 * (V1ZIR-VIDEO), and the default comes back after.
	 */
	private static void videoWallpaper(ClientGameTestContext context) {
		// The test video is made here, into the wallpapers folder: the game test clears its run folder before it starts,
		// so one put there by the workflow beforehand is gone by now.
		java.nio.file.Path ffmpeg = FFmpeg.binary();
		if (ffmpeg != null) {
			try {
				java.nio.file.Path video = Wallpapers.folder().resolve("ci-video.mp4");
				Files.createDirectories(video.getParent());
				Process make = new ProcessBuilder(ffmpeg.toString(), "-y", "-hide_banner", "-loglevel", "error", "-f", "lavfi", "-i",
					"testsrc2=size=640x360:rate=24", "-t", "4", "-pix_fmt", "yuv420p", video.toString()).redirectErrorStream(true).start();
				String said = new String(make.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
				System.out.println("V1ZIR-VIDEO test video made: exit " + make.waitFor() + (said.isEmpty() ? "" : ", " + said));
			} catch (IOException e) {
				System.out.println("V1ZIR-VIDEO could not make the test video: " + e);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
		// The wallpapers before, put back after.
		String[] before = context.computeOnClient(client -> {
			Wallpapers.Screen[] screens = Wallpapers.Screen.values();
			String[] ids = new String[screens.length];
			for (int i = 0; i < screens.length; i++) ids[i] = Wallpapers.selected(screens[i]).id;
			return ids;
		});
		String found = context.computeOnClient(client -> {
			Wallpapers.refresh();
			for (Wallpaper wallpaper : Wallpapers.all()) {
				if (wallpaper.video()) {
					// On both screens: the menu the test opens may show either.
					for (Wallpapers.Screen screen : Wallpapers.Screen.values()) Wallpapers.apply(screen, wallpaper, new WallpaperStyle());
					return wallpaper.id;
				}
			}
			return "none";
		});
		System.out.println("V1ZIR-VIDEO video wallpaper " + found + ", ffmpeg " + context.computeOnClient(client -> String.valueOf(FFmpeg.binary())));
		if (found.equals("none")) return;
		context.setScreen(MainMenus::create);
		context.waitTicks(60);
		context.takeScreenshot("wallpaper-video-1");
		context.waitTicks(30);
		context.takeScreenshot("wallpaper-video-2");
		context.runOnClient(client -> {
			Wallpapers.Screen[] screens = Wallpapers.Screen.values();
			for (int i = 0; i < screens.length; i++) {
				for (Wallpaper wallpaper : Wallpapers.all()) {
					if (wallpaper.id.equals(before[i])) Wallpapers.apply(screens[i], wallpaper, new WallpaperStyle());
				}
			}
		});
		context.waitTicks(5);
	}

	/**
	 * The game's start: the logo forms out of specks of light (played here on a reload, as the start itself comes
	 * before the test). Pictures as it forms, each with the moment of the intro it shows (V1ZIR-INTRO).
	 */
	private static void intro(ClientGameTestContext context) {
		context.runOnClient(client -> {
			LoadingScreen.introOnNextLoad();
			client.reloadResources();
		});
		for (int i = 0; i < 200 && context.computeOnClient(client -> client.getOverlay() == null); i++) context.waitTick();
		int[] at = {2, 4, 6, 8, 11, 15, 22, 32};
		int waited = 0;
		for (int i = 0; i < at.length; i++) {
			context.waitTicks(at[i] - waited);
			waited = at[i];
			float seconds = context.computeOnClient(client -> client.getOverlay() != null ? LoadingScreen.shownSeconds() : -1f);
			context.takeScreenshot("loading-intro-" + (i + 1));
			System.out.println("V1ZIR-INTRO loading-intro-" + (i + 1) + " at " + seconds + " s");
		}
		for (int i = 0; i < 3000 && context.computeOnClient(client -> client.getOverlay() != null); i++) context.waitTick();
		context.waitTicks(5);
	}

	/**
	 * Anti Crash: the server asks for two billion particles at once (the game would loop over all of them in one
	 * frame and hang) and sends a message of forty thousand letters; the client goes on (V1ZIR-ANTICRASH, how long the
	 * next ticks took) and the message is not shown.
	 */
	private static void antiCrash(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		long start = System.nanoTime();
		singleplayer.getServer().runCommand("execute as @a at @s run particle minecraft:flame ~ ~1 ~3 0.6 0.6 0.6 0 2000000000 force");
		context.waitTicks(10);
		System.out.println("V1ZIR-ANTICRASH two billion particles asked, ten ticks later after " + (System.nanoTime() - start) / 1.0e9 + " s");
		context.takeScreenshot("anti-crash-particles");
		String huge = "A".repeat(40_000);
		singleplayer.getServer().runCommand("tellraw @a {\"text\":\"" + huge + "\"}");
		context.waitTicks(5);
		String last = context.computeOnClient(client -> {
			var messages = ((ChatHudAccessor) client.inGameHud.getChatHud()).v1zir$messages();
			return messages.isEmpty() ? "none" : messages.get(0).content().getString();
		});
		System.out.println("V1ZIR-ANTICRASH after a message of 40000 letters the last chat line is " + (last.length() > 80 ? last.length() + " letters" : "\"" + last + "\""));
		context.takeScreenshot("anti-crash-text");
	}

	/**
	 * Chunk Animator: just after a jump to ground not yet loaded, the new chunk sections come in rising from below
	 * (slow here, for CI's low frame rate). Pictures as they rise and once they have settled, each with how many
	 * sections the game's renderer moved in its last frame (V1ZIR-CHUNKS; Sodium moves them in its shader, uncounted).
	 */
	private static void chunkAnimator(ClientGameTestContext context, TestSingleplayerContext singleplayer, String prefix) {
		context.runOnClient(client -> {
			ChunkAnimatorModule module = ModuleManager.get(ChunkAnimatorModule.class);
			module.setEnabled(true, false);
			module.duration.set(2.0);
			module.distance.set(24.0);
			client.options.setPerspective(Perspective.FIRST_PERSON);
		});
		// The test world is flat, so the same height is ground there too.
		singleplayer.getServer().runCommand("execute as @a at @s run tp @s ~2400 ~ ~ 30 12");
		int[] at = {6, 12, 20, 30, 45, 160};
		int waited = 0;
		for (int i = 0; i < at.length; i++) {
			context.waitTicks(at[i] - waited);
			waited = at[i];
			int moved = context.computeOnClient(client -> ChunkAnimation.movedLastFrame());
			context.takeScreenshot(prefix + "chunk-animator-" + (i + 1));
			System.out.println("V1ZIR-CHUNKS " + prefix + "chunk-animator-" + (i + 1) + " after " + at[i] + " ticks: " + moved + " sections moving");
		}
		context.runOnClient(client -> {
			ChunkAnimatorModule module = ModuleManager.get(ChunkAnimatorModule.class);
			module.duration.reset();
			module.distance.reset();
			module.setEnabled(false, false);
		});
	}

	private static void reloadShot(ClientGameTestContext context, String name) {
		context.runOnClient(client -> client.reloadResources());
		for (int i = 0; i < 200 && context.computeOnClient(client -> client.getOverlay() == null); i++) context.waitTick();
		context.waitTicks(14);
		boolean loading = context.computeOnClient(client -> client.getOverlay() != null);
		context.takeScreenshot(name);
		System.out.println("V1ZIR-LOADING " + name + " overlay shown: " + loading);
		for (int i = 0; i < 3000 && context.computeOnClient(client -> client.getOverlay() != null); i++) context.waitTick();
		context.waitTicks(5);
	}

	private static void assertMainMenu(ClientGameTestContext context, String action) {
		String screen = context.computeOnClient(client -> client.currentScreen == null ? "null" : client.currentScreen.getClass().getName());
		if (!screen.equals(V1zirMainMenu.class.getName())) {
			context.takeScreenshot("unexpected-screen");
			throw new AssertionError("After " + action + " the screen is " + screen + " instead of the V1zir main menu");
		}
	}

	private static void sky(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		look(singleplayer, 0, -25);
		singleplayer.getServer().runCommand("time set 6000");
		// Let chunk meshing finish so the first measurement is not inflated.
		context.waitTicks(100);
		bench(context, "world-vanilla-sky");
		context.runOnClient(client -> ModuleManager.get(ShaderSkyModule.class).setEnabled(true, false));

		skyShot(context, singleplayer, SkyPreset.REALISTIC, 6000, "sky-realistic-noon");
		look(singleplayer, 90, -8);
		skyShot(context, singleplayer, SkyPreset.REALISTIC, 12300, "sky-realistic-sunset");
		look(singleplayer, 0, -40);
		skyShot(context, singleplayer, SkyPreset.REALISTIC, 18000, "sky-realistic-night");
		look(singleplayer, 0, -25);
		for (SkyPreset preset : List.of(SkyPreset.MAGMA, SkyPreset.AURORA, SkyPreset.NEBULA, SkyPreset.SUNSET,
			SkyPreset.INK, SkyPreset.SYNTHWAVE, SkyPreset.BLOOD_MOON, SkyPreset.PLASMA, SkyPreset.LAGOON, SkyPreset.WINTER)) {
			skyShot(context, singleplayer, preset, 18000, "sky-" + preset.name().toLowerCase().replace('_', '-'));
		}
		// Recoloured: Ink in two picked colours and as a rainbow, Magma and the Blood Moon in colours of their own.
		skyColors(context, "Custom", 0xFFFF3D9A, 0xFF3DA5FF);
		skyShot(context, singleplayer, SkyPreset.INK, 18000, "sky-ink-custom");
		skyShot(context, singleplayer, SkyPreset.NEBULA, 18000, "sky-nebula-custom");
		skyColors(context, "Custom", 0xFF22D3EE, 0xFFA855F7);
		skyShot(context, singleplayer, SkyPreset.MAGMA, 18000, "sky-magma-custom");
		skyShot(context, singleplayer, SkyPreset.BLOOD_MOON, 18000, "sky-blood-moon-custom");
		skyShot(context, singleplayer, SkyPreset.PLASMA, 18000, "sky-plasma-custom");
		skyColors(context, "Rainbow", 0, 0);
		skyShot(context, singleplayer, SkyPreset.INK, 18000, "sky-ink-rainbow");
		context.runOnClient(client -> {
			ShaderSkyModule sky = ModuleManager.get(ShaderSkyModule.class);
			sky.colors.reset();
			sky.colorA.reset();
			sky.colorB.reset();
			sky.preset.set(SkyPreset.REALISTIC.title());
		});
		context.runOnClient(client -> ModuleManager.get(ShaderSkyModule.class).setEnabled(false, false));
		bench(context, "world-vanilla-sky-end");
		context.runOnClient(client -> ModuleManager.get(ShaderSkyModule.class).setEnabled(true, false));
	}

	/**
	 * A preset at a time of day. The shot is taken without the sky cache (which takes two refreshes to show a new
	 * preset, long at the frame rate of CI), the measurement after it with the cache, as the sky is drawn in play.
	 */
	private static void skyShot(ClientGameTestContext context, TestSingleplayerContext singleplayer, SkyPreset preset, int time, String name) {
		singleplayer.getServer().runCommand("time set " + time);
		context.runOnClient(client -> {
			ShaderSkyModule sky = ModuleManager.get(ShaderSkyModule.class);
			sky.preset.set(preset.title());
			sky.cache.set(false);
			sky.renderScale.set(1.0);
		});
		context.waitTicks(6);
		context.takeScreenshot(name);
		context.runOnClient(client -> {
			ShaderSkyModule sky = ModuleManager.get(ShaderSkyModule.class);
			sky.cache.reset();
			sky.renderScale.reset();
		});
		bench(context, name);
	}

	/** Where the sky's colours come from, and the two picked ones (ignored unless Custom). */
	private static void skyColors(ClientGameTestContext context, String source, int primary, int secondary) {
		context.runOnClient(client -> {
			ShaderSkyModule sky = ModuleManager.get(ShaderSkyModule.class);
			sky.colors.set(source);
			if (primary != 0) sky.colorA.set(primary);
			if (secondary != 0) sky.colorB.set(secondary);
		});
	}

	/** Frame time of a scene the test does not touch, for the CI benchmark table. */
	private static void bench(ClientGameTestContext context, String scene) {
		context.waitTicks(5);
		measure(context, scene, BENCH_TICKS, tick -> {
		});
	}

	/**
	 * Walking benchmark: sprints through fresh terrain while turning, once with every module off
	 * (the vanilla baseline) and once with the default modules and the Realistic sky. Both runs are
	 * profiled with Java Flight Recorder; CI prints the hottest methods of each.
	 */
	private static void walk(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("time set 6000");
		singleplayer.getServer().runCommand("effect give @a minecraft:speed 9999 4 true");
		look(singleplayer, 0, 0);
		Map<Module, Boolean> defaults = context.computeOnClient(client -> {
			Map<Module, Boolean> states = new HashMap<>();
			for (Module module : ModuleManager.all()) {
				states.put(module, module.isEnabled());
				if (module.canToggle()) module.setEnabled(false, false);
			}
			return states;
		});
		profiled("walk-vanilla", () -> walkFor(context, "walk-vanilla"));
		context.runOnClient(client -> {
			defaults.forEach((module, on) -> {
				if (module.canToggle()) module.setEnabled(on, false);
			});
			ModuleManager.get(ShaderSkyModule.class).preset.set(SkyPreset.REALISTIC.title());
		});
		profiled("walk-default", () -> walkFor(context, "walk-default"));
		moduleCosts(context, defaults);
		singleplayer.getServer().runCommand("effect give @a minecraft:speed 9999 1 true");
	}

	/**
	 * What each module costs: walks with exactly one module on (each sky preset separately), then
	 * with none again, and prints the frame time of every run. Runs alternate between walking
	 * forwards and backwards so they stay on terrain that is already generated.
	 */
	private static void moduleCosts(ClientGameTestContext context, Map<Module, Boolean> defaults) {
		List<Module> modules = context.computeOnClient(client -> {
			List<Module> list = new ArrayList<>();
			for (Module module : ModuleManager.all()) {
				if (module.canToggle() && module.category() != Category.SETTINGS) list.add(module);
			}
			return list;
		});
		List<Runnable> setups = new ArrayList<>();
		List<String> names = new ArrayList<>();
		setups.add(() -> {
		});
		names.add("cost-none");
		for (Module module : modules) {
			if (module instanceof ShaderSkyModule sky) {
				for (SkyPreset preset : SkyPreset.values()) {
					setups.add(() -> {
						sky.setEnabled(true, false);
						sky.preset.set(preset.title());
					});
					names.add("cost-sky-" + preset.name().toLowerCase(Locale.ROOT));
				}
			} else {
				setups.add(() -> module.setEnabled(true, false));
				names.add("cost-" + module.name().toLowerCase(Locale.ROOT).replace(' ', '-'));
			}
		}
		setups.add(() -> {
		});
		names.add("cost-none-again");
		for (int i = 0; i < setups.size(); i++) {
			Runnable setup = setups.get(i);
			context.runOnClient(client -> {
				for (Module module : ModuleManager.all()) {
					if (module.canToggle()) module.setEnabled(false, false);
				}
				setup.run();
			});
			context.waitTicks(10);
			walkFor(context, names.get(i), 60, i % 2 == 0);
		}
		context.runOnClient(client -> defaults.forEach((module, on) -> {
			if (module.canToggle()) module.setEnabled(on, false);
		}));
	}

	/** Sprints forward while slowly turning, then reports the frame time of the walk. */
	private static void walkFor(ClientGameTestContext context, String scene) {
		walkFor(context, scene, 120, true);
	}

	private static void walkFor(ClientGameTestContext context, String scene, int ticks, boolean forward) {
		Function<GameOptions, KeyBinding> key = forward ? options -> options.forwardKey : options -> options.backKey;
		context.getInput().holdKey(key);
		context.getInput().holdKey(options -> options.sprintKey);
		measure(context, scene, ticks, tick -> context.getInput().moveCursor(6.0, tick % 40 < 20 ? 1.5 : -1.5));
		context.getInput().releaseKey(key);
		context.getInput().releaseKey(options -> options.sprintKey);
	}

	/**
	 * Runs the given number of client ticks and prints the mean frame time, the matching FPS and
	 * the 99th percentile frame time. The client renders freely between game test ticks, so every
	 * frame is read from its own frame log (the one behind the F3 frame chart) after each tick;
	 * timing the ticks themselves could never resolve anything below 50 ms.
	 */
	private static void measure(ClientGameTestContext context, String scene, int ticks, IntConsumer step) {
		context.runOnClient(client -> frameLog(client).clear());
		List<Long> frames = new ArrayList<>();
		for (int i = 0; i < ticks; i++) {
			step.accept(i);
			context.waitTick();
			context.runOnClient(client -> {
				MultiValueDebugSampleLog log = frameLog(client);
				for (int f = 0; f < log.getLength(); f++) frames.add(log.get(f));
				log.clear();
			});
		}
		frames.sort(null);
		long total = 0L;
		for (long nanos : frames) total += nanos;
		double ms = frames.isEmpty() ? 0.0 : total / 1.0e6 / frames.size();
		double p99 = frames.isEmpty() ? 0.0 : frames.get(Math.min(frames.size() - 1, (int) (frames.size() * 0.99))) / 1.0e6;
		int fps = ms > 0.0 ? (int) Math.round(1000.0 / ms) : 0;
		System.out.printf(Locale.ROOT, "V1ZIR-BENCH %-26s %8.2f ms/frame  %4d fps  %8.2f ms p99  %5d frames%n", scene, ms, fps, p99, frames.size());
	}

	/** Bytes the calling thread has made since it started (-1 where Java does not say). */
	private static long threadAllocated() {
		return ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean bean ? bean.getCurrentThreadAllocatedBytes() : -1L;
	}

	/** The collector's runs so far and their time in milliseconds, over all of its collectors. */
	private static long[] collections() {
		long count = 0L;
		long millis = 0L;
		for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
			count += Math.max(0L, bean.getCollectionCount());
			millis += Math.max(0L, bean.getCollectionTime());
		}
		return new long[]{count, millis};
	}

	/** Durations of the frames since the last clear, oldest first, in nanoseconds. */
	private static MultiValueDebugSampleLog frameLog(MinecraftClient client) {
		return (MultiValueDebugSampleLog) field(client.getDebugHud(), DebugHud.class, "frameNanosLog");
	}

	/** Runs the body under a Java Flight Recorder recording saved as v1zir-<name>.jfr in the run directory. */
	private static void profiled(String name, Runnable body) {
		try (Recording recording = new Recording()) {
			recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(4));
			recording.enable("jdk.NativeMethodSample").withPeriod(Duration.ofMillis(4));
			recording.enable("jdk.ObjectAllocationSample");
			recording.enable("jdk.GarbageCollection");
			recording.start();
			body.run();
			recording.stop();
			recording.dump(Path.of("v1zir-" + name + ".jfr"));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void hud(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("time set 6000");
		context.runOnClient(client -> {
			ModuleManager.get(ShaderSkyModule.class).preset.set(SkyPreset.REALISTIC.title());
			for (Class<? extends Module> type : List.of(WatermarkModule.class, ArrayListModule.class, KeybindsModule.class,
				PotionsModule.class, CoordinatesModule.class, NotificationsModule.class, CrosshairModule.class,
				JumpCirclesModule.class, WorldParticlesModule.class)) {
				ModuleManager.get(type).setEnabled(true);
			}
		});
		look(singleplayer, 0, 20);
		context.waitTicks(20);
		context.getInput().holdKeyFor(options -> options.jumpKey, 2);
		context.waitTicks(14);
		context.takeScreenshot("hud-effects");
		bench(context, "world-hud-effects");

		// Jump Circles in the Water style, looking down at the ripples while they spread and settle.
		context.runOnClient(client -> ModuleManager.get(JumpCirclesModule.class).style.set("Water"));
		look(singleplayer, 0, 50);
		context.waitTicks(10);
		context.getInput().holdKeyFor(options -> options.jumpKey, 2);
		context.waitTicks(8);
		context.takeScreenshot("jump-circles-water");
		context.waitTicks(12);
		context.takeScreenshot("jump-circles-water-late");
		context.runOnClient(client -> ModuleManager.get(JumpCirclesModule.class).style.set("Glow"));
		look(singleplayer, 0, 20);
		context.waitTicks(5);

		// Color Grading looks over the same view.
		boolean gradingWasOn = context.computeOnClient(client -> {
			ColorGradingModule grading = ModuleManager.get(ColorGradingModule.class);
			boolean on = grading.isEnabled();
			grading.look.set("Amethyst");
			grading.setEnabled(true, false);
			return on;
		});
		context.waitTicks(3);
		context.takeScreenshot("color-grading-amethyst");
		context.runOnClient(client -> ModuleManager.get(ColorGradingModule.class).look.set("Frost"));
		context.waitTicks(3);
		context.takeScreenshot("color-grading-frost");
		context.runOnClient(client -> {
			ColorGradingModule grading = ModuleManager.get(ColorGradingModule.class);
			grading.look.reset();
			grading.setEnabled(gradingWasOn, false);
		});

		// Custom UI: the restyled survival inventory, in every Theme style.
		context.setScreen(() -> new InventoryScreen(MinecraftClient.getInstance().player));
		for (Theme.Style style : new Theme.Style[]{Theme.Style.GLASS, Theme.Style.NORMAL}) {
			context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(style.title()));
			context.waitTicks(10);
			Path shot = context.takeScreenshot("custom-inventory-" + style.name().toLowerCase());
			// The status effects beside the panel, close up ("-effects").
			float[] at = context.computeOnClient(client -> {
				HandledScreenAccessor screen = (HandledScreenAccessor) client.currentScreen;
				float scale = (float) client.getWindow().getScaleFactor();
				return new float[]{(screen.v1zir$x() + 176 - 8) * scale, (screen.v1zir$y() - 8) * scale, scale};
			});
			crop(shot, "effects", at[0], at[1], 150f * at[2], 90f * at[2]);
		}
		context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(Theme.Style.GLASS.title()));
		// The Glass style's inventory is LiquidGlassMC's: the pointer on a slot lights its cell of glass up.
		context.waitTicks(2);
		float[] slot = context.computeOnClient(client -> {
			HandledScreenAccessor panel = (HandledScreenAccessor) client.currentScreen;
			Slot first = ((HandledScreen<?>) client.currentScreen).getScreenHandler().slots.get(36);
			float scale = (float) client.getWindow().getScaleFactor();
			return new float[]{(panel.v1zir$x() + first.x + 8) * scale, (panel.v1zir$y() + first.y + 8) * scale};
		});
		context.getInput().setCursorPos(slot[0], slot[1]);
		context.waitTicks(10);
		context.takeScreenshot("custom-inventory-glass-hover");
		context.setScreen(() -> null);

		// The pause menu in the Glass style: glass tiles over the world, which is neither blurred nor darkened; the
		// pointer on the first one lights it up.
		context.waitTicks(2);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		context.takeScreenshot("pause-glass");
		float[] button = context.computeOnClient(client -> {
			float scale = (float) client.getWindow().getScaleFactor();
			if (client.currentScreen != null) {
				for (Element element : client.currentScreen.children()) {
					if (element instanceof ButtonWidget b && b.visible) {
						return new float[]{(b.getX() + b.getWidth() / 2f) * scale, (b.getY() + b.getHeight() / 2f) * scale};
					}
				}
			}
			return new float[]{640f, 200f};
		});
		context.getInput().setCursorPos(button[0], button[1]);
		context.waitTicks(10);
		context.takeScreenshot("pause-glass-hover");
		String pause = context.computeOnClient(client -> client.currentScreen == null ? "no screen"
			: client.currentScreen.getClass().getSimpleName() + ", world clear: " + CustomUi.clearsBackground(client.currentScreen));
		System.out.println("V1ZIR-GLASS pause menu: " + pause);
		context.setScreen(() -> null);
	}

	/** The Spotify card and its compact style over a sample song whose cover is generated here. */
	private static void spotify(ClientGameTestContext context) {
		Path cover = Path.of("v1zir-test-cover.png").toAbsolutePath();
		writeCover(cover);
		context.runOnClient(client -> {
			Media.preview(new NowPlaying(new Track("Midnight Drive", "Neon Coast", "Afterglow", 214_000L), cover.toString(), 83_000L, true,
				System.nanoTime()));
			ModuleManager.get(SpotifyModule.class).setEnabled(true, false);
		});
		context.waitTicks(30);
		context.takeScreenshot("spotify-card");
		context.runOnClient(client -> ModuleManager.get(SpotifyModule.class).style.set("Compact"));
		context.waitTicks(5);
		context.takeScreenshot("spotify-compact");
		// The debug lines under the card (what the player's backend sees; little on Linux).
		context.runOnClient(client -> {
			SpotifyModule spotify = ModuleManager.get(SpotifyModule.class);
			spotify.style.reset();
			spotify.debugInfo.set(true);
		});
		context.waitTicks(5);
		context.takeScreenshot("spotify-debug");
		context.runOnClient(client -> {
			SpotifyModule spotify = ModuleManager.get(SpotifyModule.class);
			spotify.debugInfo.set(false);
			spotify.setEnabled(false, false);
			Media.preview(null);
		});
	}

	/** A synthwave cover: a dusk gradient, a striped sun and a grid, so the card's colours have something to follow. */
	private static void writeCover(Path path) {
		BufferedImage image = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setPaint(new GradientPaint(0, 0, new Color(0x1B0B3A), 0, 300, new Color(0xE0457B)));
		g.fillRect(0, 0, 300, 300);
		g.setPaint(new GradientPaint(0, 70, new Color(0xFFD86B), 0, 190, new Color(0xFF4F9A)));
		g.fillOval(75, 60, 150, 150);
		g.setColor(new Color(0x2A0F4F));
		for (int i = 0; i < 5; i++) g.fillRect(70, 150 + i * 12, 160, 4 + i);
		g.setColor(new Color(0x2A0F4F));
		g.fillRect(0, 205, 300, 95);
		g.setColor(new Color(0x7DF9FF));
		for (int i = 0; i <= 10; i++) g.drawLine(150 + (i - 5) * 12, 205, 150 + (i - 5) * 70, 300);
		for (int i = 0; i < 6; i++) g.drawLine(0, 210 + i * i * 3, 300, 210 + i * i * 3);
		g.dispose();
		try {
			ImageIO.write(image, "png", path.toFile());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** A module toggled with the HUD showing: the Dynamic Island at the top centre shows its tab icon, name and ON. */
	private static void dynamicIsland(ClientGameTestContext context) {
		context.runOnClient(client -> {
			NotificationsModule notifications = ModuleManager.get(NotificationsModule.class);
			notifications.setEnabled(true, false);
			notifications.style.set("Island");
			ModuleManager.get(ChinaHatModule.class).setEnabled(true);
		});
		context.waitTicks(10);
		context.takeScreenshot("dynamic-island");
		// bkclient's island: the bubble with the logo has come loose from the pill.
		context.waitTicks(10);
		context.takeScreenshot("dynamic-island-later");
		context.runOnClient(client -> ModuleManager.get(ChinaHatModule.class).setEnabled(false, false));
		// Back to the idle pill before the next screenshots.
		context.waitTicks(40);
		context.takeScreenshot("dynamic-island-idle");
		// A song playing: its cover, its title and the equaliser.
		context.runOnClient(client -> Media.preview(new NowPlaying(new Track("Midnight Drive", "Neon Coast", "Afterglow", 214_000L), "", 83_000L,
			true, System.nanoTime())));
		context.waitTicks(30);
		context.takeScreenshot("dynamic-island-music");
		context.runOnClient(client -> Media.preview(null));
		context.waitTicks(30);
	}

	/**
	 * Dynamic Island in Karaoke at night: the line being sung in place of the song's title, its sung part bright, the
	 * glass light over the dark sky (V1ZIR-ISLAND, the line and how far it is sung); then with the subtitles too.
	 */
	private static void islandKaraoke(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		Track song = new Track("Night Lights", "Neon Coast", "Afterglow", 64_000L);
		String lrc = "[00:00.00]City lights are calling out my name\n[00:04.00]We run the night until the morning came\n"
			+ "[00:08.00]Every heartbeat sounds like neon rain\n[00:12.00]Hold on tight, we never feel the same\n[00:16.00]";
		singleplayer.getServer().runCommand("effect clear @a minecraft:night_vision");
		singleplayer.getServer().runCommand("time set 18000");
		boolean wasOn = context.computeOnClient(client -> ModuleManager.get(SpotifyLyricsModule.class).isEnabled());
		context.runOnClient(client -> {
			LyricsService.preview(song, lrc);
			SpotifyLyricsModule lyrics = ModuleManager.get(SpotifyLyricsModule.class);
			lyrics.preset.set("Karaoke");
			lyrics.island.set(true);
			lyrics.subtitles.set(false);
			lyrics.setEnabled(true, false);
			Media.preview(new NowPlaying(song, "", 4_400L, true, System.nanoTime()));
		});
		context.waitTicks(30);
		System.out.println("V1ZIR-ISLAND karaoke " + context.computeOnClient(client -> String.valueOf(SpotifyLyricsModule.islandLine())));
		context.takeScreenshot("dynamic-island-karaoke");
		context.waitTicks(30);
		System.out.println("V1ZIR-ISLAND karaoke later " + context.computeOnClient(client -> String.valueOf(SpotifyLyricsModule.islandLine())));
		context.takeScreenshot("dynamic-island-karaoke-later");
		context.runOnClient(client -> ModuleManager.get(SpotifyLyricsModule.class).subtitles.set(true));
		context.waitTicks(20);
		context.takeScreenshot("dynamic-island-karaoke-subtitles");
		context.runOnClient(client -> {
			SpotifyLyricsModule lyrics = ModuleManager.get(SpotifyLyricsModule.class);
			lyrics.setEnabled(wasOn, false);
			lyrics.preset.reset();
			lyrics.island.reset();
			lyrics.subtitles.reset();
			Media.preview(null);
		});
		singleplayer.getServer().runCommand("time set 6000");
		singleplayer.getServer().runCommand("effect give @a minecraft:night_vision 9999 0 true");
		context.waitTicks(30);
	}

	/** The info and widget HUD elements with live data (items, armour, walking), then their HUD editor previews. */
	private static void hudElements(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		// The sword first, so it takes the selected hotbar slot; the rest spills into the main inventory.
		for (String command : List.of(
			"item replace entity @a weapon.mainhand with minecraft:netherite_sword[damage=600]",
			"item replace entity @a weapon.offhand with minecraft:shield",
			"item replace entity @a armor.head with minecraft:diamond_helmet",
			"item replace entity @a armor.chest with minecraft:diamond_chestplate[damage=420]",
			"item replace entity @a armor.legs with minecraft:diamond_leggings[damage=150]",
			"item replace entity @a armor.feet with minecraft:diamond_boots[damage=410]",
			"give @a minecraft:totem_of_undying 3", "give @a minecraft:ender_pearl 16", "give @a minecraft:golden_apple 12",
			"give @a minecraft:end_crystal 48", "give @a minecraft:arrow 64", "give @a minecraft:experience_bottle 20",
			"give @a minecraft:cobblestone 320", "give @a minecraft:oak_log 100", "give @a minecraft:torch 40")) {
			singleplayer.getServer().runCommand(command);
		}
		List<Class<? extends Module>> elements = List.of(CompassModule.class, ClockModule.class, SpeedModule.class,
			ServerInfoModule.class, PerformanceModule.class, KeystrokesModule.class, InventoryModule.class, ArmorModule.class,
			ItemCounterModule.class);
		context.runOnClient(client -> {
			for (Class<? extends Module> type : elements) ModuleManager.get(type).setEnabled(true, false);
		});
		look(singleplayer, 0, 20);
		context.getInput().holdKey(options -> options.forwardKey);
		context.waitTicks(40);
		Path shot = context.takeScreenshot("hud-elements");
		context.getInput().releaseKey(options -> options.forwardKey);
		zoom(context, shot, ClockModule.class, "clock");
		zoom(context, shot, InventoryModule.class, "inventory");
		// The clock in 12-hour time with its seconds rolling, and without its date and session line.
		context.runOnClient(client -> {
			ClockModule clock = ModuleManager.get(ClockModule.class);
			clock.hours24.set(false);
			clock.seconds.set(true);
		});
		context.waitTicks(25);
		zoom(context, context.takeScreenshot("hud-clock-seconds"), ClockModule.class, "clock");
		context.runOnClient(client -> {
			ClockModule clock = ModuleManager.get(ClockModule.class);
			clock.date.set(false);
			clock.session.set(false);
		});
		context.waitTicks(10);
		zoom(context, context.takeScreenshot("hud-clock-compact"), ClockModule.class, "clock");
		context.runOnClient(client -> ModuleManager.get(ClockModule.class).settings().forEach(Setting::reset));
		titleLiquid(context);
		bench(context, "world-hud-elements");

		context.setScreen(ClickGuiScreen::hudEditor);
		context.waitTicks(30);
		context.takeScreenshot("hud-elements-editor");
		context.runOnClient(client -> {
			for (Class<? extends Module> type : elements) ModuleManager.get(type).setEnabled(false, false);
		});
		context.setScreen(() -> null);
		singleplayer.getServer().runCommand("clear @a");
	}


	/**
	 * The Speedrun Timer: waiting at zero, started by the first step, a split as the Nether and then the End are entered,
	 * stopped and started again with /av timer as typed in the chat, and over as the Ender Dragon gets its last hit (a new
	 * best).
	 */
	private static void speedrunTimer(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		double[] at = context.computeOnClient(client -> new double[]{client.player.getX(), client.player.getY(), client.player.getZ(),
			client.player.getYaw(), client.player.getPitch()});
		context.runOnClient(client -> {
			SpeedrunTimerModule timer = ModuleManager.get(SpeedrunTimerModule.class);
			timer.setEnabled(true, false);
			timer.restart();
		});
		context.waitTicks(20);
		zoom(context, context.takeScreenshot("hud-speedrun-waiting"), SpeedrunTimerModule.class, "timer");
		context.getInput().holdKey(options -> options.forwardKey);
		context.waitTicks(30);
		context.getInput().releaseKey(options -> options.forwardKey);
		zoom(context, context.takeScreenshot("hud-speedrun-running"), SpeedrunTimerModule.class, "timer");
		// Creative, so the jumps between the dimensions hurt nothing.
		singleplayer.getServer().runCommand("gamemode creative @a");
		singleplayer.getServer().runCommand("execute in minecraft:the_nether run tp @a 0 100 0");
		context.waitTicks(60);
		singleplayer.getServer().runCommand("execute in minecraft:the_end run tp @a 0 90 40");
		context.waitTicks(60);
		context.runOnClient(client -> client.player.networkHandler.sendChatCommand("av timer stop"));
		context.waitTicks(10);
		zoom(context, context.takeScreenshot("hud-speedrun-stopped"), SpeedrunTimerModule.class, "timer");
		context.runOnClient(client -> client.player.networkHandler.sendChatCommand("av timer start"));
		context.waitTicks(10);
		// The dragon's last hit (an explosion, as a bed's) ends the run. The End's dragon comes once the island round the
		// portal has loaded; if it is never in sight (a slow start), the credits roll instead and end the run.
		boolean dragon = false;
		for (int i = 0; i < 60 && !dragon; i++) {
			dragon = context.computeOnClient(client -> {
				for (Entity entity : client.world.getEntities()) {
					if (entity instanceof EnderDragonEntity) return true;
				}
				return false;
			});
			if (!dragon) context.waitTicks(10);
		}
		if (dragon) {
			singleplayer.getServer().runCommand("damage @e[type=minecraft:ender_dragon,limit=1] 1000 minecraft:explosion");
			for (int i = 0; i < 40 && context.computeOnClient(client -> ModuleManager.get(SpeedrunTimerModule.class).state())
				!= SpeedrunTimerModule.State.FINISHED; i++) {
				context.waitTicks(1);
			}
			SpeedrunTimerModule.State after = context.computeOnClient(client -> ModuleManager.get(SpeedrunTimerModule.class).state());
			if (after != SpeedrunTimerModule.State.FINISHED) throw new AssertionError("The dragon's last hit did not end the run: " + after);
			System.out.println("V1ZIR-SPEEDRUN the dragon's last hit ended the run");
		} else {
			System.out.println("V1ZIR-SPEEDRUN no dragon in sight, the credits end the run");
			context.setScreen(() -> new CreditsScreen(true, () -> {
			}));
			context.waitTicks(5);
			context.setScreen(() -> null);
		}
		String state = context.computeOnClient(client -> {
			SpeedrunTimerModule timer = ModuleManager.get(SpeedrunTimerModule.class);
			return timer.state() + " " + SpeedrunTimerModule.format(timer.time(), 2);
		});
		System.out.println("V1ZIR-SPEEDRUN " + state);
		singleplayer.getServer().runCommand(String.format(Locale.ROOT, "execute in minecraft:overworld run tp @a %.3f %.3f %.3f %.2f %.2f",
			at[0], at[1], at[2], at[3], at[4]));
		singleplayer.getServer().runCommand("gamemode survival @a");
		context.waitTicks(20);
		singleplayer.getClientWorld().waitForChunksRender();
		context.waitTicks(10);
		zoom(context, context.takeScreenshot("hud-speedrun-finished"), SpeedrunTimerModule.class, "timer");
		context.runOnClient(client -> ModuleManager.get(SpeedrunTimerModule.class).setEnabled(false, false));
	}

	/**
	 * A close-up of a HUD element out of a screenshot just taken, saved next to it as "<screenshot>-<name>" (the log's
	 * preview shows it enlarged).
	 */
	private static void zoom(ClientGameTestContext context, Path shot, Class<? extends HudModule> type, String name) {
		int[] rect = context.computeOnClient(client -> {
			HudModule module = ModuleManager.get(type);
			int width = client.getWindow().getScaledWidth();
			int height = client.getWindow().getScaledHeight();
			float scale = (float) client.getWindow().getScaleFactor();
			float margin = 6f;
			return new int[]{Math.round((module.x(width) - margin) * scale), Math.round((module.y(height) - margin) * scale),
				Math.round((module.width() + margin * 2f) * scale), Math.round((module.height() + margin * 2f) * scale)};
		});
		try {
			BufferedImage image = ImageIO.read(shot.toFile());
			int x = Math.max(0, Math.min(image.getWidth() - 1, rect[0]));
			int y = Math.max(0, Math.min(image.getHeight() - 1, rect[1]));
			int w = Math.max(1, Math.min(image.getWidth() - x, rect[2]));
			int h = Math.max(1, Math.min(image.getHeight() - y, rect[3]));
			String file = shot.getFileName().toString().replace(".png", "-" + name + ".png");
			ImageIO.write(image.getSubimage(x, y, w, h), "png", shot.resolveSibling(file).toFile());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * Crops of the click GUI window at the screenshot's full resolution, beside it: the whole window ("-window") and its
	 * top left corner up close ("-corner"), where the shape, the glass edge and the rim show best.
	 */
	private static void windowCrops(ClientGameTestContext context, Path shot) {
		float[] win = context.computeOnClient(client -> {
			if (!(client.currentScreen instanceof ClickGuiScreen screen)) return new float[0];
			ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
			// The window's space is the screen's divided by the GUI's own scale and centred on it, so a point of it lands
			// on the screen at its own coordinates times that scale.
			float s = (gui != null ? gui.scale.f() : 1f) * (float) client.getWindow().getScaleFactor();
			return new float[]{((Number) field(screen, ClickGuiScreen.class, "winX")).floatValue() * s,
				((Number) field(screen, ClickGuiScreen.class, "winY")).floatValue() * s,
				((Number) field(screen, ClickGuiScreen.class, "winW")).floatValue() * s,
				((Number) field(screen, ClickGuiScreen.class, "winH")).floatValue() * s};
		});
		if (win.length < 4) return;
		crop(shot, "window", win[0] - 14f, win[1] - 14f, win[2] + 28f, win[3] + 28f);
		crop(shot, "corner", win[0] - 18f, win[1] - 18f, 224f, 126f);
	}

	/** Saves the part (x, y, w, h) of a screenshot, in its pixels, beside it with the name added. */
	private static void crop(Path shot, String name, float x, float y, float w, float h) {
		try {
			BufferedImage image = ImageIO.read(shot.toFile());
			int x0 = Math.max(0, Math.min(image.getWidth() - 1, Math.round(x)));
			int y0 = Math.max(0, Math.min(image.getHeight() - 1, Math.round(y)));
			int cw = Math.max(1, Math.min(image.getWidth() - x0, Math.round(w)));
			int ch = Math.max(1, Math.min(image.getHeight() - y0, Math.round(h)));
			String file = shot.getFileName().toString().replace(".png", "-" + name + ".png");
			ImageIO.write(image.getSubimage(x0, y0, cw, ch), "png", shot.resolveSibling(file).toFile());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * The HUD in bkclient's look: Keybinds and Potions with their tabs melted into their panels, the armour pills, a
	 * cooldown (a goat horn just blown), the World Info and Player Info pills and the Radar; then the same in the Normal
	 * (solid) style, and in the HUD editor.
	 */
	private static void hudBk(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		// The effects' swirls kept out of these pictures (one floating past the camera fills a corner): with particles at
		// Minimal none rise. The effects themselves stay as they are, since Potions lists only those with an icon.
		ParticlesMode particles = context.computeOnClient(client -> client.options.getParticles().getValue());
		context.runOnClient(client -> client.options.getParticles().setValue(ParticlesMode.MINIMAL));
		for (String command : List.of(
			"effect give @a minecraft:strength 48 0", "effect give @a minecraft:fire_resistance 180 0",
			"item replace entity @a armor.head with minecraft:netherite_helmet",
			"item replace entity @a armor.chest with minecraft:netherite_chestplate[damage=300]",
			"item replace entity @a armor.legs with minecraft:netherite_leggings[damage=380]",
			"item replace entity @a armor.feet with minecraft:netherite_boots[damage=430]",
			"item replace entity @a weapon.mainhand with minecraft:goat_horn")) {
			singleplayer.getServer().runCommand(command);
		}
		List<Class<? extends Module>> others = List.of(WatermarkModule.class, ArrayListModule.class, CoordinatesModule.class);
		List<Class<? extends Module>> elements = List.of(KeybindsModule.class, PotionsModule.class, ArmorModule.class,
			CooldownsModule.class, WorldInfoModule.class, PlayerInfoModule.class, RadarModule.class, StaffListModule.class);
		// Staff List: you are staff here, in a team whose prefix is a red "[Admin] ", as servers make their ranks.
		singleplayer.getServer().runCommand("team add v1zir_staff");
		singleplayer.getServer().runCommand("team modify v1zir_staff prefix {\"text\":\"[Admin] \",\"color\":\"red\"}");
		singleplayer.getServer().runCommand("team join v1zir_staff @a");
		context.runOnClient(client -> {
			for (Class<? extends Module> type : others) ModuleManager.get(type).setEnabled(false, false);
			ModuleManager.get(KeybindsModule.class).show.set("All binds");
			ModuleManager.get(StaffListModule.class).count.set(true);
			for (Class<? extends Module> type : elements) ModuleManager.get(type).setEnabled(true, false);
		});
		look(singleplayer, 0, 20);
		context.waitTicks(5);
		context.getInput().holdKeyFor(options -> options.useKey, 2);
		context.waitTicks(30);
		System.out.println("V1ZIR-STAFF " + context.computeOnClient(client -> ModuleManager.get(StaffListModule.class).listed()));
		context.takeScreenshot("hud-bk");
		context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(Theme.Style.NORMAL.title()));
		context.waitTicks(5);
		context.takeScreenshot("hud-bk-normal");
		context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(Theme.Style.GLASS.title()));
		context.setScreen(ClickGuiScreen::hudEditor);
		context.waitTicks(30);
		context.takeScreenshot("hud-bk-editor");
		context.setScreen(() -> null);
		// The chat as bubbles: the server's and a coloured message at the left, yours at the right; then open, with
		// the input as a pill.
		singleplayer.getServer().runCommand("say The server says hello");
		singleplayer.getServer().runCommand("tellraw @a [{\"text\":\"Gold \",\"color\":\"gold\"},{\"text\":\"and aqua\",\"color\":\"aqua\"}]");
		context.runOnClient(client -> client.player.networkHandler.sendChatMessage("hi, a bubble of my own"));
		context.waitTicks(20);
		context.takeScreenshot("chat-bubbles");
		context.setScreen(() -> new ChatScreen("typing...", false));
		context.waitTicks(20);
		context.takeScreenshot("chat-open");
		// Moving an element with the chat open: Potions (shown: two effects) pressed and dragged right and down, lifted,
		// its edges snapping to the lines in reach (V1ZIR-DRAG, where it was and where it went); then put back.
		float[] potions = context.computeOnClient(client -> {
			PotionsModule p = ModuleManager.get(PotionsModule.class);
			int sw = client.getWindow().getScaledWidth(), sh = client.getWindow().getScaledHeight();
			return new float[]{p.x(sw), p.y(sh), (float) client.getWindow().getScaleFactor()};
		});
		context.getInput().setCursorPos((potions[0] + 20f) * potions[2], (potions[1] + 8f) * potions[2]);
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos((potions[0] + 140f) * potions[2], (potions[1] - 30f) * potions[2]);
		context.waitTicks(6);
		context.takeScreenshot("hud-drag-chat");
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(4);
		System.out.println("V1ZIR-DRAG Potions from " + potions[0] + ", " + potions[1] + " to " + context.computeOnClient(client -> {
			PotionsModule p = ModuleManager.get(PotionsModule.class);
			int sw = client.getWindow().getScaledWidth(), sh = client.getWindow().getScaledHeight();
			String moved = p.x(sw) + ", " + p.y(sh);
			p.moveTo(potions[0], potions[1], sw, sh);
			return moved;
		}));
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			for (Class<? extends Module> type : elements) ModuleManager.get(type).setEnabled(false, false);
			ModuleManager.get(KeybindsModule.class).show.set("Active binds");
			ModuleManager.get(StaffListModule.class).count.reset();
		});
		windowHud(context);
		singleplayer.getServer().runCommand("team remove v1zir_staff");
		singleplayer.getServer().runCommand("clear @a");
		singleplayer.getServer().runCommand("effect clear @a minecraft:strength");
		singleplayer.getServer().runCommand("effect clear @a minecraft:fire_resistance");
		context.runOnClient(client -> client.options.getParticles().setValue(particles));
	}

	/**
	 * FPS Booster's HUD at screen rate (HudLayer), here at any frame rate, for frames take long: drawn into a picture of
	 * its own and laid over the frame, the HUD has to look as it does drawn straight into the frame ("hud-rate-off", with
	 * the game's own way to layer it too), in the frame that draws the picture ("hud-rate-drawn") and in those that only
	 * lay it over ("hud-rate-kept"), also in a window its grid does not fit ("-small"). V1ZIR-HUDRATE gives how much of
	 * the pictures differs. A screen, a hidden HUD and the switch turned off have to leave the picture alone.
	 */
	private static void hudAtScreenRate(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		for (String command : List.of("item replace entity @a hotbar.0 with minecraft:diamond_sword",
			"item replace entity @a hotbar.1 with minecraft:iron_pickaxe[damage=100]",
			"item replace entity @a hotbar.4 with minecraft:cobblestone 64",
			"item replace entity @a armor.head with minecraft:netherite_helmet",
			"item replace entity @a armor.chest with minecraft:netherite_chestplate[damage=300]")) {
			singleplayer.getServer().runCommand(command);
		}
		// Only what stands still: the colours of the title and of the module list flow on from picture to picture.
		List<Class<? extends Module>> flowing = List.of(WatermarkModule.class, ArrayListModule.class);
		List<Class<? extends Module>> still = List.of(CoordinatesModule.class, KeybindsModule.class, ArmorModule.class, RadarModule.class);
		Map<Class<? extends Module>, Boolean> were = context.computeOnClient(client -> {
			Map<Class<? extends Module>, Boolean> on = new HashMap<>();
			for (Class<? extends Module> type : flowing) on.put(type, ModuleManager.get(type).isEnabled());
			for (Class<? extends Module> type : still) on.put(type, ModuleManager.get(type).isEnabled());
			for (Class<? extends Module> type : on.keySet()) ModuleManager.get(type).setEnabled(still.contains(type), false);
			ModuleManager.get(KeybindsModule.class).show.set("All binds");
			client.inGameHud.getChatHud().clear(true);
			client.getToastManager().clear();
			return on;
		});
		// In a closed room of its own high above: no sky, animals or falling leaves that move between two pictures.
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-3 ~79 ~-3 ~3 ~84 ~3 minecraft:glowstone hollow");
		singleplayer.getServer().runCommand("execute as @a at @s run tp @s ~ ~80 ~ 0 20");
		// Until the name of the item in hand has faded.
		context.waitTicks(60);
		hudRatePictures(context, "");
		context.setScreen(() -> new ChatScreen("", false));
		context.waitTicks(3);
		if (hudPictures(context) != 0L) throw new AssertionError("With a screen open the HUD should be drawn into the frame");
		context.setScreen(() -> null);
		context.runOnClient(client -> client.options.hudHidden = true);
		context.waitTicks(3);
		if (hudPictures(context) != 0L) throw new AssertionError("A hidden HUD should not be drawn into its picture");
		context.runOnClient(client -> {
			client.options.hudHidden = false;
			Optimizations.SCREEN_RATE.set(false);
		});
		context.waitTicks(3);
		if (hudPictures(context) != 0L) throw new AssertionError("HUD at screen rate is off, yet the HUD went into its picture");
		context.runOnClient(client -> Optimizations.SCREEN_RATE.set(true));
		if (hudPictures(context) == 0L) throw new AssertionError("HUD at screen rate is on again, yet the HUD does not go into its picture");
		resize(context, 1003, 611);
		context.waitTicks(20);
		hudRatePictures(context, "-small");
		resize(context, 1280, 720);
		context.runOnClient(client -> {
			HudLayer.always(false);
			ModuleManager.get(KeybindsModule.class).show.set("Active binds");
			were.forEach((type, on) -> ModuleManager.get(type).setEnabled(on, false));
		});
		singleplayer.getServer().runCommand("clear @a");
		singleplayer.getServer().runCommand("execute as @a at @s run tp @s ~ ~-80 ~");
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-3 ~79 ~-3 ~3 ~84 ~3 minecraft:air");
		context.waitTicks(10);
	}

	/** The HUD drawn into the frame, into its picture, and laid over from it, and how far these are apart. */
	private static void hudRatePictures(ClientGameTestContext context, String name) {
		context.runOnClient(client -> {
			HudLayer.always(false);
			Optimizations.LAYERS.set(false);
		});
		Path off = context.takeScreenshot("hud-rate-off" + name);
		context.runOnClient(client -> {
			HudLayer.always(true);
			Optimizations.LAYERS.set(true);
		});
		if (hudPictures(context) == 0L) throw new AssertionError("The HUD did not go into its picture");
		if ((boolean) field(null, HudLayer.class, "foreign")) throw new AssertionError("Something draws the HUD past the game's GUI");
		Path drawn = context.takeScreenshot("hud-rate-drawn" + name);
		// Not due again for as long as this takes: the frames now only lay the last picture over the world.
		context.runOnClient(client -> setStatic(HudLayer.class, "due", Long.MAX_VALUE));
		if (hudPictures(context) != 0L) throw new AssertionError("The HUD was drawn anew though its picture was not due");
		Path kept = context.takeScreenshot("hud-rate-kept" + name);
		context.runOnClient(client -> setStatic(HudLayer.class, "due", 0L));
		double first = apart(off, drawn);
		double second = apart(off, kept);
		System.out.printf(Locale.ROOT, "V1ZIR-HUDRATE%s drawn %.4f%%, kept %.4f%% of the pixels differ%n", name, first * 100.0, second * 100.0);
		// The letters of the coordinates flow through the theme's colours and the hand sways a little: far less than this.
		if (first > 0.002 || second > 0.002) throw new AssertionError("The HUD from its picture should look like the HUD drawn into the frame");
	}

	/** How often the HUD was drawn into its picture over the next few frames. */
	private static long hudPictures(ClientGameTestContext context) {
		long before = context.computeOnClient(client -> HudLayer.pictures());
		context.waitTicks(4);
		return context.computeOnClient(client -> HudLayer.pictures()) - before;
	}

	/** The share of the two pictures' pixels that can be told apart: by more than 8 of 255 in a colour. */
	private static double apart(Path one, Path two) {
		try {
			BufferedImage a = ImageIO.read(one.toFile());
			BufferedImage b = ImageIO.read(two.toFile());
			if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) throw new AssertionError(one + " and " + two + " differ in size");
			int count = 0;
			for (int y = 0; y < a.getHeight(); y++) {
				for (int x = 0; x < a.getWidth(); x++) {
					int p = a.getRGB(x, y);
					int q = b.getRGB(x, y);
					if (Math.abs((p >> 16 & 255) - (q >> 16 & 255)) > 8 || Math.abs((p >> 8 & 255) - (q >> 8 & 255)) > 8 || Math.abs((p & 255) - (q & 255)) > 8) count++;
				}
			}
			return (double) count / (a.getWidth() * a.getHeight());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * The scoreboard in the HUD's look: a server's sidebar (a title in two colours, one line from a team's prefix and
	 * colour as servers make them, the rest from the lines' own display texts, a blank line), with the module list long
	 * beside it so it has to keep clear of it; in Glass, with status effects on (the list makes room for their icons), in
	 * Normal, without the scores (as many servers send it), and the game's own for comparison. V1ZIR-SCOREBOARD gives
	 * where it was drawn each time.
	 */
	private static void scoreboard(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		List<String> commands = List.of(
			"scoreboard objectives add v1zir_side dummy [{\"text\":\"AESTHETIC\",\"color\":\"white\",\"bold\":true},{\"text\":\".GG\",\"color\":\"gold\",\"bold\":true}]",
			"scoreboard objectives setdisplay sidebar v1zir_side",
			"team add v1zir_board",
			"team modify v1zir_board prefix {\"text\":\"Gracz: \",\"color\":\"gray\"}",
			"team modify v1zir_board color green",
			"team join v1zir_board Nekoris",
			"scoreboard players set Nekoris v1zir_side 6",
			"scoreboard players set rank v1zir_side 5",
			"scoreboard players display name rank v1zir_side [{\"text\":\"Ranga: \",\"color\":\"gray\"},{\"text\":\"Szmaragd I\",\"color\":\"green\"}]",
			"scoreboard players set elo v1zir_side 4",
			"scoreboard players display name elo v1zir_side [{\"text\":\"ELO: \",\"color\":\"gray\"},{\"text\":\"1059\",\"color\":\"aqua\"}]",
			"scoreboard players set kd v1zir_side 3",
			"scoreboard players display name kd v1zir_side [{\"text\":\"K/D: \",\"color\":\"gray\"},{\"text\":\"1.76\",\"color\":\"light_purple\"}]",
			"scoreboard players set kills v1zir_side 2",
			"scoreboard players display name kills v1zir_side [{\"text\":\"Zabójstwa: \",\"color\":\"gray\"},{\"text\":\"762\",\"color\":\"red\"}]",
			"scoreboard players set gap v1zir_side 1",
			"scoreboard players display name gap v1zir_side \"\"",
			"scoreboard players set site v1zir_side 0",
			"scoreboard players display name site v1zir_side {\"text\":\"aesthetic.gg\",\"color\":\"yellow\"}");
		for (String command : commands) singleplayer.getServer().runCommand(command);
		// The module list, and modules with nothing to show in this picture on so it runs down past the screen's middle.
		List<Class<? extends Module>> listed = List.of(ArrayListModule.class, ChinaHatModule.class, HealthIndicatorModule.class,
			HitSoundModule.class, JumpCirclesModule.class, KillEffectsModule.class, PopChamsModule.class, HitParticlesModule.class,
			TargetEspModule.class);
		List<Class<? extends Module>> was = context.computeOnClient(client -> {
			List<Class<? extends Module>> on = new ArrayList<>();
			for (Class<? extends Module> type : listed) {
				Module module = ModuleManager.get(type);
				if (module.isEnabled()) on.add(type);
				module.setEnabled(true, false);
			}
			return on;
		});
		look(singleplayer, 0, 20);
		context.waitTicks(20);
		zoomScoreboard(context, context.takeScreenshot("scoreboard"));
		// The game's status effect icons at the top right: the module list slides down clear of them, the scoreboard with it.
		// (Effects given with their particles hidden have no icon either, so these keep theirs.)
		singleplayer.getServer().runCommand("effect clear @a");
		singleplayer.getServer().runCommand("effect give @a minecraft:haste 120 1");
		singleplayer.getServer().runCommand("effect give @a minecraft:jump_boost 120 0");
		singleplayer.getServer().runCommand("effect give @a minecraft:weakness 120 0");
		context.waitTicks(25);
		zoomScoreboard(context, context.takeScreenshot("scoreboard-effects"));
		singleplayer.getServer().runCommand("effect clear @a");
		context.waitTicks(25);
		context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(Theme.Style.NORMAL.title()));
		context.waitTicks(5);
		zoomScoreboard(context, context.takeScreenshot("scoreboard-normal"));
		context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(Theme.Style.GLASS.title()));
		singleplayer.getServer().runCommand("scoreboard objectives modify v1zir_side numberformat blank");
		context.waitTicks(5);
		zoomScoreboard(context, context.takeScreenshot("scoreboard-blank"));
		context.runOnClient(client -> ModuleManager.get(ScoreboardModule.class).setEnabled(false, false));
		context.waitTicks(3);
		context.takeScreenshot("scoreboard-vanilla");
		context.runOnClient(client -> {
			ModuleManager.get(ScoreboardModule.class).setEnabled(true, false);
			for (Class<? extends Module> type : listed) ModuleManager.get(type).setEnabled(was.contains(type), false);
		});
		singleplayer.getServer().runCommand("scoreboard objectives remove v1zir_side");
		singleplayer.getServer().runCommand("team remove v1zir_board");
	}

	/**
	 * A boss bar with the island at the top centre: the bar goes down under the island ("bossbar-island"), and back up
	 * to the top once the island is gone ("bossbar-plain").
	 */
	private static void bossBars(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("bossbar add v1zir:test {\"text\":\"Event: Boss fight in 5:00\",\"color\":\"gold\"}");
		singleplayer.getServer().runCommand("bossbar set v1zir:test color purple");
		singleplayer.getServer().runCommand("bossbar set v1zir:test value 60");
		singleplayer.getServer().runCommand("bossbar set v1zir:test players @a");
		boolean was = context.computeOnClient(client -> {
			NotificationsModule island = ModuleManager.get(NotificationsModule.class);
			boolean on = island.isEnabled();
			island.setEnabled(true, false);
			return on;
		});
		context.waitTicks(25);
		context.takeScreenshot("bossbar-island");
		context.runOnClient(client -> ModuleManager.get(NotificationsModule.class).setEnabled(false, false));
		context.waitTicks(25);
		context.takeScreenshot("bossbar-plain");
		context.runOnClient(client -> ModuleManager.get(NotificationsModule.class).setEnabled(was, false));
		singleplayer.getServer().runCommand("bossbar remove v1zir:test");
	}

	/**
	 * The game's toasts in the Theme style (Custom UI's Toasts): a system message, a tutorial hint with its progress, an
	 * advancement and new recipes, in the Glass and the Normal style ("toasts-glass", "toasts-normal"), each with a
	 * close-up of the corner they stack in ("-corner"); then in the game's own look with the option off
	 * ("toasts-vanilla").
	 */
	private static void toasts(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		context.runOnClient(client -> {
			// No music plays here (no sound device), so the now playing toast never shows: loading its class at least
			// checks that its mixin applies, where a bad one would crash the game when the music starts.
			NowPlayingToast.tick();
			ToastManager toasts = client.getToastManager();
			toasts.clear();
			SystemToast.add(toasts, SystemToast.Type.PERIODIC_NOTIFICATION, Text.literal("World backed up"),
				Text.literal("Saved to the backups folder"));
			TutorialToast hint = new TutorialToast(client.textRenderer, TutorialToast.Type.MOVEMENT_KEYS, Text.literal("Move around"),
				Text.literal("Press W, A, S and D"), true);
			hint.setProgress(0.6f);
			toasts.add(hint);
		});
		singleplayer.getServer().runCommand("advancement revoke @a only minecraft:story/mine_stone");
		singleplayer.getServer().runCommand("advancement grant @a only minecraft:story/mine_stone");
		singleplayer.getServer().runCommand("recipe take @a minecraft:diamond_sword");
		singleplayer.getServer().runCommand("recipe give @a minecraft:diamond_sword");
		context.waitTicks(30);
		float scale = context.computeOnClient(client -> (float) client.getWindow().getScaleFactor());
		float width = context.computeOnClient(client -> (float) client.getWindow().getScaledWidth());
		for (Theme.Style style : new Theme.Style[]{Theme.Style.GLASS, Theme.Style.NORMAL}) {
			context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(style.title()));
			context.waitTicks(4);
			Path shot = context.takeScreenshot("toasts-" + style.name().toLowerCase());
			crop(shot, "corner", (width - 190f) * scale, 0f, 190f * scale, 140f * scale);
		}
		context.runOnClient(client -> {
			ModuleManager.get(ThemeModule.class).style.set(Theme.Style.GLASS.title());
			ModuleManager.get(CustomUiModule.class).toasts.set(false);
		});
		context.waitTicks(2);
		Path vanilla = context.takeScreenshot("toasts-vanilla");
		crop(vanilla, "corner", (width - 190f) * scale, 0f, 190f * scale, 140f * scale);
		context.runOnClient(client -> {
			ModuleManager.get(CustomUiModule.class).toasts.set(true);
			client.getToastManager().clear();
		});
	}

	/** A close-up of the scoreboard at the screenshot's full resolution, beside it ("-zoom"). */
	private static void zoomScoreboard(ClientGameTestContext context, Path shot) {
		float[] rect = context.computeOnClient(client -> {
			float[] bounds = ScoreboardHud.bounds();
			float scale = (float) client.getWindow().getScaleFactor();
			System.out.println("V1ZIR-SCOREBOARD " + shot.getFileName() + " at " + bounds[0] + ", " + bounds[1] + " size " + bounds[2] + " x " + bounds[3]);
			return new float[]{bounds[0] * scale, bounds[1] * scale, bounds[2] * scale, bounds[3] * scale};
		});
		try {
			BufferedImage image = ImageIO.read(shot.toFile());
			int margin = 24;
			int x = Math.max(0, Math.min(image.getWidth() - 1, Math.round(rect[0]) - margin));
			int y = Math.max(0, Math.min(image.getHeight() - 1, Math.round(rect[1]) - margin));
			int w = Math.max(1, Math.min(image.getWidth() - x, Math.round(rect[2]) + margin * 2));
			int h = Math.max(1, Math.min(image.getHeight() - y, Math.round(rect[3]) + margin * 2));
			String file = shot.getFileName().toString().replace(".png", "-zoom.png");
			ImageIO.write(image.getSubimage(x, y, w, h), "png", shot.resolveSibling(file).toFile());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * The HUD's title and the island's name in a liquid gradient of the theme's colours (Render2D.TextStyle#liquid):
	 * three pictures a second apart as the colours flow, each with a close-up of the title ("-title").
	 */
	private static void titleLiquid(ClientGameTestContext context) {
		for (int i = 0; i < 3; i++) {
			zoom(context, context.takeScreenshot("hud-title-liquid-" + i), WatermarkModule.class, "title");
			context.waitTicks(20);
		}
	}

	/**
	 * Window HUD with a picture of its own (there is no app to show on Linux): with the chat open, the mouse over it
	 * shows the hint, a click brings it up large over the chat (V1ZIR-WINDOW-HUD: up large, true), a click beside it
	 * takes it back (false).
	 */
	private static void windowHud(ClientGameTestContext context) {
		context.runOnClient(client -> {
			WindowHudModule window = ModuleManager.get(WindowHudModule.class);
			window.app.set("Notepad.exe");
			window.preview(testWindow(640, 400));
		});
		context.setScreen(() -> new ChatScreen("", false));
		context.waitTicks(5);
		float[] at = context.computeOnClient(client -> {
			WindowHudModule window = ModuleManager.get(WindowHudModule.class);
			int sw = client.getWindow().getScaledWidth(), sh = client.getWindow().getScaledHeight();
			return new float[]{window.x(sw), window.y(sh), window.width(), window.height(), (float) client.getWindow().getScaleFactor()};
		});
		context.getInput().setCursorPos((at[0] + at[2] / 2f) * at[4], (at[1] + at[3] / 2f + 6f) * at[4]);
		context.waitTicks(10);
		context.takeScreenshot("window-hud-hint");
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		context.takeScreenshot("window-hud-growing");
		context.waitTicks(17);
		context.takeScreenshot("window-hud-enlarged");
		System.out.println("V1ZIR-WINDOW-HUD up large " + context.computeOnClient(client -> ModuleManager.get(WindowHudModule.class).modal()));
		context.getInput().setCursorPos(4 * at[4], 4 * at[4]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(20);
		System.out.println("V1ZIR-WINDOW-HUD up large after a click beside it " + context.computeOnClient(client -> ModuleManager.get(WindowHudModule.class).modal()));
		context.takeScreenshot("window-hud-back");
		context.setScreen(() -> null);
		context.runOnClient(client -> ModuleManager.get(WindowHudModule.class).setEnabled(false, false));
	}

	/** A made-up app's window: a dark page with a sidebar, a search field, three cards and a list (RGBA, rows from the top). */
	private static WindowCapture.Frame testWindow(int w, int h) {
		ByteBuffer pixels = ByteBuffer.allocateDirect(w * h * 4);
		int[] cards = {0xFF7C5CFF, 0xFF2EC4B6, 0xFFFF6B9A};
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int c = x < 150 ? 0xFF1E1E26 : y < 48 ? 0xFF22222C : 0xFF16161C;
				if (x >= 20 && x < 130 && y >= 70 && y < 250 && (y - 70) % 34 < 20) c = (y - 70) / 34 == 1 ? 0xFF4A3F8C : 0xFF30303C;
				if (x >= 170 && x < 420 && y >= 12 && y < 36) c = 0xFF2E2E3A;
				for (int k = 0; k < 3; k++) {
					int left = 170 + k * 152;
					if (x >= left && x < left + 140 && y >= 70 && y < 220) {
						float shade = 0.65f + 0.35f * (y - 70) / 150f;
						int base = cards[k];
						c = 0xFF000000 | (int) (((base >> 16) & 0xFF) * shade) << 16 | (int) (((base >> 8) & 0xFF) * shade) << 8 | (int) ((base & 0xFF) * shade);
					}
				}
				if (x >= 170 && y >= 244 && y < 384 && (y - 244) % 28 < 16) {
					int row = (y - 244) / 28;
					if (x < 170 + 300 - row * 40) c = 0xFF2A2A34;
				}
				pixels.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) (c >>> 24));
			}
		}
		pixels.flip();
		return new WindowCapture.Frame(pixels, w, h);
	}

	/** The Target HUD on a pig under the crosshair (how it picks a target without a fight): the face cut from the pig's own texture. */
	private static void targetHud(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		boolean wasOn = context.computeOnClient(client -> ModuleManager.get(TargetHudModule.class).isEnabled());
		context.runOnClient(client -> ModuleManager.get(TargetHudModule.class).setEnabled(true, false));
		singleplayer.getServer().runCommand("execute as @a at @s anchored eyes run summon minecraft:pig ^ ^-0.5 ^2.2 "
			+ "{NoAI:1b,Silent:1b,Invulnerable:1b,Tags:[\"v1zir_target\"],DeathLootTable:\"minecraft:empty\"}");
		singleplayer.getServer().runCommand("execute as @a at @s anchored eyes run tp @s ~ ~ ~ facing entity @e[tag=v1zir_target,limit=1] eyes");
		context.waitTicks(30);
		context.takeScreenshot("target-hud-mob");
		// The Classic and Card styles, with the pig hurt, under absorption and in some armour, so every part shows.
		singleplayer.getServer().runCommand("data merge entity @e[tag=v1zir_target,limit=1] {Health:6f}");
		singleplayer.getServer().runCommand("effect give @e[tag=v1zir_target] minecraft:absorption 60 1 true");
		singleplayer.getServer().runCommand("item replace entity @e[tag=v1zir_target] armor.head with minecraft:iron_helmet");
		singleplayer.getServer().runCommand("item replace entity @e[tag=v1zir_target] armor.chest with minecraft:diamond_chestplate");
		singleplayer.getServer().runCommand("item replace entity @e[tag=v1zir_target] weapon.mainhand with minecraft:golden_apple");
		for (String style : List.of("Classic", "Card")) {
			context.runOnClient(client -> ModuleManager.get(TargetHudModule.class).style.set(style));
			context.waitTicks(20);
			context.takeScreenshot("target-hud-" + style.toLowerCase(Locale.ROOT));
		}
		context.runOnClient(client -> {
			TargetHudModule hud = ModuleManager.get(TargetHudModule.class);
			hud.style.set("Classic");
			hud.armor.set("Icon");
		});
		context.waitTicks(20);
		context.takeScreenshot("target-hud-classic-icons");
		context.runOnClient(client -> {
			TargetHudModule hud = ModuleManager.get(TargetHudModule.class);
			hud.style.reset();
			hud.armor.reset();
			hud.setEnabled(wasOn, false);
		});
		hitParticles(context);
		singleplayer.getServer().runCommand("kill @e[tag=v1zir_target]");
		context.waitTicks(25);
		targetHudFaces(context, singleplayer);
	}

	/**
	 * The Target HUD on mobs whose face is not square, each shown whole in its box ("-face" crops): a villager's long
	 * one with the nose under its chin, a witch's under her hat, a piglin's wide one.
	 */
	private static void targetHudFaces(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		boolean wasOn = context.computeOnClient(client -> ModuleManager.get(TargetHudModule.class).isEnabled());
		context.runOnClient(client -> ModuleManager.get(TargetHudModule.class).setEnabled(true, false));
		for (String mob : List.of("villager", "witch", "piglin")) {
			// On the ground ahead, the player then looking it in the eyes.
			singleplayer.getServer().runCommand("execute as @a at @s rotated ~ 0 run summon minecraft:" + mob + " ^ ^ ^2.6 "
				+ "{NoAI:1b,Silent:1b,Invulnerable:1b,IsImmuneToZombification:1b,Tags:[\"v1zir_face\"],DeathLootTable:\"minecraft:empty\"}");
			singleplayer.getServer().runCommand("execute as @a at @s anchored eyes run tp @s ~ ~ ~ facing entity @e[tag=v1zir_face,limit=1] eyes");
			context.waitTicks(25);
			Path shot = context.takeScreenshot("target-hud-" + mob);
			zoom(context, shot, TargetHudModule.class, "face");
			singleplayer.getServer().runCommand("kill @e[tag=v1zir_face]");
			context.waitTicks(25);
		}
		context.runOnClient(client -> ModuleManager.get(TargetHudModule.class).setEnabled(wasOn, false));
	}

	/** Hit Particles on the pig: a plain hit, then a critical one (more, larger, brighter, with sparkles), as they spread. */
	private static void hitParticles(ClientGameTestContext context) {
		boolean wasOn = context.computeOnClient(client -> ModuleManager.get(HitParticlesModule.class).isEnabled());
		for (boolean critical : new boolean[]{false, true}) {
			context.runOnClient(client -> {
				HitParticlesModule particles = ModuleManager.get(HitParticlesModule.class);
				particles.setEnabled(true, false);
				if (client.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult hit) particles.spawn(hit.getEntity(), critical);
			});
			context.waitTicks(3);
			context.takeScreenshot(critical ? "hit-particles-crit" : "hit-particles");
			context.waitTicks(8);
			context.takeScreenshot(critical ? "hit-particles-crit-later" : "hit-particles-later");
			context.waitTicks(30);
		}
		context.runOnClient(client -> ModuleManager.get(HitParticlesModule.class).setEnabled(wasOn, false));
	}

	/**
	 * The TNT Timer over three lit TNT, with the world frozen (/tick freeze) so that their fuses stand still and none
	 * goes off: twenty seconds left (white), two and a bit (amber) and under one (red, with the glow), in both styles.
	 */
	private static void tntTimer(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		boolean wasOn = context.computeOnClient(client -> ModuleManager.get(TntTimerModule.class).isEnabled());
		context.runOnClient(client -> ModuleManager.get(TntTimerModule.class).setEnabled(true, false));
		look(singleplayer, 0, 12);
		singleplayer.getServer().runCommand("tick freeze");
		String tnt = "execute as @a at @s rotated ~ 0 run summon minecraft:tnt ";
		singleplayer.getServer().runCommand(tnt + "^ ^0.4 ^4.5 {fuse:400s,NoGravity:1b,Tags:[\"v1zir_tnt\"]}");
		singleplayer.getServer().runCommand(tnt + "^2.6 ^0.4 ^6.5 {fuse:46s,NoGravity:1b,Tags:[\"v1zir_tnt\"]}");
		singleplayer.getServer().runCommand(tnt + "^-2.6 ^0.4 ^6 {fuse:14s,NoGravity:1b,Tags:[\"v1zir_tnt\"]}");
		context.waitTicks(10);
		context.takeScreenshot("tnt-timer");
		context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(Theme.Style.NORMAL.title()));
		context.waitTicks(3);
		context.takeScreenshot("tnt-timer-normal");
		context.runOnClient(client -> {
			ModuleManager.get(ThemeModule.class).style.set(Theme.Style.GLASS.title());
			ModuleManager.get(TntTimerModule.class).setEnabled(wasOn, false);
		});
		singleplayer.getServer().runCommand("kill @e[tag=v1zir_tnt]");
		singleplayer.getServer().runCommand("tick unfreeze");
		context.waitTicks(5);
	}

	/**
	 * Target ESP around a husk the player "hit": every mode in turn, then Souls again right after a hit (swollen,
	 * flashing red) and with the husk fourteen blocks away.
	 */
	private static void targetEsp(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		look(singleplayer, 0, 4);
		plainFov(context, true);
		singleplayer.getServer().runCommand("execute as @a at @s rotated ~ 0 run summon minecraft:husk ^ ^ ^3.2 "
			+ "{NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:[\"v1zir_esp\"],DeathLootTable:\"minecraft:empty\"}");
		context.waitTicks(15);
		boolean wasOn = context.computeOnClient(client -> {
			TargetEspModule esp = ModuleManager.get(TargetEspModule.class);
			boolean on = esp.isEnabled();
			esp.setEnabled(true, false);
			return on;
		});
		// The Target HUD's card would sit right over the husk.
		boolean hudWasOn = context.computeOnClient(client -> {
			TargetHudModule hud = ModuleManager.get(TargetHudModule.class);
			boolean on = hud.isEnabled();
			hud.setEnabled(false, false);
			return on;
		});
		for (String mode : List.of("Souls", "Circles", "Ring 2", "Ghost Orbits", "Glass Ghosts", "Ring Band", "Crystal Ring", "Cubes", "Gravity")) {
			context.runOnClient(client -> {
				ModuleManager.get(TargetEspModule.class).mode.set(mode);
				// Hit again: a fight ends after eight seconds without one.
				Effects.onAttack(nearestMob(client));
			});
			context.waitTicks(12);
			context.takeScreenshot("target-esp-" + mode.toLowerCase(Locale.ROOT).replace(' ', '-'));
		}
		context.runOnClient(client -> {
			ModuleManager.get(TargetEspModule.class).mode.set("Souls");
			LivingEntity mob = nearestMob(client);
			Effects.onAttack(mob);
			mob.hurtTime = 10;
			mob.maxHurtTime = 10;
		});
		context.waitTicks(1);
		context.takeScreenshot("target-esp-hit");
		// Target fourteen blocks away: the marker keeps about its size on screen while the husk gets small.
		singleplayer.getServer().runCommand("execute as @a at @s rotated ~ 0 run tp @e[tag=v1zir_esp] ^ ^ ^14");
		context.runOnClient(client -> {
			ModuleManager.get(TargetEspModule.class).mode.set("Souls");
			Effects.onAttack(nearestMob(client));
		});
		context.waitTicks(15);
		context.takeScreenshot("target-esp-target-far");
		context.runOnClient(client -> {
			TargetEspModule esp = ModuleManager.get(TargetEspModule.class);
			esp.mode.reset();
			esp.setEnabled(wasOn, false);
			ModuleManager.get(TargetHudModule.class).setEnabled(hudWasOn, false);
		});
		plainFov(context, false);
		singleplayer.getServer().runCommand("kill @e[tag=v1zir_esp]");
		context.waitTicks(25);
	}

	/**
	 * The speed effect the test player has widens the field of view, which makes everything a few blocks away small:
	 * close-ups switch that off for their shots.
	 */
	private static void plainFov(ClientGameTestContext context, boolean plain) {
		context.runOnClient(client -> {
			if (plain) client.options.getFovEffectScale().setValue(0.0);
			else client.options.getFovEffectScale().setValue(1.0);
		});
		context.waitTicks(12);
	}

	/** The living entity nearest to the player (the mob a test summoned in front of them). */
	private static LivingEntity nearestMob(MinecraftClient client) {
		LivingEntity nearest = null;
		for (Entity entity : client.world.getEntities()) {
			if (!(entity instanceof LivingEntity living) || entity == client.player) continue;
			if (nearest == null || living.squaredDistanceTo(client.player) < nearest.squaredDistanceTo(client.player)) nearest = living;
		}
		if (nearest == null) throw new AssertionError("No mob near the player");
		return nearest;
	}

	/** Custom Indicators over the hotbar with the player hurt, a little hungry, absorbing and a few levels up. */
	private static void customIndicators(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		context.runOnClient(client -> {
			CustomIndicatorsModule bars = ModuleManager.get(CustomIndicatorsModule.class);
			bars.experience.set(true);
			bars.setEnabled(true, false);
		});
		for (String command : List.of("damage @a 7 minecraft:generic", "effect give @a minecraft:hunger 2 255 true",
			"effect give @a minecraft:absorption 30 0 true", "xp add @a 7 levels", "xp add @a 30 points")) {
			singleplayer.getServer().runCommand(command);
		}
		context.waitTicks(60);
		context.takeScreenshot("custom-indicators");
		context.runOnClient(client -> {
			CustomIndicatorsModule bars = ModuleManager.get(CustomIndicatorsModule.class);
			bars.setEnabled(false, false);
			bars.experience.reset();
		});
		// Full health and food and no experience again for the screenshots after this one.
		for (String command : List.of("effect clear @a minecraft:absorption", "effect give @a minecraft:instant_health 1 5 true",
			"effect give @a minecraft:saturation 1 10 true", "xp set @a 0 levels", "xp set @a 0 points")) {
			singleplayer.getServer().runCommand(command);
		}
		context.waitTicks(10);
	}

	/**
	 * Health Indicator over mobs (no other player can join the test world): halves and empty hearts on a husk with
	 * the number on, and one row standing for "x5" on an iron golem.
	 */
	private static void healthIndicator(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		context.runOnClient(client -> {
			HealthIndicatorModule hearts = ModuleManager.get(HealthIndicatorModule.class);
			hearts.mobs.set(true);
			hearts.number.set(true);
			hearts.setEnabled(true, false);
		});
		singleplayer.getServer().runCommand("execute as @a at @s rotated ~ 0 run summon minecraft:husk ^0.8 ^ ^4 "
			+ "{NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:13f,Tags:[\"v1zir_hearts\"],DeathLootTable:\"minecraft:empty\"}");
		singleplayer.getServer().runCommand("execute as @a at @s rotated ~ 0 run summon minecraft:iron_golem ^-1.8 ^ ^5.5 "
			+ "{NoAI:1b,Silent:1b,Health:73f,Tags:[\"v1zir_hearts\"],DeathLootTable:\"minecraft:empty\"}");
		singleplayer.getServer().runCommand("execute as @a at @s anchored eyes run tp @s ~ ~ ~ facing entity @e[tag=v1zir_hearts,sort=nearest,limit=1] eyes");
		context.waitTicks(30);
		context.takeScreenshot("health-indicator");
		context.runOnClient(client -> {
			HealthIndicatorModule hearts = ModuleManager.get(HealthIndicatorModule.class);
			hearts.setEnabled(false, false);
			hearts.mobs.reset();
			hearts.number.reset();
		});
		singleplayer.getServer().runCommand("kill @e[tag=v1zir_hearts]");
		context.waitTicks(25);
	}

	/**
	 * Chams and ESP (mobs on for the test) on a husk in the open and a pig behind a stone wall, which
	 * both show through it: Glass with Box 2D, Glow with Corners, Flat with Box 3D.
	 */
	private static void chamsAndEsp(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("time set 6000");
		look(singleplayer, 0, 8);
		for (String command : List.of(
			"execute as @a at @s rotated ~ 0 run summon minecraft:husk ^-0.6 ^ ^4 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:[\"v1zir_chams\"],DeathLootTable:\"minecraft:empty\"}",
			"execute as @a at @s rotated ~ 0 run summon minecraft:pig ^1.6 ^ ^6.5 {NoAI:1b,Silent:1b,Tags:[\"v1zir_chams\"],DeathLootTable:\"minecraft:empty\"}",
			"execute as @a at @s rotated ~ 0 run fill ^1 ^ ^5 ^2 ^1 ^5 minecraft:stone")) {
			singleplayer.getServer().runCommand(command);
		}
		context.runOnClient(client -> {
			ChamsModule chams = ModuleManager.get(ChamsModule.class);
			chams.mobs.set(true);
			chams.setEnabled(true, false);
			EspModule esp = ModuleManager.get(EspModule.class);
			esp.mobs.set(true);
			esp.setEnabled(true, false);
		});
		context.waitTicks(20);
		for (String[] look : new String[][]{{"Glass", "Box 2D"}, {"Crystal", "Corners"}, {"Glow", "Corners"}, {"Flat", "Box 3D"}}) {
			context.runOnClient(client -> {
				ModuleManager.get(ChamsModule.class).style.set(look[0]);
				ModuleManager.get(EspModule.class).mode.set(look[1]);
			});
			context.waitTicks(5);
			context.takeScreenshot("chams-" + look[0].toLowerCase(Locale.ROOT) + "-esp-" + look[1].toLowerCase(Locale.ROOT).replace(' ', '-'));
		}
		// Crystal up close, two blocks from the husk, without ESP.
		context.runOnClient(client -> {
			ModuleManager.get(ChamsModule.class).style.set("Crystal");
			ModuleManager.get(EspModule.class).setEnabled(false, false);
		});
		singleplayer.getServer().runCommand("execute as @a at @s run tp @s ^ ^ ^2");
		context.waitTicks(5);
		context.takeScreenshot("chams-crystal-close");
		for (String style : List.of("Hologram", "Galaxy", "Wireframe", "Rainbow")) {
			context.runOnClient(client -> ModuleManager.get(ChamsModule.class).style.set(style));
			context.waitTicks(5);
			context.takeScreenshot("chams-" + style.toLowerCase(Locale.ROOT) + "-close");
		}
		singleplayer.getServer().runCommand("execute as @a at @s run tp @s ^ ^ ^-2");
		context.runOnClient(client -> {
			ModuleManager.get(ChamsModule.class).style.set("Flat");
			ModuleManager.get(EspModule.class).setEnabled(true, false);
		});
		context.waitTicks(5);
		bench(context, "chams-esp");
		context.runOnClient(client -> {
			ChamsModule chams = ModuleManager.get(ChamsModule.class);
			chams.setEnabled(false, false);
			chams.mobs.reset();
			chams.style.reset();
			EspModule esp = ModuleManager.get(EspModule.class);
			esp.setEnabled(false, false);
			esp.mobs.reset();
			esp.mode.reset();
		});
		singleplayer.getServer().runCommand("kill @e[tag=v1zir_chams]");
		singleplayer.getServer().runCommand("execute as @a at @s rotated ~ 0 run fill ^1 ^ ^5 ^2 ^1 ^5 minecraft:air");
		context.waitTicks(25);
	}

	/**
	 * Kill Effects: every finisher on a mannequin in armour with a sword (a player's model and skin), killed with a
	 * command (every death nearby counts here), in two moments each; then the same scene on bodies of other shapes at
	 * once. Each has to begin, take the body off the game's hands and end by itself.
	 */
	private static void killEffects(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		boolean wasOn = context.computeOnClient(client -> {
			KillEffectsModule kills = ModuleManager.get(KillEffectsModule.class);
			boolean on = kills.isEnabled();
			kills.trigger.set("All deaths");
			kills.setEnabled(true, false);
			return on;
		});
		look(singleplayer, 0, -4);
		plainFov(context, true);
		// The moments worth a look, in seconds.
		Map<String, float[]> moments = new LinkedHashMap<>();
		moments.put("Tung Tung Tung Sahur", new float[]{1.0f, 2.3f});
		moments.put("Firing Squad", new float[]{1.6f, 3.2f});
		moments.put("Bobrito Bandito", new float[]{1.4f, 2.75f});
		moments.put("Bombardino Coccodrillo", new float[]{1.25f, 2.05f});
		moments.put("Tralalero Tralala", new float[]{0.7f, 1.9f});
		moments.put("Cappuccino Assassino", new float[]{1.0f, 2.1f});
		moments.put("Black Hole", new float[]{1.5f, 3.0f});
		moments.put("Lightning", new float[]{1.6f, 2.7f});
		moments.put("Freeze", new float[]{1.2f, 2.0f});
		moments.put("Dust", new float[]{1.4f, 2.2f});
		moments.put("Frag", new float[]{0.3f, 0.6f});
		moments.put("Dismember", new float[]{0.25f, 0.9f});
		moments.forEach((mode, at) -> {
			context.runOnClient(client -> ModuleManager.get(KillEffectsModule.class).mode.set(mode));
			singleplayer.getServer().runCommand("execute as @a at @s run summon minecraft:mannequin ~ ~ ~4 {Silent:1b,Tags:[\"v1zir_kill\"],equipment:{"
				+ "head:{id:\"minecraft:diamond_helmet\",count:1},chest:{id:\"minecraft:iron_chestplate\",count:1},mainhand:{id:\"minecraft:diamond_sword\",count:1}}}");
			singleplayer.getServer().runCommand("execute as @a at @s run tp @e[tag=v1zir_kill] ~ ~ ~4 facing entity @s");
			finisher(context, singleplayer, "kill-" + mode.toLowerCase(Locale.ROOT).replace(' ', '-'), at);
		});
		// Bodies of other shapes, all at once.
		look(singleplayer, 0, 2);
		context.runOnClient(client -> ModuleManager.get(KillEffectsModule.class).mode.set("Freeze"));
		String[] others = {"spider", "horse", "slime", "chicken", "phantom"};
		for (int i = 0; i < others.length; i++) {
			singleplayer.getServer().runCommand("execute as @a at @s run summon minecraft:" + others[i] + " ~" + (i * 2.2 - 4.4) + " ~ ~7 "
				+ "{NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:[\"v1zir_kill\"],DeathLootTable:\"minecraft:empty\"}");
		}
		finisher(context, singleplayer, "kill-shapes", 1.2f, 2.0f);
		plainFov(context, false);
		context.runOnClient(client -> {
			KillEffectsModule kills = ModuleManager.get(KillEffectsModule.class);
			kills.setEnabled(wasOn, false);
			kills.trigger.reset();
			kills.mode.reset();
		});
	}

	/** Kills what is tagged v1zir_kill and takes pictures of its finisher at these moments (seconds into the scene), then waits for its end. */
	private static void finisher(ClientGameTestContext context, TestSingleplayerContext singleplayer, String name, float... moments) {
		context.waitTicks(15);
		singleplayer.getServer().runCommand("kill @e[tag=v1zir_kill]");
		context.waitFor(client -> Finishers.count() > 0, 100);
		// By the scene's own clock: a frame takes long here, and a scene never moves on by more than a tenth of a second in one.
		for (int i = 0; i < moments.length; i++) {
			float at = moments[i];
			context.waitFor(client -> Finishers.count() == 0 || Finishers.seconds() >= at, 1200);
			if (context.computeOnClient(client -> Finishers.count()) == 0) throw new AssertionError("The finisher " + name + " ended before " + at + " s");
			context.takeScreenshot(name + (i == 0 ? "" : "-later"));
		}
		context.waitFor(client -> Finishers.count() == 0, 1600);
		// What a slime leaves behind goes too.
		singleplayer.getServer().runCommand("kill @e[type=minecraft:slime]");
		context.waitTicks(25);
		context.runOnClient(client -> Finishers.clear());
	}

	/** Shooting Stars at night, looking up: a few meteors launched at once, as a high rate would over a while. */
	private static void shootingStars(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("time set 18000");
		look(singleplayer, 0, -55);
		context.runOnClient(client -> ModuleManager.get(ShootingStarsModule.class).setEnabled(true, false));
		context.waitTicks(20);
		context.runOnClient(client -> {
			ShootingStarsModule stars = ModuleManager.get(ShootingStarsModule.class);
			for (int i = 0; i < 8; i++) invoke(stars, ShootingStarsModule.class, "spawn");
		});
		context.waitTicks(2);
		context.takeScreenshot("shooting-stars");
		bench(context, "shooting-stars");
		context.runOnClient(client -> ModuleManager.get(ShootingStarsModule.class).setEnabled(false, false));
		singleplayer.getServer().runCommand("time set 6000");
	}

	/**
	 * Motion Blur while turning. The screenshot renders a frame of its own while the game waits, so the view
	 * turns right before it: that frame sees the whole turn since the last one.
	 */
	private static void motionBlur(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		look(singleplayer, 0, 10);
		context.runOnClient(client -> {
			MotionBlurModule blur = ModuleManager.get(MotionBlurModule.class);
			blur.strength.set(1.0);
			blur.setEnabled(true, false);
		});
		context.waitTicks(10);
		context.runOnClient(client -> client.player.setYaw(client.player.getYaw() + 25f));
		context.takeScreenshot("motion-blur-turning");
		context.runOnClient(client -> {
			MotionBlurModule blur = ModuleManager.get(MotionBlurModule.class);
			blur.setEnabled(false, false);
			blur.strength.reset();
		});
		look(singleplayer, 0, 0);
	}

	/**
	 * The atmosphere and the lens: God Rays through a row of trunks under a canopy with gaps at sunset, the Mist over
	 * the land in the morning and together with the rays, and the Cinematic lens with letterbox bars.
	 */
	private static void atmosphere(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		// The sun sets in the west (yaw 90): trunks and leaves between it and the camera cut its glow into shafts.
		String[] build = {
			"fill ~-14 ~ ~-10 ~-14 ~6 ~-10 minecraft:oak_log", "fill ~-14 ~ ~-6 ~-14 ~6 ~-6 minecraft:oak_log",
			"fill ~-14 ~ ~-3 ~-14 ~6 ~-3 minecraft:oak_log", "fill ~-14 ~ ~1 ~-14 ~6 ~1 minecraft:oak_log",
			"fill ~-14 ~ ~4 ~-14 ~6 ~4 minecraft:oak_log", "fill ~-14 ~ ~8 ~-14 ~6 ~8 minecraft:oak_log",
			"fill ~-17 ~6 ~-12 ~-12 ~8 ~11 minecraft:oak_leaves[persistent=true]",
			"fill ~-17 ~6 ~-5 ~-12 ~8 ~-4 minecraft:air", "fill ~-17 ~6 ~2 ~-12 ~8 ~3 minecraft:air",
		};
		for (String command : build) singleplayer.getServer().runCommand("execute as @a at @s run " + command);
		look(singleplayer, 90, -10);
		singleplayer.getServer().runCommand("time set 12300");
		context.waitTicks(20);
		context.takeScreenshot("god-rays-off");
		context.runOnClient(client -> ModuleManager.get(GodRaysModule.class).setEnabled(true, false));
		context.waitTicks(5);
		context.takeScreenshot("god-rays-sunset");
		bench(context, "god-rays");
		context.runOnClient(client -> ModuleManager.get(MistModule.class).setEnabled(true, false));
		context.waitTicks(5);
		context.takeScreenshot("god-rays-mist-sunset");
		context.runOnClient(client -> ModuleManager.get(GodRaysModule.class).setEnabled(false, false));

		// The Mist alone in the morning, over open land and then looking down on it.
		singleplayer.getServer().runCommand("time set 23600");
		look(singleplayer, -90, 0);
		context.waitTicks(10);
		context.takeScreenshot("mist-dawn");
		bench(context, "mist");
		singleplayer.getServer().runCommand("time set 4000");
		look(singleplayer, -60, 12);
		context.waitTicks(10);
		context.takeScreenshot("mist-day");
		context.runOnClient(client -> {
			MistModule mist = ModuleManager.get(MistModule.class);
			mist.colors.set("Theme");
			mist.density.set(2.0);
		});
		context.waitTicks(5);
		context.takeScreenshot("mist-theme");
		context.runOnClient(client -> {
			MistModule mist = ModuleManager.get(MistModule.class);
			mist.setEnabled(false, false);
			mist.colors.reset();
			mist.density.reset();
		});

		context.runOnClient(client -> {
			CinematicModule cinematic = ModuleManager.get(CinematicModule.class);
			cinematic.bars.set(true);
			cinematic.fringes.set(0.8);
			cinematic.setEnabled(true, false);
		});
		look(singleplayer, 90, -10);
		singleplayer.getServer().runCommand("time set 12300");
		context.waitTicks(10);
		context.takeScreenshot("cinematic");
		context.runOnClient(client -> {
			CinematicModule cinematic = ModuleManager.get(CinematicModule.class);
			cinematic.setEnabled(false, false);
			cinematic.bars.reset();
			cinematic.fringes.reset();
		});
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-17 ~ ~-12 ~-12 ~8 ~11 minecraft:air");
		singleplayer.getServer().runCommand("time set 6000");
		look(singleplayer, 0, 0);
	}

	/**
	 * VIBE in every theme: by day Sakura, Autumn, Winter, Ocean and Dreamy, at night Fireflies, Neon and Stardust, each
	 * with its particles, haze and grade, looking out over the field.
	 */
	private static void vibe(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		look(singleplayer, 30, -6);
		for (String theme : List.of("Sakura", "Autumn", "Winter", "Ocean", "Dreamy", "Fireflies", "Neon", "Stardust")) {
			boolean night = theme.equals("Fireflies") || theme.equals("Neon") || theme.equals("Stardust");
			setTime(context, singleplayer, night ? 18000 : 6000);
			context.runOnClient(client -> {
				VibeModule vibe = ModuleManager.get(VibeModule.class);
				vibe.theme.set(theme);
				vibe.setEnabled(true, false);
			});
			context.waitTicks(25);
			context.takeScreenshot("vibe-" + theme.toLowerCase(Locale.ROOT));
		}
		bench(context, "vibe");
		context.runOnClient(client -> {
			VibeModule vibe = ModuleManager.get(VibeModule.class);
			vibe.setEnabled(false, false);
			vibe.theme.reset();
		});
		singleplayer.getServer().runCommand("time set 6000");
		look(singleplayer, 0, 0);
	}

	/** The PS5 style theme in a world: the pause menu as a control center, Options, the inventory and the hotbar. */
	private static void ps5InGame(ClientGameTestContext context) {
		context.runOnClient(client -> ModuleManager.get(ThemeModule.class).styleTheme.set("PS5"));
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(15);
		context.takeScreenshot("pause-ps5");
		context.setScreen(() -> new OptionsScreen(MinecraftClient.getInstance().currentScreen, MinecraftClient.getInstance().options));
		context.waitTicks(12);
		context.takeScreenshot("options-ps5");
		context.setScreen(() -> new InventoryScreen(MinecraftClient.getInstance().player));
		context.waitTicks(12);
		context.takeScreenshot("inventory-ps5");
		context.setScreen(() -> null);
		context.waitTicks(12);
		context.takeScreenshot("hotbar-ps5");
		// The PS5 menu's picture of this world: taken as the next frame is drawn, without the hand or the HUD.
		int before = context.computeOnClient(client -> MenuShots.saved());
		boolean asked = context.computeOnClient(MenuShots::request);
		for (int i = 0; i < 100 && context.computeOnClient(client -> MenuShots.saved()) == before; i++) context.waitTick();
		int after = context.computeOnClient(client -> MenuShots.saved());
		System.out.println("V1ZIR-PICTURE asked: " + asked + ", saved: " + (after - before));
		if (!asked || after == before) throw new AssertionError("The menu picture of the world was not saved");
		context.runOnClient(client -> ModuleManager.get(ThemeModule.class).styleTheme.reset());
		context.waitTicks(2);
	}

	/**
	 * Nametags on the player seen from behind, in enchanted armour with a sword and a totem: the Pills (distance, name,
	 * health), then in a team with its colour, then bkclient's plate (with the main hand shown too).
	 */
	private static void nametags(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		String[] gear = {
			"armor.head with minecraft:diamond_helmet[enchantments={protection:4,unbreaking:3}]",
			"armor.chest with minecraft:netherite_chestplate[enchantments={protection:4,mending:1}]",
			"armor.legs with minecraft:iron_leggings[damage=150]",
			"weapon.offhand with minecraft:totem_of_undying",
			"weapon.mainhand with minecraft:diamond_sword[enchantments={sharpness:5,fire_aspect:2,looting:3,unbreaking:3}]"};
		for (String item : gear) singleplayer.getServer().runCommand("item replace entity @a " + item);
		context.runOnClient(client -> {
			NametagsModule tags = ModuleManager.get(NametagsModule.class);
			tags.self.set(true);
			tags.rightHand.set(true);
			tags.setEnabled(true, false);
			client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
		});
		context.waitTicks(12);
		context.takeScreenshot("nametags-self");
		singleplayer.getServer().runCommand("team add v1zir_tags");
		singleplayer.getServer().runCommand("team modify v1zir_tags color aqua");
		singleplayer.getServer().runCommand("team join v1zir_tags @a");
		context.waitTicks(3);
		context.takeScreenshot("nametags-team");
		singleplayer.getServer().runCommand("team remove v1zir_tags");
		context.runOnClient(client -> ModuleManager.get(NametagsModule.class).style.set("Plate"));
		context.waitTicks(3);
		context.takeScreenshot("nametags-plate");
		context.runOnClient(client -> {
			NametagsModule tags = ModuleManager.get(NametagsModule.class);
			tags.setEnabled(false, false);
			tags.self.reset();
			tags.rightHand.reset();
			tags.style.reset();
			client.options.setPerspective(Perspective.FIRST_PERSON);
		});
		for (String slot : new String[]{"armor.head", "armor.chest", "armor.legs", "weapon.offhand", "weapon.mainhand"}) {
			singleplayer.getServer().runCommand("item replace entity @a " + slot + " with minecraft:air");
		}
	}

	/**
	 * Wet World without rain, in the morning: the field soaked, with puddles mirroring the sky, then looking down at the
	 * puddles near by, then with Drizzle ringing on them; then Full world, water over all of the field, far and near.
	 */
	private static void wetWorld(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		look(singleplayer, 20, 22);
		setTime(context, singleplayer, 3000);
		context.runOnClient(client -> ModuleManager.get(WetWorldModule.class).setEnabled(true, false));
		context.waitTicks(40);
		System.out.println("V1ZIR-TIME wet-world " + context.computeOnClient(client -> client.world.getTimeOfDay() % 24000L));
		context.takeScreenshot("wet-world");
		bench(context, "wet-world");
		look(singleplayer, 200, 48);
		context.waitTicks(20);
		context.takeScreenshot("wet-world-near");
		look(singleplayer, 20, 22);
		context.runOnClient(client -> ModuleManager.get(WetWorldModule.class).drizzle.set(true));
		context.waitTicks(10);
		context.takeScreenshot("wet-world-drizzle");
		context.runOnClient(client -> {
			WetWorldModule wet = ModuleManager.get(WetWorldModule.class);
			wet.drizzle.reset();
			wet.type.set(WetWorldModule.FULL);
		});
		context.waitTicks(10);
		context.takeScreenshot("wet-world-full");
		look(singleplayer, 200, 48);
		context.waitTicks(20);
		context.takeScreenshot("wet-world-full-near");
		look(singleplayer, 20, 22);
		context.runOnClient(client -> {
			WetWorldModule wet = ModuleManager.get(WetWorldModule.class);
			wet.setEnabled(false, false);
			wet.type.reset();
		});
		singleplayer.getServer().runCommand("time set 6000");
		look(singleplayer, 0, 0);
	}

	/**
	 * Hand Chams with the arm holding the item: a diamond sword in every look (Outline round its true silhouette, Sky
	 * as Nebula, Ink in two picked colours, Plasma as a rainbow and Aurora, Crystal, Tint), the Sky without the arm, the
	 * arm holding a block and an apple, and the Sky on the empty hand. The sword is raised fully before each shot: a
	 * newly held sword dips while the attack recharges.
	 */
	private static void handChams(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		look(singleplayer, 0, 0);
		singleplayer.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
		boolean wasOn = context.computeOnClient(client -> ModuleManager.get(HandChamsModule.class).isEnabled());
		context.runOnClient(client -> ModuleManager.get(HandChamsModule.class).setEnabled(false, false));
		context.waitTicks(30);
		context.takeScreenshot("hand-vanilla-sword");
		handLook(context, "Outline", null, null, "hand-chams-outline");
		handLook(context, "Sky", "Nebula", "Preset", "hand-chams-sky-nebula");
		context.runOnClient(client -> {
			HandChamsModule chams = ModuleManager.get(HandChamsModule.class);
			chams.skyColorA.set(0xFFFF3D9A);
			chams.skyColorB.set(0xFF3DA5FF);
		});
		handLook(context, "Sky", "Ink", "Custom", "hand-chams-sky-ink-custom");
		handLook(context, "Sky", "Plasma", "Rainbow", "hand-chams-sky-plasma-rainbow");
		handLook(context, "Sky", "Aurora", "Preset", "hand-chams-sky-aurora");
		handLook(context, "Crystal", null, null, "hand-chams-crystal");
		handLook(context, "Tint", null, null, "hand-chams-tint");
		context.runOnClient(client -> ModuleManager.get(HandChamsModule.class).armItems.set(false));
		handLook(context, "Sky", "Nebula", "Preset", "hand-chams-sky-no-arm");
		context.runOnClient(client -> ModuleManager.get(HandChamsModule.class).armItems.set(true));
		singleplayer.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:grass_block");
		context.waitTicks(30);
		handLook(context, "Outline", null, null, "hand-chams-arm-block");
		singleplayer.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:apple");
		context.waitTicks(30);
		handLook(context, "Outline", null, null, "hand-chams-arm-apple");
		singleplayer.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:air");
		context.waitTicks(15);
		handLook(context, "Sky", "Nebula", "Preset", "hand-chams-sky-empty");
		context.runOnClient(client -> {
			HandChamsModule chams = ModuleManager.get(HandChamsModule.class);
			chams.setEnabled(wasOn, false);
			chams.style.reset();
			chams.sky.reset();
			chams.skyColors.reset();
			chams.skyColorA.reset();
			chams.skyColorB.reset();
			chams.armItems.reset();
		});
		singleplayer.getServer().runCommand("clear @a");
	}

	/** One Hand Chams look (sky preset and colours for Sky), shot a few frames later. */
	private static void handLook(ClientGameTestContext context, String style, String sky, String colors, String name) {
		context.runOnClient(client -> {
			HandChamsModule chams = ModuleManager.get(HandChamsModule.class);
			chams.style.set(style);
			if (sky != null) chams.sky.set(sky);
			if (colors != null) chams.skyColors.set(colors);
			chams.setEnabled(true, false);
		});
		context.waitTicks(4);
		context.takeScreenshot(name);
	}

	/**
	 * Knives: a diamond sword in hand becomes the selected knife held by the player's own arm: at rest after its draw,
	 * in the middle of its inspect and of a stab, another knife and finish, in third person (F5), and the library on
	 * the Knives tab of the Click GUI.
	 */
	private static void knives(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
		look(singleplayer, 30f, 8f);
		boolean wasOn = context.computeOnClient(client -> {
			KnivesModule knives = ModuleManager.get(KnivesModule.class);
			boolean on = knives.isEnabled();
			knives.knife.set("Karambit");
			knives.finish.set("Sunset Fade");
			knives.setEnabled(true, false);
			return on;
		});
		// The draw plays first; the knife then rests in hand.
		context.waitTicks(40);
		context.takeScreenshot("knife-first-person");
		context.runOnClient(client -> KnifeViewModel.inspect());
		context.waitTicks(22);
		context.takeScreenshot("knife-inspect");
		context.waitTicks(100);
		context.runOnClient(client -> client.player.swingHand(Hand.MAIN_HAND));
		context.waitTicks(3);
		context.takeScreenshot("knife-attack");
		context.waitTicks(20);
		context.runOnClient(client -> {
			KnivesModule knives = ModuleManager.get(KnivesModule.class);
			knives.knife.set("Butterfly");
			knives.finish.set("Damascus");
		});
		context.waitTicks(40);
		context.runOnClient(client -> KnifeViewModel.inspect());
		context.waitTicks(30);
		context.takeScreenshot("knife-butterfly-inspect");
		context.waitTicks(100);
		context.runOnClient(client -> {
			KnivesModule knives = ModuleManager.get(KnivesModule.class);
			knives.knife.set("Bayonet");
			knives.finish.set("Sapphire");
			client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
		});
		context.waitTicks(15);
		context.takeScreenshot("knife-third-person");
		context.runOnClient(client -> client.options.setPerspective(Perspective.FIRST_PERSON));
		context.waitTicks(40);
		context.takeScreenshot("knife-bayonet");

		context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", Category.KNIVES.ordinal()));
		// The click GUI's first open in this game: what its first frames are spent on.
		profiled("clickgui-first", () -> {
			context.setScreen(ClickGuiScreen::new);
			context.waitTicks(2);
		});
		context.waitTicks(28);
		context.takeScreenshot("clickgui-tab-knives");
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			KnivesModule knives = ModuleManager.get(KnivesModule.class);
			knives.setEnabled(wasOn, false);
			knives.knife.reset();
			knives.finish.reset();
		});
		singleplayer.getServer().runCommand("clear @a");
	}

	/**
	 * Cosmetics: a top hat, angel wings and the galaxy cape on the player, seen from the front and from behind in third
	 * person, then the Cosmetics tab with the player preview.
	 */
	/** The Packs tab: every texture of the loaded packs as tiles with their previews. */
	/**
	 * The Pack Mixer with two packs in the folder that are not enabled: a current one with a magenta diamond sword and
	 * a 1.8 one with a blue sword where packs of that time keep it (textures/items). Both must show as versions of the
	 * sword; the 1.8 one is picked and applied, and the sword in hand must be blue. Then everything goes back.
	 */
	private static void packs(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		context.runOnClient(client -> {
			Path folder = client.runDirectory.toPath().resolve("resourcepacks");
			testPack(folder.resolve("v1zir-test-modern"), 46, "item/diamond_sword", new Color(235, 40, 200));
			testPack(folder.resolve("v1zir-test-legacy"), 1, "items/diamond_sword", new Color(40, 110, 255));
		});
		context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", Category.PACKS.ordinal()));
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(40);
		context.takeScreenshot("clickgui-tab-packs");
		// The Swords tab with its first texture selected.
		context.runOnClient(client -> {
			Object page = field(client.currentScreen, ClickGuiScreen.class, "packsPage");
			Class<?> type = page.getClass();
			try {
				Field filter = type.getDeclaredField("filter");
				filter.setAccessible(true);
				filter.setInt(page, 3 + Arrays.asList(PackMixer.CATEGORIES).indexOf("Swords"));
				for (PackMixer.Entry e : PackMixer.entries()) {
					if (!e.group().equals("Swords")) continue;
					Field selected = type.getDeclaredField("selected");
					selected.setAccessible(true);
					selected.set(page, e);
					break;
				}
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		context.waitTicks(20);
		context.takeScreenshot("clickgui-tab-packs-swords");
		String packs = context.computeOnClient(client -> {
			PackMixer.Entry sword = PackMixer.find("item/diamond_sword");
			StringBuilder ids = new StringBuilder();
			if (sword != null) for (PackMixer.Version v : sword.versions()) ids.append(v.packId()).append(", ");
			return ids.toString();
		});
		System.out.println("V1ZIR-PACKS diamond_sword versions: " + packs);
		if (!packs.contains("file/v1zir-test-modern") || !packs.contains("file/v1zir-test-legacy")) {
			throw new AssertionError("The Pack Mixer should offer the sword of both test packs (not enabled, one from 1.8), it has: " + packs);
		}
		context.runOnClient(client -> {
			PackMixer.choose(PackMixer.find("item/diamond_sword"), "file/v1zir-test-legacy");
			PackMixer.apply();
		});
		waitForReload(context);
		context.setScreen(() -> null);
		singleplayer.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
		look(singleplayer, 0, 0);
		context.waitTicks(30);
		context.takeScreenshot("pack-mixer-applied");
		context.runOnClient(client -> {
			PackMixer.resetAll();
			PackMixer.apply();
		});
		waitForReload(context);
		singleplayer.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:air");
	}

	private static void waitForReload(ClientGameTestContext context) {
		context.waitTicks(5);
		for (int i = 0; i < 1200 && context.computeOnClient(client -> PackMixer.reloading()); i++) context.waitTick();
		context.waitTicks(10);
	}

	/** A folder pack of that pack format with one 16x16 sword of that colour at textures/{path}.png. */
	private static void testPack(Path dir, int format, String path, Color color) {
		try {
			java.nio.file.Files.createDirectories(dir.resolve("assets/minecraft/textures").resolve(path).getParent());
			java.nio.file.Files.writeString(dir.resolve("pack.mcmeta"),
				"{\"pack\":{\"pack_format\":" + format + ",\"description\":\"V1zir test pack\"}}");
			BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
			int rgb = color.getRGB();
			int dark = color.darker().getRGB();
			for (int i = 3; i <= 14; i++) {
				// The blade along the diagonal, two pixels wide, the handle at the bottom left.
				image.setRGB(i, 15 - i, rgb);
				if (i < 14) image.setRGB(i + 1, 15 - i, dark);
			}
			for (int i = 0; i < 3; i++) image.setRGB(1 + i, 14 - i, 0xFF6B4A2B);
			image.setRGB(2, 11, rgb);
			image.setRGB(4, 13, rgb);
			ImageIO.write(image, "png", dir.resolve("assets/minecraft/textures").resolve(path + ".png").toFile());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Capes of your own for the test: a photo of another shape than a cape's and a GIF of three frames. */
	private static void writeTestCapes(Path dir) {
		try {
			Files.createDirectories(dir);
			BufferedImage photo = new BufferedImage(300, 420, BufferedImage.TYPE_INT_RGB);
			java.awt.Graphics2D g = photo.createGraphics();
			g.setPaint(new GradientPaint(0, 0, new Color(0x2B1055), 0, 420, new Color(0xFF7E5F)));
			g.fillRect(0, 0, 300, 420);
			g.setColor(new Color(0xFFD86B));
			g.fillOval(90, 150, 120, 120);
			g.setColor(new Color(0x1B0B3A));
			g.fillRect(0, 300, 300, 120);
			g.dispose();
			ImageIO.write(photo, "png", dir.resolve("Sunset Photo.png").toFile());
			javax.imageio.ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
			try (javax.imageio.stream.ImageOutputStream out = ImageIO.createImageOutputStream(dir.resolve("Pulse.gif").toFile())) {
				writer.setOutput(out);
				writer.prepareWriteSequence(null);
				int[] colours = {0x00C2FF, 0xFF3D9A, 0x7CFF6B};
				for (int colour : colours) {
					BufferedImage frame = new BufferedImage(64, 32, BufferedImage.TYPE_INT_RGB);
					java.awt.Graphics2D f = frame.createGraphics();
					f.setColor(new Color(0x101018));
					f.fillRect(0, 0, 64, 32);
					f.setColor(new Color(colour));
					f.fillRect(1, 1, 10, 16);
					f.setColor(new Color(0xFFFFFF));
					f.fillRect(4, 6, 4, 6);
					f.dispose();
					writer.writeToSequence(new javax.imageio.IIOImage(frame, null, null), null);
				}
				writer.endWriteSequence();
			} finally {
				writer.dispose();
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void cosmetics(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		look(singleplayer, 30f, 8f);
		boolean wasOn = context.computeOnClient(client -> {
			CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
			boolean on = cosmetics.isEnabled();
			cosmetics.hat.set("Top Hat");
			cosmetics.wings.set("Angel Wings");
			cosmetics.cape.set("Galaxy");
			cosmetics.setEnabled(true, false);
			client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
			return on;
		});
		context.waitTicks(20);
		context.takeScreenshot("cosmetics-third-person");
		context.runOnClient(client -> client.options.setPerspective(Perspective.THIRD_PERSON_BACK));
		context.waitTicks(15);
		context.takeScreenshot("cosmetics-back");
		context.runOnClient(client -> {
			CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
			cosmetics.hat.set("Halo");
			cosmetics.wings.set("Demon Wings");
			cosmetics.cape.set("Ice");
		});
		context.waitTicks(15);
		context.takeScreenshot("cosmetics-back-2");
		cosmeticsCloseUp(context, singleplayer);
		context.runOnClient(client -> client.options.setPerspective(Perspective.FIRST_PERSON));
		context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", Category.COSMETICS.ordinal()));
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(30);
		context.takeScreenshot("clickgui-tab-cosmetics");
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
			cosmetics.setEnabled(wasOn, false);
			cosmetics.hat.reset();
			cosmetics.wings.reset();
			cosmetics.cape.reset();
		});
	}

	/**
	 * bkclient's cosmetics on the player (the view narrowed, front and back): a chef's hat with white angel wings;
	 * cat ears, tail, paws and pink striped stockings; a fox head with phoenix wings and a Labubu on the back; an angel
	 * halo with blue dragon wings and a mage's staff; the AV cape and bkclient's Galaxy cape on the cloth. Then the
	 * Cosmetics tab's Wings, Capes, Ears and Heads shelves.
	 */
	private static void wearables(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("execute as @a at @s positioned over world_surface run tp @s ~ ~ ~");
		look(singleplayer, 30f, 8f);
		boolean wasOn = context.computeOnClient(client -> {
			CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
			boolean on = cosmetics.isEnabled();
			cosmetics.setEnabled(true, false);
			return on;
		});
		int fov = context.computeOnClient(client -> {
			int was = client.options.getFov().getValue();
			client.options.getFov().setValue(30);
			return was;
		});
		// hat, wings, back, ears, tail, paws, stockings, head
		String[][] sets = {
			{"Chef's hat", "Angel (White)", "None", "None", "None", "None", "None", "None"},
			{"None", "None", "None", "Cat ears", "Cat tail", "Cat paws", "Pink stripes", "None"},
			{"None", "Phoenix", "Labubu", "None", "None", "None", "None", "Fox head"},
			{"Angel Halo", "Dragon Wings (Blue)", "Mage Staff", "None", "None", "None", "None", "None"},
		};
		for (int i = 0; i < sets.length; i++) {
			String[] set = sets[i];
			context.runOnClient(client -> {
				CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
				cosmetics.settings().forEach(Setting::reset);
				cosmetics.hat.set(set[0]);
				cosmetics.wings.set(set[1]);
				cosmetics.back.set(set[2]);
				cosmetics.ears.set(set[3]);
				cosmetics.tail.set(set[4]);
				cosmetics.paws.set(set[5]);
				cosmetics.stockings.set(set[6]);
				cosmetics.head.set(set[7]);
				client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
			});
			context.waitTicks(15);
			context.takeScreenshot("wearables-" + (i + 1) + "-front");
			context.runOnClient(client -> client.options.setPerspective(Perspective.THIRD_PERSON_BACK));
			context.waitTicks(15);
			context.takeScreenshot("wearables-" + (i + 1) + "-back");
		}
		// The picture capes on the cloth: one of bkclient's, then two of your own from the capes folder, a photo (cut to
		// the cape's shape) and a GIF that plays (V1ZIR-CAPES, what was loaded), from behind.
		writeTestCapes(CustomCapes.folder());
		context.runOnClient(client -> CustomCapes.refresh());
		for (int i = 0; i < 100 && context.computeOnClient(client -> CustomCapes.loaded().size()) < 2; i++) context.waitTicks(2);
		System.out.println("V1ZIR-CAPES your own: " + context.computeOnClient(client -> CustomCapes.loaded().stream()
			.map(cape -> cape.title() + " (" + cape.texture() + ")").toList()));
		String[] capes = {"Galaxy", "Sunset Photo", "Pulse"};
		for (String cape : capes) {
			context.runOnClient(client -> {
				CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
				cosmetics.settings().forEach(Setting::reset);
				cosmetics.cape.set(cape);
				client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
			});
			context.waitTicks(20);
			context.takeScreenshot("capes-" + cape.toLowerCase(java.util.Locale.ROOT).replace(' ', '-') + "-back");
		}
		context.runOnClient(client -> {
			client.options.getFov().setValue(fov);
			client.options.setPerspective(Perspective.FIRST_PERSON);
			setStatic(ClickGuiScreen.class, "tab", Category.COSMETICS.ordinal());
		});
		int[] shelves = {1, 2, 4, 8};
		String[] names = {"wings", "capes", "ears", "heads"};
		for (int i = 0; i < shelves.length; i++) {
			int shelf = shelves[i];
			context.runOnClient(client -> setStatic(cosmeticsPage(), "shelf", shelf));
			context.setScreen(ClickGuiScreen::new);
			context.waitTicks(30);
			context.takeScreenshot("clickgui-cosmetics-" + names[i]);
			context.setScreen(() -> null);
		}
		context.runOnClient(client -> {
			setStatic(cosmeticsPage(), "shelf", 0);
			CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
			cosmetics.settings().forEach(Setting::reset);
			cosmetics.setEnabled(wasOn, false);
		});
	}

	/**
	 * Characters: your player turned into one (third person, from the front), standing and then walking, and another
	 * one; the click GUI's Characters tab with its cards is shot with the other tabs.
	 */
	private static void characters(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("execute as @a at @s positioned over world_surface run tp @s ~ ~ ~");
		look(singleplayer, 30f, 10f);
		context.runOnClient(client -> {
			CharactersModule characters = ModuleManager.get(CharactersModule.class);
			characters.character.set("Tralalero Tralala");
			characters.setEnabled(true, false);
			client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
		});
		context.waitTicks(20);
		context.takeScreenshot("character-tralalero");
		context.runOnClient(client -> ModuleManager.get(CharactersModule.class).character.set("Tung Tung Tung Sahur"));
		context.waitTicks(10);
		context.takeScreenshot("character-tung");
		context.getInput().holdKey(options -> options.forwardKey);
		context.waitTicks(12);
		context.takeScreenshot("character-walk");
		context.getInput().releaseKey(options -> options.forwardKey);
		context.waitTicks(4);
		System.out.println("V1ZIR-CHARACTERS models loaded: " + context.computeOnClient(client -> dev.v1zir.visuals.render.model.Characters.ALL.stream()
			.filter(entry -> entry.asset() != null).count()) + " of " + dev.v1zir.visuals.render.model.Characters.ALL.size());
		context.runOnClient(client -> {
			ModuleManager.get(CharactersModule.class).setEnabled(false, false);
			client.options.setPerspective(Perspective.FIRST_PERSON);
		});
	}

	/** The emote wheel, then every emote on the player seen from the front. */
	private static void emotes(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		look(singleplayer, 30f, 10f);
		boolean wasOn = context.computeOnClient(client -> {
			EmotesModule emotes = ModuleManager.get(EmotesModule.class);
			boolean on = emotes.isEnabled();
			emotes.setEnabled(true, false);
			emotes.cancelOnMove.set(false);
			client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
			return on;
		});
		context.setScreen(() -> new EmoteWheelScreen(0));
		context.waitTicks(15);
		context.takeScreenshot("emote-wheel");
		// Pointing at three o'clock: the tile lies there, and the player does its emote in the middle.
		context.getInput().setCursorPos(860, 360);
		context.waitTicks(12);
		context.takeScreenshot("emote-wheel-hover");
		// A click plays it, its number stops it again; the wheel closes each time.
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTick();
		playing(context, "cheer");
		context.setScreen(() -> new EmoteWheelScreen(0));
		context.waitTicks(2);
		context.getInput().pressKey(GLFW.GLFW_KEY_3);
		context.waitTick();
		playing(context, null);
		// Every emote, caught where its arms come closest to the body: the wave out at the side, the clap as the hands
		// meet, the cheer at the top, the bow halfway down, the salute held at the brow, the shrug held.
		String[][] moments = {{"wave", "12"}, {"clap", "15"}, {"cheer", "8"}, {"bow", "8"}, {"salute", "20"}, {"shrug", "14"},
			{"dance", "12"}, {"spin", "12"}};
		for (String[] moment : moments) {
			context.runOnClient(client -> EmotePlayer.play(Emote.byId(moment[0])));
			context.waitTicks(Integer.parseInt(moment[1]));
			context.takeScreenshot("emote-" + moment[0]);
		}
		context.runOnClient(client -> {
			EmotePlayer.reset();
			EmotesModule emotes = ModuleManager.get(EmotesModule.class);
			emotes.setEnabled(wasOn, false);
			emotes.settings().forEach(Setting::reset);
			client.options.setPerspective(Perspective.FIRST_PERSON);
		});
		context.waitTicks(5);
	}

	/** Checks that the wheel has closed and this emote plays (null: none). */
	private static void playing(ClientGameTestContext context, String id) {
		String is = context.computeOnClient(client -> {
			if (client.currentScreen != null) throw new AssertionError("The emote wheel is still open");
			return EmotePlayer.current() == null ? null : EmotePlayer.current().id;
		});
		if (!Objects.equals(is, id)) throw new AssertionError("The emote " + id + " should play, not " + is);
	}

	/** The in-game relay of the Shared Looks steps. */
	private static final LoopbackTransport.Bus LOOK_BUS = new LoopbackTransport.Bus();

	/**
	 * Shared looks over an in-game relay. Another player of the mod (one made in this game only) stands in front of you
	 * and their look comes from the relay: the mod's top hat, bkclient's blue dragon wings and Galaxy cape, the capybara
	 * at their shoulder, waving; seen from behind; then they turn into Tung Tung Tung Sahur. Then your own look as their
	 * game gets it (V1ZIR-LOOKS): a hat, cat ears, a cape and the emote you play; with Show my look off, cleared.
	 */
	private static void sharedLooks(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("execute as @a at @s positioned over world_surface run tp @s ~ ~ ~");
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-5 ~ ~-5 ~5 ~4 ~5 air");
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-5 ~-1 ~-5 ~5 ~-1 ~5 grass_block");
		look(singleplayer, 30f, 8f);
		context.waitTicks(5);
		context.runOnClient(client -> Looks.useTransport(() -> new LoopbackTransport(LOOK_BUS)));
		UUID friendId = UUID.nameUUIDFromBytes("v1zir-test:AestheticFriend".getBytes(StandardCharsets.UTF_8));
		String friendTopic = Looks.topic(friendId);
		// The friend's game: on the same relay, it gets your look once it looks you up.
		List<String> mine = new java.util.concurrent.CopyOnWriteArrayList<>();
		LoopbackTransport peer = new LoopbackTransport(LOOK_BUS);
		peer.start("v1zir-look-friend", friendTopic, new byte[0], new ChatTransport.Listener() {
			@Override
			public void connected() {
			}

			@Override
			public void disconnected(String reason) {
			}

			@Override
			public void message(String topic, byte[] payload) {
				mine.add(new String(payload, StandardCharsets.UTF_8));
			}
		});
		peer.publish(friendTopic, ("{\"v\":1,\"hat\":\"Top Hat\",\"wings\":\"Dragon Wings (Blue)\",\"cape\":\"Galaxy\","
			+ "\"pet\":\"Capybara\",\"emote\":\"wave\"}").getBytes(StandardCharsets.UTF_8), 1, true, null);
		int id = context.computeOnClient(client -> {
			OtherClientPlayerEntity friend = new OtherClientPlayerEntity(client.world, new GameProfile(friendId, "AestheticFriend"));
			float yaw = client.player.getYaw();
			double rad = Math.toRadians(yaw);
			friend.refreshPositionAndAngles(client.player.getX() - Math.sin(rad) * 3.6, client.player.getY(),
				client.player.getZ() + Math.cos(rad) * 3.6, yaw + 180f, 0f);
			client.world.addEntity(friend);
			return friend.getId();
		});
		context.runOnClient(client -> face(client, id, client.player.getYaw() + 180f));
		for (int i = 0; i < 40 && !context.computeOnClient(client -> Looks.look(id) != null); i++) context.waitTicks(2);
		String theirs = context.computeOnClient(client -> {
			Look look = Looks.look(id);
			return look == null ? "none" : look.signature();
		});
		System.out.println("V1ZIR-LOOKS friend: " + theirs);
		boolean whole = context.computeOnClient(client -> {
			Look look = Looks.look(id);
			return look != null && look.hat != null && look.wearable(dev.v1zir.visuals.render.model.Wearable.Slot.WINGS) != null
				&& look.cape != null && Looks.pet(id) != null && look.emote == Emote.byId("wave");
		});
		if (!whole) throw new AssertionError("The friend's look should have come whole from the relay, it is " + theirs);
		context.waitTicks(20);
		context.takeScreenshot("looks-friend");
		// From behind: the cape and the wings.
		context.runOnClient(client -> face(client, id, client.player.getYaw()));
		context.waitTicks(30);
		context.takeScreenshot("looks-friend-back");

		// They turn into a character.
		peer.publish(friendTopic, "{\"v\":1,\"character\":\"tungtungtungsahur\"}".getBytes(StandardCharsets.UTF_8), 1, true, null);
		context.runOnClient(client -> face(client, id, client.player.getYaw() + 180f));
		for (int i = 0; i < 40 && context.computeOnClient(client -> Looks.character(id) == null); i++) context.waitTicks(2);
		String character = context.computeOnClient(client -> String.valueOf(Looks.character(id)));
		System.out.println("V1ZIR-LOOKS friend's character: " + character);
		if (!character.contains("tungtungtungsahur")) throw new AssertionError("The friend should be Tung Tung Tung Sahur, is " + character);
		context.waitTicks(20);
		context.takeScreenshot("looks-friend-character");

		// Your own look, as the friend's game gets it.
		UUID myId = context.computeOnClient(client -> client.player.getUuid());
		boolean[] were = context.computeOnClient(client -> {
			CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
			EmotesModule emotes = ModuleManager.get(EmotesModule.class);
			boolean[] on = {cosmetics.isEnabled(), emotes.isEnabled()};
			cosmetics.settings().forEach(Setting::reset);
			cosmetics.hat.set("Top Hat");
			cosmetics.ears.set("Cat ears");
			cosmetics.cape.set("Azure");
			cosmetics.setEnabled(true, false);
			emotes.setEnabled(true, false);
			emotes.cancelOnMove.set(false);
			EmotePlayer.play(Emote.byId("clap"));
			return on;
		});
		peer.subscribe(Looks.topic(myId));
		for (int i = 0; i < 40 && mine.stream().noneMatch(sent -> sent.contains("\"clap\"")); i++) context.waitTicks(2);
		String sentLook = mine.isEmpty() ? "" : mine.get(mine.size() - 1);
		System.out.println("V1ZIR-LOOKS mine: " + sentLook);
		for (String part : new String[]{"\"hat\":\"Top Hat\"", "\"ears\":\"Cat ears\"", "\"cape\":\"Azure\"", "\"emote\":\"clap\""}) {
			if (!sentLook.contains(part)) throw new AssertionError("Your look on the relay should have " + part + ", it is " + sentLook);
		}
		// Show my look off: it is cleared from the relay.
		context.runOnClient(client -> ModuleManager.get(LooksModule.class).share.set(false));
		for (int i = 0; i < 40 && !mine.get(mine.size() - 1).isEmpty(); i++) context.waitTicks(2);
		if (!mine.get(mine.size() - 1).isEmpty()) throw new AssertionError("With Show my look off, your look should be cleared, it is " + mine.get(mine.size() - 1));

		context.runOnClient(client -> {
			EmotePlayer.reset();
			client.world.removeEntity(id, Entity.RemovalReason.DISCARDED);
			CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
			cosmetics.settings().forEach(Setting::reset);
			cosmetics.setEnabled(were[0], false);
			EmotesModule emotes = ModuleManager.get(EmotesModule.class);
			emotes.settings().forEach(Setting::reset);
			emotes.setEnabled(were[1], false);
			ModuleManager.get(LooksModule.class).settings().forEach(Setting::reset);
			Looks.useTransport(null);
			client.options.setPerspective(Perspective.FIRST_PERSON);
		});
		peer.stop(null, null);
		context.waitTicks(5);
	}

	/** Turns a player of this world (body and head) to the yaw. */
	private static void face(MinecraftClient client, int id, float yaw) {
		if (client.world.getEntityById(id) instanceof LivingEntity living) {
			living.setYaw(yaw);
			living.setHeadYaw(yaw);
			living.setBodyYaw(yaw);
		}
	}

	/** Pop Chams' Cubes on the player, as if they had popped a totem, seen from behind: just after and bursting. */
	private static void popChams(ClientGameTestContext context) {
		boolean wasOn = context.computeOnClient(client -> {
			PopChamsModule pop = ModuleManager.get(PopChamsModule.class);
			boolean on = pop.isEnabled();
			pop.style.set("Cubes");
			pop.self.set(true);
			pop.duration.set(2.5);
			pop.setEnabled(true, false);
			client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
			return on;
		});
		context.waitTicks(5);
		context.runOnClient(client -> ModuleManager.get(PopChamsModule.class).onPop(client.player));
		context.waitTicks(4);
		context.takeScreenshot("pop-chams-cubes");
		context.waitTicks(10);
		context.takeScreenshot("pop-chams-cubes-later");
		context.runOnClient(client -> {
			PopChamsModule pop = ModuleManager.get(PopChamsModule.class);
			pop.setEnabled(wasOn, false);
			pop.settings().forEach(Setting::reset);
			client.options.setPerspective(Perspective.FIRST_PERSON);
		});
		context.waitTicks(5);
	}

	/** Pets beside the player, seen from the front: a calico cat, a woods dog sitting, a blue parrot circling and a baby snow fox. */
	private static void pets(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("execute as @a at @s positioned over world_surface run tp @s ~ ~ ~");
		look(singleplayer, 30f, 10f);
		boolean wasOn = context.computeOnClient(client -> {
			PetsModule pets = ModuleManager.get(PetsModule.class);
			boolean on = pets.isEnabled();
			pets.animal.set("Cat");
			pets.cat.set("Calico");
			pets.setEnabled(true, false);
			client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
			return on;
		});
		context.waitTicks(30);
		context.takeScreenshot("pets-cat");
		context.runOnClient(client -> {
			PetsModule pets = ModuleManager.get(PetsModule.class);
			pets.animal.set("Dog");
			pets.dog.set("Woods");
			pets.sitting.set(true);
		});
		context.waitTicks(30);
		context.takeScreenshot("pets-dog-sitting");
		context.runOnClient(client -> {
			PetsModule pets = ModuleManager.get(PetsModule.class);
			pets.sitting.reset();
			pets.animal.set("Parrot");
			pets.parrot.set("Blue");
		});
		context.waitTicks(25);
		context.takeScreenshot("pets-parrot");
		context.runOnClient(client -> {
			PetsModule pets = ModuleManager.get(PetsModule.class);
			pets.animal.set("Fox");
			pets.fox.set("Snow");
			pets.baby.set(true);
		});
		context.waitTicks(30);
		context.takeScreenshot("pets-fox-baby");
		// A model pet: the capybara floating at your shoulder, playing its animation.
		context.runOnClient(client -> {
			PetsModule pets = ModuleManager.get(PetsModule.class);
			pets.baby.reset();
			pets.animal.set("Capybara");
		});
		context.waitTicks(20);
		context.takeScreenshot("pets-capybara");
		// The two that came with bkclient's cosmetics: a little dragon and an owl.
		context.runOnClient(client -> ModuleManager.get(PetsModule.class).animal.set("Dragon"));
		context.waitTicks(20);
		context.takeScreenshot("pets-dragon");
		context.runOnClient(client -> ModuleManager.get(PetsModule.class).animal.set("Owl"));
		context.waitTicks(20);
		context.takeScreenshot("pets-owl");
		context.runOnClient(client -> {
			PetsModule pets = ModuleManager.get(PetsModule.class);
			pets.setEnabled(wasOn, false);
			pets.settings().forEach(Setting::reset);
			client.options.setPerspective(Perspective.FIRST_PERSON);
		});
	}

	/**
	 * Close-ups of the cosmetics (the view narrowed): three sets of the new items from the front and from behind,
	 * then the cape's cloth while walking, strafing and sneaking, seen from behind. The window stays as the world's
	 * tests have it (later ones click at its pixels).
	 */
	private static void cosmeticsCloseUp(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		// Up out of any hole earlier tests left, so the legs show and walking moves the player.
		singleplayer.getServer().runCommand("execute as @a at @s positioned over world_surface run tp @s ~ ~ ~");
		context.waitTicks(5);
		int fov = context.computeOnClient(client -> {
			int was = client.options.getFov().getValue();
			client.options.getFov().setValue(30);
			return was;
		});
		String[][] sets = {
			{"Headphones", "Phoenix Wings", "Dark Gold"},
			{"Cowboy Hat", "Mecha Wings", "Blue Flame"},
			{"Antlers", "Crystal Wings", "Rose"},
		};
		for (int i = 0; i < sets.length; i++) {
			String[] set = sets[i];
			context.runOnClient(client -> {
				CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
				cosmetics.hat.set(set[0]);
				cosmetics.wings.set(set[1]);
				cosmetics.cape.set(set[2]);
				client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
			});
			context.waitTicks(15);
			context.takeScreenshot("cosmetics-set-" + (i + 1) + "-front");
			context.runOnClient(client -> client.options.setPerspective(Perspective.THIRD_PERSON_BACK));
			context.waitTicks(15);
			context.takeScreenshot("cosmetics-set-" + (i + 1) + "-back");
		}
		// The cloth on the move: a cape alone, then walking, strafing and sneaking.
		context.runOnClient(client -> {
			CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
			cosmetics.hat.set("Propeller Cap");
			cosmetics.wings.set("None");
			cosmetics.cape.set("Purple");
			client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
		});
		context.waitTicks(20);
		context.takeScreenshot("cosmetics-cape-still");
		context.getInput().holdKey(options -> options.forwardKey);
		context.waitTicks(14);
		context.takeScreenshot("cosmetics-cape-walk");
		context.getInput().holdKey(options -> options.sprintKey);
		context.waitTicks(14);
		context.takeScreenshot("cosmetics-cape-run");
		context.getInput().releaseKey(options -> options.sprintKey);
		context.getInput().releaseKey(options -> options.forwardKey);
		context.getInput().holdKey(options -> options.leftKey);
		context.waitTicks(14);
		context.takeScreenshot("cosmetics-cape-strafe");
		context.getInput().releaseKey(options -> options.leftKey);
		context.getInput().holdKey(options -> options.backKey);
		context.waitTicks(14);
		context.takeScreenshot("cosmetics-cape-backwards");
		context.getInput().releaseKey(options -> options.backKey);
		context.getInput().holdKey(options -> options.sneakKey);
		context.getInput().holdKey(options -> options.forwardKey);
		context.waitTicks(14);
		context.takeScreenshot("cosmetics-cape-sneak");
		context.getInput().releaseKey(options -> options.forwardKey);
		context.getInput().releaseKey(options -> options.sneakKey);
		context.waitTicks(4);
		context.runOnClient(client -> client.options.getFov().setValue(fov));
	}

	/**
	 * Winter: snow over open ground by day, the player from behind and in front in a Santa hat and the royal cape, at
	 * night, and under a roof (none falls there, it does beyond); then the click GUI with snow falling behind it and
	 * lying on its window. The frost, the cold cast and the lights are on screen throughout.
	 */
	private static void winter(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("execute as @a at @s positioned over world_surface run tp @s ~ ~ ~");
		singleplayer.getServer().runCommand("time set 3500");
		look(singleplayer, 30f, -4f);
		context.runOnClient(client -> client.options.setPerspective(Perspective.FIRST_PERSON));
		context.waitTicks(10);
		bench(context, "winter-off");
		context.runOnClient(client -> ModuleManager.get(WinterModule.class).setEnabled(true, false));
		// The chunks round the player are built again with the snow on them, some every tick. Measured with the sky cache, as in play.
		context.waitTicks(30);
		bench(context, "winter-on");
		// The festive sky drawn straight away for the pictures: the sky cache takes two refreshes to show a new preset,
		// long at CI's frame rate.
		context.runOnClient(client -> ModuleManager.get(ShaderSkyModule.class).cache.set(false));
		context.waitTicks(6);
		context.takeScreenshot("winter-day");
		// Up close: a wall of stone bricks (snow on top, a lip over its sides), leaves (frosted white, snow lying on them),
		// a pool (clear) and a row of grass and ferns, buried under the snow (not drawn).
		for (String command : List.of(
			"execute as @a at @s run fill ~1 ~ ~3 ~3 ~1 ~4 minecraft:stone_bricks",
			"execute as @a at @s run fill ~-3 ~ ~3 ~-2 ~ ~4 minecraft:oak_leaves[persistent=true]",
			"execute as @a at @s run fill ~-1 ~-1 ~6 ~1 ~-1 ~7 minecraft:water",
			"execute as @a at @s run fill ~-1 ~ ~2 ~0 ~ ~2 minecraft:short_grass",
			"execute as @a at @s run setblock ~1 ~ ~2 minecraft:fern")) {
			singleplayer.getServer().runCommand(command);
		}
		look(singleplayer, 0f, 38f);
		context.waitTicks(25);
		context.takeScreenshot("winter-ground");
		System.out.println("V1ZIR-WINTER leaves frosted: " + context.computeOnClient(client -> WinterModule.frostsLeaves())
			+ ", grass buried: " + context.computeOnClient(client -> WinterModule.buriesGrass()));
		// A canopy of leaves over the ground ahead: the snow falls through it and lies under it too.
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-3 ~3 ~3 ~3 ~3 ~8 minecraft:oak_leaves[persistent=true]");
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~0 ~ ~5 ~0 ~2 ~5 minecraft:oak_log");
		look(singleplayer, 0f, 20f);
		context.waitTicks(30);
		context.takeScreenshot("winter-under-tree");
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-3 ~ ~3 ~3 ~3 ~8 minecraft:air");
		for (String command : List.of(
			"execute as @a at @s run fill ~1 ~ ~3 ~3 ~1 ~4 minecraft:air",
			"execute as @a at @s run fill ~-3 ~ ~3 ~-2 ~ ~4 minecraft:air",
			"execute as @a at @s run fill ~-1 ~-1 ~6 ~1 ~-1 ~7 minecraft:grass_block",
			"execute as @a at @s run fill ~-1 ~ ~2 ~1 ~ ~2 minecraft:air")) {
			singleplayer.getServer().runCommand(command);
		}
		// Just after the blocks go (the wall, the leaves, the canopy): the snow lies on the ground where they stood at
		// once, none of it left hanging in the air where their tops were.
		look(singleplayer, 0f, 38f);
		context.waitTicks(3);
		context.takeScreenshot("winter-blocks-gone");
		look(singleplayer, 30f, -4f);
		// Steps out under the sky crunch in snow.
		context.getInput().holdKey(options -> options.forwardKey);
		context.waitTicks(16);
		context.getInput().releaseKey(options -> options.forwardKey);
		int steps = context.computeOnClient(client -> WinterModule.snowSteps);
		System.out.println("V1ZIR-WINTER snow steps while walking: " + steps);
		// By a campfire the frost on the screen thaws and a warm glow rises.
		singleplayer.getServer().runCommand("execute as @a at @s positioned over world_surface run tp @s ~ ~ ~ 0 20");
		singleplayer.getServer().runCommand("execute as @a at @s run setblock ~ ~ ~2 minecraft:campfire[lit=true]");
		context.waitTicks(80);
		float warmth = context.computeOnClient(client -> ModuleManager.get(WinterModule.class).warmth());
		System.out.println("V1ZIR-WINTER warmth by the campfire: " + warmth);
		context.takeScreenshot("winter-campfire");
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-4 ~-2 ~-4 ~4 ~2 ~4 minecraft:air replace minecraft:campfire");
		look(singleplayer, 30f, -4f);
		context.waitTicks(5);
		context.runOnClient(client -> {
			CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
			cosmetics.setEnabled(true, false);
			cosmetics.hat.set("Santa Hat");
			cosmetics.wings.set("None");
			cosmetics.cape.set("Winter");
			client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
		});
		context.waitTicks(20);
		context.takeScreenshot("winter-third-person");
		// Walking, running and sneaking on the snow: the cape swings back low over the ground and keeps its own colours
		// (the snow lies on the ground's top face only, not on what stands on it).
		context.getInput().holdKey(options -> options.forwardKey);
		context.waitTicks(12);
		context.takeScreenshot("winter-cape-walk");
		context.getInput().holdKey(options -> options.sprintKey);
		context.waitTicks(12);
		context.takeScreenshot("winter-cape-run");
		context.getInput().releaseKey(options -> options.sprintKey);
		context.getInput().holdKey(options -> options.sneakKey);
		context.waitTicks(12);
		context.takeScreenshot("winter-cape-sneak");
		context.getInput().releaseKey(options -> options.sneakKey);
		context.getInput().releaseKey(options -> options.forwardKey);
		context.waitTicks(10);
		context.runOnClient(client -> client.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
		context.waitTicks(15);
		context.takeScreenshot("winter-santa-hat");
		context.runOnClient(client -> client.options.setPerspective(Perspective.FIRST_PERSON));
		singleplayer.getServer().runCommand("time set 15000");
		context.waitTicks(20);
		context.takeScreenshot("winter-night");
		// The festive night sky: the Christmas star high in the south, the aurora over the north.
		singleplayer.getServer().runCommand("time set 18000");
		look(singleplayer, -22.6f, -38f);
		context.waitTicks(10);
		context.takeScreenshot("winter-sky-star");
		look(singleplayer, 180f, -22f);
		context.waitTicks(10);
		context.takeScreenshot("winter-sky-aurora");
		singleplayer.getServer().runCommand("time set 3500");
		// A roof over the player: no snow under it, snow beyond it.
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-4 ~3 ~-4 ~4 ~3 ~4 minecraft:spruce_planks");
		look(singleplayer, 30f, 12f);
		context.waitTicks(30);
		context.takeScreenshot("winter-under-roof");
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-4 ~3 ~-4 ~4 ~3 ~4 minecraft:air");
		context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", Category.SHADERS.ordinal()));
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(30);
		context.takeScreenshot("winter-clickgui");
		context.setScreen(() -> null);
		// Last, as the slush takes a while to firm up again: in the rain the snow turns to slush and falls wet.
		singleplayer.getServer().runCommand("time set 3500");
		singleplayer.getServer().runCommand("weather rain");
		look(singleplayer, 0f, 38f);
		context.waitTicks(160);
		System.out.println("V1ZIR-WINTER slush in the rain: " + context.computeOnClient(client -> WinterModule.slush()));
		context.takeScreenshot("winter-slush");
		singleplayer.getServer().runCommand("weather clear 1000000");
		context.runOnClient(client -> {
			ModuleManager.get(WinterModule.class).setEnabled(false, false);
			ModuleManager.get(ShaderSkyModule.class).cache.reset();
			CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
			cosmetics.setEnabled(false, false);
			cosmetics.hat.reset();
			cosmetics.wings.reset();
			cosmetics.cape.reset();
		});
		context.waitTicks(5);
	}

	/**
	 * Winter's lying snow is built into the chunks' own meshes: with Winter on, the ground ahead is white, with it off again
	 * none of it stays, and under a roof there never is any. Told by the share of white in the pictures, and run with the
	 * game's renderer and with Sodium.
	 */
	private static void lyingSnow(ClientGameTestContext context, TestSingleplayerContext singleplayer, String prefix) {
		singleplayer.getServer().runCommand("time set 3500");
		singleplayer.getServer().runCommand("execute as @a at @s positioned over world_surface run tp @s ~ ~ ~ 0 50");
		// Level grass, a mound with a step on it, and a roof beside it.
		for (String command : List.of(
			"execute as @a at @s run fill ~-6 ~ ~-2 ~6 ~5 ~12 minecraft:air",
			"execute as @a at @s run fill ~-6 ~-1 ~-2 ~6 ~-1 ~12 minecraft:grass_block",
			"execute as @a at @s run fill ~-3 ~ ~5 ~3 ~ ~9 minecraft:grass_block",
			"execute as @a at @s run fill ~-1 ~1 ~6 ~1 ~1 ~8 minecraft:grass_block")) {
			singleplayer.getServer().runCommand(command);
		}
		boolean hud = context.computeOnClient(client -> {
			boolean hidden = client.options.hudHidden;
			client.options.hudHidden = true;
			WinterModule winter = ModuleManager.get(WinterModule.class);
			winter.setEnabled(false, false);
			winter.snow.set(false);
			winter.lights.set(false);
			winter.frost.set(false);
			return hidden;
		});
		context.waitTicks(30);
		double before = whiteShare(context.takeScreenshot(prefix + "lying-snow-off"));
		context.runOnClient(client -> ModuleManager.get(WinterModule.class).setEnabled(true, false));
		context.waitTicks(30);
		double lying = whiteShare(context.takeScreenshot(prefix + "lying-snow"));
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-6 ~4 ~-2 ~6 ~4 ~12 minecraft:glass");
		context.waitTicks(30);
		double roofed = whiteShare(context.takeScreenshot(prefix + "lying-snow-roof"));
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-6 ~4 ~-2 ~6 ~4 ~12 minecraft:air");
		context.runOnClient(client -> ModuleManager.get(WinterModule.class).setEnabled(false, false));
		context.waitTicks(30);
		double after = whiteShare(context.takeScreenshot(prefix + "lying-snow-melted"));
		context.runOnClient(client -> {
			client.options.hudHidden = hud;
			WinterModule winter = ModuleManager.get(WinterModule.class);
			winter.snow.reset();
			winter.lights.reset();
			winter.frost.reset();
		});
		String shares = String.format(Locale.ROOT, "off %.2f, on %.2f, under a roof %.2f, off again %.2f", before, lying, roofed, after);
		System.out.println("V1ZIR-WINTER " + prefix + "white ground: " + shares);
		if (before > 0.05 || lying < 0.9 || roofed > 0.3 || after > 0.05) throw new AssertionError("Winter's lying snow: " + shares);
	}

	/** How much of a picture is about as light as snow. */
	private static double whiteShare(Path shot) {
		try {
			BufferedImage image = ImageIO.read(shot.toFile());
			int white = 0;
			for (int y = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					int rgb = image.getRGB(x, y);
					if (Math.min(rgb >> 16 & 0xFF, Math.min(rgb >> 8 & 0xFF, rgb & 0xFF)) > 150) white++;
				}
			}
			return white / (double) (image.getWidth() * image.getHeight());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * Cobwebs: three by two webs in front of a light blue wall, first as vanilla draws them, then see-through with the
	 * purple to black outline. The pictures are named with the prefix (the run with Sodium has its own).
	 */
	private static void cobwebs(ClientGameTestContext context, TestSingleplayerContext singleplayer, String prefix) {
		singleplayer.getServer().runCommand("time set 6000");
		for (String command : List.of(
			"execute as @a at @s run fill ~-3 ~ ~6 ~3 ~3 ~6 minecraft:light_blue_concrete",
			"execute as @a at @s run fill ~-1 ~ ~3 ~1 ~1 ~3 minecraft:cobweb")) {
			singleplayer.getServer().runCommand(command);
		}
		look(singleplayer, 0f, 12f);
		context.waitTicks(10);
		singleplayer.getClientWorld().waitForChunksRender();
		context.takeScreenshot(prefix + "cobwebs-vanilla");
		context.runOnClient(client -> ModuleManager.get(CobwebsModule.class).setEnabled(true, false));
		context.waitTicks(10);
		singleplayer.getClientWorld().waitForChunksRender();
		context.waitTicks(2);
		String found = context.computeOnClient(client -> "model " + client.getBlockRenderManager().getModel(Blocks.COBWEB.getDefaultState()).getClass().getSimpleName()
			+ ", outlined webs " + ModuleManager.get(CobwebsModule.class).outlines());
		System.out.println("V1ZIR-COBWEBS " + prefix + found);
		context.takeScreenshot(prefix + "cobwebs");
		context.runOnClient(client -> ModuleManager.get(CobwebsModule.class).setEnabled(false, false));
		for (String command : List.of(
			"execute as @a at @s run fill ~-3 ~ ~6 ~3 ~3 ~6 minecraft:air",
			"execute as @a at @s run fill ~-1 ~ ~3 ~1 ~1 ~3 minecraft:air")) {
			singleplayer.getServer().runCommand(command);
		}
	}

	/**
	 * Block Reflection in both modes over a pool with pillars of quartz, iron, gold, glass and a brick
	 * wall built in front of the player, then Rain Effects with soaked ground and splashes underfoot.
	 */
	private static void reflections(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("time set 3500");
		for (String command : List.of(
			"execute as @a at @s run fill ~-5 ~-1 ~4 ~5 ~-1 ~13 minecraft:water",
			"execute as @a at @s run fill ~-7 ~ ~15 ~-4 ~3 ~15 minecraft:quartz_block",
			"execute as @a at @s run fill ~4 ~ ~15 ~7 ~2 ~15 minecraft:iron_block",
			"execute as @a at @s run fill ~-1 ~ ~16 ~1 ~ ~16 minecraft:gold_block",
			"execute as @a at @s run fill ~-2 ~1 ~17 ~2 ~2 ~17 minecraft:glass",
			"execute as @a at @s run fill ~-12 ~ ~21 ~12 ~5 ~21 minecraft:bricks")) {
			singleplayer.getServer().runCommand(command);
		}
		look(singleplayer, 0, 22);
		context.waitTicks(20);
		bench(context, "reflection-off");
		// The block textures around the camera are complete after 16 ticks.
		context.runOnClient(client -> {
			BlockReflectionModule reflection = ModuleManager.get(BlockReflectionModule.class);
			reflection.mode.set(BlockReflectionModule.NORMAL);
			reflection.setEnabled(true, false);
		});
		context.waitTicks(30);
		context.takeScreenshot("reflection-normal");
		bench(context, "reflection-normal");
		context.runOnClient(client -> ModuleManager.get(BlockReflectionModule.class).mode.set(BlockReflectionModule.METAL));
		context.waitTicks(5);
		context.takeScreenshot("reflection-metal");
		bench(context, "reflection-metal");

		// Rain: the server ramps the rain up over 100 ticks, then the ground is soaked at once
		// instead of over the minute it takes in play.
		boolean rainWasOn = context.computeOnClient(client -> {
			ModuleManager.get(BlockReflectionModule.class).setEnabled(false, false);
			RainEffectsModule rain = ModuleManager.get(RainEffectsModule.class);
			boolean on = rain.isEnabled();
			rain.setEnabled(true, false);
			return on;
		});
		singleplayer.getServer().runCommand("weather rain");
		context.waitTicks(110);
		context.runOnClient(client -> {
			RainEffectsModule rain = ModuleManager.get(RainEffectsModule.class);
			for (String name : List.of("wet", "lastWet")) setFloat(rain, RainEffectsModule.class, name, 1f);
		});
		look(singleplayer, 0, 35);
		context.waitTicks(10);
		context.takeScreenshot("rain-wet");
		bench(context, "rain-wet");
		// Puddles over the open ground behind the player, far and near.
		look(singleplayer, 180, 18);
		context.waitTicks(5);
		context.takeScreenshot("rain-puddles");
		look(singleplayer, 180, 50);
		context.waitTicks(3);
		context.takeScreenshot("rain-puddles-near");
		// Splashes underfoot: looking down, one frame just after the jump and one just after the landing.
		look(singleplayer, 0, 65);
		context.waitTicks(5);
		context.getInput().holdKeyFor(options -> options.jumpKey, 2);
		context.takeScreenshot("rain-splash-jump");
		context.waitTicks(11);
		context.takeScreenshot("rain-splash-landing");
		context.runOnClient(client -> {
			BlockReflectionModule reflection = ModuleManager.get(BlockReflectionModule.class);
			reflection.mode.set(BlockReflectionModule.NORMAL);
			reflection.setEnabled(true, false);
		});
		look(singleplayer, 0, 22);
		context.waitTicks(10);
		context.takeScreenshot("rain-reflection-normal");
		bench(context, "rain-reflection-normal");

		// Dry again before the next steps: the module is off while the rain fades out.
		context.runOnClient(client -> {
			ModuleManager.get(BlockReflectionModule.class).setEnabled(false, false);
			ModuleManager.get(RainEffectsModule.class).setEnabled(false, false);
		});
		singleplayer.getServer().runCommand("weather clear 1000000");
		context.waitTicks(110);
		context.runOnClient(client -> ModuleManager.get(RainEffectsModule.class).setEnabled(rainWasOn, false));
		singleplayer.getServer().runCommand("time set 6000");
	}

	/**
	 * A lake reaching far out behind the player, seen from just above it: the water reflects out to its far shore
	 * (it used to stop sixty blocks out, the rest plain water with its tiled texture), and stays calm far away and
	 * through a 14x zoom instead of shimmering.
	 */
	private static void farWater(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		// Kept loaded while the fill runs (chunks load over the next ticks, not within the command).
		singleplayer.getServer().runCommand("execute as @a at @s run forceload add ~-48 ~-150 ~48 ~-16");
		context.waitTicks(20);
		singleplayer.getServer().runCommand("execute as @a at @s run fill ~-40 ~-1 ~-140 ~40 ~-1 ~-20 minecraft:water");
		singleplayer.getServer().runCommand("execute as @a at @s run forceload remove ~-48 ~-150 ~48 ~-16");
		look(singleplayer, 180, 4);
		boolean zoomWasOn = context.computeOnClient(client -> {
			BlockReflectionModule reflection = ModuleManager.get(BlockReflectionModule.class);
			reflection.mode.set(BlockReflectionModule.NORMAL);
			reflection.setEnabled(true, false);
			return ModuleManager.isEnabled(ZoomModule.class);
		});
		// The water's chunks rebuild, and the far block columns fill (in under a second).
		context.waitTicks(100);
		context.takeScreenshot("reflection-far-water");
		bench(context, "reflection-far-water");
		look(singleplayer, 180, 0.6f);
		context.runOnClient(client -> {
			ZoomModule zoom = ModuleManager.get(ZoomModule.class);
			zoom.setEnabled(true, false);
			zoom.factor.set(14.0);
		});
		context.getInput().holdKey(GLFW.GLFW_KEY_C);
		context.waitTicks(30);
		context.takeScreenshot("reflection-far-water-zoom");
		context.getInput().releaseKey(GLFW.GLFW_KEY_C);
		context.waitTicks(20);
		context.runOnClient(client -> {
			ModuleManager.get(ZoomModule.class).setEnabled(zoomWasOn, false);
			ModuleManager.get(BlockReflectionModule.class).setEnabled(false, false);
		});
	}

	/**
	 * With Sodium (CI's second client run): Sodium's Video Settings, which take the place of the game's, have V1zir
	 * Visuals' GPU page (SodiumGpuOption), registered without a fault; it is opened on that page (V1ZIR-SODIUM,
	 * sodium-video-settings-gpu). Sodium's own classes are reached by reflection: the test is built without them.
	 */
	private static void sodium(ClientGameTestContext context) {
		context.waitTicks(20);
		// In a world first: the see-through cobwebs, which Sodium must keep translucent.
		resize(context, 854, 480);
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getClientWorld().waitForChunksRender();
			resize(context, 1280, 720);
			singleplayer.getServer().runCommand("weather clear 1000000");
			singleplayer.getServer().runCommand("effect give @a minecraft:night_vision 9999 0 true");
			cobwebs(context, singleplayer, "sodium-");
			lyingSnow(context, singleplayer, "sodium-");
			chunkAnimator(context, singleplayer, "sodium-");
			context.runOnClient(client -> MainMenuModule.suspended = true);
		}
		context.runOnClient(client -> MainMenuModule.suspended = false);
		String found = context.computeOnClient(client -> {
			try {
				Object config = Class.forName("net.caffeinemc.mods.sodium.client.config.ConfigManager").getField("CONFIG").get(null);
				Object option = config.getClass().getMethod("getOption", Identifier.class).invoke(config, Identifier.of("v1zir", "gpu"));
				Object value = config.getClass().getMethod("readEnumOption", Identifier.class, Class.class)
					.invoke(config, Identifier.of("v1zir", "gpu"), GpuOption.Gpu.class);
				return "GPU option registered: " + (option != null) + ", value " + value;
			} catch (ReflectiveOperationException | RuntimeException e) {
				return "GPU option not found: " + e;
			}
		});
		System.out.println("V1ZIR-SODIUM " + found);
		context.setScreen(() -> {
			MinecraftClient client = MinecraftClient.getInstance();
			try {
				Object config = Class.forName("net.caffeinemc.mods.sodium.client.config.ConfigManager").getField("CONFIG").get(null);
				Object page = null;
				for (Object mod : (List<?>) config.getClass().getMethod("getModOptions").invoke(config)) {
					if ("v1zir".equals(mod.getClass().getMethod("configId").invoke(mod))) page = ((List<?>) mod.getClass().getMethod("pages").invoke(mod)).get(0);
				}
				Class<?> screen = Class.forName("net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen");
				Class<?> pageType = Class.forName("net.caffeinemc.mods.sodium.client.config.structure.OptionPage");
				return (Screen) screen.getMethod("createScreen", Screen.class, pageType).invoke(null, client.currentScreen, page);
			} catch (ReflectiveOperationException | RuntimeException e) {
				System.out.println("V1ZIR-SODIUM could not open its Video Settings: " + e);
				return client.currentScreen;
			}
		});
		context.waitTicks(20);
		System.out.println("V1ZIR-SODIUM screen: " + context.computeOnClient(client -> String.valueOf(client.currentScreen)));
		context.takeScreenshot("sodium-video-settings-gpu");
		context.runOnClient(client -> {
			MainMenuModule.suspended = true;
			client.setScreen(new TitleScreen());
		});
		context.waitForScreen(TitleScreen.class);
	}

	/**
	 * The PS5 style menu's top bar from the keys (a controller's D-pad): up from the buttons to the row, up again to the
	 * tab shown, right along the bar to the settings icon (V1ZIR-PS5-TOP), whose Enter opens the game's options.
	 */
	private static void ps5TopBar(ClientGameTestContext context) {
		context.getInput().pressKey(GLFW.GLFW_KEY_UP);
		context.getInput().pressKey(GLFW.GLFW_KEY_UP);
		context.waitTicks(3);
		int top = context.computeOnClient(client -> client.currentScreen instanceof ConsoleMenu menu
			&& (int) field(menu, ConsoleMenu.class, "focus") == -1 ? (int) field(menu, ConsoleMenu.class, "top") : -100);
		// Left to right: the two tabs, then the power, settings and Messages icons (no Mod Menu here), then the account.
		for (int i = top; i >= 0 && i < 3; i++) context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		context.waitTicks(8);
		int at = context.computeOnClient(client -> client.currentScreen instanceof ConsoleMenu menu ? (int) field(menu, ConsoleMenu.class, "top") : -100);
		context.takeScreenshot("main-menu-ps5-top-bar");
		boolean options = false;
		if (top >= 0 && at == 3) {
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitTicks(10);
			options = context.computeOnClient(client -> client.currentScreen instanceof OptionsScreen);
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(10);
		}
		System.out.println("V1ZIR-PS5-TOP up to the bar on " + top + ", along to " + at + ", settings opened: " + options);
	}

	/**
	 * A controller's D-pad on the game's screens: on the inventory it goes from slot to slot, on the creative inventory
	 * up to the tabs, on the click GUI from button to button; Video Settings has GPU as its first row. Each says where
	 * it went (V1ZIR-DPAD, V1ZIR-GPU-OPTION); the inventory's steps, the plainest case, must land on the next slot.
	 */
	private static void controllerGui(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
		singleplayer.getServer().runCommand("gamemode survival @a");
		context.waitTicks(10);
		context.setScreen(() -> new InventoryScreen(MinecraftClient.getInstance().player));
		context.waitTicks(10);
		String inventory = context.computeOnClient(client -> {
			if (!(client.currentScreen instanceof InventoryScreen screen)) return "no inventory: " + client.currentScreen;
			HandledScreenAccessor panel = (HandledScreenAccessor) screen;
			List<Slot> slots = screen.getScreenHandler().slots;
			// The hotbar's first slot; right is its second, up the first of the inventory's row above.
			Slot from = slots.get(36), right = slots.get(37), up = slots.get(27);
			double x = panel.v1zir$x() + from.x + 8, y = panel.v1zir$y() + from.y + 8;
			float[] r = Controller.dpad(client, screen, x, y, GLFW.GLFW_KEY_RIGHT);
			float[] u = Controller.dpad(client, screen, x, y, GLFW.GLFW_KEY_UP);
			boolean ok = r != null && r[0] == panel.v1zir$x() + right.x + 8 && r[1] == panel.v1zir$y() + right.y + 8
				&& u != null && u[0] == panel.v1zir$x() + up.x + 8 && u[1] == panel.v1zir$y() + up.y + 8;
			return (ok ? "ok" : "WRONG") + " right " + Arrays.toString(r) + " up " + Arrays.toString(u) + " from " + x + ", " + y;
		});
		System.out.println("V1ZIR-DPAD inventory " + inventory);
		if (!inventory.startsWith("ok")) throw new AssertionError("The D-pad did not go from slot to slot: " + inventory);

		singleplayer.getServer().runCommand("gamemode creative @a");
		context.setScreen(() -> null);
		context.waitTicks(10);
		context.getInput().pressKey(GLFW.GLFW_KEY_E);
		context.waitTicks(10);
		String creative = context.computeOnClient(client -> {
			if (!(client.currentScreen instanceof CreativeInventoryScreen)) return "no creative inventory: " + client.currentScreen;
			HandledScreen<?> screen = (HandledScreen<?>) client.currentScreen;
			HandledScreenAccessor panel = (HandledScreenAccessor) screen;
			// From the top left slot up: one of the tabs over the panel.
			Slot top = null;
			for (Slot slot : screen.getScreenHandler().slots) {
				if (slot.isEnabled() && (top == null || slot.y < top.y || slot.y == top.y && slot.x < top.x)) top = slot;
			}
			if (top == null) return "no slots";
			double x = panel.v1zir$x() + top.x + 8, y = panel.v1zir$y() + top.y + 8;
			float[] u = Controller.dpad(client, screen, x, y, GLFW.GLFW_KEY_UP);
			return (u != null && u[1] < panel.v1zir$y() ? "ok" : "WRONG") + " up " + Arrays.toString(u) + " from " + x + ", " + y
				+ " (panel top " + panel.v1zir$y() + ")";
		});
		System.out.println("V1ZIR-DPAD creative " + creative);
		singleplayer.getServer().runCommand("gamemode survival @a");

		// The pause menu: from the wide tile at the top down to the places under it, along them and on to Messages.
		context.setScreen(() -> null);
		context.waitTicks(3);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(10);
		context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
		float[] back = focused(context);
		context.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		float[] below = focused(context);
		context.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		float[] beside = focused(context);
		boolean messages = false;
		for (int i = 0; i < 12 && !messages; i++) {
			messages = context.computeOnClient(client -> client.currentScreen != null && MessagesUi.isPauseKey(client.currentScreen.getFocused()));
			if (!messages) context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
		}
		context.waitTicks(5);
		System.out.println("V1ZIR-DPAD pause " + Arrays.toString(back) + " down " + Arrays.toString(below) + " beside " + Arrays.toString(beside)
			+ ", Messages reached: " + messages);
		context.takeScreenshot("pause-messages-focus");
		if (below[1] <= back[1]) {
			throw new AssertionError("Down from the pause menu's wide tile should go to a tile under it: " + Arrays.toString(back) + " to " + Arrays.toString(below));
		}

		context.setScreen(() -> null);
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(30);
		String gui = context.computeOnClient(client -> {
			Screen screen = client.currentScreen;
			if (screen == null) return "no screen";
			StringBuilder out = new StringBuilder();
			double x = screen.width / 2.0, y = screen.height / 2.0;
			int reached = 0;
			for (int arrow : new int[]{GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_UP}) {
				float[] to = Controller.dpad(client, screen, x, y, arrow);
				out.append(' ').append(Arrays.toString(to));
				if (to != null) {
					x = to[0];
					y = to[1];
					reached++;
				}
			}
			return reached + " of 5 steps:" + out;
		});
		System.out.println("V1ZIR-DPAD clickgui " + gui);

		context.setScreen(() -> null);
		context.setScreen(() -> new VideoOptionsScreen(null, MinecraftClient.getInstance(), MinecraftClient.getInstance().options));
		context.waitTicks(10);
		boolean listed = context.computeOnClient(client -> client.currentScreen != null && GpuOption.listedOn(client.currentScreen));
		System.out.println("V1ZIR-GPU-OPTION first row of Video Settings: " + listed);
		context.takeScreenshot("video-settings-gpu");
		context.setScreen(() -> null);
	}

	private static void clickGui(ClientGameTestContext context) {
		worldGui(context);
		keyOpensScreen(context);
		context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", Category.VISUALS.ordinal()));
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(30);
		windowCrops(context, context.takeScreenshot("clickgui-modules"));
		bench(context, "clickgui");

		context.getInput().typeChars("sky");
		context.waitTicks(10);
		context.takeScreenshot("clickgui-search");
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);

		// Every panel style of the Theme module, ending on Glass (the default) for the screenshots after.
		for (Theme.Style style : new Theme.Style[]{Theme.Style.NORMAL, Theme.Style.GLASS}) {
			context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(style.title()));
			context.waitTicks(8);
			windowCrops(context, context.takeScreenshot("clickgui-style-" + style.name().toLowerCase()));
		}

		// One screenshot per tab; Settings holds the theme editor.
		for (Category category : new Category[]{Category.COMBAT, Category.SHADERS, Category.HUD, Category.CHARACTERS, Category.PETS, Category.EMOTES,
			Category.SETTINGS}) {
			context.setScreen(() -> null);
			context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", category.ordinal()));
			context.setScreen(ClickGuiScreen::new);
			context.waitTicks(30);
			context.takeScreenshot(category == Category.SETTINGS ? "clickgui-themes" : "clickgui-tab-" + category.name().toLowerCase(Locale.ROOT));
		}

		// A module's settings column, on the Shaders tab.
		context.setScreen(() -> null);
		context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", Category.SHADERS.ordinal()));
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(10);
		context.runOnClient(client -> {
			if (client.currentScreen instanceof ClickGuiScreen screen) screen.openSettings(ModuleManager.get(ShaderSkyModule.class));
		});
		context.waitTicks(20);
		windowCrops(context, context.takeScreenshot("clickgui-module-settings"));

		context.setScreen(() -> null);
		context.setScreen(ClickGuiScreen::hudEditor);
		context.waitTicks(30);
		context.takeScreenshot("clickgui-hud-editor");

		context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", Category.VISUALS.ordinal()));
		context.setScreen(() -> null);
		closesWhileSearching(context);
		rowClicks(context);
		bindingTypesNothing(context);
		animations(context);
		guiCost(context);
		guiOpen(context);
	}

	/**
	 * What the click GUI costs a frame, per tab and panel style: the frame time, the processor time of the screen building
	 * its elements and of the game drawing the GUI, and how many elements a frame has; first the game with no screen. The
	 * Visuals tab in the Glass style runs under Java Flight Recorder (CI prints its hottest methods).
	 */
	private static void guiCost(ClientGameTestContext context) {
		context.setScreen(() -> null);
		context.waitTicks(10);
		guiCostLine(context, "no-screen", STILL);
		for (Theme.Style style : new Theme.Style[]{Theme.Style.GLASS, Theme.Style.NORMAL}) {
			context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(style.title()));
			Category[] tabs = style == Theme.Style.GLASS
				? new Category[]{Category.VISUALS, Category.COMBAT, Category.HUD, Category.KNIVES, Category.COSMETICS, Category.CHARACTERS,
				Category.PETS, Category.EMOTES, Category.PACKS, Category.SETTINGS}
				: new Category[]{Category.VISUALS, Category.COSMETICS, Category.PETS, Category.SETTINGS};
			for (Category category : tabs) {
				context.setScreen(() -> null);
				context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", category.ordinal()));
				context.setScreen(ClickGuiScreen::new);
				context.waitTicks(30);
				String scene = style.name().toLowerCase(Locale.ROOT) + "-" + category.name().toLowerCase(Locale.ROOT);
				if (style == Theme.Style.GLASS && category == Category.VISUALS) profiled("clickgui", () -> guiCostLine(context, scene, STILL));
				else if (style == Theme.Style.GLASS && category == Category.PETS) profiled("clickgui-pets", () -> guiCostLine(context, scene, STILL));
				else guiCostLine(context, scene, STILL);
				// As it is used: the pointer going over the cards (hover, tooltips, pictures turning).
				if (style == Theme.Style.GLASS && (category == Category.VISUALS || category == Category.PETS || category == Category.COSMETICS
					|| category == Category.CHARACTERS || category == Category.EMOTES)) {
					if (category == Category.VISUALS) profiled("clickgui-mouse", () -> guiCostLine(context, scene + "-mouse", POINTER));
					else guiCostLine(context, scene + "-mouse", POINTER);
				}
			}
		}
		previewTextures(context);
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			ModuleManager.get(ThemeModule.class).style.set(Theme.Style.GLASS.title());
			setStatic(ClickGuiScreen.class, "tab", Category.VISUALS.ordinal());
			// The game's GUI render state as named here, for the click GUI's cost.
			for (Class<?> type : List.of(GuiRenderState.class, GuiRenderState.class.getDeclaredClasses().length > 0
				? GuiRenderState.class.getDeclaredClasses()[0] : GuiRenderState.class)) {
				for (Field field : type.getDeclaredFields()) System.out.println("V1ZIR-GUISTATE " + type.getName() + " field " + field);
				for (Method method : type.getDeclaredMethods()) System.out.println("V1ZIR-GUISTATE " + type.getName() + " method " + method);
			}
			for (Class<?> inner : GuiRenderState.class.getDeclaredClasses()) System.out.println("V1ZIR-GUISTATE inner " + inner.getName());
		});
		// How the game keeps the renderers of the GUI's 3D pictures (one per kind, or more), with the Pets tab open.
		context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", Category.PETS.ordinal()));
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(20);
		context.runOnClient(client -> {
			try {
				Object renderer = null;
				for (Field field : client.gameRenderer.getClass().getDeclaredFields()) {
					if (field.getType() != GuiRenderer.class) continue;
					field.setAccessible(true);
					renderer = field.get(client.gameRenderer);
				}
				if (renderer == null) {
					System.out.println("V1ZIR-GUIRENDERER none found");
					return;
				}
				for (Field field : GuiRenderer.class.getDeclaredFields()) {
					if (Modifier.isStatic(field.getModifiers())) continue;
					field.setAccessible(true);
					Object v = field.get(renderer);
					String value = v instanceof Map<?, ?> map ? "map of " + map.size() + " " + map : v instanceof Collection<?> list ? "collection of " + list.size()
						: String.valueOf(v);
					System.out.println("V1ZIR-GUIRENDERER " + field.getType().getSimpleName() + " " + field.getName() + " = "
						+ (value.length() > 400 ? value.substring(0, 400) : value));
				}
			} catch (ReflectiveOperationException | RuntimeException e) {
				System.out.println("V1ZIR-GUIRENDERER failed: " + e);
			}
		});
		context.setScreen(() -> null);
		context.waitTicks(5);
	}

	/**
	 * What opening the click GUI costs, the hitch felt each time it opens: making the screen, showing it (init) and the
	 * first frames after, once after a short break and once after a long one (what it keeps for its
	 * animations is freed after a few idle seconds). Then several openings and closings under Java Flight Recorder (CI
	 * prints its hottest methods).
	 */
	private static void guiOpen(ClientGameTestContext context) {
		context.setScreen(() -> null);
		context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", Category.VISUALS.ordinal()));
		for (int ticks : new int[]{20, 140, 20, 140}) {
			context.waitTicks(ticks);
			guiOpenLine(context, "after " + ticks / 20 + " s");
			context.setScreen(() -> null);
		}
		profiled("clickgui-open", () -> {
			for (int i = 0; i < 8; i++) {
				context.setScreen(ClickGuiScreen::new);
				context.waitTicks(6);
				context.setScreen(() -> null);
				context.waitTicks(6);
			}
		});
	}

	/** One opening of guiOpen: the times of making and showing the screen, and the frames right after (ms). */
	private static void guiOpenLine(ClientGameTestContext context, String label) {
		double[] made = context.computeOnClient(client -> {
			frameLog(client).clear();
			long begun = System.nanoTime();
			ClickGuiScreen screen = new ClickGuiScreen();
			long built = System.nanoTime();
			client.setScreen(screen);
			long shown = System.nanoTime();
			return new double[]{(built - begun) / 1.0e6, (shown - built) / 1.0e6};
		});
		context.waitTicks(10);
		String frames = context.computeOnClient(client -> {
			MultiValueDebugSampleLog log = frameLog(client);
			StringBuilder out = new StringBuilder();
			for (int f = 0; f < Math.min(10, log.getLength()); f++) out.append(String.format(Locale.ROOT, " %.0f", log.get(f) / 1.0e6));
			return out.toString();
		});
		System.out.printf(Locale.ROOT, "V1ZIR-GUIOPEN %-10s made %6.1f ms  shown %6.1f ms  frames after:%s%n", label, made[0], made[1], frames);
	}

	/** guiCostLine's scenes: the GUI left alone, the pointer sweeping over it, the wheel scrolling the cards up and down. */
	private static final int STILL = 0;
	private static final int POINTER = 1;
	private static final int WHEEL = 2;

	/**
	 * The textures the GUI's 3D pictures make (the game makes one again whenever a picture's size changes): while a
	 * tab opens and its cards grow in, while its cards scroll and while the pointer goes over them, with the pictures'
	 * canvases of a steady size and, to compare, with their rectangles taken as they were.
	 */
	private static void previewTextures(ClientGameTestContext context) {
		context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(Theme.Style.GLASS.title()));
		for (boolean steady : new boolean[]{false, true}) {
			for (Category category : new Category[]{Category.PETS, Category.COSMETICS}) {
				String scene = (steady ? "steady-" : "exact-") + category.name().toLowerCase(Locale.ROOT);
				context.setScreen(() -> null);
				context.runOnClient(client -> {
					EntityPicture.steady = steady;
					setStatic(ClickGuiScreen.class, "tab", category.ordinal());
				});
				context.waitTicks(2);
				context.runOnClient(client -> {
					HitchMonitor.resetTotals();
					HitchMonitor.traceTextures(true);
				});
				context.setScreen(ClickGuiScreen::new);
				context.waitTicks(30);
				context.runOnClient(client -> {
					long made = Math.round(HitchMonitor.texturesPerFrame() * HitchMonitor.totalFrames());
					List<String> makers = HitchMonitor.textureMakers();
					System.out.printf(Locale.ROOT, "V1ZIR-GUIOPENTEX %-18s %4d textures made in %d frames as the tab opened%s%n", scene, made,
						HitchMonitor.totalFrames(), makers.isEmpty() ? "" : ": " + String.join(" | ", makers.subList(0, Math.min(3, makers.size()))));
					HitchMonitor.traceTextures(false);
				});
				guiCostLine(context, scene + "-scroll", WHEEL);
				guiCostLine(context, scene + "-mouse", POINTER);
			}
		}
		context.runOnClient(client -> EntityPicture.steady = true);
		context.setScreen(() -> null);
	}

	/**
	 * One line of guiCost: frames, the processor's parts of a frame, the elements, the memory the render thread made a
	 * frame and the collector's pauses, over BENCH_TICKS ticks; with POINTER, the pointer sweeps over the window
	 * meanwhile, with WHEEL it rests over the cards and scrolls them down and up. Where textures were made, another
	 * line says from where.
	 */
	private static void guiCostLine(ClientGameTestContext context, String scene, int motion) {
		int[] window = context.computeOnClient(client -> new int[]{client.getWindow().getWidth(), client.getWindow().getHeight()});
		long[] start = context.computeOnClient(client -> {
			frameLog(client).clear();
			HitchMonitor.resetTotals();
			HitchMonitor.traceTextures(true);
			long[] gc = collections();
			return new long[]{Render2D.submitted(), threadAllocated(), gc[0], gc[1]};
		});
		List<Long> frames = new ArrayList<>();
		if (motion == WHEEL) context.getInput().setCursorPos(window[0] * 0.72, window[1] * 0.55);
		for (int i = 0; i < BENCH_TICKS; i++) {
			if (motion == POINTER) {
				context.getInput().setCursorPos(window[0] * (0.5 + 0.32 * Math.sin(i * 0.37)), window[1] * (0.5 + 0.28 * Math.sin(i * 0.23 + 1.0)));
			} else if (motion == WHEEL && i % 2 == 0) {
				context.getInput().scroll((i / 10) % 2 == 0 ? -1.0 : 1.0);
			}
			context.waitTick();
			context.runOnClient(client -> {
				MultiValueDebugSampleLog log = frameLog(client);
				for (int f = 0; f < log.getLength(); f++) frames.add(log.get(f));
				log.clear();
			});
		}
		String parts = context.computeOnClient(client -> {
			long counted = Math.max(1L, HitchMonitor.totalFrames());
			long[] gc = collections();
			return String.format(Locale.ROOT, "menu %6.2f ms  other screens %6.2f ms  drawing %6.2f ms  HUD %5.2f ms  showing %6.2f ms  cap %5.2f ms  %6d elements  %5.2f textures made  %7.0f kB made  GC %d (%d ms)  card: GUI %6.1f ms  blur %5.1f ms",
				HitchMonitor.averageMs(HitchMonitor.MENU), HitchMonitor.averageMs(HitchMonitor.SCREEN), HitchMonitor.averageMs(HitchMonitor.DRAW),
				HitchMonitor.averageMs(HitchMonitor.HUD), HitchMonitor.averageMs(HitchMonitor.SHOW), HitchMonitor.averageMs(HitchMonitor.CAP),
				(Render2D.submitted() - start[0]) / counted, HitchMonitor.texturesPerFrame(),
				(threadAllocated() - start[1]) / 1024.0 / counted, gc[0] - start[2], gc[1] - start[3], GpuTimer.ms(GpuTimer.GUI), GpuTimer.ms(GpuTimer.BLUR));
		});
		List<String> makers = context.computeOnClient(client -> {
			List<String> list = HitchMonitor.textureMakers();
			HitchMonitor.traceTextures(false);
			return list;
		});
		// The pointer back off the window, so the scenes after this one are not hovered.
		if (motion != STILL) context.getInput().setCursorPos(1, 1);
		frames.sort(null);
		long total = 0L;
		for (long nanos : frames) total += nanos;
		double ms = frames.isEmpty() ? 0.0 : total / 1.0e6 / frames.size();
		double p99 = frames.isEmpty() ? 0.0 : frames.get(Math.min(frames.size() - 1, (int) (frames.size() * 0.99))) / 1.0e6;
		System.out.printf(Locale.ROOT, "V1ZIR-GUICOST %-18s %8.2f ms/frame %8.2f ms p99  %s%n", scene, ms, p99, parts);
		if (!makers.isEmpty()) System.out.printf(Locale.ROOT, "V1ZIR-GUITEX %-18s %s%n", scene, String.join(" | ", makers.subList(0, Math.min(4, makers.size()))));
	}

	/**
	 * The GUI's key hangs it up in the world, without a screen, with the crosshair as its pointer: a left click turns a
	 * module on or off, the wheel leaves the hotbar alone, W is typed into the search once that is clicked; turned away
	 * from it the mouse is the game's and the key brings it back, then folds it away.
	 */
	private static void worldGui(ClientGameTestContext context) {
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			setStatic(ClickGuiScreen.class, "tab", Category.VISUALS.ordinal());
			ModuleManager.get(ClickGuiModule.class).window.set(ClickGuiModule.IN_WORLD);
			client.player.setPitch(0f);
			client.player.getInventory().setSelectedSlot(4);
		});
		context.waitTicks(3);
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
		hungUp(context);
		String screen = context.computeOnClient(client -> client.currentScreen == null ? null : client.currentScreen.getClass().getSimpleName());
		if (screen != null) throw new AssertionError("Right Shift should open the Click GUI in the world, not " + screen);
		if (!context.computeOnClient(client -> WorldGui.aimed())) throw new AssertionError("The Click GUI in the world should hang where the player looks");
		for (Theme.Style style : new Theme.Style[]{Theme.Style.NORMAL, Theme.Style.GLASS}) {
			context.runOnClient(client -> ModuleManager.get(ThemeModule.class).style.set(style.title()));
			context.waitTicks(8);
			context.takeScreenshot("clickgui-world-" + style.name().toLowerCase());
		}

		float[] at = context.computeOnClient(client -> {
			Object row = row(worldGuiScreen(), FreeLookModule.class);
			return new float[]{(float) field(row, row.getClass(), "x") + 30f, (float) field(row, row.getClass(), "y") + 10f};
		});
		aim(context, at[0], at[1]);
		boolean before = context.computeOnClient(client -> ModuleManager.get(FreeLookModule.class).isEnabled());
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		boolean once = context.computeOnClient(client -> ModuleManager.get(FreeLookModule.class).isEnabled());
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		boolean twice = context.computeOnClient(client -> ModuleManager.get(FreeLookModule.class).isEnabled());
		if (once == before || twice != before) throw new AssertionError("A click on a module of the GUI in the world should turn it on or off: " + before + ", " + once + ", " + twice);
		context.getInput().scroll(-1.0);
		context.waitTicks(2);
		int slot = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		if (slot != 4) throw new AssertionError("The wheel on the GUI in the world turned the hotbar to slot " + slot);

		at = context.computeOnClient(client -> {
			Object search = field(worldGuiScreen(), ClickGuiScreen.class, "searchField");
			return new float[]{(float) field(search, search.getClass(), "x") + 30f, (float) field(search, search.getClass(), "y") + 9f};
		});
		aim(context, at[0], at[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		double[] from = context.computeOnClient(client -> new double[]{client.player.getX(), client.player.getZ()});
		context.getInput().holdKey(GLFW.GLFW_KEY_W);
		context.getInput().typeChars("w");
		context.waitTicks(6);
		context.getInput().releaseKey(GLFW.GLFW_KEY_W);
		String search = context.computeOnClient(client -> (String) field(worldGuiScreen(), ClickGuiScreen.class, "search"));
		double walked = context.computeOnClient(client -> Math.hypot(client.player.getX() - from[0], client.player.getZ() - from[1]));
		if (!"w".equals(search) || walked > 0.05) throw new AssertionError("W should be typed into the search, which says \"" + search + "\"; the player walked " + walked);
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(2);
		if (!context.computeOnClient(client -> WorldGui.isOpen())) throw new AssertionError("Escape with something in the search should only empty it");

		context.runOnClient(client -> client.player.setYaw(client.player.getYaw() + 130f));
		context.waitTicks(5);
		if (context.computeOnClient(client -> WorldGui.aimed())) throw new AssertionError("Turned away from the GUI in the world, the mouse should be the game's");
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
		hungUp(context);
		if (!context.computeOnClient(client -> WorldGui.aimed())) throw new AssertionError("Its key should bring the GUI in the world back before the player");
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
		context.waitFor(client -> field(null, WorldGui.class, "current") == null, 400);
		if (context.computeOnClient(client -> client.currentScreen != null)) throw new AssertionError("Folded away, the GUI in the world should leave no screen");
	}

	/** With its Window setting on "On the screen" the key opens the GUI as a screen. */
	private static void keyOpensScreen(ClientGameTestContext context) {
		context.runOnClient(client -> ModuleManager.get(ClickGuiModule.class).window.set(ClickGuiModule.ON_SCREEN));
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
		context.waitTicks(5);
		boolean opened = context.computeOnClient(client -> client.currentScreen instanceof ClickGuiScreen);
		context.setScreen(() -> null);
		context.runOnClient(client -> ModuleManager.get(ClickGuiModule.class).window.set(ClickGuiModule.IN_WORLD));
		if (!opened) throw new AssertionError("Right Shift did not open the Click GUI on the screen");
		context.waitTicks(20);
	}

	/** Waits until the GUI in the world has opened and come to rest. */
	private static void hungUp(ClientGameTestContext context) {
		context.waitFor(client -> {
			Object gui = field(null, WorldGui.class, "current");
			if (gui == null || !WorldGui.isOpen()) return false;
			Spring open = (Spring) field(gui, WorldGui.class, "open");
			return open.value > 0.98f && Math.abs(open.speed) < 0.1f;
		}, 600);
		context.waitTicks(10);
	}

	/** The GUI hanging in the world. */
	private static ClickGuiScreen worldGuiScreen() {
		return (ClickGuiScreen) field(field(null, WorldGui.class, "current"), WorldGui.class, "gui");
	}

	/** Turns the player so that the crosshair is on a point of the GUI in the world (its own pixels). */
	private static void aim(ClientGameTestContext context, float x, float y) {
		context.runOnClient(client -> {
			Object gui = field(null, WorldGui.class, "current");
			try {
				Method stand = WorldGui.class.getDeclaredMethod("stand", boolean.class);
				Method pane = WorldGui.class.getDeclaredMethod("pane", boolean.class);
				stand.setAccessible(true);
				pane.setAccessible(true);
				stand.invoke(gui, false);
				Vector3f to = ((Matrix4f) pane.invoke(gui, false)).transformPosition(x, y, 0f, new Vector3f());
				client.player.setYaw((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
				client.player.setPitch((float) -Math.toDegrees(Math.asin(to.y / to.length())));
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		context.waitTicks(4);
	}

	/** A letter typed by chance (W, trying to walk) goes into the search; the GUI's own key (Right Shift) still closes it. */
	private static void closesWhileSearching(ClientGameTestContext context) {
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(5);
		context.getInput().typeChars("w");
		context.waitTicks(2);
		context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
		context.waitTicks(2);
		String left = context.computeOnClient(client -> client.currentScreen == null ? null : client.currentScreen.getClass().getSimpleName());
		if (left != null) throw new AssertionError("Right Shift did not close the Click GUI while its search had the keys: " + left);
		context.waitTicks(20);
	}

	/** A row of the click GUI's Visuals tab, by its module (package private there). */
	private static Object row(MinecraftClient client, Class<? extends Module> type) {
		return row(client.currentScreen, type);
	}

	private static Object row(Screen gui, Class<? extends Module> type) {
		Object list = ((Object[]) field(gui, ClickGuiScreen.class, "lists"))[Category.VISUALS.ordinal()];
		for (Object row : (List<?>) field(list, list.getClass(), "rows")) {
			if (type.isInstance(field(row, row.getClass(), "module"))) return row;
		}
		throw new AssertionError(type.getSimpleName() + " is not on the Visuals tab");
	}

	/** Clicks a point of the click GUI's window (its own space) with a mouse button. */
	private static void clickWindow(ClientGameTestContext context, float x, float y, int button) {
		double s = context.computeOnClient(client -> ModuleManager.get(ClickGuiModule.class).scale.f() * client.getWindow().getScaleFactor());
		context.getInput().setCursorPos(x * s, y * s);
		context.waitTicks(1);
		context.getInput().pressMouse(button);
		context.waitTicks(1);
	}

	/**
	 * A module's row: a left click turns it on, another off; a right click slides its settings out (and leaves it as it
	 * is), another puts them away.
	 */
	private static void rowClicks(ClientGameTestContext context) {
		context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", Category.VISUALS.ordinal()));
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(20);
		float[] at = context.computeOnClient(client -> {
			Object row = row(client, FreeLookModule.class);
			return new float[]{(float) field(row, row.getClass(), "x") + 30f, (float) field(row, row.getClass(), "y") + 10f};
		});
		boolean before = context.computeOnClient(client -> ModuleManager.get(FreeLookModule.class).isEnabled());
		clickWindow(context, at[0], at[1], GLFW.GLFW_MOUSE_BUTTON_LEFT);
		boolean once = context.computeOnClient(client -> ModuleManager.get(FreeLookModule.class).isEnabled());
		clickWindow(context, at[0], at[1], GLFW.GLFW_MOUSE_BUTTON_LEFT);
		boolean twice = context.computeOnClient(client -> ModuleManager.get(FreeLookModule.class).isEnabled());
		if (once == before || twice != before) throw new AssertionError("A left click on a module should turn it on or off: " + before + ", " + once + ", " + twice);
		clickWindow(context, at[0], at[1], GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		context.waitTicks(20);
		boolean open = context.computeOnClient(client -> {
			Object row = row(client, FreeLookModule.class);
			return (boolean) field(row, row.getClass(), "opened");
		});
		boolean kept = context.computeOnClient(client -> ModuleManager.get(FreeLookModule.class).isEnabled()) == before;
		context.takeScreenshot("clickgui-row-settings");
		clickWindow(context, at[0], at[1], GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		boolean closed = context.computeOnClient(client -> {
			Object row = row(client, FreeLookModule.class);
			return !(boolean) field(row, row.getClass(), "opened");
		});
		context.setScreen(() -> null);
		if (!open || !kept || !closed) throw new AssertionError("A right click on a module should only open and close its settings: opened " + open + ", kept " + kept + ", closed " + closed);
		context.waitTicks(20);
	}

	/**
	 * A key bound on a module's row (a middle click on it, then the key as it comes from the keyboard: pressed, its
	 * letter, let go): the module takes it, and its letter is not typed into the search too.
	 */
	private static void bindingTypesNothing(ClientGameTestContext context) {
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(20);
		Module module = ModuleManager.get(FreeLookModule.class);
		int was = context.computeOnClient(client -> module.key());
		float[] at = context.computeOnClient(client -> {
			Object row = row(client, FreeLookModule.class);
			return new float[]{(float) field(row, row.getClass(), "x") + 30f, (float) field(row, row.getClass(), "y") + 10f};
		});
		clickWindow(context, at[0], at[1], GLFW.GLFW_MOUSE_BUTTON_MIDDLE);
		context.getInput().holdKey(GLFW.GLFW_KEY_K);
		context.getInput().typeChars("k");
		context.getInput().releaseKey(GLFW.GLFW_KEY_K);
		context.waitTicks(2);
		String search = context.computeOnClient(client -> (String) field(client.currentScreen, ClickGuiScreen.class, "search"));
		int key = context.computeOnClient(client -> module.key());
		context.runOnClient(client -> module.setKey(was));
		context.setScreen(() -> null);
		if (key != GLFW.GLFW_KEY_K) throw new AssertionError(module.name() + " did not take K when it was bound: " + key);
		if (!search.isEmpty()) throw new AssertionError("The key bound on a row was typed into the search too: \"" + search + "\"");
		context.waitTicks(20);
	}

	/**
	 * The window opening, a tab of the dock clicked while it does, and both ways it closes, each played at half speed so
	 * that a frame lands inside it; then its header dragging it.
	 */
	private static void animations(ClientGameTestContext context) {
		context.runOnClient(client -> {
			ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
			gui.closeAnimation.set(ClickGuiModule.CLOSE_FADE);
			gui.animationSpeed.set(0.5);
			setStatic(ClickGuiScreen.class, "tab", Category.VISUALS.ordinal());
		});
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(4);
		context.takeScreenshot("clickgui-opening");
		clickOpening(context);
		context.waitTicks(40);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(3);
		context.takeScreenshot("clickgui-close-fade");
		context.waitTicks(30);

		context.runOnClient(client -> {
			ModuleManager.get(ClickGuiModule.class).closeAnimation.set(ClickGuiModule.CLOSE_SHATTER);
			setStatic(ClickGuiScreen.class, "tab", Category.VISUALS.ordinal());
		});
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(40);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(6);
		context.takeScreenshot("clickgui-close-shatter");
		context.waitTicks(50);
		context.runOnClient(client -> {
			ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
			gui.closeAnimation.set(ClickGuiModule.CLOSE_FADE);
			gui.animationSpeed.set(1.0);
		});
		dragWindow(context);
	}

	/** While the window still opens, a click on the dock's Combat tab picks it. */
	private static void clickOpening(ClientGameTestContext context) {
		float[] at = context.computeOnClient(client -> {
			Object dock = field(client.currentScreen, ClickGuiScreen.class, "dock");
			Class<?> type = clickGuiClass("Dock");
			float cell = (float) field(dock, type, "cell");
			return new float[]{(float) field(dock, type, "x") + 3f + (Category.COMBAT.ordinal() + 0.5f) * cell, (float) field(dock, type, "y") + 17f};
		});
		clickWindow(context, at[0], at[1], GLFW.GLFW_MOUSE_BUTTON_LEFT);
		int tab = context.computeOnClient(client -> (int) field(null, ClickGuiScreen.class, "tab"));
		if (tab != Category.COMBAT.ordinal()) throw new AssertionError("A click on the dock's Combat tab should pick it: " + Category.values()[tab]);
	}

	/**
	 * The window dragged by its header: a frame mid-drag, then where it stays; a double click on the header brings it back
	 * to the middle.
	 */
	private static void dragWindow(ClientGameTestContext context) {
		context.runOnClient(client -> setStatic(ClickGuiScreen.class, "tab", Category.VISUALS.ordinal()));
		context.setScreen(ClickGuiScreen::new);
		context.waitTicks(40);
		double[] bar = barPoint(context);
		if (bar.length < 2) throw new AssertionError("The click GUI did not open for the drag");
		context.getInput().setCursorPos(bar[0], bar[1]);
		context.waitTicks(2);
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		for (int i = 0; i < 6; i++) {
			context.getInput().moveCursor(-36.0, 12.0);
			context.waitTicks(1);
		}
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		float[] offset = context.computeOnClient(client -> new float[]{(float) field(null, ClickGuiScreen.class, "offsetX"),
			(float) field(null, ClickGuiScreen.class, "offsetY")});
		if (offset[0] > -20f || offset[1] < 6f) {
			throw new AssertionError("The header should have dragged the window left and down, it is at " + offset[0] + ", " + offset[1]);
		}
		context.waitTicks(10);
		windowCrops(context, context.takeScreenshot("clickgui-dragged"));
		// A double click on the header: the window is back in the middle.
		bar = barPoint(context);
		context.getInput().setCursorPos(bar[0], bar[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		float[] back = context.computeOnClient(client -> new float[]{(float) field(null, ClickGuiScreen.class, "offsetX"),
			(float) field(null, ClickGuiScreen.class, "offsetY")});
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			setFloat(null, ClickGuiScreen.class, "offsetX", 0f);
			setFloat(null, ClickGuiScreen.class, "offsetY", 0f);
		});
		if (back[0] != 0f || back[1] != 0f) {
			throw new AssertionError("A double click on the header should bring the window back to the middle, it is at " + back[0] + ", " + back[1]);
		}
		context.waitTicks(10);
	}

	/** A point on the click GUI's header, between the tab's name and the search (window pixels), or nothing if the GUI is not open. */
	private static double[] barPoint(ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			if (!(client.currentScreen instanceof ClickGuiScreen screen)) return new double[0];
			double s = ModuleManager.get(ClickGuiModule.class).scale.f() * client.getWindow().getScaleFactor();
			float x = (float) field(screen, ClickGuiScreen.class, "winX");
			float y = (float) field(screen, ClickGuiScreen.class, "winY");
			float w = (float) field(screen, ClickGuiScreen.class, "winW");
			return new double[]{(x + w * 0.5f) * s, (y + 7f) * s};
		});
	}

	/**
	 * Sets the time of day and waits (up to five seconds) until the client's world has it: the server sends the time
	 * on its own schedule, so a shot right after the command can still show the old one.
	 */
	private static void setTime(ClientGameTestContext context, TestSingleplayerContext singleplayer, int time) {
		singleplayer.getServer().runCommand("time set " + time);
		for (int i = 0; i < 100; i++) {
			boolean there = context.computeOnClient(client -> {
				long now = Math.floorMod(client.world.getTimeOfDay(), 24000L);
				long diff = Math.abs(now - time);
				return Math.min(diff, 24000L - diff) < 400L;
			});
			if (there) return;
			context.waitTicks(1);
		}
	}

	private static void look(TestSingleplayerContext singleplayer, float yaw, float pitch) {
		singleplayer.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ " + yaw + " " + pitch);
	}

	/** Where the middle of the widget in focus is, in GUI pixels; -1, -1 with none. */
	private static float[] focused(ClientGameTestContext context) {
		return context.computeOnClient(client -> client.currentScreen != null && client.currentScreen.getFocused() instanceof ClickableWidget widget
			? new float[]{widget.getX() + widget.getWidth() / 2f, widget.getY() + widget.getHeight() / 2f} : new float[]{-1f, -1f});
	}

	private static Object field(Object target, Class<?> owner, String name) {
		try {
			Field field = owner.getDeclaredField(name);
			field.setAccessible(true);
			return field.get(target);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Cannot read " + owner.getSimpleName() + "." + name, e);
		}
	}

	private static void invoke(Object target, Class<?> owner, String name) {
		try {
			Method method = owner.getDeclaredMethod(name);
			method.setAccessible(true);
			method.invoke(target);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Cannot call " + owner.getSimpleName() + "." + name, e);
		}
	}

	private static void setFloat(Object target, Class<?> owner, String name, float value) {
		try {
			Field field = owner.getDeclaredField(name);
			field.setAccessible(true);
			field.setFloat(target, value);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Cannot write " + owner.getSimpleName() + "." + name, e);
		}
	}

	/** One of the click GUI's package private classes, by its simple name. */
	private static Class<?> clickGuiClass(String name) {
		try {
			return Class.forName("dev.v1zir.visuals.gui.clickgui." + name);
		} catch (ClassNotFoundException e) {
			throw new AssertionError(e);
		}
	}

	/** The click GUI's Cosmetics tab (package private there). */
	private static Class<?> cosmeticsPage() {
		try {
			return Class.forName("dev.v1zir.visuals.gui.clickgui.CosmeticsPage");
		} catch (ClassNotFoundException e) {
			throw new AssertionError(e);
		}
	}

	private static void setStatic(Class<?> owner, String name, Object value) {
		try {
			Field field = owner.getDeclaredField(name);
			field.setAccessible(true);
			field.set(null, value);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Cannot write " + owner.getSimpleName() + "." + name, e);
		}
	}
}
