package dev.v1zir.visuals.module.impl.client;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.discord.DiscordNotes;
import dev.v1zir.visuals.discord.DiscordPictures;
import dev.v1zir.visuals.gui.UiSounds;
import dev.v1zir.visuals.gui.discord.DiscordGuideScreen;
import dev.v1zir.visuals.gui.discord.DiscordScreen;
import dev.v1zir.visuals.gui.messages.MessageBanners;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.KeySetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Discord Overlay: Discord in the game, on by default and nothing to set up, no bot and no token. The messages the
 * Discord app on this PC shows as Windows notifications come as banners with Discord's badge (DiscordNotes reads
 * them), and Discord's icon (here, in the click GUI's corner and the main menu's) opens the Discord app's own window in
 * a round window over the game (DiscordScreen), to read and write in it. Off, none of it is there. Windows only.
 */
public final class DiscordModule extends Module {
	/** Only direct and group messages become banners (off: whatever Discord notifies, mentions in servers too). */
	public final BoolSetting onlyPrivate = add(new BoolSetting("Only private messages", true));
	/** The message's words on the banner (off: only who wrote). */
	public final BoolSetting showText = add(new BoolSetting("Show message text", true));
	public final BoolSetting sound = add(new BoolSetting("Sound", true));
	/** Opens Discord's window in the game. */
	public final KeySetting openKey = add(new KeySetting("Open key", GLFW.GLFW_KEY_UNKNOWN));
	/** How often Discord's window is captured while it shows. */
	public final NumberSetting fps = add(new NumberSetting("Window FPS", 30.0, 5.0, 60.0, 1.0));
	/** Turned on, it opens the guide (what to switch on when no messages come) and turns itself off again. */
	public final BoolSetting guide = add(new BoolSetting("Guide", false));

	/** Discord messages since Discord's window was last opened (the Discord buttons show them). */
	private static volatile int unseen;
	private DiscordNotes.State told = DiscordNotes.State.OFF;

	public DiscordModule() {
		super("Discord Overlay", "Discord in the game without a bot: messages from the Discord app as banners, and its window on Discord's icon",
			Category.HUD);
		setSubCategory("Media");
		setEnabled(true, false);
		forgetOldLink();
	}

	@Override
	public boolean showInList() {
		return false;
	}

	/** Whether Discord's overlay is on (its buttons show only then). */
	public static boolean on() {
		DiscordModule module = ModuleManager.get(DiscordModule.class);
		return module != null && module.isEnabled();
	}

	@Override
	public void onTick() {
		if (guide.on()) {
			guide.set(false);
			mc.setScreen(new DiscordGuideScreen(mc.currentScreen));
		}
		DiscordNotes.tick(true);
		DiscordNotes.State state = DiscordNotes.state();
		if (state != told) {
			told = state;
			if (state == DiscordNotes.State.FAILED || state == DiscordNotes.State.UNSUPPORTED) {
				V1zir.LOGGER.info("Discord Overlay: {} ({})", state, DiscordNotes.detail());
			} else {
				V1zir.LOGGER.debug("Discord Overlay: {}{}", state, DiscordNotes.fromCopy() ? " (from a copy of the list)" : "");
			}
		}
		DiscordNotes.Note note;
		while ((note = DiscordNotes.poll()) != null) show(note);
	}

	@Override
	protected void onDisable() {
		DiscordNotes.tick(false);
		told = DiscordNotes.State.OFF;
	}

	@Override
	public void onKeyPressed(int key) {
		if (openKey.isSet() && key == openKey.key()) DiscordScreen.open(mc.currentScreen);
	}

	/**
	 * The old Discord link's saved tokens (config/v1zir/discord.json, from the version with a Developer Portal app) are
	 * deleted: nothing uses them any more, and they should not stay lying around.
	 */
	private static void forgetOldLink() {
		Path folder = FabricLoader.getInstance().getConfigDir().resolve(V1zir.MOD_ID);
		for (String name : new String[]{"discord.json", "discord.json.tmp"}) {
			try {
				if (Files.deleteIfExists(folder.resolve(name))) V1zir.LOGGER.info("Deleted the old Discord link's saved login ({})", name);
			} catch (IOException e) {
				V1zir.LOGGER.warn("Could not delete the old Discord link's {} ({})", name, e.getClass().getSimpleName());
			}
		}
	}

	/** A message from Discord as a banner (with the sender's picture), and its sound. */
	private void show(DiscordNotes.Note note) {
		if (onlyPrivate.on() && !note.privateMessage()) return;
		String language = mc.getLanguageManager().getLanguage();
		String body = showText.on() && !note.body().isBlank() ? note.body()
			: language != null && language.startsWith("pl") ? "Nowa wiadomość" : "New message";
		MessageBanners.Banner banner = MessageBanners.pushDiscord(note.title(), body);
		if (banner == null) return;
		banner.fromDiscordApp();
		if (note.picture() != null) banner.picture(note.picture());
		else if (!note.pictureUrl().isEmpty()) DiscordPictures.fetch(note.pictureUrl(), banner::picture);
		unseen++;
		if (sound.on()) {
			if (UiSounds.on()) UiSounds.play(UiSounds.NOTIFY, 1f);
			else mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.5f, 0.4f));
		}
	}

	/** Discord messages since its window was last opened. */
	public static int unseen() {
		return unseen;
	}

	/** Discord's window was opened: its messages are seen. */
	public static void seen() {
		unseen = 0;
	}
}
