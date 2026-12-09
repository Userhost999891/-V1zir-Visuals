package dev.v1zir.visuals.discord;

import dev.v1zir.visuals.V1zir;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Discord's pictures (who wrote a message, the linked account's own) from Discord's picture servers, as small PNGs:
 * Discord gives any picture as PNG at the size asked for. Only Discord's own servers are asked; the newest few are
 * kept, so a second message from someone shows their picture at once.
 */
public final class DiscordPictures {
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
		.followRedirects(HttpClient.Redirect.NORMAL).build();
	private static final int MAX_BYTES = 512 * 1024;
	private static final int KEPT = 48;
	private static final Map<String, byte[]> KEPT_PICTURES = new ConcurrentHashMap<>();
	private static final Map<String, Boolean> ASKED = new ConcurrentHashMap<>();

	private DiscordPictures() {
	}

	/**
	 * The picture at a Discord address, as a 64 pixel PNG, to done (on the HTTP client's thread) when it has come; at
	 * once when it was fetched before. Nothing for an address that is not Discord's.
	 */
	public static void fetch(String url, Consumer<byte[]> done) {
		String png = normalize(url);
		if (png == null) return;
		byte[] kept = KEPT_PICTURES.get(png);
		if (kept != null) {
			done.accept(kept);
			return;
		}
		try {
			HttpRequest request = HttpRequest.newBuilder(URI.create(png)).timeout(Duration.ofSeconds(10))
				.header("User-Agent", "AestheticVisuals (Minecraft mod)").GET().build();
			HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray()).thenAccept(response -> {
				byte[] bytes = response.body();
				if (response.statusCode() != 200 || bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES) return;
				if (KEPT_PICTURES.size() >= KEPT) KEPT_PICTURES.clear();
				KEPT_PICTURES.put(png, bytes);
				done.accept(bytes);
			}).exceptionally(e -> null);
		} catch (RuntimeException e) {
			V1zir.LOGGER.debug("Discord picture not fetched ({})", e.getClass().getSimpleName());
		}
	}

	/** The picture at a Discord address if it was fetched, else null; asks for it once (render thread, each frame). */
	@Nullable
	public static byte[] get(String url) {
		String png = normalize(url);
		if (png == null) return null;
		byte[] kept = KEPT_PICTURES.get(png);
		if (kept == null && ASKED.putIfAbsent(png, Boolean.TRUE) == null) fetch(url, bytes -> ASKED.remove(png));
		return kept;
	}

	/**
	 * The address as a 64 pixel PNG of Discord's picture servers (a WebP or GIF one asked as PNG), or null when it is
	 * not Discord's.
	 */
	@Nullable
	static String normalize(String url) {
		if (url == null || url.isBlank()) return null;
		URI uri;
		try {
			uri = URI.create(url.trim());
		} catch (IllegalArgumentException e) {
			return null;
		}
		String host = uri.getHost();
		if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null) return null;
		host = host.toLowerCase(Locale.ROOT);
		if (!host.equals("cdn.discordapp.com") && !host.equals("media.discordapp.net")) return null;
		String path = uri.getRawPath();
		if (path == null || path.isEmpty()) return null;
		String lower = path.toLowerCase(Locale.ROOT);
		if (lower.endsWith(".webp") || lower.endsWith(".gif") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
			path = path.substring(0, path.lastIndexOf('.')) + ".png";
		} else if (!lower.endsWith(".png")) {
			// Discord's own default pictures have no extension in some places.
			path = path + ".png";
		}
		return "https://" + host + path + "?size=64";
	}
}
