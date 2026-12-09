package dev.v1zir.visuals.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.v1zir.visuals.V1zir;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The player's Discord in the game, linked the way Discord allows apps on the player's own computer to link: through
 * the Discord app running there (DiscordIpc), as the player's own Discord application (made once in Discord's Developer
 * Portal, DiscordConfig), which the player allows in Discord's own Authorize window. No bot and no account token: a bot
 * cannot see anyone's private messages, and an account's token must never be given to anything. Linked, Discord hands
 * over the notifications it would show (direct messages first: DiscordModule makes banners of them), opens a
 * conversation when asked (a banner's click) and mutes or deafens the player. One thread keeps the link (and finds
 * Discord again when it was closed and opened), another reads Discord's messages; the game's thread only reads the
 * state and the queued notifications.
 */
public final class DiscordLink {
	/** Where the link is. */
	public enum State {
		/** Off (the Discord module is off). */
		OFF,
		/** No app details yet: the guide's steps first. */
		SETUP,
		/** Details saved, not linked yet: Connect asks Discord. */
		IDLE,
		/** Waiting for the Discord app to run on this computer. */
		SEARCHING,
		/** Talking to Discord (logging in with the tokens). */
		CONNECTING,
		/** Discord shows its Authorize window: waiting for the player there. */
		AUTHORIZING,
		/** Linked. */
		CONNECTED,
		/** Something went wrong (problem() says what); Connect tries again. */
		FAILED
	}

	/** What went wrong. */
	public enum Problem {
		NONE,
		/** Discord does not know the Client ID. */
		INVALID_ID,
		/** The player chose Cancel in Discord's window. */
		DENIED,
		/** Discord refused the Client Secret (or the ID). */
		BAD_SECRET,
		/** http://localhost is missing from the app's Redirects. */
		REDIRECT,
		/** Nothing chosen in Discord's window for a long time. */
		TIMEOUT,
		/** Discord's servers could not be reached. */
		NETWORK,
		/** Anything else; detail() has Discord's words. */
		OTHER
	}

	/** A notification from Discord: where (a channel's ID), who and what, the sender's picture, and whether it is private. */
	public record Note(String channelId, String title, String body, String iconUrl, boolean privateMessage) {
	}

	/** Discord's API (another in the game tests, with a fake Discord: read when used, so a test can set it). */
	private static String api() {
		return System.getProperty("v1zir.discord.api", "https://discord.com/api");
	}
	/** The address the app needs among its Redirects (Discord asks for one when the code is traded for tokens). */
	public static final String REDIRECT_URI = "http://localhost";
	/** What the app asks for: its link to the Discord app, the notifications, and the voice settings. */
	private static final String[] SCOPES = {"rpc", "rpc.notifications.read", "rpc.voice.read", "rpc.voice.write", "identify"};
	private static final long CALL_MS = 15_000L;
	/** How long Discord's Authorize window may wait for the player. */
	private static final long AUTHORIZE_MS = 180_000L;
	private static final int MAX_NOTES = 40;
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

	private static final Map<String, CompletableFuture<JsonObject>> PENDING = new ConcurrentHashMap<>();
	private static final ConcurrentLinkedQueue<Note> NOTES = new ConcurrentLinkedQueue<>();
	/** Channels' types as Discord told them (1 a direct message, 3 a group's), by ID. */
	private static final Map<String, Integer> CHANNEL_TYPES = new ConcurrentHashMap<>();
	private static final AtomicLong NONCE = new AtomicLong();
	private static final Object WAKE = new Object();

	private static volatile State state = State.OFF;
	private static volatile Problem problem = Problem.NONE;
	private static volatile String detail = "";
	private static volatile boolean wanted;
	/** Connect was clicked: Discord may show its Authorize window. */
	private static volatile boolean askNow;
	/** Disconnect was clicked: the link ends. */
	private static volatile boolean dropNow;
	@Nullable
	private static volatile Thread worker;
	@Nullable
	private static volatile DiscordIpc ipc;
	private static volatile String userId = "";
	private static volatile String userName = "";
	private static volatile String avatarUrl = "";
	private static volatile boolean muted;
	private static volatile boolean deafened;
	private static volatile String voiceChannelId = "";
	private static volatile String voiceChannel = "";
	/** Notifications received (all), for the game tests. */
	private static volatile int received;

