package dev.v1zir.visuals.render.window;

import com.mojang.blaze3d.textures.GpuTextureView;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import dev.v1zir.visuals.V1zir;
import net.minecraft.client.MinecraftClient;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * One app's window as the game shows it (Window Screen in the world, Window HUD on the screen): found by the app's
 * file name, drawn into a bitmap by a thread of its own as often as asked while it is shown (twice a second while it
 * is not), the newest picture put into a texture on the render thread, and mouse messages sent to the window that
 * takes the app's input. A click keeps the game in front of the app (WindowLookup.holdFront). Told it is active
 * (focus), the app takes the game's keys too: characters as characters, the keys that type nothing as keys
 * (WindowKeys). Windows only.
 */
public final class WindowFeed {
	public static final int WM_MOUSEMOVE = 0x200;
	public static final int WM_LBUTTONDOWN = 0x201;
	public static final int WM_LBUTTONUP = 0x202;
	public static final int WM_RBUTTONDOWN = 0x204;
	public static final int WM_RBUTTONUP = 0x205;
	public static final int WM_MOUSEWHEEL = 0x20A;
	public static final int MK_LBUTTON = 1;
	public static final int MK_RBUTTON = 2;

	private final String name;
	private final Supplier<String> app;
	private final DoubleSupplier fps;
	private WindowCapture capture;
	private final WindowTexture texture = new WindowTexture();
	private volatile WinDef.HWND target;
	private volatile WinDef.HWND input;
	private volatile String targetApp;
	private volatile String title = "";
	/** The app's window told it is active (focus), to be told otherwise again; null while it takes no keys. */
	private volatile WinDef.HWND focused;
	/** The most characters a paste sends. */
	private static final int MAX_PASTE = 2000;
	private long inputFoundAt;
	private volatile long shownAt;
	private Thread thread;

	/** name names its thread; app is the app's file name and fps how often to capture while shown, both read live. */
	public WindowFeed(String name, Supplier<String> app, DoubleSupplier fps) {
		this.name = name;
		this.app = app;
		this.fps = fps;
	}

	/** Starts capturing (again). */
	public void start() {
		stop();
		// A capture of its own: a worker just stopped may still be finishing with the last one.
		WindowCapture own = new WindowCapture();
		capture = own;
		Thread worker = new Thread(() -> {
			boolean warned = false;
			try {
				while (!Thread.currentThread().isInterrupted()) {
					WinDef.HWND window = refresh(own);
					if (window == null) {
						title = "";
						pause(500L);
						continue;
					}
					title = WindowLookup.title(window);
					if (own.prepare(window) && own.capture(window)) {
						warned = false;
					} else if (!warned) {
						warned = true;
						V1zir.LOGGER.warn("{}: {} gave no picture", name, targetApp);
					}
					pause(interval());
				}
			} finally {
				own.close();
			}
		}, "V1zir " + name);
		worker.setDaemon(true);
		worker.setPriority(Thread.NORM_PRIORITY - 1);
		worker.start();
		thread = worker;
	}

	public void stop() {
		Thread worker = thread;
		thread = null;
		if (worker != null) worker.interrupt();
	}

	/** Stops capturing and lets go of the window and the texture. */
	public void close() {
		focus(false);
		stop();
		WindowLookup.releaseFront();
		target = null;
		input = null;
		title = "";
		MinecraftClient.getInstance().execute(texture::close);
	}

	/** The app's window (found again if it closed or the app changed), and the window that takes its input. */
	@Nullable
	private WinDef.HWND refresh(WindowCapture own) {
		String wanted = app.get();
		WinDef.HWND window = target;
		if (window == null || !wanted.equals(targetApp) || !User32.INSTANCE.IsWindow(window)) {
			window = WindowLookup.find(wanted);
			target = window;
			targetApp = wanted;
			input = null;
			WinDef.HWND told = focused;
			if (told != null && !told.equals(window)) {
				// Another window now (the app changed or reopened): the old one is told it is left.
				focused = null;
				if (User32.INSTANCE.IsWindow(told)) WindowKeys.activate(told, false);
			}
			if (window == null) return null;
			own.close();
			V1zir.LOGGER.info("{}: showing \"{}\" of {}", name, WindowLookup.title(window), wanted);
		}
		// Apps swap the window that takes the mouse (Chromium's render widget, on a new page): looked for again each second.
		WinDef.HWND in = input;
		long now = System.currentTimeMillis();
		if (in == null || now - inputFoundAt > 1000L || !User32.INSTANCE.IsWindow(in)) {
			input = WindowLookup.inputOf(window);
			inputFoundAt = now;
		}
		return window;
	}

	/** As often as asked while shown, twice a second when not. */
	private long interval() {
		if (System.currentTimeMillis() - shownAt > 1000L) return 500L;
		return (long) (1000.0 / Math.max(1.0, fps.getAsDouble()));
	}

