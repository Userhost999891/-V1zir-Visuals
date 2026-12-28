package dev.v1zir.visuals.render.finisher;

/** A value on a spring: knocked, it swings out and comes back to its rest. */
final class Spring {
	private final float stiffness;
	private final float damping;
	float value;
	float speed;
	float rest;

	/** hertz: how many times a second it would swing; damping: 1 comes back without swinging over. */
	Spring(float hertz, float damping, float rest) {
		float w = (float) (Math.PI * 2.0 * hertz);
		this.stiffness = w * w;
		this.damping = 2f * damping * w;
		this.rest = rest;
		this.value = rest;
	}

	void knock(float speed) {
		this.speed += speed;
	}

	float step(float dt) {
		int steps = Math.max(1, (int) Math.ceil(dt * 240f));
		float h = dt / steps;
		for (int i = 0; i < steps; i++) {
			speed += ((rest - value) * stiffness - speed * damping) * h;
			value += speed * h;
		}
		return value;
	}
}
