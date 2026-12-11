import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinBase;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;
import dev.v1zir.visuals.discord.DiscordIpc;
import dev.v1zir.visuals.discord.DiscordPresence;

import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Discord Rich Presence (DiscordPresence over DiscordIpc) against a fake Discord made as the Discord app makes its own:
 * the named pipe discord-ipc-0 on Windows, the socket discord-ipc-0 in XDG_RUNTIME_DIR elsewhere ("PRESENCE").
 * <ol>
 * <li>A wrong application ID: the fake closes as Discord does (4000 Invalid Client ID), and the presence says it was
 * refused.</li>
 * <li>The right one: the handshake carries it, Discord's READY names the user, the presence goes out at once with its
 * texts (quotes and Polish letters escaped), its time and its logo.</li>
 * <li>A new presence waits for Discord's limit (one each few seconds); a text too short is left out and one too long
 * cut to Discord's 128.</li>
 * <li>Discord's ping is answered; switching off clears the presence at once.</li>
 * <li>Discord goes (closed, restarting): the presence says so at once, and comes back with Discord, sent again.</li>
 * <li>Server addresses: names show, IP addresses, this computer and home network names never do.</li>
 * </ol>
 * Fails on any of these.
 */
public final class DiscordPresenceCheck {
	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
	private static final String GOOD = "123456789012345678";
	private static final String BAD = "999999999999999999";
	private static final List<String> FAILED = Collections.synchronizedList(new ArrayList<>());
	/** What the fake got, each with when (milliseconds). */
	private static final List<String> GOT = Collections.synchronizedList(new ArrayList<>());
	private static final List<Long> GOT_AT = Collections.synchronizedList(new ArrayList<>());
	private static volatile boolean pingNow;
	/** The fake drops its client, as Discord quitting does. */
	private static volatile boolean dropNow;

	/**
	 * One client's connection, as the fake sees it. Read only when something came (ready): on Windows a pipe opened this
	 * way serves one call at a time, so a read that waits would hold back the fake's own ping.
	 */
	private interface Conn {
		boolean ready() throws IOException;

		String[] read() throws IOException;

		void write(int op, String json) throws IOException;

		void end();
	}

