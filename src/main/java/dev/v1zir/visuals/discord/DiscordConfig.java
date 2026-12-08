package dev.v1zir.visuals.discord;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.v1zir.visuals.V1zir;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;

/**
 * The player's own Discord application (its Client ID and Client Secret, from Discord's Developer Portal) and the
 * tokens Discord gave for it once the player allowed it in Discord, in config/v1zir/discord.json. Only on this
 * computer: the mod never sends them anywhere but to Discord itself, and never writes them to the log.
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

	public static String clientId() {
		load();
		return clientId;
	}

	public static String clientSecret() {
		load();
		return clientSecret;
	}

	/** Whether both details are filled in and look right. */
	public static boolean ready() {
		load();
		return validId(clientId) && validSecret(clientSecret);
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
