package dev.v1zir.visuals.discord;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.v1zir.visuals.V1zir;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Properties;

/**
 * The Discord application the link goes through (its Client ID and Client Secret, from Discord's Developer Portal) and
 * the tokens Discord gave for it once the player allowed it in Discord, in config/v1zir/discord.json. The app is the
 * player's own (typed into the guide) or, when they typed none, a shared one: one person's app for a group of friends,
 * written in config/v1zir/discord-app.properties (made empty on the first start, to fill in) or packed into the mod's
 * jar as discord-app.properties. Only on this computer: the mod never sends them anywhere but to Discord itself, and
 * never writes them to the log.
 */
public final class DiscordConfig {
	private static final Object LOCK = new Object();
	private static boolean loaded;
	private static String clientId = "";
	private static String clientSecret = "";
	private static String accessToken = "";
	private static String refreshToken = "";
	/** When the access token stops working (milliseconds since 1970), 0 when unknown. */
	private static long expiresAt;
	/** Whether the player has allowed the app in Discord at least once (then it may ask again by itself). */
	private static boolean authorized;
	/** The shared app (discord-app.properties), used while the player has typed no app of their own. */
	private static String sharedId = "";
	private static String sharedSecret = "";
	/** The shared file's last change as last read (-1 before the first look), and when it was last looked at. */
	private static volatile long sharedStamp = -1L;
	private static volatile long sharedLooked;
	private static final long SHARED_LOOK_MS = 2_000L;
	private static final String SHARED_FILE = "discord-app.properties";
	/** Changes with every change, so the link notices new details. */
	private static int revision;

	private DiscordConfig() {
	}

	/** A Client ID: Discord's IDs are 17 to 20 digits. */
	public static boolean validId(String id) {
		return id != null && id.matches("\\d{17,20}");
	}

	/** A Client Secret: 32 letters, digits, dashes or underscores (Discord's are 32 long). */
	public static boolean validSecret(String secret) {
		return secret != null && secret.matches("[A-Za-z0-9_\\-]{20,64}");
	}

	/** The app's Client ID: the player's own, else the shared one. */
	public static String clientId() {
		load();
		lookShared();
		synchronized (LOCK) {
			return ownApp() ? clientId : sharedId;
		}
	}

	/** The app's Client Secret: the player's own, else the shared one. */
	public static String clientSecret() {
		load();
		lookShared();
		synchronized (LOCK) {
			return ownApp() ? clientSecret : sharedSecret;
		}
	}

	/** Whether both details are there (the player's or the shared ones) and look right. */
	public static boolean ready() {
		return validId(clientId()) && validSecret(clientSecret());
	}

	/** Whether the shared app is the one in use (then the guide asks only for Connect). */
	public static boolean shared() {
		load();
		lookShared();
		synchronized (LOCK) {
			return !ownApp() && validId(sharedId) && validSecret(sharedSecret);
		}
	}

	/** Whether the player typed an app of their own into the guide. */
	private static boolean ownApp() {
		return !clientId.isEmpty() || !clientSecret.isEmpty();
	}

	public static String accessToken() {
		load();
		return accessToken;
	}

	public static String refreshToken() {
		load();
		return refreshToken;
	}

	public static long expiresAt() {
		load();
		return expiresAt;
	}

	public static boolean authorized() {
		load();
		return authorized;
	}

	public static int revision() {
		return revision;
	}

	/** New details of the app: the tokens of another app (or the old secret) are forgotten. */
	public static void setApp(String id, String secret) {
		load();
		synchronized (LOCK) {
			String newId = id == null ? "" : id.trim();
			String newSecret = secret == null ? "" : secret.trim();
			if (newId.equals(clientId) && newSecret.equals(clientSecret)) return;
			if (!newId.equals(clientId)) authorized = false;
			clientId = newId;
			clientSecret = newSecret;
			accessToken = "";
			refreshToken = "";
			expiresAt = 0L;
			revision++;
		}
		save();
	}

	/** The tokens Discord gave (expiresIn in seconds). */
	public static void setTokens(String access, String refresh, long expiresIn) {
		load();
		synchronized (LOCK) {
			accessToken = access == null ? "" : access;
			if (refresh != null && !refresh.isEmpty()) refreshToken = refresh;
			expiresAt = expiresIn > 0 ? System.currentTimeMillis() + expiresIn * 1000L : 0L;
			authorized = true;
		}
		save();
	}

	/** Forgets the tokens (Disconnect, or Discord no longer takes them); keepAllowed keeps asking by itself. */
	public static void forgetTokens(boolean keepAllowed) {
		load();
		synchronized (LOCK) {
			accessToken = "";
			refreshToken = "";
			expiresAt = 0L;
			if (!keepAllowed) authorized = false;
			revision++;
		}
		save();
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve(V1zir.MOD_ID).resolve("discord.json");
	}

	private static Path sharedFile() {
		return FabricLoader.getInstance().getConfigDir().resolve(V1zir.MOD_ID).resolve(SHARED_FILE);
	}

