package dev.v1zir.visuals.browser;

import com.mojang.blaze3d.textures.GpuTextureView;
import dev.v1zir.visuals.V1zir;
import net.dimaskama.mcef.api.MCEFApi;
import net.dimaskama.mcef.api.MCEFBrowser;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import org.cef.CefClient;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * The one Chromium browser of the Browser HUD, run by MCEF Modern (DimasKama, LGPL-2.1, bundled in the mod's jar).
 * MCEF starts only when the browser is first wanted: the first time it installs Chromium into config/mcef-modern, on
 * 64-bit Windows unpacked from the mod's own jar (jcefmaven finds it there), elsewhere downloaded (about 150 MB), which
 * status() reports. Everything here runs on the render thread; coordinates are
 * the browser's own pixels.
 */
public final class Browser {
	public static final String GOOGLE = "https://www.google.com";
	public static final String YOUTUBE = "https://www.youtube.com";
	public static final String DISCORD = "https://discord.com/app";

	@Nullable
	private static MCEFBrowser browser;
	@Nullable
	private static String failure;
	private static boolean started;
	private static String first = GOOGLE;
	private static int width = -1;
	private static int height = -1;
	/** The zoom level the page was given last, the page it was given for, and frames since (zoom goes per site). */
	private static double zoomLevel = Double.NaN;
	private static String zoomedUrl = "";
	private static int zoomFrames;
	/** The page the scrollbars were last made thin and dark on, and frames since. */
	private static String styledUrl = "";
	private static int styleFrames;
	/** Progress and when it was sampled, and how fast it goes (per second, smoothed), for secondsLeft. */
	private static float sampleProgress = -1f;
	private static long sampleTime;
	private static float rate = -1f;
	/**
	 * How often Chromium draws the page while it is on the screen (30 on the HUD, 60 full screen), what it was told last,
	 * and when the page was last drawn: one not drawn for a second (another screen, the HUD hidden) is drawn once a
	 * second, which costs next to nothing, until it shows again.
	 */
	private static int frameRate = 30;
	private static int toldRate = -1;
	private static long drawnAt;
	private static final long ASLEEP_AFTER_MS = 1000L;
	/** Pages that are never drawn (Discord's app in the background): what they paint is not copied into the game. */
	private static final java.util.Set<Object> UNSEEN = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
	/** The longest the game waits for Chromium to close when it quits. */
	private static final long SHUTDOWN_WAIT_MS = 3000L;

	private Browser() {
	}

	/** The address of a home page by its name (Google, YouTube, Discord). */
	public static String home(String name) {
		return switch (name) {
			case "YouTube" -> YOUTUBE;
			case "Discord" -> DISCORD;
			default -> GOOGLE;
		};
	}

	/** Asks for the browser at url: starts MCEF the first time, and opens the page once it is ready. */
	public static void start(String url) {
		if (browser != null || failure != null) return;
		if (!started) first = url;
		try {
			if (!started) prepareAwt();
			started = true;
			CompletableFuture<MCEFApi> future = MCEFApi.initialize().getFuture();
			if (future.isCompletedExceptionally()) {
				failure = reason(future);
				V1zir.LOGGER.warn("Browser could not start: {}", failure);
				return;
			}
			MCEFApi api = future.getNow(null);
			if (api == null) return;
			// Before the first page, which asks for focus as it loads (FocusLoop), and gets the message router's
			// function only when the router was there before it (DiscordAlerts).
			CefClient client = client(api);
			if (client != null) {
				FocusLoop.guard(client);
				DiscordAlerts.prepare(client);
			}
			browser = api.createBrowser(first, false);
			// Without MCEF's field, the page's own client, as soon as the page exists.
			if (client == null) FocusLoop.guard(browser.getCefBrowser().getClient());
			// Small on the HUD it needs no more than 30 frames a second; full screen gets 60 (BrowserScreen).
			toldRate = -1;
			drawnAt = System.currentTimeMillis();
			fullScreen(false);
			width = -1;
			height = -1;
		} catch (Throwable t) {
			failure = describe(t);
			V1zir.LOGGER.warn("Browser could not start", t);
		}
	}

	/**
	 * How often Chromium draws the page: 30 times a second while it is the HUD's small window (each frame it draws is
	 * copied into the game, which costs the game frames), 60 full screen.
	 */
	public static void fullScreen(boolean on) {
		frameRate = on ? 60 : 30;
		pace();
	}

	/** Each tick: a page that has not been drawn for a second goes down to one frame a second. */
	public static void tick() {
		pace();
	}

	/** Tells Chromium the frame rate the page should have now, only when it changed. */
	private static void pace() {
		MCEFBrowser page = browser;
		if (page == null) return;
		int wanted = System.currentTimeMillis() - drawnAt > ASLEEP_AFTER_MS ? 1 : frameRate;
		if (wanted == toldRate) return;
		toldRate = wanted;
		try {
			page.getCefBrowser().setWindowlessFrameRate(wanted);
		} catch (RuntimeException e) {
			V1zir.LOGGER.debug("Could not set the browser's frame rate", e);
		}
	}

	/** Whether what a page paints is copied into the game (MCEF's paint, MCEFBrowserImplMixin): not for pages never drawn. */
	public static boolean shown(Object page) {
		return !UNSEEN.contains(page);
	}

	/**
	 * The game is quitting (instead of MCEF's own close, which waits for Chromium to finish starting however long that
	 * takes): the pages close, then Chromium, if it is running, given a few seconds at most; still starting, it is left
	 * to end with the game.
	 */
	public static void shutdown() {
		close();
		try {
			MCEFApi.Initialization init = net.dimaskama.mcef.impl.MCEFApiImpl.getInitialization();
			if (init == null) return;
			MCEFApi api = init.getFuture().getNow(null);
			if (!(api instanceof net.dimaskama.mcef.impl.MCEFApiImpl running)) {
				V1zir.LOGGER.info("Browser: Chromium was still starting as the game quit; not waiting for it");
				return;
			}
			Thread closer = new Thread(running::close, "V1zir browser shutdown");
			closer.setDaemon(true);
			closer.start();
			closer.join(SHUTDOWN_WAIT_MS);
			if (closer.isAlive()) V1zir.LOGGER.warn("Browser: Chromium did not close within {} ms; the game quits without waiting", SHUTDOWN_WAIT_MS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (Throwable t) {
			V1zir.LOGGER.warn("Browser: Chromium did not close cleanly", t);
		}
	}

	/** MCEF's one client, which its pages share (a private field of MCEF Modern's API object); null if not found. */
	@Nullable
	private static CefClient client(MCEFApi api) {
		try {
			Field field = api.getClass().getDeclaredField("client");
			field.setAccessible(true);
			return (CefClient) field.get(api);
		} catch (ReflectiveOperationException | RuntimeException e) {
			V1zir.LOGGER.warn("Browser: MCEF's client was not found (no Discord alerts)", e);
			return null;
		}
	}

	/**
	 * Chromium's callbacks run on AWT's event thread. MCEF starts Chromium from a thread of Java's common pool, which
	 * on newer Java (25) is an "innocuous" thread whose class loader cannot see the mods' classes; an event thread
	 * made from it inherits that. It is made here instead, from the game's thread, and given the mod's class loader.
	 */
	private static void prepareAwt() {
		try {
			ClassLoader loader = Browser.class.getClassLoader();
			java.awt.EventQueue.invokeLater(() -> {
				Thread thread = Thread.currentThread();
				thread.setContextClassLoader(loader);
				// Chromium's callbacks failing there printed only "Exception in thread ...": the whole error, logged.
				thread.setUncaughtExceptionHandler((t, e) -> logAwt(e));
			});
		} catch (Throwable t) {
			V1zir.LOGGER.debug("AWT's event thread not prepared", t);
		}
	}

	/** An error on AWT's event thread, written out whole (to the log, or to the process's own error stream if that fails). */
	private static void logAwt(Throwable error) {
		java.io.StringWriter text = new java.io.StringWriter();
		try {
			error.printStackTrace(new java.io.PrintWriter(text, true));
		} catch (Throwable t) {
			text.append(error.getClass().getName()).append(" (its stack could not be printed: ").append(String.valueOf(t)).append(')');
		}
		try {
			V1zir.LOGGER.error("Browser (Chromium's thread): {}", text);
		} catch (Throwable t) {
			try {
				java.io.FileOutputStream err = new java.io.FileOutputStream(java.io.FileDescriptor.err);
				err.write(("Browser (Chromium's thread): " + text + System.lineSeparator()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
				err.flush();
			} catch (Throwable ignored) {
				// Nowhere left to write it.
			}
		}
	}

	public static boolean ready() {
		return browser != null;
	}

	/** What is happening while the browser is not ready yet (downloading, starting), or why it failed; empty once ready. */
	public static String status() {
		if (failure != null) return "Browser failed: " + failure;
		if (browser != null) return "";
		float progress = progress();
		return stage() + (progress >= 0f ? String.format(Locale.ROOT, " %d%%", Math.round(progress * 100f)) : "");
	}

	/** Why the browser could not start, or null. */
	@Nullable
	public static String failure() {
		return failure;
	}

	/** The step the browser's start is at: downloading, unpacking or installing Chromium, or starting it. */
	public static String stage() {
		if (!started) return "Starting the browser";
		try {
			return switch (MCEFApi.initialize().getStage()) {
				case DOWNLOADING -> "Downloading Chromium";
				case EXTRACTING -> "Unpacking Chromium";
				case INSTALL -> "Installing Chromium";
				case INITIALIZING -> "Starting Chromium";
				case DONE -> "Opening the page";
				default -> "Looking for Chromium";
			};
		} catch (Throwable t) {
			return "Starting the browser";
		}
	}

	/** Whether Chromium is being downloaded, which happens only the first time. */
	public static boolean downloading() {
		if (!started || browser != null || failure != null) return false;
		try {
			return MCEFApi.initialize().getStage() == MCEFApi.Initialization.Stage.DOWNLOADING;
		} catch (Throwable t) {
			return false;
		}
	}

	/** 0 to 1 while Chromium downloads, unpacks or installs, -1 when there is no measure. */
	public static float progress() {
		if (browser != null || failure != null || !started) return -1f;
		try {
			float pct = MCEFApi.initialize().getPercentage();
			return pct < 0f ? -1f : Math.min(1f, pct / 100f);
		} catch (Throwable t) {
			return -1f;
		}
	}

	/**
	 * Roughly how many seconds the current step has left, from how fast its progress has gone lately; -1 while that is
	 * not known yet. Called every frame the loading window is drawn.
	 */
	public static int secondsLeft() {
		float p = progress();
		long now = System.nanoTime();
		if (p < 0f || sampleProgress < 0f || p < sampleProgress) {
			// No measure, the first one, or a new step that starts again from zero.
			sampleProgress = p;
			sampleTime = now;
			rate = -1f;
			return -1;
		}
		double elapsed = (now - sampleTime) / 1.0e9;
		if (elapsed >= 0.5) {
			float latest = (float) ((p - sampleProgress) / elapsed);
			rate = rate < 0f ? latest : rate * 0.75f + latest * 0.25f;
			sampleProgress = p;
			sampleTime = now;
		}
		if (rate <= 1.0e-4f) return -1;
		return Math.round((1f - p) / rate);
	}

	/** The browser's page as a texture, or null before it has painted; asked for only where it is drawn (it wakes the page). */
	@Nullable
	public static GpuTextureView view() {
		if (browser == null) return null;
		drawnAt = System.currentTimeMillis();
		if (toldRate != frameRate) pace();
		return browser.getTextureView();
	}

	/** The page's size in pixels; only an actual change goes to Chromium. */
	public static void resize(int w, int h) {
		if (browser == null || w < 8 || h < 8 || w == width && h == height) return;
		width = w;
		height = h;
		browser.resize(w, h);
	}

	/**
	 * One more page, never shown: size w by h, drawing once a second at most (Discord's app in the background,
	 * DiscordAlerts). Null before MCEF is ready.
	 */
	@Nullable
	public static MCEFBrowser createHidden(String url, int w, int h) {
		try {
			MCEFApi api = MCEFApi.initialize().getFuture().getNow(null);
			if (api == null) return null;
			MCEFBrowser page = api.createBrowser(url, false);
			UNSEEN.add(page);
			page.resize(w, h);
			try {
				page.getCefBrowser().setWindowlessFrameRate(1);
			} catch (Throwable ignored) {
				// The default rate, then.
			}
			return page;
		} catch (Throwable t) {
			V1zir.LOGGER.warn("Hidden page not opened", t);
			return null;
		}
	}

	/** Runs a script in the page the player sees. */
	public static void execute(String script) {
		if (browser == null) return;
		try {
			browser.getCefBrowser().executeJavaScript(script, url(), 0);
		} catch (Throwable t) {
			V1zir.LOGGER.debug("Script not run", t);
		}
	}

	public static void close() {
		DiscordAlerts.stop();
		if (browser != null) {
			try {
				browser.close();
			} catch (Throwable t) {
				V1zir.LOGGER.warn("Browser did not close cleanly", t);
			}
		}
		browser = null;
		toldRate = -1;
		width = -1;
		height = -1;
		zoomLevel = Double.NaN;
		zoomedUrl = "";
		styledUrl = "";
	}

	/**
	 * Lays the page out as if it were cssWidth pixels wide, scaled to fit the browser's width (never enlarged above its
	 * own size): in a small window a page keeps the layout it has on a computer instead of a squeezed one with
	 * scrollbars. Called every frame the page is drawn; Chromium only hears of a change, of a new page (it keeps zoom
	 * per site) and once a second besides, in case a page reset it.
	 */
	public static void fitWidth(int cssWidth) {
		fitWidth(cssWidth, 1.0);
	}

	/**
	 * As fitWidth(cssWidth), for a page rendered at supersample times the size it is drawn at: the zoom may go up to
	 * that, so the page looks no larger than at 100% once drawn smaller.
	 */
	public static void fitWidth(int cssWidth, double supersample) {
		if (browser == null || width <= 0) return;
		zoom(cssWidth <= 0 ? supersample : Math.min(supersample, width / (double) cssWidth));
	}

	/** The page at the given zoom (1 = 100%); see fitWidth. */
	public static void zoom(double factor) {
		if (browser == null) return;
		double level = Math.log(Math.max(0.25, Math.min(4.0, factor))) / Math.log(1.2);
		String now = url();
		boolean changed = Double.isNaN(zoomLevel) || Math.abs(level - zoomLevel) > 1.0e-3 || !now.equals(zoomedUrl);
		if (changed || ++zoomFrames >= 60) {
			zoomFrames = 0;
			zoomLevel = level;
			zoomedUrl = now;
			try {
				browser.getCefBrowser().setZoomLevel(level);
			} catch (Throwable t) {
				V1zir.LOGGER.debug("Zoom not set", t);
			}
		}
		styleScrollbars(now);
	}

	/**
	 * Thin, dark scrollbars instead of Chromium's broad white ones, on every page: set on the page's root element from
	 * script (allowed under a page's content security policy), when a page opens and again a little later, once it
	 * has loaded.
	 */
	private static void styleScrollbars(String now) {
		boolean fresh = !now.equals(styledUrl);
		if (fresh) {
			styledUrl = now;
			styleFrames = 0;
		}
		styleFrames++;
		if (!fresh && styleFrames != 45 && styleFrames != 180) return;
		try {
			browser.getCefBrowser().executeJavaScript("(function(){var r=document.documentElement;if(!r)return;"
				+ "r.style.setProperty('scrollbar-width','thin');r.style.setProperty('scrollbar-color','rgba(255,255,255,0.28) transparent');})();",
				now, 0);
		} catch (Throwable t) {
			V1zir.LOGGER.debug("Scrollbars not styled", t);
		}
	}

	// ------------------------------------------------------------------ navigation

	public static void load(String url) {
		if (browser == null) {
			first = url;
			return;
		}
		browser.getCefBrowser().loadURL(url);
	}

	/** What was typed in the address bar: an address as it is (https:// added if missing), anything else searched for. */
	public static void go(String typed) {
		String text = typed.trim();
		if (text.isEmpty()) return;
		boolean address = text.startsWith("http://") || text.startsWith("https://")
			|| !text.contains(" ") && text.contains(".") && !text.endsWith(".");
		if (address) load(text.startsWith("http") ? text : "https://" + text);
		else load(GOOGLE + "/search?q=" + java.net.URLEncoder.encode(text, java.nio.charset.StandardCharsets.UTF_8));
	}

	public static void back() {
		if (browser != null && browser.getCefBrowser().canGoBack()) browser.getCefBrowser().goBack();
	}

	public static void forward() {
		if (browser != null && browser.getCefBrowser().canGoForward()) browser.getCefBrowser().goForward();
	}

	public static void reload() {
		if (browser != null) browser.getCefBrowser().reload();
	}

	public static String url() {
		if (browser == null) return first;
		String url = browser.getCefBrowser().getURL();
		return url == null || url.isEmpty() ? first : url;
	}

	// ------------------------------------------------------------------ input (the browser's pixels)

	public static void focus(boolean focused) {
		if (browser != null) browser.setFocus(focused);
	}

	public static void mouseMoved(int x, int y) {
		if (browser != null) browser.onMouseMoved(x, y);
	}

	public static void mouseClicked(int x, int y, MouseInput button, boolean doubled) {
		if (browser != null) browser.onMouseClicked(new Click(x, y, button), doubled);
	}

	public static void mouseReleased(int x, int y, MouseInput button) {
		if (browser != null) browser.onMouseReleased(new Click(x, y, button));
	}

	public static void mouseScrolled(int x, int y, double amount) {
		if (browser != null) browser.onMouseScrolled(x, y, amount);
	}

	/** A key for the page, with its real scan code so that Backspace, Enter and shortcuts work on Windows (BrowserKeys). */
	public static void keyPressed(KeyInput input) {
		if (browser == null) return;
		if (!BrowserKeys.pressed(browser.getCefBrowser(), input)) browser.onKeyPressed(input);
	}

	public static void keyReleased(KeyInput input) {
		if (browser == null) return;
		if (!BrowserKeys.released(browser.getCefBrowser(), input)) browser.onKeyReleased(input);
	}

	public static void charTyped(CharInput input) {
		if (browser != null) browser.onCharTyped(input);
	}

	private static String reason(CompletableFuture<?> future) {
		try {
			future.join();
			return "unknown";
		} catch (Throwable t) {
			return describe(t);
		}
	}

	/** The innermost cause of a failure (MCEF and the future wrap it twice), as its kind and message. */
	private static String describe(Throwable t) {
		Throwable root = t;
		while (root.getCause() != null && root.getCause() != root) root = root.getCause();
		return root.getClass().getSimpleName() + (root.getMessage() != null ? ": " + root.getMessage() : "");
	}
}
