import com.sun.jna.Callback;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;
import dev.v1zir.visuals.discord.DiscordNotes;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Discord Overlay's reading of Windows' notification list (DiscordNotes) on a real Windows, with Windows' own SQLite
 * (winsqlite3.dll). First a toast's XML as Discord's look (texts, picture, UTF-16, the old template), then a list of its
 * own made like Windows' (its two tables, toasts kept as XML, in WAL mode): what was in it before the start does not
 * come, another app's toast does not, Discord's do, each once, with their picture and whether it is a server's; then the
 * same while another connection holds the list for itself (as Windows can), when a copy of it is read. Last, for
 * information only, this machine's own list: its tables, and a toast shown through PowerShell read back. Prints
 * "NOTES OK", or what failed and exits 1.
 */
public class DiscordNotesCheck {
	private static final long FILETIME_1970 = 116_444_736_000_000_000L;
	private static final int OPEN_READONLY = 0x1;
	private static final int OPEN_READWRITE = 0x2;
	private static final int OPEN_CREATE = 0x4;
	private static final String SCHEMA = """
		CREATE TABLE NotificationHandler ([RecordId] INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, [PrimaryId] TEXT NOT NULL,
			[HandlerType] TEXT NOT NULL, [CreatedTime] INTEGER DEFAULT 0 NOT NULL, [ModifiedTime] INTEGER DEFAULT 0 NOT NULL,
			[WNSId] TEXT, [WNFEventName] TEXT, [SystemDataPropertySet] BLOB, [ParentId] INTEGER);
		CREATE TABLE Notification ([Order] INTEGER PRIMARY KEY NOT NULL, [Id] INTEGER NOT NULL, [HandlerId] INTEGER NOT NULL,
			[ActivityId] GUID, [Type] TEXT NOT NULL, [Payload] BLOB, [Tag] TEXT NOT NULL, [Group] TEXT NOT NULL,
			[ExpiryTime] INTEGER NOT NULL, [ArrivalTime] INTEGER NOT NULL, [DataVersion] INTEGER, [PayloadType] TEXT,
			[BootId] INTEGER DEFAULT 0, [ExpiresOnReboot] TRUE DEFAULT FALSE,
			CONSTRAINT [FK_Notification_NotificationHandler] FOREIGN KEY ([HandlerId]) REFERENCES [NotificationHandler]([RecordId]) ON DELETE CASCADE);
		""";

	private static final List<String> FAILED = new ArrayList<>();
	private static int toasts;

	interface Sqlite extends Library {
		Sqlite LIB = Native.load("winsqlite3", Sqlite.class);

		int sqlite3_open_v2(byte[] filename, PointerByReference db, int flags, Pointer vfs);

		int sqlite3_exec(Pointer db, byte[] sql, Row callback, Pointer arg, PointerByReference error);

		int sqlite3_close_v2(Pointer db);

		int sqlite3_busy_timeout(Pointer db, int milliseconds);

		Pointer sqlite3_errmsg(Pointer db);
	}

	/** One row of sqlite3_exec's answer. */
	interface Row extends Callback {
		int invoke(Pointer arg, int columns, Pointer values, Pointer names);
	}

	public static void main(String[] args) throws Exception {
		System.out.println("Windows " + System.getProperty("os.version") + ", " + System.getProperty("os.arch"));
		parsing();
		Path dir = Files.createTempDirectory("v1zir-notes-check");
		Path list = dir.resolve("wpndatabase.db");
		Path picture = dir.resolve("kuba.png");
		Files.write(picture, png());
		ownList(list, picture);
		DiscordNotes.tick(false);
		DiscordNotes.source(null, null);
		if (FAILED.isEmpty()) System.out.println("NOTES OK");
		else for (String failure : FAILED) System.out.println("NOTES FAILED: " + failure);
		// Only information from here on: whether this machine's own list can be read, and shows a toast.
		try {
			thisMachine();
		} catch (Throwable e) {
			System.out.println("REAL LIST: " + e);
		}
		System.exit(FAILED.isEmpty() ? 0 : 1);
	}

	// ------------------------------------------------------------------ a toast's XML

