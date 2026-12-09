package dev.v1zir.visuals.module.impl.client;

import dev.v1zir.visuals.discord.DiscordConfig;
import dev.v1zir.visuals.discord.DiscordLink;
import dev.v1zir.visuals.discord.DiscordPictures;
import dev.v1zir.visuals.gui.UiSounds;
import dev.v1zir.visuals.gui.discord.DiscordScreen;
import dev.v1zir.visuals.gui.discord.DiscordSetupScreen;
import dev.v1zir.visuals.gui.messages.MessageBanners;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.KeySetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.glfw.GLFW;

/**
 * Discord: the player's own Discord app on this PC linked to the game (DiscordLink, through an app of their own from
 * Discord's Developer Portal, set up with the guide), so their private messages come as banners with Discord's badge
 * (a click opens that conversation in Discord's window in the game, DiscordScreen) and Discord's mic and sound can be
 * switched from the game. On by default; nothing happens until it is set up.
 */
public final class DiscordModule extends Module {
	/** Only direct and group messages become banners (off: whatever Discord notifies, mentions in servers too). */
	public final BoolSetting onlyPrivate = add(new BoolSetting("Only private messages", true));
	/** The message's words on the banner (off: only who wrote). */
	public final BoolSetting showText = add(new BoolSetting("Show message text", true));
	public final BoolSetting sound = add(new BoolSetting("Sound", true));
	/** Opens Discord's window in the game (or the guide, until it is linked). */
	public final KeySetting openKey = add(new KeySetting("Open key", GLFW.GLFW_KEY_UNKNOWN));
	/** How often Discord's window is captured while it shows. */
	public final NumberSetting fps = add(new NumberSetting("Window FPS", 30.0, 5.0, 60.0, 1.0));
	/** Turned on, it opens the guide and turns itself off again. */
	public final BoolSetting setUp = add(new BoolSetting("Set up", false));

	/** Discord messages since Discord's window was last opened (the main menu's Discord button shows them). */
	private static volatile int unseen;

	public DiscordModule() {
		super("Discord", "Your Discord's private messages as banners, and Discord's window in the game (set up once with the guide)",
			Category.SETTINGS);
		setEnabled(true, false);
	}

	@Override
	public boolean showInList() {
		return false;
	}

	@Override
	public void onTick() {
		if (setUp.on()) {
			setUp.set(false);
			mc.setScreen(new DiscordSetupScreen(mc.currentScreen));
		}
		// The link runs only once its details are there (the guide's fields).
		DiscordLink.tick(DiscordConfig.ready());
		DiscordLink.Note note;
		while ((note = DiscordLink.poll()) != null) show(note);
	}

	@Override
	protected void onDisable() {
		DiscordLink.tick(false);
	}

	@Override
	public void onKeyPressed(int key) {
		if (openKey.isSet() && key == openKey.key()) DiscordScreen.openOrSetUp(mc.currentScreen);
	}

	/** A notification from Discord as a banner (with the sender's picture once it has come), and its sound. */
	private void show(DiscordLink.Note note) {
		if (onlyPrivate.on() && !note.privateMessage()) return;
		String language = mc.getLanguageManager().getLanguage();
		String body = showText.on() && !note.body().isBlank() ? note.body()
			: language != null && language.startsWith("pl") ? "Nowa wiadomość" : "New message";
		MessageBanners.Banner banner = MessageBanners.pushDiscord(note.title(), body);
		if (banner == null) return;
		banner.discordChannel(note.channelId());
		if (!note.iconUrl().isEmpty()) DiscordPictures.fetch(note.iconUrl(), banner::picture);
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
