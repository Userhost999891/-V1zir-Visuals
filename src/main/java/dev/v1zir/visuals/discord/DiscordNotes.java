package dev.v1zir.visuals.discord;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;
import com.sun.jna.ptr.PointerByReference;
import org.jetbrains.annotations.Nullable;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Discord's messages from the Discord app on this PC, without a bot, a token or anything to set up: the Discord app
 * shows each new message as a Windows notification, and Windows keeps those in its notification list (a small SQLite
 * file in the player's own AppData, wpndatabase.db). This reads only Discord's from it, about once a second, with
 * Windows' own SQLite (winsqlite3.dll, Windows 10 and 11) and only reading, and gives each new one as a Note: who wrote
 * (and where, for a server), the text, and the sender's picture (Discord saves it next to its notification). Nothing is
 * written to the list and nothing leaves the PC. While Windows holds the list so that it cannot be read in place, a
 * copy of it is read instead, made in the temporary folder only when the list changed and deleted again right after.
 * Windows only.
 */
public final class DiscordNotes {
	/** How often the list is read, and how often again after it could not be. */
	private static final long POLL_MS = 1000L;
	private static final long RETRY_MS = 5000L;
	/** How often the Discord app is looked for among the programs running, and Windows' switches are read. */
	private static final long LOOK_MS = 5000L;
	/** While a copy is read: a new one at least this often, even when the list looks unchanged; the list itself tried again. */
	private static final long COPY_ANYWAY_MS = 20_000L;
	private static final long LIVE_AGAIN_MS = 300_000L;
	/** A notification's picture larger than this is not read. */
	private static final long MAX_PICTURE = 2L * 1024L * 1024L;
	/** Notes not taken yet past this many are dropped (the oldest first): nobody is taking them. */
	private static final int MAX_WAITING = 64;
	/** Discord's apps in Windows' list (com.squirrel.Discord.Discord, its PTB and Canary), as SQL's LIKE matches them. */
	private static final String DISCORD = "%discord%";
	private static final String[] PROGRAMS = {"discord.exe", "discordptb.exe", "discordcanary.exe"};
	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");

	private static final int SQLITE_OK = 0;
	private static final int SQLITE_ROW = 100;
	private static final int SQLITE_DONE = 101;
	private static final int SQLITE_NULL = 5;
	private static final int SQLITE_OPEN_READONLY = 0x1;
	private static final int SQLITE_OPEN_READWRITE = 0x2;
	/** SQLite copies a text bound with this (the bytes JNA hands over are gone after the call): -1 as a whole 64-bit pointer. */
	private static final Pointer SQLITE_TRANSIENT = Pointer.createConstant(-1L);

	private static final ConcurrentLinkedQueue<Note> NOTES = new ConcurrentLinkedQueue<>();
	private static final Object LOCK = new Object();
	private static volatile State state = State.OFF;
	private static volatile String detail = "";
	private static volatile boolean appRunning;
	private static volatile boolean fromCopy;
	/** Each start and stop: a reader of an older one ends. */
	private static volatile int generation;
	private static boolean wanted;
	/** The list read and whose notifications (the Windows check points them at its own; null: the player's). */
	@Nullable
	private static volatile Path source;
	private static volatile String app = DISCORD;
	@Nullable
	private static Sqlite sqlite;
	private static String sqliteProblem = "";
	private static boolean sqliteLoaded;

	private DiscordNotes() {
	}

	/** Where the reading is. */
	public enum State {
		/** Not reading (the Discord module is off). */
		OFF,
		/** Not Windows, or Windows without its SQLite (older than Windows 10). */
		UNSUPPORTED,
		/** Looking at the list for the first time. */
		STARTING,
		/** Windows has no notification list (no app ever showed a notification here). */
		NO_LIST,
		/** The list is read, but Discord never showed a notification on this PC: its desktop notifications are off. */
		WAITING,
		/** Windows has Discord's notifications (or every app's) switched off. */
		BLOCKED,
		/** Discord's notifications are read as they come. */
		READING,
		/** The list could not be read (detail says why); tried again every few seconds. */
		FAILED
	}

	/**
	 * One of Discord's notifications: its title (who wrote; for a server also where, as "Name (#channel, Server)"), its
	 * text, whether it is a private message (a direct or group one, not a server's), and the sender's picture: the PNG
	 * Discord saved for its notification, or an address on Discord's picture servers ("" for neither).
	 */
	public record Note(String title, String body, boolean privateMessage, @Nullable byte[] picture, String pictureUrl) {
	}

	/** Windows' SQLite, the part of it read with (the one way of calling of 64-bit Windows, on x64 and ARM). */
	private interface Sqlite extends Library {
		int sqlite3_open_v2(byte[] filename, PointerByReference db, int flags, @Nullable Pointer vfs);

		int sqlite3_close_v2(Pointer db);

		int sqlite3_busy_timeout(Pointer db, int milliseconds);

		int sqlite3_prepare_v2(Pointer db, byte[] sql, int bytes, PointerByReference statement, @Nullable Pointer tail);

		int sqlite3_bind_int64(Pointer statement, int index, long value);

		int sqlite3_bind_text(Pointer statement, int index, byte[] text, int bytes, Pointer destructor);

		int sqlite3_step(Pointer statement);

		int sqlite3_column_type(Pointer statement, int column);

		long sqlite3_column_int64(Pointer statement, int column);

		Pointer sqlite3_column_blob(Pointer statement, int column);

		Pointer sqlite3_column_text(Pointer statement, int column);

		int sqlite3_column_bytes(Pointer statement, int column);

		int sqlite3_finalize(Pointer statement);

		Pointer sqlite3_errmsg(Pointer db);
	}

	/** Reads while on is true (the Discord module, each tick), and stops when it is not. */
	public static void tick(boolean on) {
		synchronized (LOCK) {
			if (on == wanted) return;
			wanted = on;
			int mine = ++generation;
			NOTES.clear();
			appRunning = false;
			fromCopy = false;
			detail = "";
			if (!on) {
				state = State.OFF;
				return;
			}
			if (!WINDOWS) {
				state = State.UNSUPPORTED;
				detail = "Windows only";
				return;
			}
			state = State.STARTING;
			Thread thread = new Thread(() -> run(mine), "V1zir Discord notes");
			thread.setDaemon(true);
			thread.setPriority(Thread.MIN_PRIORITY);
			thread.start();
		}
	}

	/** The next new notification, or null. */
	@Nullable
	public static Note poll() {
		return NOTES.poll();
	}

	public static State state() {
		return state;
	}

	/** What went wrong, for FAILED and UNSUPPORTED ("" otherwise). */
	public static String detail() {
		return detail;
	}

	/** Whether the Discord app (its stable, PTB or Canary build) is running on this PC. */
	public static boolean appRunning() {
		return appRunning;
	}

	/** Whether Discord's messages come now: the list is read, Discord shows notifications, and it is running. */
	public static boolean working() {
		return state == State.READING && appRunning;
	}

	/** Whether a copy of the list is read (Windows holds the list itself). */
	public static boolean fromCopy() {
		return fromCopy;
	}

	/**
	 * Reads another list, and another app's notifications (a SQL LIKE pattern), from the next start on: for the Windows
	 * check (.github/discord/DiscordNotesCheck.java). Null and null go back to the player's list and Discord.
	 */
	public static void source(@Nullable Path list, @Nullable String appPattern) {
		source = list;
		app = appPattern == null || appPattern.isBlank() ? DISCORD : appPattern;
	}

	/** Windows' notification list of this player. */
	public static Path list() {
		Path chosen = source;
		if (chosen != null) return chosen;
		String local = System.getenv("LOCALAPPDATA");
		Path base = local != null && !local.isBlank() ? Path.of(local) : Path.of(System.getProperty("user.home"), "AppData", "Local");
		return base.resolve("Microsoft").resolve("Windows").resolve("Notifications").resolve("wpndatabase.db");
	}

	@Nullable
	private static synchronized Sqlite sqlite() {
		if (!sqliteLoaded) {
			sqliteLoaded = true;
			try {
				sqlite = Native.load("winsqlite3", Sqlite.class);
			} catch (Throwable e) {
				sqlite = null;
				sqliteProblem = "winsqlite3.dll: " + e.getClass().getSimpleName();
			}
		}
		return sqlite;
	}

	private static void run(int mine) {
		Reader reader = new Reader(mine);
		try {
			while (generation == mine) {
				long wait;
				try {
					wait = reader.read();
				} catch (RuntimeException | LinkageError e) {
					reader.set(State.FAILED, e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage()));
					wait = RETRY_MS;
				}
				if (generation != mine) break;
				try {
					Thread.sleep(wait);
				} catch (InterruptedException e) {
					break;
				}
			}
		} finally {
			reader.close();
		}
	}

	/** One reading run (from a start to its stop): where it got to in the list, and its copy of the list. */
	private static final class Reader {
		private final int mine;
		private boolean started;
		/** The newest notification gone through: its arrival (Windows' FILETIME) and its row. */
		private long lastTime;
		private long lastRow;
		private boolean known;
		private boolean blocked;
		private List<String> handlers = List.of();
		private long lookedAt = Long.MIN_VALUE / 2;
		/** Reading a copy: since when the list itself was last tried, and the list's files when last copied. */
		private boolean copying;
		private long liveTriedAt;
		private long copiedAt;
		private String copiedStamp = "";
		@Nullable
		private Path copyDir;

		Reader(int mine) {
			this.mine = mine;
		}

		void set(State to, String why) {
			if (generation != mine) return;
			state = to;
			detail = why;
		}

		/** One look at the list; how long to wait before the next. */
		long read() {
			long now = System.currentTimeMillis();
			if (now - lookedAt >= LOOK_MS) {
				lookedAt = now;
				look();
			}
			Sqlite lib = sqlite();
			if (lib == null) {
				set(State.UNSUPPORTED, sqliteProblem);
				return RETRY_MS * 6;
			}
			Path list = list();
			if (!Files.isRegularFile(list)) {
				set(State.NO_LIST, list.toString());
				return RETRY_MS;
			}
			String problem = null;
			if (!copying || now - liveTriedAt >= LIVE_AGAIN_MS) {
				liveTriedAt = now;
				problem = query(lib, list, true);
				if (problem == null) copying = false;
			}
			if (copying || problem != null) {
				String copyProblem = readCopy(lib, list, now, problem != null);
				if (copyProblem == null) {
					copying = true;
					problem = null;
				} else {
					problem = (problem == null ? "" : problem + "; ") + "copy: " + copyProblem;
				}
			}
			fromCopy = copying && problem == null;
			if (problem != null) {
				set(State.FAILED, problem);
				return RETRY_MS;
			}
			set(blocked ? State.BLOCKED : known ? State.READING : State.WAITING, "");
			return POLL_MS;
		}

		/**
		 * The list read from a copy, when it changed (or a while after the last), and the copy deleted again at once: a
		 * copy of the player's notifications never stays on disk. Null when it went well.
		 */
		@Nullable
		private String readCopy(Sqlite lib, Path list, long now, boolean fresh) {
			Path wal = list.resolveSibling(list.getFileName() + "-wal");
			String stamp = stamp(list) + "|" + stamp(wal);
			// Unchanged since the last copy: nothing new in it.
			if (!fresh && stamp.equals(copiedStamp) && now - copiedAt < COPY_ANYWAY_MS) return null;
			Path dir = null;
			try {
				dir = copyFolder();
				clear(dir);
				Path copy = dir.resolve("notes.db");
				copy(list, copy);
				if (Files.isRegularFile(wal)) copy(wal, dir.resolve("notes.db-wal"));
				copiedStamp = stamp;
				copiedAt = now;
				return query(lib, copy, false);
			} catch (IOException | RuntimeException e) {
				return e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
			} finally {
				if (dir != null) clear(dir);
			}
		}

		/**
		 * This game's folder for the list's copy (in the temporary folder, by its process number), made once; the
		 * folders of games that are not running any more (one that crashed while it read) go then.
		 */
		private Path copyFolder() throws IOException {
			Path dir = copyDir;
			if (dir != null) return dir;
			Path parent = Path.of(System.getProperty("java.io.tmpdir"), "v1zir-discord-notes");
			Files.createDirectories(parent);
			try (DirectoryStream<Path> folders = Files.newDirectoryStream(parent)) {
				for (Path folder : folders) {
					String name = folder.getFileName().toString();
					if (!name.chars().allMatch(Character::isDigit) || name.isEmpty()) continue;
					if (ProcessHandle.of(Long.parseLong(name)).map(ProcessHandle::isAlive).orElse(false)) continue;
					clear(folder);
					Files.deleteIfExists(folder);
				}
			} catch (IOException | RuntimeException e) {
				// Left as it is: only space, and tried again next time.
			}
			dir = parent.resolve(String.valueOf(ProcessHandle.current().pid()));
			Files.createDirectories(dir);
			copyDir = dir;
			return dir;
		}

		/**
		 * Reads the list (only reading it, for Windows' own; its copy as it is): whether Discord is in it, and the
		 * notifications that came since the last look. Null when it went well, else what went wrong.
		 */
		@Nullable
		private String query(Sqlite lib, Path file, boolean readOnly) {
			PointerByReference handle = new PointerByReference();
			int code = lib.sqlite3_open_v2(cString(file.toString()), handle, readOnly ? SQLITE_OPEN_READONLY : SQLITE_OPEN_READWRITE, null);
			Pointer db = handle.getValue();
			try {
				if (code != SQLITE_OK) return "open: " + message(lib, db, code);
				lib.sqlite3_busy_timeout(db, 250);
				// Windows keeps each app that ever showed a notification: Discord is there once it did.
				List<String> found = new ArrayList<>();
				try (Statement apps = new Statement(lib, db, "SELECT PrimaryId FROM NotificationHandler WHERE PrimaryId LIKE ?1")) {
					apps.bind(1, app);
					while (apps.next()) found.add(apps.text(0));
				}
				known = !found.isEmpty();
				handlers = found;
				if (!started) {
					// What is in the list already is not new: only what comes from now on.
					try (Statement newest = new Statement(lib, db, "SELECT MAX(ArrivalTime), MAX(rowid) FROM Notification")) {
						if (newest.next()) {
							lastTime = newest.number(0);
							lastRow = newest.number(1);
						}
					}
					started = true;
					return null;
				}
				try (Statement notes = new Statement(lib, db,
					"SELECT n.rowid, n.ArrivalTime, n.Payload FROM Notification n JOIN NotificationHandler h ON h.RecordId = n.HandlerId"
						+ " WHERE (n.ArrivalTime > ?1 OR n.rowid > ?2) AND n.Type = 'toast' AND h.PrimaryId LIKE ?3"
						+ " ORDER BY n.ArrivalTime, n.rowid LIMIT 40")) {
					notes.bind(1, lastTime);
					notes.bind(2, lastRow);
					notes.bind(3, app);
					while (notes.next()) {
						long row = notes.number(0);
						long time = notes.number(1);
						lastRow = Math.max(lastRow, row);
						lastTime = Math.max(lastTime, time);
						Note note = parse(notes.bytes(2));
						if (note == null || generation != mine) continue;
						// Set before the note is there, so whoever takes it knows where it came from.
						fromCopy = !readOnly;
						NOTES.add(note);
						while (NOTES.size() > MAX_WAITING) NOTES.poll();
					}
				}
				return null;
			} catch (SqlFailure e) {
				return e.getMessage();
			} finally {
				if (db != null) lib.sqlite3_close_v2(db);
			}
		}

		/** Whether Discord runs, and whether Windows lets its notifications (or any app's) through. */
		private void look() {
			try {
				appRunning = ProcessHandle.allProcesses().anyMatch(process -> {
					String command = process.info().command().orElse("");
					int slash = Math.max(command.lastIndexOf('\\'), command.lastIndexOf('/'));
					String name = command.substring(slash + 1).toLowerCase(Locale.ROOT);
					for (String program : PROGRAMS) if (name.equals(program)) return true;
					return false;
				});
			} catch (RuntimeException e) {
				appRunning = false;
			}
			blocked = switchedOff(handlers);
		}

		void close() {
			Path dir = copyDir;
			copyDir = null;
			if (dir == null) return;
			clear(dir);
			try {
				Files.deleteIfExists(dir);
			} catch (IOException e) {
				// Gone with the next game's start (its process is not running then).
			}
		}

	}

	/**
	 * Whether Windows lets no notification of Discord's through: all apps' notifications are off, or Discord's own (each
	 * Discord app it knows) is switched off in Windows' settings. Only read from the player's registry.
	 */
	private static boolean switchedOff(List<String> handlers) {
		try {
			String push = "Software\\Microsoft\\Windows\\CurrentVersion\\PushNotifications";
			if (Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, push, "ToastEnabled")
				&& Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, push, "ToastEnabled") == 0) {
				return true;
			}
			if (handlers.isEmpty()) return false;
			for (String handler : handlers) {
				String key = "Software\\Microsoft\\Windows\\CurrentVersion\\Notifications\\Settings\\" + handler;
				boolean off = Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, key, "Enabled")
					&& Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, key, "Enabled") == 0;
				if (!off) return false;
			}
			return true;
		} catch (Throwable e) {
			return false;
		}
	}

	// ------------------------------------------------------------------ a notification's XML

	/**
	 * A toast's XML (as Windows keeps it) as a Note: its texts (the first is the title, the rest the message) and its
	 * picture. Null when it has no text or cannot be read.
	 */
	@Nullable
	public static Note parse(@Nullable byte[] payload) {
		if (payload == null || payload.length == 0) return null;
		Document document;
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			// Only the toast itself: no document types, outside files or entities.
			factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			factory.setXIncludeAware(false);
			factory.setExpandEntityReferences(false);
			factory.setNamespaceAware(false);
			DocumentBuilder builder = factory.newDocumentBuilder();
			builder.setErrorHandler(QUIET);
			document = builder.parse(new InputSource(new StringReader(xml(payload))));
		} catch (Exception e) {
			return null;
		}
		// The first binding's texts (a toast with two layouts has them in each), without the small "via" line.
		Element root = document.getDocumentElement();
		NodeList bindings = root.getElementsByTagName("binding");
		Element within = bindings.getLength() > 0 ? (Element) bindings.item(0) : root;
		List<String> texts = new ArrayList<>();
		NodeList found = within.getElementsByTagName("text");
		for (int i = 0; i < found.getLength(); i++) {
			Element text = (Element) found.item(i);
			if (!text.getAttribute("placement").isEmpty()) continue;
			String words = clean(text.getTextContent());
			if (!words.isEmpty()) texts.add(words);
		}
		if (texts.isEmpty()) return null;
		String title = texts.get(0);
		String body = String.join("\n", texts.subList(1, texts.size()));
		// The sender's picture: the one over the app's icon, else the first.
		String src = "";
		NodeList images = within.getElementsByTagName("image");
		for (int i = 0; i < images.getLength(); i++) {
			Element image = (Element) images.item(i);
			String at = image.getAttribute("src").trim();
			if (at.isEmpty()) continue;
			if (src.isEmpty() || "appLogoOverride".equalsIgnoreCase(image.getAttribute("placement"))) src = at;
		}
		byte[] picture = null;
		String url = "";
		String lower = src.toLowerCase(Locale.ROOT);
		if (lower.startsWith("https://")) {
			url = src;
		} else if (!src.isEmpty()) {
			Path file = file(src);
			if (file != null) picture = picture(file);
		}
		return new Note(title, body, !fromServer(title), picture, url);
	}

	/** Whether a title is a server's message ("Name (#channel, Server)"), not a direct or group one. */
	static boolean fromServer(String title) {
		return title.contains("(#") || title.contains(", #") || title.contains(" in #");
	}

	/** The toast's text: UTF-8 (or UTF-16 when it is that), without a byte order mark or ending zeros. */
	private static String xml(byte[] payload) {
		boolean utf16 = payload.length >= 2 && (payload[0] == (byte) 0xFF && payload[1] == (byte) 0xFE || payload[0] != 0 && payload[1] == 0);
		String text = new String(payload, utf16 ? StandardCharsets.UTF_16LE : StandardCharsets.UTF_8);
		int start = 0;
		while (start < text.length() && text.charAt(start) == '\uFEFF') start++;
		int end = text.length();
		while (end > start && text.charAt(end - 1) == 0) end--;
		return text.substring(start, end);
	}

	/** Words with their spaces and lines made single, and without control characters. */
	private static String clean(String text) {
		StringBuilder out = new StringBuilder(text.length());
		boolean space = false;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '\n') {
				while (!out.isEmpty() && out.charAt(out.length() - 1) == ' ') out.setLength(out.length() - 1);
				if (!out.isEmpty() && out.charAt(out.length() - 1) != '\n') out.append('\n');
				space = false;
			} else if (Character.isWhitespace(c) || Character.isISOControl(c)) {
				space = !out.isEmpty() && out.charAt(out.length() - 1) != '\n';
			} else {
				if (space) out.append(' ');
				space = false;
				out.append(c);
			}
		}
		return out.toString().strip();
	}

	/** A picture's file from its src (file:///C:/… or C:\…), or null for anything else. */
	@Nullable
	static Path file(String src) {
		try {
			if (src.regionMatches(true, 0, "file:", 0, 5)) {
				try {
					return Path.of(URI.create(src));
				} catch (RuntimeException e) {
					// Not a well-formed address (spaces left as they are): the path after the slashes.
					String rest = src.substring(5);
					while (rest.startsWith("/")) rest = rest.substring(1);
					rest = URLDecoder.decode(rest.replace("+", "%2B"), StandardCharsets.UTF_8);
					Path path = Path.of(rest);
					return path.isAbsolute() ? path : null;
				}
			}
			Path path = Path.of(src);
			return path.isAbsolute() ? path : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** A picture file's PNG, when it is one and not too large. */
	@Nullable
	private static byte[] picture(Path file) {
		try {
			if (!Files.isRegularFile(file) || Files.size(file) > MAX_PICTURE) return null;
			byte[] bytes = Files.readAllBytes(file);
			boolean png = bytes.length > 8 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
			return png ? bytes : null;
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	private static final ErrorHandler QUIET = new ErrorHandler() {
		@Override
		public void warning(SAXParseException e) {
		}

		@Override
		public void error(SAXParseException e) {
		}

		@Override
		public void fatalError(SAXParseException e) throws SAXParseException {
			throw e;
		}
	};

	// ------------------------------------------------------------------ SQLite

	/** One query: its rows one by one, then let go. */
	private static final class Statement implements AutoCloseable {
		private final Sqlite lib;
		private final Pointer db;
		private final Pointer statement;

		Statement(Sqlite lib, Pointer db, String sql) throws SqlFailure {
			this.lib = lib;
			this.db = db;
			PointerByReference out = new PointerByReference();
			int code = lib.sqlite3_prepare_v2(db, cString(sql), -1, out, null);
			if (code != SQLITE_OK || out.getValue() == null) throw new SqlFailure("query: " + message(lib, db, code));
			statement = out.getValue();
		}

		void bind(int index, long value) throws SqlFailure {
			int code = lib.sqlite3_bind_int64(statement, index, value);
			if (code != SQLITE_OK) throw new SqlFailure("bind: " + message(lib, db, code));
		}

		void bind(int index, String text) throws SqlFailure {
			byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
			int code = lib.sqlite3_bind_text(statement, index, bytes, bytes.length, SQLITE_TRANSIENT);
			if (code != SQLITE_OK) throw new SqlFailure("bind: " + message(lib, db, code));
		}

		boolean next() throws SqlFailure {
			int code = lib.sqlite3_step(statement);
			if (code == SQLITE_ROW) return true;
			if (code == SQLITE_DONE) return false;
			throw new SqlFailure("read: " + message(lib, db, code));
		}

		long number(int column) {
			return lib.sqlite3_column_type(statement, column) == SQLITE_NULL ? 0L : lib.sqlite3_column_int64(statement, column);
		}

		String text(int column) {
			Pointer text = lib.sqlite3_column_text(statement, column);
			int length = lib.sqlite3_column_bytes(statement, column);
			return text == null || length <= 0 ? "" : new String(text.getByteArray(0, length), StandardCharsets.UTF_8);
		}

		@Nullable
		byte[] bytes(int column) {
			Pointer blob = lib.sqlite3_column_blob(statement, column);
			int length = lib.sqlite3_column_bytes(statement, column);
			return blob == null || length <= 0 ? null : blob.getByteArray(0, length);
		}

		@Override
		public void close() {
			lib.sqlite3_finalize(statement);
		}
	}

	private static final class SqlFailure extends Exception {
		private static final long serialVersionUID = 1L;

		SqlFailure(String message) {
			super(message, null, false, false);
		}
	}

	private static byte[] cString(String text) {
		byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		byte[] out = new byte[bytes.length + 1];
		System.arraycopy(bytes, 0, out, 0, bytes.length);
		return out;
	}

	private static String message(Sqlite lib, @Nullable Pointer db, int code) {
		String text = "";
		if (db != null) {
			Pointer message = lib.sqlite3_errmsg(db);
			if (message != null) text = message.getString(0, "UTF-8");
		}
		return "SQLite " + code + (text.isBlank() ? "" : " (" + text + ")");
	}

	/** A file's size and time, to tell whether it changed ("" when it is not there). */
	private static String stamp(Path file) {
		try {
			return Files.size(file) + "@" + Files.getLastModifiedTime(file).toMillis();
		} catch (IOException e) {
			return "";
		}
	}

	/** The files in a folder deleted (the list's copy and its journal files). */
	private static void clear(Path dir) {
		try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
			for (Path file : files) {
				try {
					Files.deleteIfExists(file);
				} catch (IOException e) {
					// Still open somewhere for a moment: next time.
				}
			}
		} catch (IOException e) {
			// Not there.
		}
	}

	/** A file copied while another program has it open for writing (Java opens it sharing reading and writing). */
	private static void copy(Path from, Path to) throws IOException {
		try (InputStream in = Files.newInputStream(from)) {
			Files.copy(in, to, StandardCopyOption.REPLACE_EXISTING);
		}
	}
}