	public static void main(String[] args) throws Exception {
		System.out.println("PRESENCE on " + System.getProperty("os.name"));
		Thread fake = new Thread(DiscordPresenceCheck::fake, "fake Discord");
		fake.setDaemon(true);
		fake.start();
		Thread.sleep(500);

		// 1. A wrong application ID: refused.
		DiscordPresence.show(null);
		DiscordPresence.tick(true, BAD);
		await(DiscordPresence.State.REFUSED, 15_000L);
		expect(DiscordPresence.state() == DiscordPresence.State.REFUSED, "a wrong ID refused, got " + DiscordPresence.state());
		expect(DiscordPresence.detail().contains("4000"), "Discord's reason kept, got " + DiscordPresence.detail());
		System.out.println("PRESENCE wrong ID: " + DiscordPresence.state() + " (" + DiscordPresence.detail() + ")");
		DiscordPresence.tick(false, BAD);
		// The fake takes the next client once the refused one is gone.
		Thread.sleep(500);

		// 2. The right one: shown at once.
		DiscordPresence.Activity first = new DiscordPresence.Activity("Gra na serwerze", "Świat \"Kuby\"", 1_700_000_000L, "logo",
			"Aesthetic Visuals 1.0");
		DiscordPresence.show(first);
		int before = GOT.size();
		DiscordPresence.tick(true, GOOD);
		await(DiscordPresence.State.SHOWING, 15_000L);
		expect(DiscordPresence.showing(), "shown, got " + DiscordPresence.state() + " " + DiscordPresence.detail());
		expect(DiscordPresence.user().equals("Kuba Ś"), "the user from READY, got [" + DiscordPresence.user() + "]");
		String handshake = waitFor(before, "\"v\":1", 10_000L);
		expect(handshake != null && handshake.startsWith("op 0 ") && handshake.contains("\"client_id\":\"" + GOOD + "\""),
			"the handshake with the right ID, got " + handshake);
		String sent = waitFor(before, "SET_ACTIVITY", 10_000L);
		long firstAt = at(sent);
		expect(sent != null && sent.startsWith("op 1 "), "the presence as a frame, got " + sent);
		if (sent != null) {
			expect(sent.contains("\"cmd\":\"SET_ACTIVITY\""), "SET_ACTIVITY");
			expect(sent.contains("\"pid\":" + ProcessHandle.current().pid()), "this process's id, for Discord to clear it when it ends");
			expect(sent.contains("\"details\":\"Gra na serwerze\""), "the first line");
			expect(sent.contains("\"state\":\"Świat \\\"Kuby\\\"\""), "the second line, its quotes escaped: " + sent);
			expect(sent.contains("\"timestamps\":{\"start\":1700000000}"), "since when");
			expect(sent.contains("\"assets\":{\"large_image\":\"logo\",\"large_text\":\"Aesthetic Visuals 1.0\"}"), "the logo and its text");
			expect(sent.contains("\"instance\":false") && sent.contains("\"nonce\":\""), "instance and nonce");
			System.out.println("PRESENCE shown for " + DiscordPresence.user() + ": " + sent.substring(5));
		}

		// 3. A new one: after Discord's limit; a short text left out, a long one cut.
		String longer = "a".repeat(200);
		DiscordPresence.show(new DiscordPresence.Activity("x", longer, 0L, "", ""));
		int mark = GOT.size();
		String second = waitFor(mark, "SET_ACTIVITY", 15_000L);
		long gap = second == null ? -1 : at(second) - firstAt;
		expect(second != null, "the new presence sent");
		if (second != null) {
			expect(gap >= 3500L, "the new one waited for Discord's limit, after " + gap + " ms");
			expect(!second.contains("\"details\""), "a one-letter text left out: " + second);
			expect(second.contains("\"state\":\"" + "a".repeat(127) + "…\""), "a long text cut to 128");
			expect(!second.contains("timestamps") && !second.contains("assets"), "no time and no picture when none: " + second);
			System.out.println("PRESENCE changed after " + gap + " ms");
		}

		// 4. Discord's ping answered; off clears it at once.
		mark = GOT.size();
		pingNow = true;
		String pong = waitFor(mark, "\"ping\":7", 10_000L);
		expect(pong != null && pong.startsWith("op 4 "), "the ping answered with a pong, got " + pong);
		mark = GOT.size();
		long offAt = System.currentTimeMillis();
		DiscordPresence.tick(false, GOOD);
		String cleared = waitFor(mark, "SET_ACTIVITY", 10_000L);
		expect(cleared != null && !cleared.contains("\"activity\""), "switched off: the presence cleared, got " + cleared);
		if (cleared != null) System.out.println("PRESENCE cleared " + (at(cleared) - offAt) + " ms after switching off");
		expect(DiscordPresence.state() == DiscordPresence.State.OFF, "off, got " + DiscordPresence.state());

		// 5. Discord goes and comes back: noticed at once, then shown and sent again.
		Thread.sleep(500);
		int on = GOT.size();
		DiscordPresence.tick(true, GOOD);
		await(DiscordPresence.State.SHOWING, 20_000L);
		expect(DiscordPresence.showing(), "on again: shown, got " + DiscordPresence.state() + " " + DiscordPresence.detail());
		expect(waitFor(on, "SET_ACTIVITY", 10_000L) != null, "on again: the presence sent");
		mark = GOT.size();
		long dropAt = System.currentTimeMillis();
		dropNow = true;
		long until = dropAt + 5000L;
		while (DiscordPresence.showing() && System.currentTimeMillis() < until) Thread.sleep(20);
		long noticed = System.currentTimeMillis() - dropAt;
		expect(!DiscordPresence.showing(), "Discord went: noticed, still " + DiscordPresence.state());
		expect(DiscordPresence.user().isEmpty(), "Discord went: no user any more, got " + DiscordPresence.user());
		await(DiscordPresence.State.SHOWING, 20_000L);
		long back = System.currentTimeMillis() - dropAt;
		expect(DiscordPresence.showing(), "Discord back: shown again, got " + DiscordPresence.state() + " " + DiscordPresence.detail());
		String again = waitFor(mark, "SET_ACTIVITY", 10_000L);
		expect(again != null && again.contains("\"state\":\"" + "a".repeat(127)), "Discord back: the presence sent again, got " + again);
		System.out.println("PRESENCE Discord went: noticed after " + noticed + " ms, shown again after " + back + " ms");
		mark = GOT.size();
		DiscordPresence.tick(false, GOOD);
		expect(waitFor(mark, "SET_ACTIVITY", 10_000L) != null, "off again: cleared");

		// 6. What a profile may show of a server's address.
		for (String shown : new String[]{"play.example.com", "mc.server.pl:25566", "Example.org."}) {
			expect(DiscordPresence.publicName(shown), "a server's name shows: " + shown);
		}
		for (String hidden : new String[]{"192.168.1.20", "83.24.10.7:25566", "localhost", "[::1]:25565", "fe80::1", "kuba-pc",
			"minecraft.lan", "server.local", "nas.home", "10.0.0.5.nip.io", ""}) {
			expect(!DiscordPresence.publicName(hidden), "never on a profile: [" + hidden + "]");
		}

		System.out.println("PRESENCE the fake got " + GOT.size() + " messages");
		System.out.println(FAILED.isEmpty() ? "PRESENCE OK" : "PRESENCE FAILED: " + FAILED);
		System.exit(FAILED.isEmpty() ? 0 : 1);
	}

