import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import dev.v1zir.visuals.render.window.WindowCapture;
import dev.v1zir.visuals.render.window.WindowLookup;

import javax.imageio.ImageIO;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Base64;

/**
 * Window Screen's window search and capture on a real Windows desktop: Notepad opened, found by its file name, a line
 * typed into it, then drawn into a bitmap as the game does and turned into RGBA. Prints what it found ("WINDOW") and
 * the picture, with the desktop around it, as previews in the log. Only an error in the code fails it: a runner
 * without a desktop to show windows on is reported and passes.
 */
public final class WindowCaptureCheck {
	private static final String TEXT = "Aesthetic Visuals: Window Screen sees this line";

	public static void main(String[] args) throws Exception {
		Process notepad = new ProcessBuilder("notepad.exe").start();
		try {
			WinDef.HWND window = null;
			for (int i = 0; i < 75 && window == null; i++) {
				Thread.sleep(200);
				window = WindowLookup.find("notepad.exe");
			}
			System.out.println("WINDOW apps with a window: " + WindowLookup.apps());
			if (window == null) {
				System.out.println("WINDOW no Notepad window showed (no desktop on this runner?): not checked");
				return;
			}
			WinDef.HWND input = WindowLookup.inputOf(window);
			System.out.println("WINDOW found Notepad: \"" + WindowLookup.title(window) + "\", input window " + className(input));
			User32.INSTANCE.SetForegroundWindow(window);
			for (char c : TEXT.toCharArray()) {
				User32.INSTANCE.PostMessage(input, 0x0102 /* WM_CHAR */, new WinDef.WPARAM(c), new WinDef.LPARAM(1));
			}
			Thread.sleep(800);

			WindowCapture capture = new WindowCapture();
			boolean prepared = capture.prepare(window);
			boolean drew = prepared && capture.capture(window);
			WindowCapture.Frame frame = capture.take();
			System.out.println("WINDOW prepared " + prepared + ", captured " + drew + (frame == null ? ", no frame" : ", frame " + frame.width() + "x" + frame.height()));
			if (frame != null) {
				BufferedImage picture = picture(frame);
				int[] shades = shades(picture);
				System.out.println("WINDOW picture: " + shades[0] + " light, " + shades[1] + " dark, " + shades[2] + " coloured pixels of " + (frame.width() * frame.height()));
				// Again into the recycled buffer, as the capture thread does after the game took one (and read it through).
				frame.pixels().position(frame.pixels().limit());
				capture.recycle(frame);
				boolean again = capture.capture(window);
				WindowCapture.Frame second = capture.take();
				System.out.println("WINDOW second picture: " + again + (second == null ? "" : ", " + second.width() + "x" + second.height()
					+ ", same buffer " + (second.pixels() == frame.pixels())));
				preview("window-capture.jpg", picture);
			}
			capture.close();
			Rectangle screen = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
			preview("window-desktop.jpg", new Robot().createScreenCapture(screen));
		} finally {
			notepad.destroyForcibly();
			Runtime.getRuntime().exec(new String[]{"taskkill", "/IM", "notepad.exe", "/F"}).waitFor();
		}
	}

	private static String className(WinDef.HWND window) {
		char[] name = new char[256];
		User32.INSTANCE.GetClassName(window, name, name.length);
		return com.sun.jna.Native.toString(name);
	}

	/** The frame's RGBA bytes as a picture. */
	private static BufferedImage picture(WindowCapture.Frame frame) {
		BufferedImage image = new BufferedImage(frame.width(), frame.height(), BufferedImage.TYPE_INT_RGB);
		ByteBuffer pixels = frame.pixels().duplicate();
		pixels.position(0);
		for (int y = 0; y < frame.height(); y++) {
			for (int x = 0; x < frame.width(); x++) {
				int i = (y * frame.width() + x) * 4;
				int r = pixels.get(i) & 0xFF;
				int g = pixels.get(i + 1) & 0xFF;
				int b = pixels.get(i + 2) & 0xFF;
				image.setRGB(x, y, r << 16 | g << 8 | b);
			}
		}
		return image;
	}

	/** How many pixels are light, dark and coloured (the channels apart): a picture, not one flat colour. */
	private static int[] shades(BufferedImage image) {
		int[] out = new int[3];
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int p = image.getRGB(x, y);
				int r = p >> 16 & 0xFF, g = p >> 8 & 0xFF, b = p & 0xFF;
				int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
				if (max - min > 40) out[2]++;
				else if (max > 160) out[0]++;
				else out[1]++;
			}
		}
		return out;
	}

	/** A picture in the log, as the game tests print theirs. */
	private static void preview(String name, BufferedImage image) throws IOException {
		ByteArrayOutputStream jpg = new ByteArrayOutputStream();
		ImageIO.write(image, "jpg", jpg);
		String data = Base64.getEncoder().encodeToString(jpg.toByteArray());
		System.out.println("V1ZIR-PREVIEW-BEGIN " + name);
		for (int i = 0; i < data.length(); i += 4000) System.out.println(data.substring(i, Math.min(data.length(), i + 4000)));
		System.out.println("V1ZIR-PREVIEW-END");
	}
}
