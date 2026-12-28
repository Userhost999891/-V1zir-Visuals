package dev.v1zir.visuals.render.window;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

/**
 * The game's keys for an app's window (Window HUD and the Discord window): what the player types goes as characters
 * (WM_CHAR, as the game read them with the player's keyboard layout, Polish letters too), and the keys that type
 * nothing (Enter, Backspace, Delete, Tab, the arrows, Home, End, Page Up and Down, F1 to F12) as the key going down and
 * up with its scan code. Letters never go as keys: the app's own message loop would turn each into its character
 * again, and it would come twice. Windows only.
 */
public final class WindowKeys {
	public static final int WM_KEYDOWN = 0x100;
	public static final int WM_KEYUP = 0x101;
	public static final int WM_CHAR = 0x102;
	private static final int WM_ACTIVATE = 0x006;
	private static final int WM_SETFOCUS = 0x007;
	private static final int WM_KILLFOCUS = 0x008;
	private static final int MAPVK_VK_TO_VSC = 0;
	/** The game's (GLFW's) numbers of the keys that type nothing, kept here so this needs nothing of the game's. */
	public static final int KEY_ESCAPE = 256;
	public static final int KEY_ENTER = 257;
	public static final int KEY_TAB = 258;
	public static final int KEY_BACKSPACE = 259;
	public static final int KEY_INSERT = 260;
	public static final int KEY_DELETE = 261;
	public static final int KEY_RIGHT = 262;
	public static final int KEY_LEFT = 263;
	public static final int KEY_DOWN = 264;
	public static final int KEY_UP = 265;
	public static final int KEY_PAGE_UP = 266;
	public static final int KEY_PAGE_DOWN = 267;
	public static final int KEY_HOME = 268;
	public static final int KEY_END = 269;
	public static final int KEY_F1 = 290;
	public static final int KEY_F12 = 301;
	public static final int KEY_KP_ENTER = 335;

	private WindowKeys() {
	}

	/** user32's MapVirtualKey, which JNA's User32 does not have. */
	private interface Keys extends StdCallLibrary {
		Keys INSTANCE = Native.load("user32", Keys.class, W32APIOptions.DEFAULT_OPTIONS);

		int MapVirtualKey(int code, int mapType);
	}

	/** A game (GLFW) key that types nothing, as a Windows virtual key; 0 for any other (it goes as its character). */
	public static int virtualKey(int key) {
		return switch (key) {
			case KEY_ENTER, KEY_KP_ENTER -> 0x0D;
			case KEY_BACKSPACE -> 0x08;
			case KEY_TAB -> 0x09;
			case KEY_ESCAPE -> 0x1B;
			case KEY_DELETE -> 0x2E;
			case KEY_INSERT -> 0x2D;
			case KEY_HOME -> 0x24;
			case KEY_END -> 0x23;
			case KEY_PAGE_UP -> 0x21;
			case KEY_PAGE_DOWN -> 0x22;
			case KEY_LEFT -> 0x25;
			case KEY_UP -> 0x26;
			case KEY_RIGHT -> 0x27;
			case KEY_DOWN -> 0x28;
			default -> key >= KEY_F1 && key <= KEY_F12 ? 0x70 + key - KEY_F1 : 0;
		};
	}

	/** Whether the virtual key is one of the extended keys (the arrows and the block above them, the keypad's Enter). */
	private static boolean extended(int vk, int key) {
		return vk >= 0x21 && vk <= 0x28 || vk == 0x2D || vk == 0x2E || key == KEY_KP_ENTER;
	}

	/**
	 * A key going down (or up) in the window: vk a virtual key, scancode the game's (Windows' own scan code, the extended
	 * flag at 0x100; 0 when unknown, then worked out from the key).
	 */
	public static void key(WinDef.HWND window, int vk, int glfwKey, int scancode, boolean down) {
		if (window == null || vk == 0) return;
		int scan = scancode & 0xFF;
		if (scan == 0) {
			try {
				scan = Keys.INSTANCE.MapVirtualKey(vk, MAPVK_VK_TO_VSC) & 0xFF;
			} catch (UnsatisfiedLinkError | RuntimeException ignored) {
				// No scan code: apps read the virtual key.
			}
		}
		boolean ext = (scancode & 0x100) != 0 || extended(vk, glfwKey);
		// One press; the scan code; the extended flag; for a key going up, its previous state (down) and the transition.
		long flags = 1L | (long) scan << 16 | (ext ? 1L << 24 : 0L);
		if (!down) flags |= 1L << 30 | 1L << 31;
		User32.INSTANCE.PostMessage(window, down ? WM_KEYDOWN : WM_KEYUP, new WinDef.WPARAM(vk), new WinDef.LPARAM(flags));
	}

	/**
	 * Tells an app's frame it is (or no longer is) the active window, as Windows tells it when it is clicked or left. An
	 * app built on Chromium (Discord, Spotify, a browser) takes the keys sent to it only while it thinks it is active;
	 * told so, it takes them and stays behind the game. Told it is not, it lets them go again (and shows its own
	 * notifications again, which it holds back while it is active).
	 */
	public static void activate(WinDef.HWND frame, boolean active) {
		if (frame == null) return;
		User32.INSTANCE.PostMessage(frame, WM_ACTIVATE, new WinDef.WPARAM(active ? 1 : 0), new WinDef.LPARAM(0));
		User32.INSTANCE.PostMessage(frame, active ? WM_SETFOCUS : WM_KILLFOCUS, new WinDef.WPARAM(0), new WinDef.LPARAM(0));
	}

	/** Characters typed, one message each (a character beyond the first 65536 as its two UTF-16 halves). */
	public static void type(WinDef.HWND window, String text) {
		if (window == null || text == null) return;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			User32.INSTANCE.PostMessage(window, WM_CHAR, new WinDef.WPARAM(c), new WinDef.LPARAM(1L));
		}
	}
}