	// ------------------------------------------------------------------ the fake Discord

	private static void fake() {
		try {
			if (WINDOWS) {
				WinNT.HANDLE server = Kernel32.INSTANCE.CreateNamedPipe("\\\\.\\pipe\\discord-ipc-0", WinBase.PIPE_ACCESS_DUPLEX,
					WinBase.PIPE_TYPE_BYTE | WinBase.PIPE_READMODE_BYTE | WinBase.PIPE_WAIT, 1, 65536, 65536, 0, null);
				if (server == null || WinBase.INVALID_HANDLE_VALUE.equals(server)) throw new IOException("no pipe: " + Kernel32.INSTANCE.GetLastError());
				while (true) {
					boolean joined = Kernel32.INSTANCE.ConnectNamedPipe(server, null) || Kernel32.INSTANCE.GetLastError() == 535;
					if (!joined) throw new IOException("no client: " + Kernel32.INSTANCE.GetLastError());
					serve(new PipeConn(server));
				}
			}
			String root = System.getenv("XDG_RUNTIME_DIR");
			if (root == null || root.isBlank()) throw new IOException("XDG_RUNTIME_DIR is not set");
			Path socket = Path.of(root, "discord-ipc-0");
			Files.deleteIfExists(socket);
			try (ServerSocketChannel server = ServerSocketChannel.open(StandardProtocolFamily.UNIX)) {
				server.bind(UnixDomainSocketAddress.of(socket));
				while (true) serve(new SocketConn(server.accept()));
			} finally {
				Files.deleteIfExists(socket);
			}
		} catch (IOException | RuntimeException e) {
			FAILED.add("fake Discord: " + e);
		}
	}

	/** One client: the handshake answered (refused for the wrong ID), then what it sends kept, and a ping when asked. */
	private static void serve(Conn conn) {
		try {
			String[] hello = conn.read();
			got(hello);
			if (hello[1].contains(BAD)) {
				conn.write(DiscordIpc.CLOSE, "{\"code\":4000,\"message\":\"Invalid Client ID\"}");
				return;
			}
			conn.write(DiscordIpc.FRAME, "{\"cmd\":\"DISPATCH\",\"data\":{\"v\":1,\"config\":{\"cdn_host\":\"cdn.discordapp.com\"},"
				+ "\"user\":{\"id\":\"1\",\"username\":\"kuba\",\"global_name\":\"Kuba \\u015a\"}},\"evt\":\"READY\",\"nonce\":null}");
			while (true) {
				if (dropNow) {
					// Discord quits: the connection just ends.
					dropNow = false;
					return;
				}
				if (pingNow) {
					pingNow = false;
					conn.write(DiscordIpc.PING, "{\"ping\":7}");
				}
				if (!conn.ready()) {
					Thread.sleep(20);
					continue;
				}
				String[] frame = conn.read();
				got(frame);
				if (frame[1].contains("SET_ACTIVITY")) {
					conn.write(DiscordIpc.FRAME, "{\"cmd\":\"SET_ACTIVITY\",\"data\":{},\"evt\":null,\"nonce\":\"1\"}");
				}
			}
		} catch (IOException e) {
			// The client closed.
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			conn.end();
		}
	}

	private static void got(String[] frame) {
		GOT_AT.add(System.currentTimeMillis());
		GOT.add("op " + frame[0] + " " + frame[1]);
	}

	private static final class PipeConn implements Conn {
		private final WinNT.HANDLE pipe;

		PipeConn(WinNT.HANDLE pipe) {
			this.pipe = pipe;
		}

		@Override
		public boolean ready() throws IOException {
			IntByReference waiting = new IntByReference();
			if (!Kernel32.INSTANCE.PeekNamedPipe(pipe, null, 0, null, waiting, null)) {
				throw new IOException("the client went: " + Kernel32.INSTANCE.GetLastError());
			}
			return waiting.getValue() > 0;
		}