	private DiscordLink() {
	}

	// ------------------------------------------------------------------ the game's side

	/** Each tick: on, the link is kept (found again when Discord comes back); off, it ends. */
	public static void tick(boolean on) {
		wanted = on;
		Thread running = worker;
		if (on && (running == null || !running.isAlive())) {
			Thread thread = new Thread(DiscordLink::run, "V1zir Discord");
			thread.setDaemon(true);
			thread.setPriority(Thread.NORM_PRIORITY - 1);
			worker = thread;
			thread.start();
		} else if (!on && running != null) {
			worker = null;
			running.interrupt();
			DiscordIpc open = ipc;
			if (open != null) open.close();
			state = State.OFF;
		}
	}

	/** Connect: the details are saved; Discord shows its Authorize window if the app is not allowed yet. */
	public static void connect() {
		problem = Problem.NONE;
		detail = "";
		askNow = true;
		dropNow = false;
		wake();
	}

	/** Disconnect: the tokens are forgotten and the link ends (Connect links again). */
	public static void disconnect() {
		DiscordConfig.forgetTokens(false);
		askNow = false;
		dropNow = true;
		DiscordIpc open = ipc;
		if (open != null) open.close();
		wake();
	}

	public static State state() {
		return state;
	}

	public static boolean connected() {
		return state == State.CONNECTED;
	}

	public static Problem problem() {
		return problem;
	}

	/** Discord's own words about what went wrong (may be empty). */
	public static String detail() {
		return detail;
	}

	/** The linked account's name as Discord shows it ("" until linked). */
	public static String userName() {
		return userName;
	}

	public static String userId() {
		return userId;
	}

	/** The linked account's picture ("" when it has none). */
	public static String avatarUrl() {
		return avatarUrl;
	}

	public static boolean muted() {
		return muted;
	}

	public static boolean deafened() {
		return deafened;
	}

	/** The voice channel the player is in ("" when in none). */
	public static String voiceChannel() {
		return voiceChannel;
	}

	public static boolean inVoice() {
		return !voiceChannelId.isEmpty();
	}

	public static int received() {
		return received;
	}

	/** The next notification that came, or null (the game's thread). */
	@Nullable
	public static Note poll() {
		return NOTES.poll();
	}

	/** Opens the conversation (its channel's ID) in the Discord app. */
	public static void openChannel(String channelId) {
		if (channelId == null || channelId.isEmpty() || !connected()) return;
		JsonObject args = new JsonObject();
		args.addProperty("channel_id", channelId);
		args.addProperty("timeout", 5);
		request("SELECT_TEXT_CHANNEL", args, null);
	}

	public static void setMuted(boolean on) {
		voice("mute", on);
		muted = on;
	}

	public static void setDeafened(boolean on) {
		voice("deaf", on);
		deafened = on;
	}

	/** Leaves the voice channel the player is in. */
	public static void leaveVoice() {
		if (!connected()) return;
		JsonObject args = new JsonObject();
		args.add("channel_id", null);
		request("SELECT_VOICE_CHANNEL", args, null);
	}

	private static void voice(String key, boolean on) {
		if (!connected()) return;
		JsonObject args = new JsonObject();
		args.addProperty(key, on);
		request("SET_VOICE_SETTINGS", args, null).thenAccept(DiscordLink::voiceSettings);
	}

	// ------------------------------------------------------------------ the link's thread

