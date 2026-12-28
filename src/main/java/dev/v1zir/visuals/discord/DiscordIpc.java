package dev.v1zir.visuals.discord;

import java.io.Closeable;
import java.io.EOFException;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The local connection to the Discord app running on this computer, the way Discord's own SDK makes it: a named pipe
 * on Windows (discord-ipc-0 to 9), a Unix socket elsewhere (in the runtime or temporary folder, Flatpak's and Snap's
 * too). Each message is its op code and its length, both 32-bit little-endian, then that much UTF-8 JSON. It talks only
 * to the app on this computer; nothing here goes over the internet.
 */
public final class DiscordIpc implements Closeable {
	public static final int HANDSHAKE = 0;
	public static final int FRAME = 1;
	public static final int CLOSE = 2;
	public static final int PING = 3;
	public static final int PONG = 4;
	/** Longer than this is not one of Discord's messages (a broken connection read as a length). */
	private static final int MAX_FRAME = 16 << 20;
	/** How long a read on Windows waits between looks at the pipe while nothing has come. */
	private static final long POLL_MS = 12L;
	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
	/** Where the sockets can be, below each temporary folder (Discord itself, Flatpak's, Snap's, Vesktop's). */
	private static final String[] UNIX_FOLDERS = {"", "app/com.discordapp.Discord/", "app/com.discordapp.DiscordCanary/",
		"snap.discord/", "snap.discord-canary/", ".flatpak/dev.vencord.Vesktop/xdg-run/"};

	/** One message: its op code and its JSON. */
	public record Frame(int op, String json) {
	}

	/** Windows: the pipe (read and written as a file). */
	private final RandomAccessFile pipe;
	/** Elsewhere: the socket. */
	private final SocketChannel socket;
	private final String name;
	private final Object writing = new Object();
	private final Object reading = new Object();
	private volatile boolean closed;

	private DiscordIpc(RandomAccessFile pipe, SocketChannel socket, String name) {
		this.pipe = pipe;
		this.socket = socket;
		this.name = name;
	}

	/** Connects to the Discord app (the first of its pipes or sockets that answers); IOException when none runs. */
	public static DiscordIpc open() throws IOException {
		IOException last = null;
		for (String place : places()) {
			try {
				if (WINDOWS) return new DiscordIpc(new RandomAccessFile(place, "rw"), null, place);
				SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
				try {
					channel.connect(UnixDomainSocketAddress.of(place));
				} catch (IOException e) {
					channel.close();
					throw e;
				}
				return new DiscordIpc(null, channel, place);
			} catch (FileNotFoundException e) {
				// No pipe of this number: the next one.
			} catch (IOException | UnsupportedOperationException e) {
				last = e instanceof IOException io ? io : new IOException(e);
			}
		}
		throw last != null ? last : new IOException("Discord is not running");
	}

	/** The pipes, or the sockets that exist, to try in order. */
	static List<String> places() {
		List<String> out = new ArrayList<>();
		if (WINDOWS) {
			for (int i = 0; i < 10; i++) out.add("\\\\.\\pipe\\discord-ipc-" + i);
			return out;
		}
		List<String> roots = new ArrayList<>();
		for (String variable : new String[]{"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) {
			String value = System.getenv(variable);
			if (value != null && !value.isBlank() && !roots.contains(value)) roots.add(value);
		}
		if (!roots.contains("/tmp")) roots.add("/tmp");
		for (String root : roots) {
			for (String folder : UNIX_FOLDERS) {
				for (int i = 0; i < 10; i++) {
					Path path = Path.of(root, folder + "discord-ipc-" + i);
					if (Files.exists(path)) out.add(path.toString());
				}
			}
		}
		return out;
	}

	/** Which pipe or socket it is connected to. */
	public String name() {
		return name;
	}

	/** Sends one message (any thread; one at a time). */
	public void send(int op, String json) throws IOException {
		if (closed) throw new EOFException("closed");
		byte[] body = json.getBytes(StandardCharsets.UTF_8);
		ByteBuffer frame = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
		frame.putInt(op).putInt(body.length).put(body).flip();
		synchronized (writing) {
			if (pipe != null) {
				pipe.write(frame.array(), 0, frame.limit());
			} else {
				while (frame.hasRemaining()) socket.write(frame);
			}
		}
	}

	/**
	 * The next message, waiting for it (one reading thread). On Windows the pipe is only read once something has come:
	 * a read that waits would hold the pipe, and a message sent meanwhile would wait for Discord's next one (Windows
	 * serves one call at a time on a pipe opened this way).
	 */
	public Frame read() throws IOException {
		synchronized (reading) {
			byte[] head = new byte[8];
			readFully(head);
			ByteBuffer header = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
			int op = header.getInt();
			int length = header.getInt();
			if (length < 0 || length > MAX_FRAME) throw new IOException("Not a Discord message (length " + length + ")");
			byte[] body = new byte[length];
			readFully(body);
			return new Frame(op, new String(body, StandardCharsets.UTF_8));
		}
	}

	private void readFully(byte[] into) throws IOException {
		int done = 0;
		while (done < into.length) {
			if (closed) throw new EOFException("closed");
			if (pipe != null) {
				long waiting = pipe.length();
				if (waiting <= 0) {
					pause();
					continue;
				}
				int n = pipe.read(into, done, (int) Math.min(into.length - done, waiting));
				if (n < 0) throw new EOFException("Discord closed the connection");
				done += n;
			} else {
				int n = socket.read(ByteBuffer.wrap(into, done, into.length - done));
				if (n < 0) throw new EOFException("Discord closed the connection");
				done += n;
			}
		}
	}

	private static void pause() throws InterruptedIOException {
		try {
			Thread.sleep(POLL_MS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new InterruptedIOException("stopped");
		}
	}

	public boolean closed() {
		return closed;
	}

	@Override
	public void close() {
		if (closed) return;
		closed = true;
		try {
			if (pipe != null) pipe.close();
			else socket.close();
		} catch (IOException ignored) {
			// Gone already.
		}
	}
}