		@Override
		public String[] read() throws IOException {
			ByteBuffer header = ByteBuffer.wrap(exactly(8)).order(ByteOrder.LITTLE_ENDIAN);
			int op = header.getInt();
			int length = header.getInt();
			return new String[]{String.valueOf(op), new String(exactly(length), StandardCharsets.UTF_8)};
		}

		private byte[] exactly(int length) throws IOException {
			byte[] out = new byte[length];
			int done = 0;
			while (done < length) {
				byte[] chunk = new byte[length - done];
				IntByReference read = new IntByReference();
				if (!Kernel32.INSTANCE.ReadFile(pipe, chunk, chunk.length, read, null) || read.getValue() <= 0) {
					throw new IOException("read failed: " + Kernel32.INSTANCE.GetLastError());
				}
				System.arraycopy(chunk, 0, out, done, read.getValue());
				done += read.getValue();
			}
			return out;
		}

		@Override
		public synchronized void write(int op, String json) throws IOException {
			byte[] bytes = frame(op, json);
			IntByReference written = new IntByReference();
			if (!Kernel32.INSTANCE.WriteFile(pipe, bytes, bytes.length, written, null) || written.getValue() != bytes.length) {
				throw new IOException("write failed: " + Kernel32.INSTANCE.GetLastError());
			}
		}

		@Override
		public void end() {
			Kernel32.INSTANCE.FlushFileBuffers(pipe);
			Kernel32.INSTANCE.DisconnectNamedPipe(pipe);
		}
	}

	private static final class SocketConn implements Conn {
		private static final String[] GONE = new String[0];
		private final SocketChannel channel;
		/** What came, read by a thread of its own (a socket reads and writes at once). */
		private final java.util.concurrent.BlockingQueue<String[]> came = new java.util.concurrent.LinkedBlockingQueue<>();

		SocketConn(SocketChannel channel) {
			this.channel = channel;
			Thread reader = new Thread(() -> {
				try {
					while (true) {
						ByteBuffer header = exactly(8).order(ByteOrder.LITTLE_ENDIAN);
						int op = header.getInt();
						int length = header.getInt();
						came.add(new String[]{String.valueOf(op), new String(exactly(length).array(), StandardCharsets.UTF_8)});
					}
				} catch (IOException e) {
					came.add(GONE);
				}
			}, "fake reader");
			reader.setDaemon(true);
			reader.start();
		}

		@Override
		public boolean ready() {
			return !came.isEmpty();
		}

		@Override
		public String[] read() throws IOException {
			String[] frame;
			try {
				frame = came.take();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new IOException("stopped");
			}
			if (frame == GONE) throw new IOException("closed");
			return frame;
		}

		private ByteBuffer exactly(int length) throws IOException {
			ByteBuffer out = ByteBuffer.allocate(length);
			while (out.hasRemaining()) {
				if (channel.read(out) < 0) throw new IOException("closed");
			}
			out.flip();
			return out;
		}

		@Override
		public synchronized void write(int op, String json) throws IOException {
			ByteBuffer out = ByteBuffer.wrap(frame(op, json));
			while (out.hasRemaining()) channel.write(out);
		}

		@Override
		public void end() {
			try {
				channel.close();
			} catch (IOException ignored) {
				// Gone.
			}
		}
	}

	private static byte[] frame(int op, String json) {
		byte[] body = json.getBytes(StandardCharsets.UTF_8);
		ByteBuffer frame = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
		frame.putInt(op).putInt(body.length).put(body);
		return frame.array();
	}

	// ------------------------------------------------------------------ helpers

	private static void await(DiscordPresence.State state, long millis) throws InterruptedException {
		long until = System.currentTimeMillis() + millis;
		while (DiscordPresence.state() != state && System.currentTimeMillis() < until) Thread.sleep(50);
	}

	/** The first message the fake got from the index on that contains the text, waiting for it; null when none came. */
	private static String waitFor(int from, String text, long millis) throws InterruptedException {
		long until = System.currentTimeMillis() + millis;
		while (System.currentTimeMillis() < until) {
			synchronized (GOT) {
				for (int i = from; i < GOT.size(); i++) if (GOT.get(i).contains(text)) return GOT.get(i);
			}
			Thread.sleep(50);
		}
		return null;
	}

	private static long at(String message) {
		synchronized (GOT) {
			int i = GOT.indexOf(message);
			return i < 0 ? -1 : GOT_AT.get(i);
		}
	}

	private static void expect(boolean ok, String what) {
		if (!ok) {
			FAILED.add(what);
			System.out.println("  failed: " + what);
		}
	}
}