	private static void run() {
		while (wanted && !Thread.currentThread().isInterrupted()) {
			if (!DiscordConfig.ready()) {
				set(State.SETUP, Problem.NONE, "");
				idle(1_000L);
				continue;
			}
			if (dropNow || !askNow && !DiscordConfig.authorized() && DiscordConfig.refreshToken().isEmpty()) {
				// Not allowed yet (or let go): nothing to ask Discord until Connect.
				dropNow = false;
				if (state != State.FAILED) set(State.IDLE, Problem.NONE, "");
				idle(1_000L);
				continue;
			}
			DiscordIpc connection;
			try {
				connection = DiscordIpc.open();
			} catch (IOException e) {
				set(State.SEARCHING, Problem.NONE, "");
				idle(3_000L);
				continue;
			}
			ipc = connection;
			long retry = 2_000L;
			try {
				session(connection);
			} catch (Failure f) {
				set(State.FAILED, f.problem, f.getMessage());
				// Wrong details or no answer in Discord's window: not asked again by itself (Connect does).
				askNow = false;
				retry = f.problem == Problem.NETWORK ? 30_000L : Long.MAX_VALUE;
			} catch (IOException e) {
				// Discord closed (or restarted): found again. Let go on purpose (Disconnect): not looked for.
				if (!dropNow && state != State.FAILED) set(State.SEARCHING, Problem.NONE, "");
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			} catch (RuntimeException e) {
				V1zir.LOGGER.warn("Discord link failed", e);
				set(State.FAILED, Problem.OTHER, e.getClass().getSimpleName());
				retry = 30_000L;
			} finally {
				connection.close();
				ipc = null;
				for (CompletableFuture<JsonObject> reply : PENDING.values()) reply.completeExceptionally(new IOException("closed"));
				PENDING.clear();
				voiceChannelId = "";
				voiceChannel = "";
			}
			if (retry == Long.MAX_VALUE) {
				// Until Connect, or new details.
				int revision = DiscordConfig.revision();
				while (wanted && !askNow && DiscordConfig.revision() == revision && !Thread.currentThread().isInterrupted()) idle(1_000L);
			} else {
				idle(retry);
			}
		}
		if (worker == null || worker == Thread.currentThread()) state = State.OFF;
	}

	/** One connection to Discord: the handshake, logging in, the events wanted, then reading until it closes. */
	private static void session(DiscordIpc connection) throws IOException, InterruptedException, Failure {
		set(State.CONNECTING, Problem.NONE, "");
		int revision = DiscordConfig.revision();
		String clientId = DiscordConfig.clientId();
		JsonObject hello = new JsonObject();
		hello.addProperty("v", 1);
		hello.addProperty("client_id", clientId);
		connection.send(DiscordIpc.HANDSHAKE, hello.toString());
		DiscordIpc.Frame first = connection.read();
		if (first.op() == DiscordIpc.CLOSE) throw closed(first.json());
		JsonObject ready = parse(first.json());
		if (ready == null || !"READY".equals(text(ready, "evt"))) throw new IOException("Discord did not say it was ready");
		Thread reader = new Thread(() -> read(connection), "V1zir Discord reader");
		reader.setDaemon(true);
		reader.start();
		try {
			login(clientId);
			for (String event : new String[]{"NOTIFICATION_CREATE", "VOICE_SETTINGS_UPDATE", "VOICE_CHANNEL_SELECT"}) {
				try {
					call("SUBSCRIBE", new JsonObject(), event, CALL_MS);
				} catch (Failure f) {
					// An event the app may not have (a scope not given): the rest still works.
					V1zir.LOGGER.warn("Discord: no {} events ({})", event, f.getMessage());
				}
			}
			request("GET_VOICE_SETTINGS", null, null).thenAccept(DiscordLink::voiceSettings);
			request("GET_SELECTED_VOICE_CHANNEL", null, null).thenAccept(DiscordLink::voiceChannel);
			set(State.CONNECTED, Problem.NONE, "");
			askNow = false;
			V1zir.LOGGER.info("Discord linked through {}", connection.name());
			while (reader.isAlive() && !connection.closed()) {
				if (!wanted || dropNow || DiscordConfig.revision() != revision) return;
				Thread.sleep(200L);
			}
			throw new IOException("Discord closed the connection");
		} finally {
			reader.interrupt();
			connection.close();
		}
	}

