package dev.v1zir.visuals.util;

/** A value on a spring: knocked, it swings out and comes back to its rest; its rest moved, it goes there, over it and back. */
public final class Spring {
	private final float stiffness;
	private final float damping;
	public float value;
	public float speed;
	public float rest;

	/** hertz: how many times a second it would swing; damping: 1 comes back without swinging over. */
	public Spring(float hertz, float damping, float rest) {
		float w = (float) (Math.PI * 2.0 * hertz);
		this.stiffness = w * w;
		this.damping = 2f * damping * w;
		this.rest = rest;
		this.value = rest;
	}

	public void knock(float speed) {
		this.speed += speed;
	}

	public float step(float dt) {
		int steps = Math.max(1, (int) Math.ceil(dt * 240f));
		float h = dt / steps;
		for (int i = 0; i < steps; i++) {
			speed += ((rest - value) * stiffness - speed * damping) * h;
			value += speed * h;
		}
		return value;
	}
}
