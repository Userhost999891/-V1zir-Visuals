package dev.v1zir.visuals.gui.menu;

import net.minecraft.client.gui.screen.Screen;
import org.jetbrains.annotations.Nullable;

/**
 * How a screen opened from the main menu comes in: up out of the pane that has just filled the screen ({@link MenuPane}),
 * settling from slightly smaller (ScreenMixin draws it around the screen). The time advances by at most a thirtieth of a
 * second per frame, so a screen that is slow to open the first time (classes loading, world or server icons decoding)
 * still plays its whole entrance after the hitch instead of jumping to its end; the pane covers the moment the hitch
 * happens.
 */
public final class ScreenTransition {
	private static final float ENTER_SECONDS = 0.32f;
	static final float MAX_STEP = 1f / 30f;

	@Nullable
	private static Screen entering;
	private static float progress;
	private static long lastFrame;

	private ScreenTransition() {
	}

	/** The screen about to be set comes in with the entrance; called right before it is set. */
	static void enter(Screen screen) {
		entering = screen;
		progress = 0f;
		lastFrame = 0L;
	}

	/** Per frame, from ScreenMixin: how far this screen has come in, 1 when it is not coming in (or done). */
	public static float progress(Screen screen) {
		if (screen != entering) return 1f;
		long now = System.nanoTime();
		if (lastFrame != 0L) progress += Math.min((now - lastFrame) / 1.0e9f, MAX_STEP) / ENTER_SECONDS;
		lastFrame = now;
		if (progress >= 1f) {
			entering = null;
			return 1f;
		}
		return progress;
	}

	/**
	 * A spring's way from 0 to 1 over t from 0 to 1, critically damped: it starts softly, is quick in the middle and
	 * comes to rest without passing its end.
	 */
	static float spring(float t) {
		if (t <= 0f) return 0f;
		if (t >= 1f) return 1f;
		float k = 8.5f * t;
		// The curve ends a hair below 1; the rest is spread over it.
		return (float) ((1.0 - (1.0 + k) * Math.exp(-k)) / 0.99807);
	}
}