	/** Logs in with the tokens kept, a refreshed one, or (allowed or asked for) Discord's Authorize window. */
	private static void login(String clientId) throws IOException, InterruptedException, Failure {
		String token = DiscordConfig.accessToken();
		long expires = DiscordConfig.expiresAt();
		long now = System.currentTimeMillis();
		if (!token.isEmpty() && (expires == 0L || expires - now > 60_000L) && authenticate(token)) return;
		String refresh = DiscordConfig.refreshToken();
		if (!refresh.isEmpty()) {
			Tokens fresh = null;
			try {
				fresh = trade("grant_type", "refresh_token", "refresh_token", refresh);
			} catch (Failure f) {
				if (f.problem == Problem.NETWORK) throw f;
				// Refused (taken back in Discord's settings): asked anew below.
			}
			if (fresh != null) {
				DiscordConfig.setTokens(fresh.access, fresh.refresh, fresh.expiresIn);
				if (authenticate(fresh.access)) return;
			}
			DiscordConfig.forgetTokens(true);
		}
		if (!askNow && !DiscordConfig.authorized()) throw new IOException("Not allowed in Discord yet");
		set(State.AUTHORIZING, Problem.NONE, "");
		JsonObject args = new JsonObject();
		args.addProperty("client_id", clientId);
		JsonArray scopes = new JsonArray();
		for (String scope : SCOPES) scopes.add(scope);
		args.add("scopes", scopes);
		JsonObject granted;
		try {
			granted = call("AUTHORIZE", args, null, AUTHORIZE_MS);
		} catch (Failure f) {
			// Cancel in Discord's window: not asked again by itself.
			if (f.problem == Problem.DENIED) DiscordConfig.forgetTokens(false);
			throw f;
		}
		String code = granted != null ? text(granted, "code") : "";
		if (code.isEmpty()) throw new Failure(Problem.OTHER, "Discord gave no code");
		set(State.CONNECTING, Problem.NONE, "");
		Tokens tokens = trade("grant_type", "authorization_code", "code", code, "redirect_uri", REDIRECT_URI);
		DiscordConfig.setTokens(tokens.access, tokens.refresh, tokens.expiresIn);
		if (!authenticate(tokens.access)) throw new Failure(Problem.OTHER, "Discord did not take its own token");
	}

	/** Logs in with a token: true when Discord took it (and then who the player is is known). */
	private static boolean authenticate(String token) throws IOException, InterruptedException {
		JsonObject args = new JsonObject();
		args.addProperty("access_token", token);
		JsonObject data;
		try {
			data = call("AUTHENTICATE", args, null, CALL_MS);
		} catch (Failure f) {
			return false;
		}
		JsonObject user = data != null ? object(data, "user") : null;
		if (user != null) {
			userId = text(user, "id");
			String global = text(user, "global_name");
			userName = !global.isEmpty() ? global : text(user, "username");
			String avatar = text(user, "avatar");
			avatarUrl = avatar.isEmpty() || userId.isEmpty() ? "" : "https://cdn.discordapp.com/avatars/" + userId + "/" + avatar + ".png?size=64";
		}
		return true;
	}

	/** Trades a code (or a refresh token) for tokens at Discord's OAuth2 endpoint, with the app's details. */
	private static Tokens trade(String... fields) throws Failure, InterruptedException {
		StringBuilder form = new StringBuilder();
		append(form, "client_id", DiscordConfig.clientId());
		append(form, "client_secret", DiscordConfig.clientSecret());
		for (int i = 0; i + 1 < fields.length; i += 2) append(form, fields[i], fields[i + 1]);
		HttpRequest request = HttpRequest.newBuilder(URI.create(api() + "/oauth2/token"))
			.timeout(Duration.ofSeconds(20))
			.header("Content-Type", "application/x-www-form-urlencoded")
			.header("Accept", "application/json")
			.header("User-Agent", "AestheticVisuals (Minecraft mod)")
			.POST(HttpRequest.BodyPublishers.ofString(form.toString()))
			.build();
		HttpResponse<String> response;
		try {
			response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
		} catch (IOException e) {
			throw new Failure(Problem.NETWORK, e.getClass().getSimpleName());
		}
		JsonObject body = parse(response.body());
		if (response.statusCode() / 100 == 2 && body != null && !text(body, "access_token").isEmpty()) {
			long expiresIn = body.has("expires_in") && body.get("expires_in").isJsonPrimitive() ? body.get("expires_in").getAsLong() : 0L;
			return new Tokens(text(body, "access_token"), text(body, "refresh_token"), expiresIn);
		}
		String error = body != null ? text(body, "error") : "";
		String description = body != null ? text(body, "error_description") : "";
		String words = (error + (description.isEmpty() ? "" : ": " + description)).trim();
		if (words.isEmpty()) words = "HTTP " + response.statusCode();
		if (description.toLowerCase(Locale.ROOT).contains("redirect")) throw new Failure(Problem.REDIRECT, words);
		if ("invalid_client".equals(error) || response.statusCode() == 401) throw new Failure(Problem.BAD_SECRET, words);
		throw new Failure(Problem.OTHER, words);
	}

