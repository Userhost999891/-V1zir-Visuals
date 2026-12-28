package dev.v1zir.visuals.render.window;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32Util;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The windows of the apps open on Windows (Window Screen): the largest visible, titled window of an app by its file
 * name, the child that takes an app's input, and the apps there are. Windows only; elsewhere nothing is found.
 */
public final class WindowLookup {
	/** Parts of Windows itself, never an app to show. */
	private static final Set<String> SYSTEM = Set.of("explorer.exe", "textinputhost.exe", "applicationframehost.exe", "systemsettings.exe",
		"shellexperiencehost.exe", "searchhost.exe", "startmenuexperiencehost.exe", "lockapp.exe", "searchapp.exe");
	/** Child windows that draw but take no input. */
	private static final Set<String> NO_INPUT = Set.of("Intermediate D3D Window");
	private static final int WS_EX_TOOLWINDOW = 0x80;
	private static final int WS_EX_APPWINDOW = 0x40000;
	private static final int WS_EX_NOACTIVATE = 0x8000000;
	private static final int GW_OWNER = 4;
	private static final int GW_HWNDPREV = 3;
	private static final int LSFW_LOCK = 1;
	private static final int LSFW_UNLOCK = 2;
	private static final int SW_SHOWNOACTIVATE = 4;
	/** SetWindowPos's place for a window under all others. */
	private static final long HWND_BOTTOM = 1L;
	/** How long after a click on an app the game is kept in front of it. */
	private static final long HOLD_FRONT_MS = 2000L;
	private static final int DWMWA_CLOAKED = 14;
	/** Windows smaller than this (pixels across or down) are not an app's window. */
	private static final int MIN_SIZE = 80;
	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
	/** The game's window while an app clicked from it is held behind it, and until when (0 when not held). */
	private static volatile WinDef.HWND game;
	private static volatile long frontUntil;
	/** The apps last found with a window open (appsLater), when that look ended, and whether one is under way. */
	private static volatile List<String> found = List.of();
	private static volatile long foundAt;
	private static final AtomicBoolean looking = new AtomicBoolean();
	@Nullable
	private static ExecutorService looker;

	private WindowLookup() {
	}

	public static boolean supported() {
		return WINDOWS;
	}

	/**
	 * The apps with a window open as last found, and a new look in the background when that one is older than maxAge
	 * milliseconds. Going through every window on the desktop (often hundreds, each asked several things) takes many
	 * milliseconds, the first time far more: on the game's thread it made the click GUI stutter every few seconds.
	 * Empty until the first look is done. Any thread.
	 */
	public static List<String> appsLater(long maxAge) {
		if (supported() && System.currentTimeMillis() - foundAt >= maxAge && looking.compareAndSet(false, true)) {
			try {
				looker().execute(() -> {
					try {
						found = apps();
					} catch (RuntimeException | LinkageError e) {
						// No list this time (JNA missing or a call refused): the last one stays.
					} finally {
						foundAt = System.currentTimeMillis();
						looking.set(false);
					}
				});
			} catch (RuntimeException e) {
				looking.set(false);
			}
		}
		return found;
	}

	private static synchronized ExecutorService looker() {
		if (looker == null) {
			looker = Executors.newSingleThreadExecutor(task -> {
				Thread thread = new Thread(task, "V1zir open apps");
				thread.setDaemon(true);
				thread.setPriority(Thread.NORM_PRIORITY - 1);
				return thread;
			});
		}
		return looker;
	}

	/** The largest visible, titled window of the app whose file name is executable (e.g. Spotify.exe), or null. */
	@Nullable
	public static WinDef.HWND find(String executable) {
		if (!supported() || executable == null || executable.isBlank()) return null;
		String needle = executable.toLowerCase(Locale.ROOT);
		WinDef.HWND[] best = {null};
		long[] bestArea = {0L};
		User32.INSTANCE.EnumWindows((hwnd, data) -> {
			String image = image(hwnd);
			if (image != null && image.toLowerCase(Locale.ROOT).equals(needle)) {
				WinDef.RECT rect = new WinDef.RECT();
				if (User32.INSTANCE.GetWindowRect(hwnd, rect)) {
					long area = (long) (rect.right - rect.left) * (rect.bottom - rect.top);
					if (area > bestArea[0]) {
						bestArea[0] = area;
						best[0] = hwnd;
					}
				}
			}
			return true;
		}, null);
		return best[0];
	}

	/** The apps with a window open, by file name, sorted (this game and parts of Windows left out). */
	public static List<String> apps() {
		if (!supported()) return List.of();
		TreeSet<String> out = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		User32.INSTANCE.EnumWindows((hwnd, data) -> {
			String image = image(hwnd);
			if (image != null && !SYSTEM.contains(image.toLowerCase(Locale.ROOT))) out.add(image);
			return true;
		}, null);
		return new ArrayList<>(out);
	}

