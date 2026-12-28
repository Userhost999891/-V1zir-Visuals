package dev.v1zir.visuals.discord;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Discord Rich Presence: what the player does shows on their Discord profile ("Playing Aesthetic Visuals", in the menu
 * or on which server, for how long, with the mod's logo), the way Discord's own SDK and other clients do it. It goes
 * through the Discord app on this computer (DiscordIpc: a named pipe on Windows, a socket elsewhere) as the mod's
 * Discord application, known by its ID alone: that ID is public (Discord shows it to everyone who sees the presence),
 * so there is no bot, no token, no secret and no login. Discord clears the presence by itself when the game closes.
 * Nothing here goes over the internet; it needs no Minecraft (the Discord module tells it what to show), so the Windows
 * check runs it against a fake Discord (.github/discord/DiscordPresenceCheck.java).
 */
public final class DiscordPresence {
	/** At least this long between two updates (Discord takes about five each twenty seconds). */
	private static final long MIN_GAP_MS = 4000L;
	/** How long Discord has to answer the handshake. */
	private static final long READY_WAIT_MS = 10_000L;
	/** How often Discord is looked for while it does not run, and again after a lost connection. */
	private static final long NOT_RUNNING_MS = 10_000L;
	private static final long AGAIN_MS = 5000L;
	/** After Discord refused the application (a wrong ID): only rarely again, it will not change by itself. */
	private static final long REFUSED_MS = 120_000L;
	/** How often the connection looks at what came and what to send. */
	private static final long STEP_MS = 250L;
	/** Switched off: how long Discord has to answer the cleared presence before the connection closes. */
	private static final long CLEAR_WAIT_MS = 1000L;
	/** Discord's texts are 2 to 128 characters long; one shorter or longer refuses the whole presence. */
	private static final int MIN_TEXT = 2;
	private static final int MAX_TEXT = 128;
	private static final Pattern ID = Pattern.compile("\\d{17,20}");
	private static final Pattern EVT = Pattern.compile("\"evt\"\\s*:\\s*\"([A-Z_]+)\"");
	private static final Pattern CODE = Pattern.compile("\"code\"\\s*:\\s*(\\d+)");
	private static final Pattern MESSAGE = Pattern.compile("\"message\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
	private static final Pattern GLOBAL_NAME = Pattern.compile("\"global_name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
	private static final Pattern USERNAME = Pattern.compile("\"username\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
	/** What the reading thread hands over when the connection ended. */
	private static final DiscordIpc.Frame ENDED = new DiscordIpc.Frame(-1, "");

	private static final Object LOCK = new Object();
	private static volatile State state = State.OFF;
	private static volatile String detail = "";
	private static volatile String user = "";
	/** What to show (null: nothing, the presence cleared). */
	@Nullable
	private static volatile Activity wanted;
	/** Each start and stop: a connection of an older one ends. */
	private static volatile int generation;
	private static boolean on;
	private static String applicationId = "";
	private static long nonce;

	private DiscordPresence() {
	}

	/** Where the presence is. */
	public enum State {
		/** Not shown (switched off). */
		OFF,
		/** No application ID set (discord-presence.properties), or not one. */
		NO_APP,
		/** The Discord app does not run on this computer (looked for again every few seconds). */
		NO_DISCORD,
		/** Connected, waiting for Discord to accept. */
		CONNECTING,
		/** Discord shows it on the profile. */
		SHOWING,
		/** Discord refused the application (detail says why: a wrong ID). */
		REFUSED,
		/** Something else went wrong (detail says what); tried again after a while. */
		FAILED
	}

	/**
	 * What shows on the profile: two lines (details, state; either may be empty), since when (Unix seconds; 0 for no
	 * time), and the big picture (an Art Asset's name in the application, its hover text).
	 */
	public record Activity(String details, String state, long start, String largeImage, String largeText) {
	}

	/**
	 * Shows the presence while on is true (each tick), with this application, and clears it when off. A new application
	 * ID starts again.
	 */
	public static void tick(boolean on, String applicationId) {
		String id = applicationId == null ? "" : applicationId.strip();
		synchronized (LOCK) {
			if (on == DiscordPresence.on && id.equals(DiscordPresence.applicationId)) return;
			DiscordPresence.on = on;
			DiscordPresence.applicationId = id;
			int mine = ++generation;
			detail = "";
			user = "";
			if (!on) {
				state = State.OFF;
				return;
			}
			if (!ID.matcher(id).matches()) {
				state = State.NO_APP;
				detail = id.isEmpty() ? "" : "not an application ID: " + id;
				return;
			}
			state = State.CONNECTING;
			Thread thread = new Thread(() -> run(mine, id), "V1zir Discord presence");
			thread.setDaemon(true);
			thread.setPriority(Thread.MIN_PRIORITY);
			thread.start();
		}
	}

	/** What to show from now on (null clears it); sent when it changed, at most every few seconds. */
	public static void show(@Nullable Activity activity) {
		wanted = activity;
	}

	public static State state() {
		return state;
	}

	/** What went wrong, for REFUSED, FAILED and NO_APP ("" otherwise). */
	public static String detail() {
		return detail;
	}

	/** The Discord user it shows on (their display name), once Discord accepted; "" before. */
	public static String user() {
		return user;
	}

	/** Whether the presence shows on the player's profile now. */
	public static boolean showing() {
		return state == State.SHOWING;
	}

	/** The connection's state, while it is the current one (a stopped one no longer changes what shows). */
	private static void set(int mine, State to, String why) {
		synchronized (LOCK) {
			if (generation != mine) return;
			state = to;
			detail = why;
			if (to != State.SHOWING) user = "";
		}
	}

	private static void setUser(int mine, String name) {
		synchronized (LOCK) {
			if (generation == mine) user = name;
		}
	}

	private static void run(int mine, String id) {
		while (generation == mine) {
			long wait = NOT_RUNNING_MS;
			DiscordIpc ipc;
			try {
				ipc = DiscordIpc.open();
			} catch (IOException | RuntimeException e) {
				set(mine, State.NO_DISCORD, "");
				ipc = null;
			}
			if (ipc != null) {
				try {
					wait = session(mine, id, ipc);
				} catch (IOException e) {
					set(mine, State.FAILED, words(e));
					wait = AGAIN_MS;
				} catch (InterruptedException e) {
					break;
				} catch (RuntimeException e) {
					set(mine, State.FAILED, words(e));
					wait = AGAIN_MS;
				} finally {
					ipc.close();
				}
				setUser(mine, "");
			}
			if (!sleep(mine, wait)) break;
		}
	}

	/**
	 * One connection, from the handshake until Discord goes, the application is refused or the presence is switched off;
	 * how long to wait before the next.
	 */
	private static long session(int mine, String id, DiscordIpc ipc) throws IOException, InterruptedException {
		set(mine, State.CONNECTING, "");
		BlockingQueue<DiscordIpc.Frame> in = new LinkedBlockingQueue<>();
		Thread reader = new Thread(() -> {
			try {
				while (true) in.put(ipc.read());
			} catch (IOException | InterruptedException | RuntimeException e) {
				in.offer(ENDED);
			}
		}, "V1zir Discord presence reader");
		reader.setDaemon(true);
		reader.start();
		ipc.send(DiscordIpc.HANDSHAKE, "{\"v\":1,\"client_id\":" + quote(id) + "}");
		DiscordIpc.Frame first = in.poll(READY_WAIT_MS, TimeUnit.MILLISECONDS);
		if (first == null) {
			set(mine, State.FAILED, "Discord did not answer");
			return AGAIN_MS;
		}
		if (first == ENDED || first.op() == DiscordIpc.CLOSE) {
			// Discord answers a wrong application ID by closing: 4000 "Invalid Client ID".
			set(mine, State.REFUSED, first == ENDED ? "closed" : refusal(first.json()));
			return REFUSED_MS;
		}
		if (!"READY".equals(event(first.json()))) {
			set(mine, State.FAILED, "unexpected answer: " + shorten(first.json(), 80));
			return AGAIN_MS;
		}
		setUser(mine, name(first.json()));
		set(mine, State.SHOWING, "");
		Activity sent = null;
		boolean anySent = false;
		long sentAt = 0;
		while (true) {
			DiscordIpc.Frame frame = in.poll(STEP_MS, TimeUnit.MILLISECONDS);
			if (frame != null) {
				if (frame == ENDED) {
					// Discord went (closed or restarting): said at once, and looked for again in a few seconds.
					set(mine, State.NO_DISCORD, "");
					return AGAIN_MS;
				}
				if (frame.op() == DiscordIpc.PING) {
					ipc.send(DiscordIpc.PONG, frame.json());
				} else if (frame.op() == DiscordIpc.CLOSE) {
					set(mine, State.REFUSED, refusal(frame.json()));
					return REFUSED_MS;
				} else if ("ERROR".equals(event(frame.json()))) {
					// The presence itself refused (a text too short or long): shown, the connection kept.
					set(mine, State.FAILED, refusal(frame.json()));
				} else if (state == State.FAILED) {
					set(mine, State.SHOWING, "");
				}
			}
			if (generation != mine) {
				// Switched off: cleared at once, not when the game closes, and Discord's answer awaited (it got it).
				ipc.send(DiscordIpc.FRAME, activityFrame(null));
				in.poll(CLEAR_WAIT_MS, TimeUnit.MILLISECONDS);
				return 0;
			}
			Activity want = wanted;
			long now = System.currentTimeMillis();
			if ((!anySent || !Objects.equals(want, sent)) && now - sentAt >= MIN_GAP_MS) {
				ipc.send(DiscordIpc.FRAME, activityFrame(want));
				sent = want;
				anySent = true;
				sentAt = now;
			}
		}
	}

	/**
	 * Whether a server's address is a name anyone may see on a profile (play.example.com), not an IP address (often a
	 * friend's home), this computer, or a name only this network knows (no dot, .local, .lan, .home, .internal).
	 */
	public static boolean publicName(String address) {
		String host = address.strip().toLowerCase(Locale.ROOT);
		int colon = host.indexOf(':');
		if (colon >= 0) {
			// Two colons: an IPv6 address; one: a name and its port.
			if (host.indexOf(':', colon + 1) >= 0) return false;
			host = host.substring(0, colon);
		}
		if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
		if (host.isEmpty() || host.startsWith("[") || host.indexOf('.') < 0) return false;
		for (String local : new String[]{".local", ".lan", ".home", ".internal", ".localhost", ".localdomain"}) {
			if (host.endsWith(local)) return false;
		}
		// An IP address, also one inside a name (1.2.3.4.nip.io).
		return !host.matches("[0-9.]+") && !host.matches("(?:.*\\.)?\\d{1,3}(?:\\.\\d{1,3}){3}(?:\\..*)?");
	}

	/** The SET_ACTIVITY message for this presence (null clears it). */
	static String activityFrame(@Nullable Activity activity) {
		StringBuilder out = new StringBuilder("{\"cmd\":\"SET_ACTIVITY\",\"args\":{\"pid\":").append(ProcessHandle.current().pid());
		if (activity != null) {
			out.append(",\"activity\":{");
			boolean comma = false;
			comma = field(out, comma, "details", activity.details());
			comma = field(out, comma, "state", activity.state());
			if (activity.start() > 0) {
				if (comma) out.append(',');
				out.append("\"timestamps\":{\"start\":").append(activity.start()).append('}');
				comma = true;
			}
			String image = text(activity.largeImage());
			if (!image.isEmpty()) {
				if (comma) out.append(',');
				out.append("\"assets\":{\"large_image\":").append(quote(image));
				String hover = text(activity.largeText());
				if (!hover.isEmpty()) out.append(",\"large_text\":").append(quote(hover));
				out.append('}');
				comma = true;
			}
			if (comma) out.append(',');
			out.append("\"instance\":false}");
		}
		synchronized (LOCK) {
			nonce++;
			return out.append("},\"nonce\":\"").append(nonce).append("\"}").toString();
		}
	}

	private static boolean field(StringBuilder out, boolean comma, String key, String value) {
		String text = text(value);
		if (text.isEmpty()) return comma;
		if (comma) out.append(',');
		out.append('"').append(key).append("\":").append(quote(text));
		return true;
	}

	/** A text as Discord takes it: trimmed, cut to its length, and none at all when shorter than it allows. */
	static String text(@Nullable String value) {
		if (value == null) return "";
		String text = value.strip();
		// Counted as Discord counts (UTF-16 units, as JavaScript does).
		if (text.length() < MIN_TEXT) return "";
		if (text.length() > MAX_TEXT) {
			int end = MAX_TEXT - 1;
			if (Character.isHighSurrogate(text.charAt(end - 1))) end--;
			text = text.substring(0, end) + "…";
		}
		return text;
	}

	/** A JSON string. */
	static String quote(String value) {
		StringBuilder out = new StringBuilder(value.length() + 2).append('"');
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			switch (c) {
				case '"' -> out.append("\\\"");
				case '\\' -> out.append("\\\\");
				case '\n' -> out.append("\\n");
				case '\r' -> out.append("\\r");
				case '\t' -> out.append("\\t");
				default -> {
					if (c < 0x20 || c == 0x2028 || c == 0x2029) out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
					else out.append(c);
				}
			}
		}
		return out.append('"').toString();
	}

	/** A JSON string's text back (the escapes Discord uses). */
	static String unquote(String value) {
		StringBuilder out = new StringBuilder(value.length());
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (c != '\\' || i + 1 >= value.length()) {
				out.append(c);
				continue;
			}
			char next = value.charAt(++i);
			switch (next) {
				case 'n' -> out.append('\n');
				case 'r' -> out.append('\r');
				case 't' -> out.append('\t');
				case 'b' -> out.append('\b');
				case 'f' -> out.append('\f');
				case 'u' -> {
					if (i + 4 < value.length()) {
						try {
							out.append((char) Integer.parseInt(value.substring(i + 1, i + 5), 16));
							i += 4;
						} catch (NumberFormatException e) {
							out.append("\\u");
						}
					} else {
						out.append("\\u");
					}
				}
				default -> out.append(next);
			}
		}
		return out.toString();
	}

	@Nullable
	private static String event(String json) {
		Matcher m = EVT.matcher(json);
		return m.find() ? m.group(1) : null;
	}

	/** Discord's reason in a closing or error message ("4000 Invalid Client ID"). */
	static String refusal(String json) {
		Matcher code = CODE.matcher(json);
		Matcher message = MESSAGE.matcher(json);
		String words = message.find() ? unquote(message.group(1)) : "";
		String number = code.find() ? code.group(1) : "";
		String out = (number + " " + words).strip();
		return out.isEmpty() ? shorten(json, 80) : out;
	}

	/** The user's display name from Discord's READY (their username without one). */
	static String name(String json) {
		Matcher global = GLOBAL_NAME.matcher(json);
		if (global.find()) {
			String found = unquote(global.group(1)).strip();
			if (!found.isEmpty()) return found;
		}
		Matcher username = USERNAME.matcher(json);
		return username.find() ? unquote(username.group(1)).strip() : "";
	}

	private static String shorten(String text, int max) {
		return text.length() <= max ? text : text.substring(0, max) + "…";
	}

	private static String words(Exception e) {
		return e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
	}

	/** Waits, a little at a time so that a stop ends it soon; false once stopped. */
	private static boolean sleep(int mine, long millis) {
		long until = System.currentTimeMillis() + millis;
		while (generation == mine) {
			long left = until - System.currentTimeMillis();
			if (left <= 0) return true;
			try {
				Thread.sleep(Math.min(left, 500L));
			} catch (InterruptedException e) {
				return false;
			}
		}
		return false;
	}
}
