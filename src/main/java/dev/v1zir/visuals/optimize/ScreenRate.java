package dev.v1zir.visuals.optimize;

import dev.v1zir.visuals.V1zir;
import net.minecraft.client.util.Window;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

/**
 * How often the computer's screens show a new picture: what cannot be seen any sooner need not be drawn more often. The
 * fastest screen counts (the game's window can be on any of them). Under 120 pictures a second it is a whole number of
 * times the screen's own rate, 120 for a 60 Hz one: what is drawn at this rate is then never a whole picture behind, and
 * moves as evenly from one picture to the next as if it were drawn in every frame. Render thread only.
 */
public final class ScreenRate {
	private static final int LEAST = 120;
	private static final int MOST = 500;
	private static final long LOOK_NANOS = 15_000_000_000L;
	private static long interval = 1_000_000_000L / LEAST;
	private static long lookedAt;
	private static long window = -1L;

	private ScreenRate() {
	}

	/** Nanoseconds from one of the screen's pictures to the next. */
	public static long interval() {
		long now = System.nanoTime();
		Window current = V1zir.mc().getWindow();
		// Looked up again when the window changes its size, and now and then (a screen can be plugged in).
		long size = (long) current.getWidth() << 32 | current.getHeight();
		if (size != window || now - lookedAt > LOOK_NANOS) {
			window = size;
			lookedAt = now;
			int rate = fastest();
			if (rate > 0 && rate < LEAST) rate *= Math.ceilDiv(LEAST, rate);
			interval = 1_000_000_000L / Math.clamp(rate, LEAST, MOST);
		}
		return interval;
	}

	private static int fastest() {
		int rate = 0;
		PointerBuffer screens = GLFW.glfwGetMonitors();
		for (int i = 0; screens != null && i < screens.limit(); i++) {
			GLFWVidMode mode = GLFW.glfwGetVideoMode(screens.get(i));
			if (mode != null) rate = Math.max(rate, mode.refreshRate());
		}
		return rate;
	}
}
