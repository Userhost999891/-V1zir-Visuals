package dev.v1zir.visuals.module.impl.client;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.discord.DiscordNotes;
import dev.v1zir.visuals.discord.DiscordPictures;
import dev.v1zir.visuals.discord.DiscordPresence;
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
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Discord Overlay: Discord in the game, on by default, no bot and no token.
 * <ul>
 * <li>Rich Presence, as other clients have it: what the player does shows on their Discord profile (in the menu, in
 * singleplayer or on which server, for how long, with the mod's logo), through the Discord app on this computer as the
 * mod's Discord application, known by its public ID (discord-presence.properties). Every system.</li>
 * <li>The messages the Discord app shows as Windows notifications come as banners with Discord's badge (DiscordNotes
 * reads them). Windows.</li>
 * <li>Discord's icon (here, in the click GUI's corner and the main menu's) opens the Discord app's own window in a round
 * window over the game (DiscordScreen), to read and write in it. Windows.</li>
 * </ul>
 * Off, none of it is there.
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
	/** The status on the Discord profile (Rich Presence). */
	public final BoolSetting presence = add(new BoolSetting("Rich Presence", true));
	/** The world's name or the server's address in it (off: only singleplayer or multiplayer). */
	public final BoolSetting showWhere = add(new BoolSetting("Show where I play", true).visibleIf(presence::on));

	/** The Art Asset with the mod's logo in its Discord application (uploaded there as "logo"). */
	private static final String LOGO = "logo";
	/** The file with the mod's Discord application's ID: in the config folder, else the one built into the mod. */
	private static final String PRESENCE_FILE = "discord-presence.properties";
	private static final String APPLICATION_ID = applicationId();
	/** The logo's hover text: the mod and its version. */
	private static final String LOGO_TEXT = "Aesthetic Visuals " + V1zir.version();
	/** The hint (what is not working) comes once a game, this long after the start, and not after the second. */
	private static final long HINT_AFTER_MS = 45_000L;
	private static final long HINT_UNTIL_MS = 10L * 60_000L;

	/** Discord messages since Discord's window was last opened (the Discord buttons show them). */
	private static volatile int unseen;
	private DiscordNotes.State told = DiscordNotes.State.OFF;
	private DiscordPresence.State toldPresence = DiscordPresence.State.OFF;
	/** Where the player is (menu, a world, a server) and since when (Unix seconds), for the presence's time. */
	private String where = "";
	private long since;
	/** Since when the module runs, and whether this game showed its hint. */
	private long startedAt;
	private boolean hinted;

	public DiscordModule() {
		super("Discord Overlay", "Discord in the game without a bot: your status on your Discord profile, messages as banners, and Discord's window on its icon",
			Category.HUD);
		setSubCategory("Media");
		setEnabled(true, false);
		forgetOldLink();
	}

	@Override
	public boolean showInList() {
		return false;
	}

	/** Whether the mod has a Discord application for Rich Presence (an ID in discord-presence.properties). */
	public static boolean hasApplication() {
		return !APPLICATION_ID.isEmpty();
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
		DiscordPresence.tick(presence.on(), APPLICATION_ID);
		if (presence.on()) DiscordPresence.show(activity());
		hint();
		DiscordPresence.State now = DiscordPresence.state();
		if (now != toldPresence) {
			toldPresence = now;
			String detail = DiscordPresence.detail();
			if (now == DiscordPresence.State.REFUSED || now == DiscordPresence.State.FAILED || now == DiscordPresence.State.NO_APP) {
				V1zir.LOGGER.info("Discord Rich Presence: {}{}", now, detail.isEmpty() ? "" : " (" + detail + ")");
			} else {
				V1zir.LOGGER.debug("Discord Rich Presence: {}", now);
			}
		}
	}

	/**
	 * Once a game, when the Discord app runs but its messages cannot come (or the profile status cannot show): a
	 * Discord banner that says why, and opens the guide on a click. A player without Discord gets none.
	 */
	private void hint() {
		if (hinted) return;
		long now = System.currentTimeMillis();
		if (startedAt == 0L) startedAt = now;
		long running = now - startedAt;
		if (running < HINT_AFTER_MS) return;
		String hint = DiscordGuideScreen.hint();
		if (!hint.isEmpty()) {
			hinted = true;
			MessageBanners.Banner banner = MessageBanners.pushDiscord("Discord Overlay", hint);
			if (banner != null) banner.opensGuide();
			V1zir.LOGGER.info("Discord Overlay hint: {}", hint);
		} else if (running >= HINT_UNTIL_MS) {
			hinted = true;
		}
	}

	/**
	 * What shows on the Discord profile: where the player is (the main menu, singleplayer, a server, Realms), the
	 * world's name or the server's address when wanted, and for how long they are there.
	 */
	private DiscordPresence.Activity activity() {
		String language = mc.getLanguageManager().getLanguage();
		boolean pl = language != null && language.startsWith("pl");
		String key;
		String details;
		String state = "";
		IntegratedServer local = mc.getServer();
		ServerInfo entry = mc.getCurrentServerEntry();
		if (mc.world == null) {
			key = "menu";
			details = pl ? "W menu" : "In the menu";
		} else if (local != null) {
			String world = local.getSaveProperties().getLevelName();
			key = "world:" + world;
			details = pl ? "Gra jednoosobowa" : "Singleplayer";
			if (showWhere.on()) state = world;
		} else if (entry != null && entry.isRealm()) {
			key = "realm:" + entry.name;
			details = pl ? "Gra na Realms" : "Playing on Realms";
			if (showWhere.on()) state = entry.name;
		} else {
			String address = entry == null ? "" : entry.address.strip();
			if (address.endsWith(":25565")) address = address.substring(0, address.length() - 6);
			key = "server:" + address;
			details = pl ? "Gra na serwerze" : "Multiplayer";
			// A server's name, never a computer's number (a friend's home) or a name only this network knows.
			if (showWhere.on() && DiscordPresence.publicName(address)) state = address;
		}
		if (!key.equals(where)) {
			where = key;
			since = System.currentTimeMillis() / 1000L;
		}
		return new DiscordPresence.Activity(details, state, since, LOGO, LOGO_TEXT);
	}

	/**
	 * The mod's Discord application's ID (public: Discord shows it with the presence; not a secret): config/v1zir/
	 * discord-presence.properties when a player set their own, else the one built into the mod (discord-presence.properties
	 * in the project's folder, application_id=...). "" when neither has one.
	 */
	private static String applicationId() {
		Path own = FabricLoader.getInstance().getConfigDir().resolve(V1zir.MOD_ID).resolve(PRESENCE_FILE);
		if (Files.isRegularFile(own)) {
			try (Reader reader = Files.newBufferedReader(own, StandardCharsets.UTF_8)) {
				String id = applicationId(reader);
				if (!id.isEmpty()) return id;
			} catch (IOException | IllegalArgumentException e) {
				V1zir.LOGGER.warn("Could not read {} ({})", own, e.getClass().getSimpleName());
			}
		}
		try (InputStream in = DiscordModule.class.getResourceAsStream("/" + PRESENCE_FILE)) {
			if (in == null) return "";
			return applicationId(new InputStreamReader(in, StandardCharsets.UTF_8));
		} catch (IOException | IllegalArgumentException e) {
			V1zir.LOGGER.warn("Could not read the built-in {} ({})", PRESENCE_FILE, e.getClass().getSimpleName());
			return "";
		}
	}

	private static String applicationId(Reader reader) throws IOException {
		Properties properties = new Properties();
		properties.load(reader);
		return properties.getProperty("application_id", "").strip();
	}

	@Override
	protected void onDisable() {
		DiscordNotes.tick(false);
		told = DiscordNotes.State.OFF;
		DiscordPresence.tick(false, APPLICATION_ID);
		toldPresence = DiscordPresence.State.OFF;
		where = "";
		startedAt = 0L;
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
