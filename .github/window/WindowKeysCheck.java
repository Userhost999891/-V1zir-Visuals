import com.sun.jna.Native;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import dev.v1zir.visuals.render.window.WindowKeys;
import dev.v1zir.visuals.render.window.WindowLookup;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Typing into a Chromium app's window from another app, as the game does for Discord's window (Discord is built on
 * Chromium): Chrome opened on a page with a text field, put behind Notepad, then sent characters and keys the ways the
 * game can send them (WindowKeys), to its input window and to its frame, before and after a click on the field. The page
 * puts what its field holds in its title, read back here ("KEYS"). It reports what reached the page; only an error in
 * the code fails it.
 */
public final class WindowKeysCheck {
	private static final int WM_MOUSEMOVE = 0x200;
	private static final int WM_LBUTTONDOWN = 0x201;
	private static final int WM_LBUTTONUP = 0x202;
	private static final int WM_ACTIVATE = 0x006;
	private static final int WM_SETFOCUS = 0x007;
	private static final int WM_KILLFOCUS = 0x008;

	public static void main(String[] args) throws Exception {
		String chrome = null;
		for (String candidate : new String[]{"C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe",
			"C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe",
			"C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe"}) {
			if (Files.isRegularFile(Path.of(candidate))) {
				chrome = candidate;
				break;
			}
		}
		if (chrome == null) {
			System.out.println("KEYS no Chrome or Edge on this runner: not checked");
			return;
		}
		String exe = Path.of(chrome).getFileName().toString();
		Path dir = Files.createTempDirectory("v1zir-keys");
		Path page = dir.resolve("page.html");
		Files.writeString(page, "<!doctype html><meta charset=utf-8><title>V:</title>"
			+ "<body style='margin:0;background:#2b2d31'>"
			+ "<textarea id=t autofocus style='position:fixed;left:0;top:0;width:100%;height:100%;border:0;margin:0;font-size:30px'></textarea>"
			+ "<script>const t=document.getElementById('t');"
			+ "const show=()=>{document.title='V:'+t.value+(document.activeElement===t?'':' (blur)')+(window.entered?' [enter]':'');};"
			+ "t.addEventListener('input',show);t.addEventListener('blur',show);t.addEventListener('focus',show);"
			+ "addEventListener('keydown',e=>{if(e.key==='Enter'){e.preventDefault();window.entered=true;show();}});setInterval(show,300);</script>");
		Process browser = new ProcessBuilder(chrome, "--user-data-dir=" + dir.resolve("profile"), "--no-first-run",
			"--no-default-browser-check", "--disable-sync", "--window-size=700,400", "--app=" + page.toUri()).start();
		Process notepad = null;
		try {
			WinDef.HWND window = null;
			for (int i = 0; i < 100; i++) {
				Thread.sleep(200);
				window = WindowLookup.find(exe);
				if (window != null && WindowLookup.title(window).startsWith("V:")) break;
			}
			if (window == null || !WindowLookup.title(window).startsWith("V:")) {
				System.out.println("KEYS the page's window did not show (no desktop on this runner?): not checked; apps " + WindowLookup.apps());
				return;
			}
			Thread.sleep(1500);
			WinDef.HWND input = WindowLookup.inputOf(window);
			System.out.println("KEYS " + exe + ": frame " + className(window) + ", input window " + className(input) + ", title \"" + WindowLookup.title(window) + "\"");

			// Another app in front, as the game is.
			notepad = new ProcessBuilder("notepad.exe").start();
			WinDef.HWND pad = null;
			for (int i = 0; i < 50 && pad == null; i++) {
				Thread.sleep(200);
				pad = WindowLookup.find("notepad.exe");
			}
			if (pad != null) User32.INSTANCE.SetForegroundWindow(pad);
			Thread.sleep(800);
			System.out.println("KEYS in front: " + front() + "; the page says \"" + WindowLookup.title(window) + "\"");

			type("1 characters to the input window", window, input, "ab");
			type("2 characters to the frame", window, window, "cd");

			// The frame told it is active, as when it is clicked, without coming forward: Chromium gives its page the keys.
			activate(window, true);
			System.out.println("KEYS told it is active: in front " + front() + "; the page says \"" + WindowLookup.title(window) + "\"");
			type("3 told active, characters to the input window", window, input, "ef");
			type("4 told active, characters to the frame", window, window, "gh");
			type("5 told active, Polish letters to the input window", window, input, "\u0105\u0119\u017c");
			keys("6 told active, Backspace to the input window", window, input, WindowKeys.KEY_BACKSPACE);
			keys("7 told active, Backspace to the frame", window, window, WindowKeys.KEY_BACKSPACE);
			keys("8 told active, Enter to the input window", window, input, WindowKeys.KEY_ENTER);
			activate(window, false);
			type("9 told inactive again, characters to the input window", window, input, "ij");

			// A click on the page (the field fills it), as the player clicks Discord's message box.
			int[] at = WindowLookup.map(window, input, 200, 150);
			long point = (long) (at[1] & 0xFFFF) << 16 | (at[0] & 0xFFFF);
			User32.INSTANCE.PostMessage(input, WM_MOUSEMOVE, new WinDef.WPARAM(0), new WinDef.LPARAM(point));
			User32.INSTANCE.PostMessage(input, WM_LBUTTONDOWN, new WinDef.WPARAM(1), new WinDef.LPARAM(point));
			User32.INSTANCE.PostMessage(input, WM_LBUTTONUP, new WinDef.WPARAM(0), new WinDef.LPARAM(point));
			Thread.sleep(600);
			System.out.println("KEYS clicked the page: in front " + front() + "; the page says \"" + WindowLookup.title(window) + "\"");
			type("10 after the click, characters to the input window", window, input, "kl");
			if (pad != null) User32.INSTANCE.SetForegroundWindow(pad);
			Thread.sleep(600);
			System.out.println("KEYS Notepad in front again: " + front() + "; the page says \"" + WindowLookup.title(window) + "\"");
			type("11 behind Notepad again, characters to the input window", window, input, "mn");
			activate(window, true);
			type("12 told active again, characters to the input window", window, input, "op");
			activate(window, false);
			System.out.println("KEYS in front at the end: " + front());
		} finally {
			browser.destroyForcibly();
			if (notepad != null) notepad.destroyForcibly();
			Runtime.getRuntime().exec(new String[]{"taskkill", "/IM", "notepad.exe", "/F"}).waitFor();
		}
	}