	private static void append(StringBuilder form, String key, String value) {
		if (!form.isEmpty()) form.append('&');
		form.append(URLEncoder.encode(key, StandardCharsets.UTF_8)).append('=').append(URLEncoder.encode(value, StandardCharsets.UTF_8));
	}

	private record Tokens(String access, String refresh, long expiresIn) {
	}

	// ------------------------------------------------------------------ messages

	/** Asks Discord something and waits for the answer (the link's thread). */
	@Nullable
	private static JsonObject call(String command, @Nullable JsonObject args, @Nullable String event, long timeout)
		throws IOException, InterruptedException, Failure {
		CompletableFuture<JsonObject> reply = request(command, args, event);
		try {
			return reply.get(timeout, TimeUnit.MILLISECONDS);
		} catch (ExecutionException e) {
			Throwable cause = e.getCause();
			if (cause instanceof Failure f) throw f;
			if (cause instanceof IOException io) throw io;
			throw new IOException(cause);
		} catch (TimeoutException e) {
			reply.cancel(false);
			throw new Failure(Problem.TIMEOUT, command);
		}
	}

	/** Asks Discord something; the answer completes the future (Discord's data, null when it has none). Any thread. */
	private static CompletableFuture<JsonObject> request(String command, @Nullable JsonObject args, @Nullable String event) {
		CompletableFuture<JsonObject> reply = new CompletableFuture<>();
		DiscordIpc connection = ipc;
		if (connection == null) {
			reply.completeExceptionally(new IOException("Not connected"));
			return reply;
		}
		String nonce = Long.toString(NONCE.incrementAndGet());
		JsonObject message = new JsonObject();
		message.addProperty("cmd", command);
		message.add("args", args != null ? args : new JsonObject());
		if (event != null) message.addProperty("evt", event);
		message.addProperty("nonce", nonce);
		PENDING.put(nonce, reply);
		reply.whenComplete((data, error) -> PENDING.remove(nonce));
		try {
			connection.send(DiscordIpc.FRAME, message.toString());
		} catch (IOException e) {
			reply.completeExceptionally(e);
		}
		return reply;
	}

	/** The reading thread: Discord's answers to their questions, its events to theirs. */
	private static void read(DiscordIpc connection) {
		try {
			while (!Thread.currentThread().isInterrupted()) {
				DiscordIpc.Frame frame = connection.read();
				switch (frame.op()) {
					case DiscordIpc.FRAME -> handle(parse(frame.json()));
					case DiscordIpc.PING -> connection.send(DiscordIpc.PONG, frame.json());
					case DiscordIpc.CLOSE -> {
						Failure why = closed(frame.json());
						if (why.problem != Problem.OTHER) set(State.FAILED, why.problem, why.getMessage());
						connection.close();
						return;
					}
					default -> {
						// PONG and anything newer: nothing to do.
					}
				}
			}
		} catch (IOException e) {
			connection.close();
		}
	}

	private static void handle(@Nullable JsonObject message) {
		if (message == null) return;
		String event = text(message, "evt");
		JsonObject data = object(message, "data");
		String nonce = text(message, "nonce");
		if (!nonce.isEmpty()) {
			CompletableFuture<JsonObject> reply = PENDING.get(nonce);
			if (reply != null) {
				if ("ERROR".equals(event)) reply.completeExceptionally(error(text(message, "cmd"), data));
				else reply.complete(data);
				return;
			}
		}
		if (!"DISPATCH".equals(text(message, "cmd")) || data == null) return;
		switch (event) {
			case "NOTIFICATION_CREATE" -> note(data);
			case "VOICE_SETTINGS_UPDATE" -> voiceSettings(data);
			case "VOICE_CHANNEL_SELECT" -> {
				String id = text(data, "channel_id");
				voiceChannelId = id;
				if (id.isEmpty()) voiceChannel = "";
				else request("GET_SELECTED_VOICE_CHANNEL", null, null).thenAccept(DiscordLink::voiceChannel);
			}
			default -> {
				// Not subscribed to anything else.
			}
		}
	}