	/**
	 * The file name of the app of a window you could switch to (as Alt+Tab lists them), not this game's, or null: shown
	 * and titled, not hidden by Windows (a suspended app's or another desktop's window), no tool window, overlay or
	 * dialog of another window, and of a real size. Apps running only in the background have no such window.
	 */
	@Nullable
	private static String image(WinDef.HWND hwnd) {
		if (!User32.INSTANCE.IsWindowVisible(hwnd) || User32.INSTANCE.GetWindowTextLength(hwnd) == 0) return null;
		int style = User32.INSTANCE.GetWindowLong(hwnd, User32.GWL_EXSTYLE);
		boolean appWindow = (style & WS_EX_APPWINDOW) != 0;
		// Tool windows and overlays that never take the keys (a game overlay, a notification) are not apps' windows.
		if ((style & (WS_EX_TOOLWINDOW | WS_EX_NOACTIVATE)) != 0 && !appWindow) return null;
		if (!appWindow && User32.INSTANCE.GetWindow(hwnd, new WinDef.DWORD(GW_OWNER)) != null) return null;
		if (cloaked(hwnd)) return null;
		WinDef.RECT rect = new WinDef.RECT();
		if (!User32.INSTANCE.GetWindowRect(hwnd, rect)) return null;
		boolean minimized = Extra.INSTANCE.IsIconic(hwnd);
		if (!minimized && (rect.right - rect.left < MIN_SIZE || rect.bottom - rect.top < MIN_SIZE)) return null;
		IntByReference pid = new IntByReference();
		User32.INSTANCE.GetWindowThreadProcessId(hwnd, pid);
		if (pid.getValue() == 0 || pid.getValue() == ProcessHandle.current().pid()) return null;
		try {
			String path = Kernel32Util.QueryFullProcessImageName(pid.getValue(), 0);
			if (path == null) return null;
			return path.substring(Math.max(path.lastIndexOf('\\'), path.lastIndexOf('/')) + 1);
		} catch (RuntimeException e) {
			// An app run as administrator does not say what it is.
			return null;
		}
	}

	/**
	 * The window of an app that takes its mouse: the largest visible Chromium render widget among all its windows inside
	 * (Spotify, Discord; a hidden one is an old page's), else its largest visible child that takes input, else itself.
	 */
	public static WinDef.HWND inputOf(WinDef.HWND frame) {
		WinDef.HWND[] widget = {null};
		WinDef.HWND[] child = {null};
		long[] widgetArea = {0L};
		long[] childArea = {0L};
		User32.INSTANCE.EnumChildWindows(frame, (hwnd, data) -> {
			if (!User32.INSTANCE.IsWindowVisible(hwnd)) return true;
			char[] name = new char[256];
			User32.INSTANCE.GetClassName(hwnd, name, name.length);
			String type = Native.toString(name);
			if (NO_INPUT.contains(type)) return true;
			WinDef.RECT rect = new WinDef.RECT();
			if (!User32.INSTANCE.GetWindowRect(hwnd, rect)) return true;
			long area = (long) (rect.right - rect.left) * (rect.bottom - rect.top);
			if (type.equals("Chrome_RenderWidgetHostHWND")) {
				if (area > widgetArea[0]) {
					widgetArea[0] = area;
					widget[0] = hwnd;
				}
			} else if (area > childArea[0]) {
				childArea[0] = area;
				child[0] = hwnd;
			}
			return true;
		}, null);
		if (widget[0] != null) return widget[0];
		// No render widget that says it is visible (some report none while the app is behind the game): any render
		// widget, as before, which takes clicks all the same.
		WinDef.HWND any = User32.INSTANCE.FindWindowEx(frame, null, "Chrome_RenderWidgetHostHWND", null);
		if (any != null) return any;
		return child[0] != null ? child[0] : frame;
	}

	/** A point inside one window as the same point inside another (the app's frame to the window that takes its input). */
	public static int[] map(WinDef.HWND from, WinDef.HWND to, int x, int y) {
		if (from == null || to == null || from.equals(to)) return new int[]{x, y};
		WinDef.POINT point = new WinDef.POINT(x, y);
		Extra.INSTANCE.MapWindowPoints(from, to, point, 1);
		return new int[]{point.x, point.y};
	}

	/** user32 calls JNA's User32 does not have (loaded on first use, which is on Windows only). */
	private interface Extra extends StdCallLibrary {
		Extra INSTANCE = Native.load("user32", Extra.class, W32APIOptions.DEFAULT_OPTIONS);

		int MapWindowPoints(WinDef.HWND from, WinDef.HWND to, WinDef.POINT points, int count);

		boolean IsIconic(WinDef.HWND window);

		boolean ClientToScreen(WinDef.HWND window, WinDef.POINT point);

		boolean LockSetForegroundWindow(int code);
	}

	/** A point inside a window as a point on the screen (what a mouse wheel message carries). */
	public static int[] toScreen(WinDef.HWND window, int x, int y) {
		WinDef.POINT point = new WinDef.POINT(x, y);
		if (window != null) Extra.INSTANCE.ClientToScreen(window, point);
		return new int[]{point.x, point.y};
	}

