import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinBase;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;
import dev.v1zir.visuals.discord.DiscordIpc;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The Discord link's connection on Windows (DiscordIpc) against a fake Discord: a named pipe made as the Discord app
 * makes its own (discord-ipc-0) that answers the handshake, takes a message the mod sends while its reader waits, sends
 * three messages at once and then closes. A message must not wait for Discord's next one, every message must come
 * whole, and the close must be noticed ("DISCORD"). Fails on any of these.
 */
public final class DiscordPipeCheck {
	private static final String NAME = "\\\\.\\pipe\\discord-ipc-0";

	public static void main(String[] args) throws Exception {
		WinNT.HANDLE server = Kernel32.INSTANCE.CreateNamedPipe(NAME, WinBase.PIPE_ACCESS_DUPLEX,
			WinBase.PIPE_TYPE_BYTE | WinBase.PIPE_READMODE_BYTE | WinBase.PIPE_WAIT, 1, 65536, 65536, 0, null);
		if (server == null || WinBase.INVALID_HANDLE_VALUE.equals(server)) throw new IllegalStateException("no pipe: " + Kernel32.INSTANCE.GetLastError());
		List<String> got = Collections.synchronizedList(new ArrayList<>());
		long[] sentAt = new long[1];
		Thread fake = new Thread(() -> {
			try {
				boolean joined = Kernel32.INSTANCE.ConnectNamedPipe(server, null) || Kernel32.INSTANCE.GetLastError() == 535;
				if (!joined) throw new IOException("no client");
				String hello = readFrame(server);
				got.add(hello);
				writeFrame(server, 1, "{\"cmd\":\"DISPATCH\",\"evt\":\"READY\",\"data\":{\"v\":1}}");
				String asked = readFrame(server);
				got.add(asked);
				sentAt[0] = System.nanoTime();
				// Three at once, as Discord does when several events come together.
				StringBuilder big = new StringBuilder();
				for (int i = 0; i < 3000; i++) big.append('x');
				writeFrame(server, 1, "{\"cmd\":\"DISPATCH\",\"evt\":\"NOTIFICATION_CREATE\",\"data\":{\"n\":1}}");
				writeFrame(server, 1, "{\"cmd\":\"DISPATCH\",\"evt\":\"NOTIFICATION_CREATE\",\"data\":{\"n\":2,\"body\":\"" + big + "\"}}");
				writeFrame(server, 1, "{\"cmd\":\"DISPATCH\",\"evt\":\"NOTIFICATION_CREATE\",\"data\":{\"n\":3,\"body\":\"zażółć\"}}");
				Thread.sleep(800);
				Kernel32.INSTANCE.FlushFileBuffers(server);
				Kernel32.INSTANCE.DisconnectNamedPipe(server);
				Kernel32.INSTANCE.CloseHandle(server);
				got.add("closed");
			} catch (Exception e) {
				got.add("fake failed: " + e);
			}
		}, "fake Discord");
		fake.setDaemon(true);
		fake.start();

		DiscordIpc ipc = DiscordIpc.open();
		System.out.println("DISCORD connected to " + ipc.name());
		ipc.send(DiscordIpc.HANDSHAKE, "{\"v\":1,\"client_id\":\"123456789012345678\"}");
		DiscordIpc.Frame ready = ipc.read();
		System.out.println("DISCORD first message: op " + ready.op() + " " + ready.json());
		List<DiscordIpc.Frame> frames = Collections.synchronizedList(new ArrayList<>());
		Throwable[] ended = new Throwable[1];
		long[] endedAt = new long[1];
		Thread reader = new Thread(() -> {
			try {
				while (true) frames.add(ipc.read());
			} catch (Throwable t) {
				ended[0] = t;
				endedAt[0] = System.nanoTime();
			}
		}, "reader");
		reader.setDaemon(true);
		reader.start();
		Thread.sleep(400);
		// Sent while the reader waits for Discord: must go at once.
		long start = System.nanoTime();
		ipc.send(DiscordIpc.FRAME, "{\"cmd\":\"SUBSCRIBE\",\"evt\":\"NOTIFICATION_CREATE\",\"args\":{},\"nonce\":\"1\"}");
		double sendMs = (System.nanoTime() - start) / 1e6;
		System.out.printf("DISCORD a message sent while the reader waited took %.1f ms%n", sendMs);
		for (int i = 0; i < 100 && frames.size() < 3; i++) Thread.sleep(50);
		System.out.println("DISCORD messages read: " + frames.size());
		for (DiscordIpc.Frame frame : frames) {
			String json = frame.json();
			System.out.println("DISCORD   op " + frame.op() + ", " + json.length() + " characters: " + (json.length() > 90 ? json.substring(0, 90) + "..." : json));
		}
		reader.join(5000);
		double noticed = endedAt[0] == 0 ? -1 : (endedAt[0] - sentAt[0]) / 1e6 - 800;
		System.out.println("DISCORD the close was noticed: " + (ended[0] != null) + (ended[0] != null ? " (" + ended[0] + ", about " + Math.round(noticed) + " ms after)" : ""));
		System.out.println("DISCORD the fake Discord got: " + got);
		ipc.close();

		boolean ok = sendMs < 500 && frames.size() == 3 && ended[0] != null
			&& frames.get(1).json().length() > 3000 && frames.get(2).json().contains("żółć")
			&& got.size() >= 2 && got.get(0).contains("client_id") && got.get(1).contains("SUBSCRIBE");
		System.out.println("DISCORD " + (ok ? "OK" : "FAILED"));
		if (!ok) System.exit(1);
	}

	private static String readFrame(WinNT.HANDLE pipe) throws IOException {
		byte[] head = readExactly(pipe, 8);
		ByteBuffer header = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
		int op = header.getInt();
		int length = header.getInt();
		return "op " + op + " " + new String(readExactly(pipe, length), StandardCharsets.UTF_8);
	}

	private static byte[] readExactly(WinNT.HANDLE pipe, int length) throws IOException {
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

	private static void writeFrame(WinNT.HANDLE pipe, int op, String json) throws IOException {
		byte[] body = json.getBytes(StandardCharsets.UTF_8);
		ByteBuffer frame = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
		frame.putInt(op).putInt(body.length).put(body);
		byte[] bytes = frame.array();
		IntByReference written = new IntByReference();
		if (!Kernel32.INSTANCE.WriteFile(pipe, bytes, bytes.length, written, null) || written.getValue() != bytes.length) {
			throw new IOException("write failed: " + Kernel32.INSTANCE.GetLastError());
		}
	}
}
