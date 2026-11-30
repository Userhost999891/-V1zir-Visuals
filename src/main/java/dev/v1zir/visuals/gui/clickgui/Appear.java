package dev.v1zir.visuals.gui.clickgui;

import java.util.Arrays;

/**
 * Cards whose pictures come in one after another as a page opens (or as they scroll into view): a few start each
 * frame, and each grows into place over a moment, so a tab full of live pictures fills in smoothly instead of all at
 * once in one heavy frame.
 */
final class Appear {
	/** How long one picture takes to come in, seconds. */
	private static final float SECONDS = 0.16f;
	/** How many pictures may start coming in each frame. */
	private static final int PER_FRAME = 5;

	/** Per card: 0..1 how far it has come in, below 0 while it waits its turn. */
	private float[] state = new float[0];
	private int budget;
	private float dt;

	/** Called once a frame, before the cards: how many there are, and the frame's seconds. */
	void frame(int count, float dt) {
		if (state.length != count) {
			state = new float[count];
			Arrays.fill(state, -1f);
		}
		budget = PER_FRAME;
		this.dt = dt;
	}

	/** Every picture comes in again (the page opened anew, or shows other cards). */
	void restart() {
		Arrays.fill(state, -1f);
	}

	/** How far card i's picture has come in (0..1, eased); a card waiting its turn is 0, and may start now. */
	float of(int i) {
		if (i < 0 || i >= state.length) return 1f;
		if (state[i] < 0f) {
			if (budget <= 0) return 0f;
			budget--;
			state[i] = 0f;
		}
		state[i] = Math.min(1f, state[i] + dt / SECONDS);
		float t = state[i];
		return t * t * (3f - 2f * t);
	}

	/** How far in from each side a picture of this size still is. */
	static float inset(float size, float in) {
		return size * 0.09f * (1f - in);
	}

	/** How far below its place it still is. */
	static float rise(float in) {
		return 3f * (1f - in);
	}
}