	private static void parsing() {
		String discord = "<toast launch=\"x\"><visual><binding template=\"ToastGeneric\"><text>Kuba</text><text>hej, gramy dziś?\n  o 18</text>"
			+ "<text placement=\"attribution\">via Discord</text><image placement=\"appLogoOverride\" hint-crop=\"circle\" src=\"https://cdn.discordapp.com/avatars/1/a.webp\"/>"
			+ "</binding></visual><audio silent=\"true\"/></toast>";
		DiscordNotes.Note note = DiscordNotes.parse(discord.getBytes(StandardCharsets.UTF_8));
		expect(note != null, "a Discord toast read");
		if (note != null) {
			expect(note.title().equals("Kuba"), "title Kuba, got " + note.title());
			expect(note.body().equals("hej, gramy dziś?\no 18"), "the text without the via line, got [" + note.body() + "]");
			expect(note.privateMessage(), "a direct message is private");
			expect(note.pictureUrl().equals("https://cdn.discordapp.com/avatars/1/a.webp"), "picture address, got " + note.pictureUrl());
		}
		// UTF-16 with its byte order mark, and the old template (numbered texts, an image without placement).
		String old = "\uFEFF<toast><visual><binding template=\"ToastImageAndText02\"><image id=\"1\" src=\"\"/><text id=\"1\">Ola (#ogólny, Serwer)</text>"
			+ "<text id=\"2\">siema</text></binding></visual></toast>";
		note = DiscordNotes.parse(old.getBytes(StandardCharsets.UTF_16LE));
		expect(note != null && note.title().equals("Ola (#ogólny, Serwer)") && !note.privateMessage() && note.body().equals("siema"),
			"UTF-16 old template, a server's message: " + note);
		// Not a toast it can read: nothing, and no outside entity is ever read.
		expect(DiscordNotes.parse("<toast><visual/></toast>".getBytes(StandardCharsets.UTF_8)) == null, "a toast without text gives nothing");
		String entity = "<!DOCTYPE toast [<!ENTITY x SYSTEM \"file:///C:/Windows/win.ini\">]><toast><visual><binding><text>&x;</text></binding></visual></toast>";
		expect(DiscordNotes.parse(entity.getBytes(StandardCharsets.UTF_8)) == null, "a document type is refused");
		System.out.println("parsing: " + (FAILED.isEmpty() ? "ok" : FAILED.size() + " failed"));
	}

	// ------------------------------------------------------------------ a list made like Windows'

	private static void ownList(Path list, Path picture) throws Exception {
		Pointer db = open(list, OPEN_READWRITE | OPEN_CREATE);
		exec(db, "PRAGMA journal_mode=WAL;");
		exec(db, SCHEMA);
		exec(db, "INSERT INTO NotificationHandler (RecordId, PrimaryId, HandlerType) VALUES (1, 'com.squirrel.Discord.Discord', 'app:desktop'),"
			+ " (2, 'Microsoft.Windows.Explorer', 'app:desktop');");
		toast(db, 1, "Stara", "była przed startem", "");
		DiscordNotes.source(list, null);
		DiscordNotes.tick(true);
		awaitState(DiscordNotes.State.READING, 20_000L);
		toast(db, 2, "Explorer", "not Discord's", "");
		// The picture as a file address, then as a plain path (Discord's app writes one of the two).
		toast(db, 1, "Kuba", "hej, gramy dziś?", picture.toUri().toString());
		toast(db, 1, "Ola (#ogólny, Serwer)", "siema wszystkim", picture.toString());
		List<DiscordNotes.Note> notes = collect(2, 20_000L);
		expect(notes.size() == 2, "two notes, got " + titles(notes));
		if (notes.size() == 2) {
			DiscordNotes.Note kuba = notes.get(0);
			DiscordNotes.Note ola = notes.get(1);
			expect(kuba.title().equals("Kuba") && kuba.body().equals("hej, gramy dziś?") && kuba.privateMessage(), "Kuba's message, got " + kuba);
			expect(kuba.picture() != null && kuba.picture().length > 8, "Kuba's picture from file:///");
			expect(ola.title().equals("Ola (#ogólny, Serwer)") && !ola.privateMessage(), "Ola's server message, got " + ola);
			expect(ola.picture() != null, "Ola's picture from a plain path");
		}
		expect(collect(1, 3_000L).isEmpty(), "nothing more (each once, not the old one, not another app's)");
		expect(!DiscordNotes.fromCopy(), "the list itself read, not a copy");
		System.out.println("own list: " + DiscordNotes.state() + ", notes " + titles(notes));

		// Held for itself by another connection, as Windows can: the list cannot be read in place, a copy of it can.
		close(db);
		Pointer held = open(list, OPEN_READWRITE);
		exec(held, "PRAGMA locking_mode=EXCLUSIVE;");
		exec(held, "BEGIN EXCLUSIVE; COMMIT;");
		toast(held, 1, "Zosia", "a teraz z kopii", "");
		List<DiscordNotes.Note> copied = collect(1, 40_000L);
		expect(copied.size() == 1 && copied.get(0).title().equals("Zosia"), "Zosia's message through the copy, got " + titles(copied));
		expect(DiscordNotes.fromCopy(), "read from a copy while the list is held");
		toast(held, 1, "Zosia", "druga z kopii", "");
		List<DiscordNotes.Note> again = collect(1, 40_000L);
		expect(again.size() == 1 && again.get(0).body().equals("druga z kopii"), "a second one through a new copy, got " + again);
		System.out.println("held list: " + DiscordNotes.state() + (DiscordNotes.fromCopy() ? " from a copy" : "") + ", notes "
			+ titles(copied) + " " + titles(again));
		close(held);
	}

