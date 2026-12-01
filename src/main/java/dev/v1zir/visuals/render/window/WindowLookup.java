package dev.v1zir.visuals.render.window;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.Kernel32Util;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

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

	private WindowLookup() {
	}

	public static boolean supported() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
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

	/** The file name of the app of a visible, titled top-level window (not this game), or null. */
	@Nullable
	private static String image(WinDef.HWND hwnd) {
		if (!User32.INSTANCE.IsWindowVisible(hwnd) || User32.INSTANCE.GetWindowTextLength(hwnd) == 0) return null;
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
	}

	/** The title of a window. */
	public static String title(WinDef.HWND window) {
		char[] title = new char[512];
		User32.INSTANCE.GetWindowText(window, title, title.length);
		return Native.toString(title);
	}
}
