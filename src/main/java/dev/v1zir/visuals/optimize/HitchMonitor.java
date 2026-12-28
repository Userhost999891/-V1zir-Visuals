package dev.v1zir.visuals.optimize;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.gui.hud.Notifications;
import dev.v1zir.visuals.render.font.Icons;
import net.minecraft.client.MinecraftClient;

import javax.management.NotificationEmitter;
import javax.management.openmbean.CompositeData;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Finds what is behind sudden drops of the frame rate (hitches): a frame that takes far longer than those around it.
 * The client's own work is timed in a few parts each frame (its tick, the world's effects, the post effects, the
 * HUD, its menus), and so are the other screens and the drawing of the GUI, to see where a frame goes; Java's garbage
 * collection reports its pauses. A hitch is written to the log (latest.log) with the time of
 * each part in that frame and any pause of the collector that fell in it, at most once every few seconds, and once a
 * minute a summary. When hitches come again and again, a notification says once what is behind them: the collector
 * (give the game more memory), the client's own work (which part), or the game itself (chunks, the server).
 * Render thread only, but for the collector's reports.
 */
public final class HitchMonitor {
	public static final int TICK = 0;
	public static final int WORLD = 1;
	public static final int POST = 2;
	public static final int HUD = 3;
	/** The client's own screens (the click GUI, its menus) building their elements. */
	public static final int MENU = 4;
	/** Any other screen (the game's, other mods') building its elements. */
	public static final int SCREEN = 5;
	/** The game drawing the GUI's elements (GuiRenderer): sorting, vertices, the draws, on the processor. */
	public static final int DRAW = 6;
	/**
	 * The game showing the finished frame (RenderSystem.flipFrame): the swap, where the processor waits while the graphics
	 * card is frames behind or for V-Sync, and the window's events (keys and clicks handled there).
	 */
	public static final int SHOW = 7;
	/** The wait for the next frame at a capped frame rate (Max Framerate, FramePacer). */
	public static final int CAP = 8;
	private static final String[] PARTS = {"client tick", "world effects", "post effects", "HUD", "menus", "other screens", "drawing the GUI",
		"showing the frame", "the frame rate cap"};
	/** Parts below this are the client's own work; the rest is timed to show where a frame goes. */
	private static final int OURS = SCREEN;
	/** A frame is a hitch from this long, and when it takes this many times the usual. */
	private static final long MIN_HITCH_NANOS = 50_000_000L;
	private static final float HITCH_FACTOR = 3f;
	private static final long LOG_EVERY_NANOS = 5_000_000_000L;
	private static final long SUMMARY_NANOS = 60_000_000_000L;
	/** The type of the collector's reports (com.sun.management), read through the plain management interfaces. */
	private static final String GC_NOTIFICATION = "com.sun.management.gc.notification";
	/** Collector pauses this long count as stutter. */
	private static final long LONG_PAUSE_MS = 60L;

	private static final long[] spent = new long[PARTS.length];
	/** Each part's time over the frames since resetTotals, and how many frames that was (the game test reads them). */
	private static final long[] totals = new long[PARTS.length];
	private static long totalFrames;
	/**
	 * Textures made on the graphics card this frame and since resetTotals (GlStateManagerMixin). Settled frames make
	 * none; one that makes some each frame (a picture drawn again at a new size) keeps the driver allocating.
	 */
	private static int texturesThisFrame;
	private static long texturesTotal;
	/** The game test: how often textures were made from each place (traceTextures), or null. */
	private static Map<String, Integer> textureMakers;
	private static long lastFrame;
	private static float usual = 16_000_000f;
	private static long lastLogged;
	private static long windowStart;
	private static int hitches;
	private static long worst;
	private static volatile long pauseNanos;
	private static volatile long pauseWorstMs;
	private static volatile int longPauses;
	private static volatile String lastPause = "";
	private static boolean warned;
	/** The graphics card notice (the client's effects take much of a slow frame) was shown this session. */
	private static boolean gpuWarned;
	/** In this minute's hitches: how much of their time was the client's own work, and which part the most. */
	private static long hitchTime;
	private static long hitchOurs;
	private static final long[] hitchParts = new long[PARTS.length];
	private static boolean started;