	private static void toast(Pointer db, int handler, String title, String body, String picture) {
		toasts++;
		long time = System.currentTimeMillis() * 10_000L + FILETIME_1970;
		String xml = "<toast><visual><binding template=\"ToastGeneric\"><text>" + escape(title) + "</text><text>" + escape(body) + "</text>"
			+ (picture.isEmpty() ? "" : "<image placement=\"appLogoOverride\" src=\"" + escape(picture) + "\"/>") + "</binding></visual></toast>";
		exec(db, "INSERT INTO Notification (Id, HandlerId, Type, Payload, Tag, [Group], ExpiryTime, ArrivalTime, PayloadType) VALUES ("
			+ toasts + ", " + handler + ", 'toast', CAST('" + xml.replace("'", "''") + "' AS BLOB), '" + toasts + "', 'g', "
			+ (time + 36_000_000_000L) + ", " + time + ", 'xml');");
	}

	private static String escape(String text) {
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}

	// ------------------------------------------------------------------ this machine's own list (information only)

	private static void thisMachine() throws Exception {
		Path real = DiscordNotes.list();
		System.out.println("REAL LIST: " + real + (Files.isRegularFile(real) ? ", " + Files.size(real) + " bytes" : ", not there"));
		if (Files.isRegularFile(real)) {
			Pointer db = open(real, OPEN_READONLY);
			try {
				query(db, "SELECT name, sql FROM sqlite_master WHERE type = 'table'", "table");
				query(db, "SELECT RecordId, PrimaryId, HandlerType FROM NotificationHandler", "app");
				query(db, "SELECT Type, COUNT(*) FROM Notification GROUP BY Type", "count");
			} finally {
				Sqlite.LIB.sqlite3_close_v2(db);
			}
		}
		DiscordNotes.source(null, "%powershell%");
		DiscordNotes.tick(true);
		long until = System.currentTimeMillis() + 20_000L;
		while (DiscordNotes.state() == DiscordNotes.State.STARTING && System.currentTimeMillis() < until) Thread.sleep(200L);
		System.out.println("REAL LIST state: " + DiscordNotes.state() + " " + DiscordNotes.detail() + (DiscordNotes.fromCopy() ? " (copy)" : ""));
		String script = String.join("\n",
			"$ErrorActionPreference = 'Stop'",
			"[Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] | Out-Null",
			"[Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, ContentType = WindowsRuntime] | Out-Null",
			"$xml = New-Object Windows.Data.Xml.Dom.XmlDocument",
			"$xml.LoadXml('<toast><visual><binding template=\"ToastGeneric\"><text>V1zir check</text><text>Hello from the notes check</text></binding></visual></toast>')",
			"$toast = New-Object Windows.UI.Notifications.ToastNotification $xml",
			"$app = '{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\\WindowsPowerShell\\v1.0\\powershell.exe'",
			"[Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier($app).Show($toast)",
			"'toast shown'");
		Path log = Files.createTempFile("v1zir-toast", ".txt");
		// Encoded, so Windows' command line keeps the script's quotes.
		String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
		Process process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded)
			.redirectErrorStream(true).redirectOutput(log.toFile()).start();
		if (!process.waitFor(90, TimeUnit.SECONDS)) process.destroyForcibly();
		String output = Files.readString(log, StandardCharsets.UTF_8).strip();
		System.out.println("REAL LIST powershell: " + output.replace('\n', ' '));
		List<DiscordNotes.Note> notes = collect(1, 20_000L);
		System.out.println("REAL LIST read back: " + (notes.isEmpty() ? "nothing" : notes.get(0)) + "; state " + DiscordNotes.state() + " "
			+ DiscordNotes.detail() + (DiscordNotes.fromCopy() ? " (copy)" : ""));
		DiscordNotes.tick(false);
	}

	private static void query(Pointer db, String sql, String label) {
		Row row = (arg, columns, values, names) -> {
			StringBuilder line = new StringBuilder("REAL LIST " + label + ":");
			Pointer[] cells = values.getPointerArray(0, columns);
			for (Pointer cell : cells) line.append(" | ").append(cell == null ? "NULL" : cell.getString(0, "UTF-8").replaceAll("\\s+", " "));
			System.out.println(line);
			return 0;
		};
		PointerByReference error = new PointerByReference();
		int code = Sqlite.LIB.sqlite3_exec(db, cString(sql), row, null, error);
		if (code != 0) System.out.println("REAL LIST " + label + ": SQLite " + code + " " + message(db));
	}

	// ------------------------------------------------------------------ helpers

	private static void awaitState(DiscordNotes.State wanted, long ms) throws InterruptedException {
		long until = System.currentTimeMillis() + ms;
		while (DiscordNotes.state() != wanted && System.currentTimeMillis() < until) Thread.sleep(100L);
		expect(DiscordNotes.state() == wanted, "state " + wanted + ", got " + DiscordNotes.state() + " " + DiscordNotes.detail());
	}

	private static List<DiscordNotes.Note> collect(int count, long ms) throws InterruptedException {
		List<DiscordNotes.Note> notes = new ArrayList<>();
		long until = System.currentTimeMillis() + ms;
		while (System.currentTimeMillis() < until && notes.size() < count) {
			DiscordNotes.Note note;
			while ((note = DiscordNotes.poll()) != null) notes.add(note);
			if (notes.size() < count) Thread.sleep(100L);
		}
		return notes;
	}

	private static String titles(List<DiscordNotes.Note> notes) {
		List<String> titles = new ArrayList<>();
		for (DiscordNotes.Note note : notes) titles.add(note.title());
		return titles.toString();
	}

	private static Pointer open(Path file, int flags) {
		PointerByReference handle = new PointerByReference();
		int code = Sqlite.LIB.sqlite3_open_v2(cString(file.toString()), handle, flags, null);
		if (code != 0) throw new IllegalStateException("open " + file + ": SQLite " + code + " " + message(handle.getValue()));
		// The reader's own looks hold the list for a moment now and then: wait for them.
		Sqlite.LIB.sqlite3_busy_timeout(handle.getValue(), 10_000);
		return handle.getValue();
	}

	private static void exec(Pointer db, String sql) {
		PointerByReference error = new PointerByReference();
		int code = Sqlite.LIB.sqlite3_exec(db, cString(sql), null, null, error);
		if (code != 0) throw new IllegalStateException("SQLite " + code + " " + message(db) + " in " + sql);
	}

	private static void close(Pointer db) {
		Sqlite.LIB.sqlite3_close_v2(db);
	}

	private static String message(Pointer db) {
		if (db == null) return "";
		Pointer text = Sqlite.LIB.sqlite3_errmsg(db);
		return text == null ? "" : text.getString(0, "UTF-8");
	}

	private static byte[] cString(String text) {
		byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		byte[] out = new byte[bytes.length + 1];
		System.arraycopy(bytes, 0, out, 0, bytes.length);
		return out;
	}

	private static byte[] png() throws Exception {
		BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) image.setRGB(x, y, 0xFF5865F2);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, "png", out);
		return out.toByteArray();
	}

	private static void expect(boolean ok, String what) {
		if (!ok) {
			FAILED.add(what);
			System.out.println("  failed: " + what);
		}
	}
}