	/** Tells the frame it is (or is no longer) the active window, as Windows tells it when it is clicked or left. */
	private static void activate(WinDef.HWND window, boolean active) throws InterruptedException {
		User32.INSTANCE.PostMessage(window, WM_ACTIVATE, new WinDef.WPARAM(active ? 1 : 0), new WinDef.LPARAM(0));
		User32.INSTANCE.PostMessage(window, active ? WM_SETFOCUS : WM_KILLFOCUS, new WinDef.WPARAM(0), new WinDef.LPARAM(0));
		Thread.sleep(400);
	}

	private static void type(String what, WinDef.HWND window, WinDef.HWND to, String text) throws InterruptedException {
		String before = WindowLookup.title(window);
		WindowKeys.type(to, text);
		Thread.sleep(700);
		System.out.println("KEYS " + what + " \"" + text + "\": \"" + before + "\" -> \"" + WindowLookup.title(window) + "\"");
	}

	private static void keys(String what, WinDef.HWND window, WinDef.HWND to, int key) throws InterruptedException {
		String before = WindowLookup.title(window);
		int vk = WindowKeys.virtualKey(key);
		WindowKeys.key(to, vk, key, 0, true);
		WindowKeys.key(to, vk, key, 0, false);
		Thread.sleep(700);
		System.out.println("KEYS " + what + ": \"" + before + "\" -> \"" + WindowLookup.title(window) + "\"");
	}

	private static String front() {
		WinDef.HWND hwnd = User32.INSTANCE.GetForegroundWindow();
		return hwnd == null ? "nothing" : "\"" + WindowLookup.title(hwnd) + "\" (" + className(hwnd) + ")";
	}

	private static String className(WinDef.HWND window) {
		if (window == null) return "none";
		char[] name = new char[256];
		User32.INSTANCE.GetClassName(window, name, name.length);
		return Native.toString(name);
	}
}