	/** The desktop window manager's word on a window (loaded on first use, on Windows only). */
	private interface Dwm extends StdCallLibrary {
		Dwm INSTANCE = Native.load("dwmapi", Dwm.class, W32APIOptions.DEFAULT_OPTIONS);

		int DwmGetWindowAttribute(WinDef.HWND window, int attribute, IntByReference value, int size);
	}

	/** Whether Windows keeps the window out of sight though it says it is shown (a suspended app, another desktop). */
	private static boolean cloaked(WinDef.HWND hwnd) {
		try {
			IntByReference value = new IntByReference();
			return Dwm.INSTANCE.DwmGetWindowAttribute(hwnd, DWMWA_CLOAKED, value, 4) == 0 && value.getValue() != 0;
		} catch (UnsatisfiedLinkError | RuntimeException e) {
			return false;
		}
	}

	/**
	 * A click is about to go to an app from the game: while the game is in front, no other app may come forward for a
	 * moment. Apps built on Chromium (browsers, Spotify, Discord) bring their window forward when clicked, and on some
	 * PCs Windows lets them: a game in full screen would be swapped for the app.
	 */
	static void holdFront() {
		WinDef.HWND front = User32.INSTANCE.GetForegroundWindow();
		if (front == null || pid(front) != ProcessHandle.current().pid()) return;
		game = front;
		frontUntil = System.currentTimeMillis() + HOLD_FRONT_MS;
		Extra.INSTANCE.LockSetForegroundWindow(LSFW_LOCK);
	}

	/**
	 * Each tick while held (game thread): the app clicked (its window app) that came forward all the same, or over the
	 * game, goes behind it again; the hold ends after a moment.
	 */
	static void keepFront(@Nullable WinDef.HWND app) {
		if (frontUntil == 0L) return;
		WinDef.HWND own = game;
		if (own == null || System.currentTimeMillis() > frontUntil || !User32.INSTANCE.IsWindow(own)) {
			releaseFront();
			return;
		}
		if (app == null) return;
		long appPid = pid(app);
		WinDef.HWND front = User32.INSTANCE.GetForegroundWindow();
		if (front != null && !front.equals(own) && pid(front) == appPid) {
			// Once per click: brought back, the game stays where the player puts it after that.
			releaseFront();
			if (Extra.INSTANCE.IsIconic(own)) User32.INSTANCE.ShowWindow(own, WinUser.SW_RESTORE);
			User32.INSTANCE.SetForegroundWindow(own);
		} else if (own.equals(front) && above(app, own)) {
			// Still behind with the keys, but its window put over the game's.
			User32.INSTANCE.SetWindowPos(own, null, 0, 0, 0, 0, WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
		}
	}

	/** Whether the window is minimized (then it draws nothing, and gives no picture). */
	public static boolean minimized(@Nullable WinDef.HWND window) {
		return window != null && supported() && Extra.INSTANCE.IsIconic(window);
	}

	/**
	 * A minimized app's window shown again without taking the keys, and put behind the game when the game is in
	 * front: it draws again, so its picture comes, and the player stays in the game.
	 */
	public static void restoreBehind(@Nullable WinDef.HWND window) {
		if (window == null || !supported()) return;
		WinDef.HWND front = User32.INSTANCE.GetForegroundWindow();
		User32.INSTANCE.ShowWindow(window, SW_SHOWNOACTIVATE);
		boolean gameInFront = front != null && pid(front) == ProcessHandle.current().pid();
		User32.INSTANCE.SetWindowPos(window, gameInFront ? front : new WinDef.HWND(new Pointer(HWND_BOTTOM)), 0, 0, 0, 0,
			WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
	}

	/** A moment in which no other app may come forward over the game (an app is about to be opened from it). */
	public static void holdFrontNow() {
		holdFront();
	}

		/** Others may come forward again. */
	static void releaseFront() {
		if (frontUntil == 0L) return;
		frontUntil = 0L;
		game = null;
		Extra.INSTANCE.LockSetForegroundWindow(LSFW_UNLOCK);
	}

	/** Whether window a is above window b on the screen (both apps' own windows). */
	private static boolean above(WinDef.HWND a, WinDef.HWND b) {
		WinDef.DWORD previous = new WinDef.DWORD(GW_HWNDPREV);
		WinDef.HWND w = User32.INSTANCE.GetWindow(b, previous);
		for (int i = 0; w != null && i < 4096; i++) {
			if (w.equals(a)) return true;
			w = User32.INSTANCE.GetWindow(w, previous);
		}
		return false;
	}

	private static long pid(WinDef.HWND window) {
		IntByReference pid = new IntByReference();
		User32.INSTANCE.GetWindowThreadProcessId(window, pid);
		return pid.getValue() & 0xFFFFFFFFL;
	}

	/** The title of a window. */
	public static String title(WinDef.HWND window) {
		char[] title = new char[512];
		User32.INSTANCE.GetWindowText(window, title, title.length);
		return Native.toString(title);
	}
}