	/**
	 * The shared app, read again when its file changed (every two seconds at most, so it can be filled in while the game
	 * runs): the file in the config folder, else the one in the mod's jar. The file is made empty, to fill in, when there
	 * is none. Another app than before: its tokens are forgotten and Discord asks again.
	 */
	private static void lookShared() {
		long now = System.currentTimeMillis();
		if (sharedStamp != -1L && now - sharedLooked < SHARED_LOOK_MS) return;
		synchronized (LOCK) {
			if (sharedStamp != -1L && now - sharedLooked < SHARED_LOOK_MS) return;
			sharedLooked = now;
			Path path = sharedFile();
			long stamp;
			try {
				if (!Files.exists(path)) writeSharedTemplate(path);
				stamp = Files.isRegularFile(path) ? Files.getLastModifiedTime(path).toMillis() : 0L;
			} catch (IOException e) {
				stamp = 0L;
			}
			if (stamp == sharedStamp) return;
			boolean first = sharedStamp == -1L;
			sharedStamp = stamp;
			String[] app = readShared(path);
			if (!validId(app[0]) || !validSecret(app[1])) app = readSharedInJar();
			if (app[0].equals(sharedId) && app[1].equals(sharedSecret)) return;
			boolean otherApp = !app[0].equals(sharedId);
			sharedId = app[0];
			sharedSecret = app[1];
			if (first || ownApp()) return;
			// The shared app changed while in use.
			accessToken = "";
			refreshToken = "";
			expiresAt = 0L;
			if (otherApp) authorized = false;
			revision++;
		}
		save();
	}

	/** The Client ID and Secret in a discord-app.properties file ("" for what is missing). */
	private static String[] readShared(Path path) {
		if (!Files.isRegularFile(path)) return new String[]{"", ""};
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			return shared(reader);
		} catch (IOException | RuntimeException e) {
			// Never the file's contents: they hold the secret.
			V1zir.LOGGER.warn("Could not read {} ({})", path, e.getClass().getSimpleName());
			return new String[]{"", ""};
		}
	}

	/** The shared app packed into the mod's jar (discord-app.properties at its root), if it is there. */
	private static String[] readSharedInJar() {
		try (InputStream in = DiscordConfig.class.getResourceAsStream("/" + SHARED_FILE)) {
			if (in == null) return new String[]{"", ""};
			return shared(new InputStreamReader(in, StandardCharsets.UTF_8));
		} catch (IOException | RuntimeException e) {
			V1zir.LOGGER.warn("Could not read {} in the mod ({})", SHARED_FILE, e.getClass().getSimpleName());
			return new String[]{"", ""};
		}
	}

	private static String[] shared(Reader reader) throws IOException {
		Properties properties = new Properties();
		properties.load(reader);
		return new String[]{properties.getProperty("client_id", "").trim(), properties.getProperty("client_secret", "").trim()};
	}

	/** An empty discord-app.properties with what goes in it, for whoever shares their app with friends. */
	private static void writeSharedTemplate(Path path) throws IOException {
		Files.createDirectories(path.getParent());
		Files.writeString(path, String.join("\n",
			"# Aesthetic Visuals: wspólna aplikacja Discord (Twoja, dla Ciebie i znajomych). Shared Discord app.",
			"# 1. https://discord.com/developers/applications -> New Application",
			"# 2. OAuth2 -> Redirects -> Add Redirect: http://localhost -> Save Changes",
			"# 3. App Testers -> dodaj nicki znajomych (muszą przyjąć zaproszenie z maila; do 50 osób)",
			"# 4. OAuth2 -> skopiuj Client ID i Client Secret (Reset Secret) i wklej poniżej, po znaku =",
			"# Ten plik daj tylko znajomym (do .minecraft/config/v1zir/). Nie wrzucaj go na GitHub ani publicznie.",
			"client_id=",
			"client_secret=",
			""), StandardCharsets.UTF_8);
	}

	private static void load() {
		if (loaded) return;
		synchronized (LOCK) {
			if (loaded) return;
			loaded = true;
			Path path = file();
			if (!Files.isRegularFile(path)) return;
			try {
				JsonObject root = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
				clientId = text(root, "clientId");
				clientSecret = text(root, "clientSecret");
				accessToken = text(root, "accessToken");
				refreshToken = text(root, "refreshToken");
				expiresAt = root.has("expiresAt") && root.get("expiresAt").isJsonPrimitive() ? root.get("expiresAt").getAsLong() : 0L;
				authorized = root.has("authorized") && root.get("authorized").isJsonPrimitive() && root.get("authorized").getAsBoolean();
			} catch (IOException | RuntimeException e) {
				// Never the file's contents: they hold the secret.
				V1zir.LOGGER.warn("Could not read {} ({})", path, e.getClass().getSimpleName());
			}
		}
	}

	private static String text(JsonObject o, String key) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : "";
	}

	private static void save() {
		JsonObject root = new JsonObject();
		synchronized (LOCK) {
			root.addProperty("clientId", clientId);
			root.addProperty("clientSecret", clientSecret);
			root.addProperty("accessToken", accessToken);
			root.addProperty("refreshToken", refreshToken);
			root.addProperty("expiresAt", expiresAt);
			root.addProperty("authorized", authorized);
		}
		Path path = file();
		try {
			Files.createDirectories(path.getParent());
			Path temp = path.resolveSibling("discord.json.tmp");
			Files.writeString(temp, root.toString(), StandardCharsets.UTF_8);
			try {
				// Only this user may read it, where the system has such permissions.
				Files.setPosixFilePermissions(temp, PosixFilePermissions.fromString("rw-------"));
			} catch (UnsupportedOperationException | IOException ignored) {
				// Windows: the user's own folder already keeps it to them.
			}
			Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			V1zir.LOGGER.warn("Could not save {} ({})", path, e.getClass().getSimpleName());
		}
	}
}
