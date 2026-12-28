package dev.v1zir.visuals.util;

/**
 * A value that moves to its target over a set time along a cubic Bézier curve, as CSS transitions do, restarting
 * from where it is whenever the target changes. The curves with control points above 1 overshoot a little and settle
 * back, which gives the snappy "boing" the Target HUD's Classic and Card styles move with.
 * <p>
 * Adapted from the Animation and Easing classes of bkclient (Copyright (c) 2026 bkclient), used under its licence
 * (see THIRD_PARTY_NOTICES.md); rewritten for this mod.
 */
public final class Tween {
	/** Overshoots by about a tenth and settles: the Classic and Card styles' main curve. */
	public static final Curve SNAPPY = new Curve(0.45f, 1.45f, 0.49f, 1.15f);
	/** A smaller overshoot, for sizes and the whole panel's contents. */
	public static final Curve SIZE = new Curve(0.27f, 1.09f, 0.49f, 1.06f);
	/** Ease in and out, no overshoot: counting numbers. */
	public static final Curve EASE_IN_OUT = new Curve(0.42f, 0f, 0.58f, 1f);
	/** Pulls back a little before it goes: HUD elements leaving. */
	public static final Curve BACK = new Curve(0.62f, -0.16f, 0.8f, 0.37f);
	/** Fast start, gentle stop: chat bubbles coming in. */
	public static final Curve OUT_CUBIC = new Curve(0.33f, 1f, 0.68f, 1f);
	/** A little past the end and back: the chat's input coming up. */
	public static final Curve BACK_OUT = new Curve(0.34f, 1.56f, 0.64f, 1f);

	private final long durationMs;
	private Curve curve;
	private float value;
	private float from;
	private float target;
	private long start;

	public Tween(long durationMs, float initial, Curve curve) {
		this.durationMs = Math.max(1L, durationMs);
		this.curve = curve;
		this.value = initial;
		this.from = initial;
		this.target = initial;
	}

	/** Moves towards target (restarting from the current value when the target changed) and returns the value now. */
	public float update(float newTarget) {
		long now = System.currentTimeMillis();
		if (newTarget != target) {
			from = value;
			target = newTarget;
			start = now;
		}
		long elapsed = now - start;
		if (elapsed >= durationMs) {
			value = target;
		} else {
			float t = elapsed / (float) durationMs;
			value = from + (target - from) * curve.at(t);
		}
		return value;
	}

	public float update(boolean on) {
		return update(on ? 1f : 0f);
	}

	/** The curve of the moves from now on (a move under way finishes along the new one). */
	public Tween curve(Curve curve) {
		this.curve = curve;
		return this;
	}

	public float target() {
		return target;
	}

	public float value() {
		return value;
	}

	public void snap(float v) {
		value = v;
		from = v;
		target = v;
	}

	/** A cubic Bézier from (0, 0) to (1, 1) through the control points (x1, y1) and (x2, y2), read as y for a given x. */
	public static final class Curve {
		private final float x1;
		private final float y1;
		private final float x2;
		private final float y2;

		public Curve(float x1, float y1, float x2, float y2) {
			this.x1 = x1;
			this.y1 = y1;
			this.x2 = x2;
			this.y2 = y2;
		}

		public float at(float x) {
			if (x <= 0f) return 0f;
			if (x >= 1f) return 1f;
			// The curve's parameter for this x: Newton's method, falling back to bisection where it is flat.
			float t = x;
			for (int i = 0; i < 6; i++) {
				float err = bezier(t, x1, x2) - x;
				float slope = slope(t, x1, x2);
				if (Math.abs(err) < 1e-4f) return bezier(t, y1, y2);
				if (Math.abs(slope) < 1e-5f) break;
				t -= err / slope;
			}
			float lo = 0f;
			float hi = 1f;
			t = x;
			for (int i = 0; i < 24; i++) {
				float v = bezier(t, x1, x2);
				if (Math.abs(v - x) < 1e-4f) break;
				if (v < x) lo = t;
				else hi = t;
				t = (lo + hi) * 0.5f;
			}
			return bezier(t, y1, y2);
		}

		private static float bezier(float t, float p1, float p2) {
			float u = 1f - t;
			return 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t;
		}

		private static float slope(float t, float p1, float p2) {
			float u = 1f - t;
			return 3f * u * u * p1 + 6f * u * t * (p2 - p1) + 3f * t * t * (1f - p2);
		}
	}
}