	private static void pause(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** Render thread: the newest picture, if one came, into the texture. */
	public void upload() {
		WindowCapture own = capture;
		if (own == null) return;
		WindowCapture.Frame picture = own.take();
		if (picture != null) {
			texture.upload(picture);
			own.recycle(picture);
		}
	}

	/** Render thread: a picture shown as if the app had sent it (previews and the game tests). */
	public void show(WindowCapture.Frame picture) {
		texture.upload(picture);
	}

	/** Each client tick: after a click, the game stays in front of the app (WindowLookup.keepFront). */
	public void tick() {
		WindowLookup.keepFront(target);
	}

	/** It is being drawn: captured as often as asked from now on. */
	public void shown() {
		shownAt = System.currentTimeMillis();
	}

	@Nullable
	public GpuTextureView view() {
		return texture.view();
	}

	public int width() {
		return texture.width();
	}

	public int height() {
		return texture.height();
	}

	/**
	 * The apps with a window open (as WindowLookup found them), as choices, and the one chosen, spelled as it was chosen
	 * (kept as a choice while it is closed).
	 */
	public static List<String> choices(String current, List<String> apps) {
		List<String> choices = new ArrayList<>(apps);
		if (current == null || current.isBlank()) return choices;
		choices.removeIf(current::equalsIgnoreCase);
		choices.add(current);
		choices.sort(String.CASE_INSENSITIVE_ORDER);
		return choices;
	}

	/** The title of the app's window ("" while it is not found). */
	public String title() {
		return title;
	}

	/** Whether the app's window was found. */
	public boolean found() {
		return target != null;
	}

	/**
	 * A mouse message at a pixel of the picture (the window's inside), to the window that takes the app's input. A
	 * button pressed keeps the game in front of the app for a moment.
	 */
	public void post(int message, int buttons, int x, int y) {
		WinDef.HWND destination = input;
		if (destination == null) return;
		if (message == WM_LBUTTONDOWN || message == WM_RBUTTONDOWN) WindowLookup.holdFront();
		int[] at = WindowLookup.map(target, destination, x, y);
		long packed = (long) (at[1] & 0xFFFF) << 16 | (at[0] & 0xFFFF);
		User32.INSTANCE.PostMessage(destination, message, new WinDef.WPARAM(buttons), new WinDef.LPARAM(packed));
	}

	/** The mouse wheel turned over a pixel of the picture: notches up (positive) or down. */
	public void wheel(double notches, int x, int y) {
		WinDef.HWND destination = input;
		WinDef.HWND window = target;
		if (destination == null || window == null || notches == 0) return;
		// The wheel's message carries the point on the screen, and its turn in the high word of its first value.
		int[] screen = WindowLookup.toScreen(window, x, y);
		int delta = (int) Math.round(notches * 120.0);
		long packed = (long) (screen[1] & 0xFFFF) << 16 | (screen[0] & 0xFFFF);
		User32.INSTANCE.PostMessage(destination, WM_MOUSEWHEEL, new WinDef.WPARAM((long) (delta & 0xFFFF) << 16), new WinDef.LPARAM(packed));
	}

	/** Whether the app's window is minimized (it draws nothing then: restore() brings it back). */
	public boolean minimized() {
		return WindowLookup.minimized(target);
	}

	/** The app's window, minimized, shown again behind the game without taking the keys, so its picture comes. */
	public void restore() {
		WindowLookup.restoreBehind(target);
	}

	/**
	 * The game's keys to the app from now on (on), or no more (off). The app is told it is the active window, which it
	 * believes while it stays behind the game (WindowKeys.activate), and then told it is left. Any thread.
	 */
	public void focus(boolean on) {
		WinDef.HWND told = focused;
		if (on) {
			WinDef.HWND window = target;
			if (window == null || window.equals(told)) return;
			if (told != null) WindowKeys.activate(told, false);
			WindowKeys.activate(window, true);
			focused = window;
		} else if (told != null) {
			focused = null;
			if (User32.INSTANCE.IsWindow(told)) WindowKeys.activate(told, false);
		}
	}

	/** Whether the app takes the game's keys (focus). */
	public boolean focused() {
		return focused != null;
	}

	/**
	 * A key of the game (its GLFW key, scan code, modifiers and action) while the app takes the keys: the keys that type
	 * nothing (Enter, Backspace, Tab, Delete, the arrows, Home, End, Page Up and Down) go to the app as keys, Ctrl+V
	 * pastes the game's clipboard there as characters (the app never sees Ctrl held, which went to the game), and the
	 * rest are the app's as well, their characters coming as characters (type). F1 to F25 and Escape stay the game's:
	 * false for those.
	 */
	public boolean keyEvent(int key, int scancode, int modifiers, int action) {
		if (key == GLFW.GLFW_KEY_ESCAPE || key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) return false;
		boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && (modifiers & GLFW.GLFW_MOD_ALT) == 0;
		if (ctrl && key == GLFW.GLFW_KEY_V) {
			if (action != GLFW.GLFW_RELEASE) paste();
			return true;
		}
		int vk = WindowKeys.virtualKey(key);
		WinDef.HWND destination = keysTo();
		if (vk != 0 && destination != null) WindowKeys.key(destination, vk, key, scancode, action != GLFW.GLFW_RELEASE);
		return true;
	}

	/** Characters typed in the game, to the app. */
	public void type(String text) {
		WinDef.HWND destination = keysTo();
		if (destination != null && text != null && !text.isEmpty()) WindowKeys.type(destination, text);
	}

	/** The game's clipboard typed into the app, its lines joined by spaces (a line's end would send a message). */
	public void paste() {
		String text = MinecraftClient.getInstance().keyboard.getClipboard();
		if (text == null || text.isEmpty()) return;
		text = text.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ').replace('\t', ' ');
		if (text.length() > MAX_PASTE) text = text.substring(0, MAX_PASTE);
		type(text);
	}

	/** The window keys go to: the one that takes the app's input (Chromium's page), else its frame. */
	@Nullable
	private WinDef.HWND keysTo() {
		if (focused == null) return null;
		WinDef.HWND in = input;
		return in != null ? in : target;
	}
}