	/**
	 * A session of one screen (the click GUI from opening to closing): its frames, how even they came, the worst of
	 * them and what it was made of, the collector's pauses and the memory made a frame, written to the log as it ends.
	 */
	private static final long SESSION_MIN_NANOS = 2_000_000_000L;
	/** Frame times in quarter milliseconds, up to 100 ms (the last bucket holds the longer ones). */
	private static final int[] sessionFrameTimes = new int[400];
	private static String session;
	private static long sessionBegun;
	private static long sessionFrames;
	private static long sessionNanos;
	private static long sessionWorst;
	private static String sessionWorstParts = "";
	/** Each part's time over the session's frames. */
	private static final long[] sessionSpent = new long[PARTS.length];
	private static long sessionAllocated;
	private static volatile int sessionPauses;
	private static volatile long sessionPauseMs;

	private HitchMonitor() {
	}

	/** Listens to the collector's pauses (once, at start). */
	public static void start() {
		if (started) return;
		started = true;
		try {
			for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
				if (!(bean instanceof NotificationEmitter emitter)) continue;
				emitter.addNotificationListener((notification, handback) -> {
					if (!GC_NOTIFICATION.equals(notification.getType()) || !(notification.getUserData() instanceof CompositeData data)) return;
					String name = String.valueOf(data.get("gcName"));
					// Concurrent collectors report whole cycles, most of which run beside the game: only pauses count.
					if (name.contains("Concurrent") || name.contains("Cycles")) return;
					if (!(data.get("gcInfo") instanceof CompositeData gc) || !(gc.get("duration") instanceof Long duration)) return;
					long ms = duration;
					pauseNanos += ms * 1_000_000L;
					if (ms > pauseWorstMs) pauseWorstMs = ms;
					sessionPauses++;
					sessionPauseMs += ms;
					if (ms >= LONG_PAUSE_MS) {
						longPauses++;
						Runtime runtime = Runtime.getRuntime();
						lastPause = String.format(Locale.ROOT, "%s %d ms, heap %d of %d MB", name, ms,
							(runtime.totalMemory() - runtime.freeMemory()) >> 20, runtime.maxMemory() >> 20);
						V1zir.LOGGER.info("Hitch: garbage collection paused the game ({})", lastPause);
					}
				}, null, null);
			}
		} catch (Throwable e) {
			// A Java without the management extensions: frames are still timed.
			V1zir.LOGGER.debug("Garbage collection pauses are not reported here", e);
		}
	}

	public static long begin() {
		return System.nanoTime();
	}

	/** Adds the time since begin to a part of this frame. */
	public static void end(int part, long begun) {
		spent[part] += System.nanoTime() - begun;
	}

	/** A texture was made on the graphics card (TextureCountMixin). */
	public static void textureMade() {
		texturesThisFrame++;
		Map<String, Integer> makers = textureMakers;
		if (makers != null) makers.merge(maker(), 1, Integer::sum);
	}

	/** The game test: from now on, notes where each texture is made, until traceTextures(false). */
	public static void traceTextures(boolean on) {
		textureMakers = on ? new HashMap<>() : null;
	}

	/** The game test: where the textures made since traceTextures(true) were made, the most first, each with its count. */
	public static List<String> textureMakers() {
		Map<String, Integer> makers = textureMakers;
		if (makers == null) return List.of();
		List<Map.Entry<String, Integer>> sorted = new ArrayList<>(makers.entrySet());
		sorted.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
		List<String> out = new ArrayList<>();
		for (Map.Entry<String, Integer> entry : sorted) out.add(entry.getValue() + "x " + entry.getKey());
		return out;
	}

	/** The first few calls outside the graphics code that led to the texture. */
	private static String maker() {
		StringBuilder out = new StringBuilder();
		int shown = 0;
		for (StackTraceElement frame : new Throwable().getStackTrace()) {
			String type = frame.getClassName();
			if (type.equals(HitchMonitor.class.getName()) || type.startsWith("com.mojang.blaze3d.")) continue;
			if (shown > 0) out.append(" < ");
			out.append(type.substring(type.lastIndexOf('.') + 1)).append('.').append(frame.getMethodName());
			if (++shown == 6) break;
		}
		return out.toString();
	}

	/** Once per finished frame (Optimizations.endFrame). */
	public static void endFrame() {
		long now = System.nanoTime();
		long frame = lastFrame == 0L ? 0L : now - lastFrame;
		lastFrame = now;
		if (windowStart == 0L) windowStart = now;
		MinecraftClient client = MinecraftClient.getInstance();
		// Loading, a paused or hidden window and the frames around them say nothing about smoothness.
		boolean counts = frame > 0L && client.getOverlay() == null && client.isWindowFocused() && client.world != null;
		if (counts) {
			if (frame > MIN_HITCH_NANOS && frame > usual * HITCH_FACTOR) hitch(now, frame);
			else usual += (Math.min(frame, MIN_HITCH_NANOS) - usual) * 0.05f;
		}
		if (session != null && frame > 0L && client.getOverlay() == null && client.isWindowFocused()) sessionFrame(frame);
		for (int i = 0; i < spent.length; i++) {
			totals[i] += spent[i];
			spent[i] = 0L;
		}
		texturesTotal += texturesThisFrame;
		texturesThisFrame = 0;
		totalFrames++;
		pauseNanos = 0L;
		if (now - windowStart >= SUMMARY_NANOS) {
			if (hitches > 0) {
				V1zir.LOGGER.info("Hitches in the last minute: {}, the worst {} ms; usual frame {} ms; collector pauses of {} ms or more: {} (worst {} ms)",
					hitches, worst / 1_000_000L, String.format(Locale.ROOT, "%.1f", usual / 1.0e6f), LONG_PAUSE_MS, longPauses, pauseWorstMs);
			}
			if (GpuTimer.measured() && client.world != null) {
				V1zir.LOGGER.info("Graphics card per frame: {}", gpuParts(0.05f));
				gpuNotice(client);
			}
			// Not in the game test (software rendering there hitches all the time; its log has the lines anyway).
			if (hitches >= 5 && !warned && !"loopback".equals(System.getProperty("v1zir.messages.relay"))) {
				warned = true;
				Notifications.push(Icons.CPU, "Lag spikes: " + hitches + " in a minute", cause(), false);
				V1zir.LOGGER.info("Hitches: {}", cause());
			}
			windowStart = now;
			hitchTime = 0L;
			hitchOurs = 0L;
			for (int i = 0; i < hitchParts.length; i++) hitchParts[i] = 0L;
			hitches = 0;
			worst = 0L;
			longPauses = 0;
			pauseWorstMs = 0L;
		}
	}

	/** Starts timing a screen's session (the click GUI as it opens); it ends with sessionEnd. Render thread. */
	public static void sessionStart(String name) {
		if (session != null) sessionEnd();
		session = name;
		sessionBegun = System.nanoTime();
		sessionFrames = 0L;
		sessionNanos = 0L;
		sessionWorst = 0L;
		sessionWorstParts = "";
		Arrays.fill(sessionFrameTimes, 0);
		Arrays.fill(sessionSpent, 0L);
		sessionPauses = 0;
		sessionPauseMs = 0L;
		sessionAllocated = allocatedBytes();
	}

	/** A frame of the session; spent still holds its parts. */
	private static void sessionFrame(long frame) {
		sessionFrames++;
		sessionNanos += frame;
		sessionFrameTimes[(int) Math.min(sessionFrameTimes.length - 1, frame / 250_000L)]++;
		for (int i = 0; i < spent.length; i++) sessionSpent[i] += spent[i];
		if (frame <= sessionWorst) return;
		sessionWorst = frame;
		StringBuilder parts = new StringBuilder();
		for (int i = 0; i < spent.length; i++) {
			if (spent[i] < 500_000L) continue;
			parts.append(parts.length() == 0 ? "" : ", ").append(PARTS[i]).append(' ').append(String.format(Locale.ROOT, "%.1f", spent[i] / 1.0e6)).append(" ms");
		}
		if (pauseNanos > 0L) parts.append(parts.length() == 0 ? "" : ", ").append("garbage collection ").append(pauseNanos / 1_000_000L).append(" ms");
		if (texturesThisFrame > 0) parts.append(parts.length() == 0 ? "" : ", ").append(texturesThisFrame).append(" textures made");
		sessionWorstParts = parts.length() == 0 ? "the game itself" : parts.toString();
	}

	/**
	 * Ends the session: one line in the log (latest.log) with its frame rate, where a frame's time went on average
	 * (the parts timed), how even the frames came (the slowest one in a hundred), the worst frame and its parts, the
	 * collector's pauses, the memory made a frame and the client's passes on the graphics card. A session of a moment
	 * is not written. Render thread.
	 */
	public static void sessionEnd() {
		String name = session;
		if (name == null) return;
		session = null;
		if (System.nanoTime() - sessionBegun < SESSION_MIN_NANOS || sessionFrames < 10L) return;
		// The time the slowest 1 % of frames take or more: what is felt as stutter.
		long slowest = Math.max(1L, sessionFrames / 100L);
		int bucket = sessionFrameTimes.length - 1;
		for (long seen = sessionFrameTimes[bucket]; bucket > 0 && seen < slowest; ) seen += sessionFrameTimes[--bucket];
		double average = sessionNanos / 1.0e6 / sessionFrames;
		long allocated = allocatedBytes();
		String memory = allocated >= 0L && sessionAllocated >= 0L
			? String.format(Locale.ROOT, "; %.0f kB of memory made a frame", (allocated - sessionAllocated) / 1024.0 / sessionFrames) : "";
		StringBuilder parts = new StringBuilder();
		for (int i = 0; i < sessionSpent.length; i++) {
			double ms = sessionSpent[i] / 1.0e6 / sessionFrames;
			if (ms >= 0.05) parts.append(parts.length() == 0 ? "" : ", ").append(PARTS[i]).append(' ').append(String.format(Locale.ROOT, "%.2f", ms)).append(" ms");
		}
		V1zir.LOGGER.info("{}: {} s, {} frames, {} ms a frame ({} FPS{}), the slowest 1 % {} ms or more, the worst {} ms ({}); garbage collection {} pauses, {} ms in all{}{}",
			name, String.format(Locale.ROOT, "%.1f", sessionNanos / 1.0e9), sessionFrames, String.format(Locale.ROOT, "%.1f", average),
			Math.round(1000.0 / average), parts.length() == 0 ? "" : "; of that " + parts, String.format(Locale.ROOT, "%.1f", bucket * 0.25),
			String.format(Locale.ROOT, "%.1f", sessionWorst / 1.0e6), sessionWorstParts, sessionPauses, sessionPauseMs, memory,
			GpuTimer.measured() ? "; graphics card a frame: " + gpuParts(0.05f) : "");
	}

	/** Bytes this thread has made since it started, or -1 where Java does not say. */
	private static long allocatedBytes() {
		try {
			return ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean bean ? bean.getCurrentThreadAllocatedBytes() : -1L;
		} catch (Throwable e) {
			return -1L;
		}
	}

	/** Starts the totals over (the game test measures a scene with them). */
	public static void resetTotals() {
		for (int i = 0; i < totals.length; i++) totals[i] = 0L;
		totalFrames = 0L;
		texturesTotal = 0L;
	}

	/** Textures made on the graphics card per frame since resetTotals. */
	public static double texturesPerFrame() {
		return totalFrames == 0L ? 0.0 : (double) texturesTotal / totalFrames;
	}

	/** A part's average time per frame since resetTotals, in milliseconds. */
	public static double averageMs(int part) {
		return totalFrames == 0L ? 0.0 : totals[part] / 1.0e6 / totalFrames;
	}

	/** Frames finished since resetTotals. */
	public static long totalFrames() {
		return totalFrames;
	}

	/** What the hitches of this minute were mostly made of, in words for the player. */
	private static String cause() {
		if (longPauses >= 2) return "Java stops to free memory: give Minecraft more RAM (4-6 GB) in the launcher";
		if (hitchTime > 0L && hitchOurs * 3L > hitchTime) {
			int most = 0;
			for (int i = 1; i < OURS; i++) if (hitchParts[i] > hitchParts[most]) most = i;
			return "Aesthetic Visuals' " + PARTS[most] + " (turn off heavy modules there)";
		}
		if (hitchTime > 0L && hitchParts[SHOW] * 2L > hitchTime) return "the graphics card or its driver: frames wait to be shown (lower the render distance or the shaders)";
		return "Minecraft itself (chunks loading, the server, other mods), not Aesthetic Visuals";
	}

	private static void hitch(long now, long frame) {
		hitches++;
		worst = Math.max(worst, frame);
		hitchTime += frame;
		for (int i = 0; i < spent.length; i++) {
			if (i < OURS) hitchOurs += spent[i];
			hitchParts[i] += spent[i];
		}
		if (now - lastLogged < LOG_EVERY_NANOS) return;
		lastLogged = now;
		StringBuilder parts = new StringBuilder();
		long ours = 0L;
		boolean others = false;
		for (int i = 0; i < spent.length; i++) {
			if (i < OURS) ours += spent[i];
			if (spent[i] < 1_000_000L) continue;
			// The client's own parts after its total, then the game's after a semicolon.
			parts.append(i >= OURS && !others ? "; " : ", ").append(PARTS[i]).append(' ').append(spent[i] / 1_000_000L).append(" ms");
			if (i >= OURS) others = true;
		}
		long pause = pauseNanos;
		if (texturesThisFrame > 0) parts.append("; ").append(texturesThisFrame).append(texturesThisFrame == 1 ? " texture" : " textures").append(" made");
		String card = GpuTimer.measured() ? "; Aesthetic Visuals on the graphics card " + gpuParts(0.5f) : "";
		V1zir.LOGGER.info("Hitch: a frame took {} ms (usually {} ms); V1zir's own work {} ms{}{}{}", frame / 1_000_000L,
			String.format(Locale.ROOT, "%.1f", usual / 1.0e6f), ours / 1_000_000L, parts, pause > 0L ? "; garbage collection " + pause / 1_000_000L + " ms" : "", card);
	}

	/** The client's parts on the graphics card that take at least min ms per frame, costliest first, in words. */
	private static String gpuParts(float min) {
		StringBuilder out = new StringBuilder();
		boolean[] done = new boolean[GpuTimer.GUI + 1];
		for (int n = 0; n <= GpuTimer.GUI; n++) {
			int best = -1;
			for (int i = 0; i <= GpuTimer.GUI; i++) {
				if (!done[i] && GpuTimer.ms(i) >= min && (best < 0 || GpuTimer.ms(i) > GpuTimer.ms(best))) best = i;
			}
			if (best < 0) break;
			done[best] = true;
			if (out.length() > 0) out.append(", ");
			out.append(GpuTimer.name(best)).append(' ').append(String.format(Locale.ROOT, "%.1f", GpuTimer.ms(best))).append(" ms");
		}
		return out.length() == 0 ? "none" : out.toString();
	}

	/**
	 * Once a session: when frames are slow (under about 55 FPS) and the client's own passes take much of each on the
	 * graphics card, says which one and how long, as that is what to lower or turn off. Not in the game test.
	 */
	private static void gpuNotice(MinecraftClient client) {
		if (gpuWarned || "loopback".equals(System.getProperty("v1zir.messages.relay"))) return;
		float frameMs = usual / 1.0e6f;
		float effects = GpuTimer.effects();
		int costliest = GpuTimer.costliest();
		if (frameMs < 18f || costliest < 0 || effects < frameMs * 0.35f) return;
		gpuWarned = true;
		String text = String.format(Locale.ROOT, "%s takes %.1f ms of each frame on your graphics card: lower its quality or turn it off",
			GpuTimer.name(costliest), GpuTimer.ms(costliest));
		Notifications.push(Icons.CPU, "Low FPS: " + GpuTimer.name(costliest), text, false);
		V1zir.LOGGER.info("Low FPS: {} (frames {} ms, V1zir's passes {} ms on the graphics card)", text, String.format(Locale.ROOT, "%.1f", frameMs),
			String.format(Locale.ROOT, "%.1f", effects));
	}
}