	/** A notification: queued once it is known whether it came in private (its channel asked about the first time). */
	private static void note(JsonObject data) {
		String channelId = text(data, "channel_id");
		String title = text(data, "title");
		String body = text(data, "body");
		String icon = text(data, "icon_url");
		received++;
		Integer type = CHANNEL_TYPES.get(channelId);
		if (type != null || channelId.isEmpty()) {
			queue(new Note(channelId, title, body, icon, type != null ? isPrivate(type) : !title.contains("(#")));
			return;
		}
		JsonObject args = new JsonObject();
		args.addProperty("channel_id", channelId);
		request("GET_CHANNEL", args, null).whenComplete((channel, error) -> {
			boolean known = channel != null && channel.has("type") && channel.get("type").isJsonPrimitive();
			if (known) CHANNEL_TYPES.put(channelId, channel.get("type").getAsInt());
			// Unknown: a server's notification says where in its title ("name (#channel, server)").
			boolean isPrivate = known ? isPrivate(channel.get("type").getAsInt()) : !title.contains("(#");
			queue(new Note(channelId, title, body, icon, isPrivate));
		});
	}

	private static boolean isPrivate(int channelType) {
		return channelType == 1 || channelType == 3;
	}

	private static void queue(Note note) {
		NOTES.add(note);
		while (NOTES.size() > MAX_NOTES) NOTES.poll();
	}

	private static void voiceSettings(@Nullable JsonObject data) {
		if (data == null) return;
		if (data.has("mute") && data.get("mute").isJsonPrimitive()) muted = data.get("mute").getAsBoolean();
		if (data.has("deaf") && data.get("deaf").isJsonPrimitive()) deafened = data.get("deaf").getAsBoolean();
	}

	private static void voiceChannel(@Nullable JsonObject channel) {
		if (channel == null) {
			voiceChannelId = "";
			voiceChannel = "";
			return;
		}
		voiceChannelId = text(channel, "id");
		voiceChannel = text(channel, "name");
	}

	// ------------------------------------------------------------------ helpers

	/** Why Discord closed the connection (its CLOSE message: a code and words). */
	private static Failure closed(String json) {
		JsonObject why = parse(json);
		int code = why != null && why.has("code") && why.get("code").isJsonPrimitive() ? why.get("code").getAsInt() : 0;
		String words = why != null ? text(why, "message") : "";
		if (code == 4000) return new Failure(Problem.INVALID_ID, words);
		return new Failure(Problem.OTHER, words.isEmpty() ? "closed (" + code + ")" : words);
	}

	/** An error Discord answered a question with. */
	private static Failure error(String command, @Nullable JsonObject data) {
		String words = data != null ? text(data, "message") : "";
		int code = data != null && data.has("code") && data.get("code").isJsonPrimitive() ? data.get("code").getAsInt() : 0;
		String lower = words.toLowerCase(Locale.ROOT);
		if ("AUTHORIZE".equals(command) && (lower.contains("access_denied") || lower.contains("cancel"))) return new Failure(Problem.DENIED, words);
		if (code == 4000 || lower.contains("invalid client")) return new Failure(Problem.INVALID_ID, words);
		return new Failure(Problem.OTHER, words.isEmpty() ? command + " failed (" + code + ")" : words);
	}

	private static void set(State newState, Problem newProblem, String newDetail) {
		state = newState;
		problem = newProblem;
		detail = newDetail == null ? "" : newDetail;
	}

	private static void idle(long millis) {
		synchronized (WAKE) {
			try {
				WAKE.wait(Math.max(1L, millis));
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

	private static void wake() {
		synchronized (WAKE) {
			WAKE.notifyAll();
		}
	}

	@Nullable
	private static JsonObject parse(String json) {
		try {
			JsonElement element = JsonParser.parseString(json);
			return element.isJsonObject() ? element.getAsJsonObject() : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	@Nullable
	private static JsonObject object(JsonObject o, String key) {
		return o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : null;
	}

	private static String text(JsonObject o, String key) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : "";
	}

	/** Something that stops the link until the player acts (or, for the network, a while). */
	static final class Failure extends Exception {
		final Problem problem;

		Failure(Problem problem, String words) {
			super(words, null, false, false);
			this.problem = problem;
		}
	}
}
