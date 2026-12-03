package dev.v1zir.visuals.render.cosmetic;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

/**
 * How a cape moves: a chain of points down its middle from the shoulders, one per sixteenth of its height. The top one
 * goes where the wearer's motion takes it and the rest follow, pulled down by their weight, each one unit from the next
 * and bent no more than a few degrees at each joint, so the cape waves in one smooth curve and settles without
 * bouncing. Walking or running leaves it trailing behind, falling lifts it, crouching flicks it out, sideways steps sway
 * it, and under water it hangs lighter. Ticked with the game (CosmeticsFeature.tick) and drawn between its last two
 * ticks (TextureCape).
 * <p>
 * It behaves as bkclient's cape does (bkclient's cape motion is the WaveyCapes mod's): the same number of points, weight,
 * bend limit and response to the wearer's motion. The code is this mod's own.
 * <p>
 * Its space: x forward (the way the wearer's body faces), y up, z to the wearer's left, in sixteenths of the cape.
 */
public final class CapeChain {
	public static final int POINTS = 16;
	/** How far a joint may bend from straight before it is brought back (degrees), and to how far it is brought back. */
	private static final double BEND = 5.0;
	private static final double BEND_BACK = 4.0;
	/** The cape's weight: how far its points sink each tick before their lengths pull them back. */
	private static final float WEIGHT = 2.0f;
	private static final float TICK = 0.05f;
	/** Passes over the lengths each tick. */
	private static final int RELAX = 3;
	/** The game's own cape eases after its wearer by this much of the way each tick. */
	private static final double EASE = 0.25;

	final float[] x = new float[POINTS];
	final float[] y = new float[POINTS];
	final float[] z = new float[POINTS];
	final float[] lastX = new float[POINTS];
	final float[] lastY = new float[POINTS];
	final float[] lastZ = new float[POINTS];
	/** Where the cape would hang if it eased after the wearer, in the world. */
	private double trailX;
	private double trailZ;
	private boolean trailed;
	private boolean crouched;
	private boolean fresh = true;
	/** The last tick it was moved (CosmeticsFeature forgets those not moved for a while). */
	long ticked;

	public CapeChain() {
		for (int i = 0; i < POINTS; i++) {
			y[i] = -i;
			lastY[i] = -i;
		}
	}

	/** One tick of the wearer: the top point follows their motion, the rest follow it. */
	void tick(PlayerEntity wearer, long tick) {
		ticked = tick;
		System.arraycopy(x, 0, lastX, 0, POINTS);
		System.arraycopy(y, 0, lastY, 0, POINTS);
		System.arraycopy(z, 0, lastZ, 0, POINTS);
		double px = wearer.getX();
		double pz = wearer.getZ();
		// Far off (a teleport): the trail starts again where the wearer is.
		if (!trailed || Math.abs(px - trailX) > 10.0 || Math.abs(pz - trailZ) > 10.0) {
			trailX = px;
			trailZ = pz;
			trailed = true;
		}
		trailX += (px - trailX) * EASE;
		trailZ += (pz - trailZ) * EASE;
		double backX = trailX - px;
		double backZ = trailZ - pz;
		float yaw = wearer.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
		float sin = MathHelper.sin(yaw);
		float cos = MathHelper.cos(yaw);
		// The body faces (-sin, cos) and its left is (cos, sin): how far the wearer got ahead of the trail, and to its left
		// (the sway the game's own cape has too).
		double ahead = backX * sin - backZ * cos;
		double aside = -(backX * cos + backZ * sin);
		double climb = wearer.getY() - wearer.lastY;
		// Falling lifts it out behind; crouching down flicks it out and up once.
		double lift = MathHelper.clamp(-climb * 10.0, 0.0, 1.0);
		boolean crouching = wearer.isSneaking();
		boolean flick = crouching && !crouched;
		crouched = crouching;
		x[0] += (float) (ahead + lift + (flick ? 3.0 : 0.0));
		y[0] += (float) (climb * 4.0 + (flick ? 1.0 : 0.0));
		z[0] += (float) aside;
		float weight = wearer.isSubmergedInWater() ? WEIGHT / 10f : WEIGHT;
		if (fresh) {
			// A new cape starts a little swung out and finds its way down.
			fresh = false;
			x[0] += 1f;
			y[0] += 1f;
			for (int i = 0; i < 5; i++) relax(weight);
		}
		relax(weight);
		recentre();
	}

	/** One step of the points: they sink, stay behind the shoulders, bend gently and keep their lengths. */
	private void relax(float weight) {
		float sink = weight * TICK;
		for (int i = 1; i < POINTS; i++) y[i] -= sink;
		// Nothing goes in front of the top point: that is the wearer's back.
		for (int i = 1; i < POINTS; i++) if (x[i] > x[0]) x[i] = x[0];
		// The joints from the lowest up, each held within BEND of straight.
		for (int i = POINTS - 2; i >= 1; i--) holdBend(i);
		// The lengths, from the bottom up and over again, then each point exactly a unit under the one above.
		for (int pass = 0; pass < RELAX; pass++) {
			for (int s = POINTS - 2; s >= 0; s--) halve(s, s + 1);
		}
		for (int s = 0; s < POINTS - 1; s++) {
			float dx = x[s] - x[s + 1], dy = y[s] - y[s + 1], dz = z[s] - z[s + 1];
			float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (length < 1.0e-4f) continue;
			x[s + 1] = x[s] - dx / length;
			y[s + 1] = y[s] - dy / length;
			z[s + 1] = z[s] - dz / length;
		}
	}

	/**
	 * Joint i (between point i-1 above and i+1 below, seen from the side): when the cape bends there by more than BEND
	 * from straight, the point below is turned back to BEND_BACK about it.
	 */
	private void holdBend(int i) {
		double up = Math.atan2(y[i - 1] - y[i], x[i - 1] - x[i]);
		double down = Math.atan2(y[i + 1] - y[i], x[i + 1] - x[i]);
		double turn = Math.toDegrees(down - up);
		if (turn > 360.0) turn -= 360.0;
		if (turn < -360.0) turn += 360.0;
		double size = Math.abs(turn);
		double to;
		if (size < 180.0 - BEND) to = 180.0 - BEND_BACK;
		else if (size > 180.0 + BEND) to = 180.0 + BEND_BACK;
		else return;
		// The point below goes where the one above is, turned about this joint by the angle allowed.
		double a = Math.toRadians(turn < 0 ? -to : to);
		float ux = x[i - 1] - x[i], uy = y[i - 1] - y[i];
		float c = (float) Math.cos(a), s = (float) Math.sin(a);
		x[i + 1] = x[i] + ux * c - uy * s;
		y[i + 1] = y[i] + ux * s + uy * c;
	}

	/** A length's two ends put half a unit either side of its middle (the top point stays where it is). */
	private void halve(int a, int b) {
		float mx = (x[a] + x[b]) * 0.5f, my = (y[a] + y[b]) * 0.5f, mz = (z[a] + z[b]) * 0.5f;
		float dx = x[a] - x[b], dy = y[a] - y[b], dz = z[a] - z[b];
		float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (length < 1.0e-4f) return;
		dx /= length;
		dy /= length;
		dz /= length;
		if (a != 0) {
			x[a] = mx + dx * 0.5f;
			y[a] = my + dy * 0.5f;
			z[a] = mz + dz * 0.5f;
		}
		x[b] = mx - dx * 0.5f;
		y[b] = my - dy * 0.5f;
		z[b] = mz - dz * 0.5f;
	}

	/** Keeps the numbers small: the top point drifts with the wearer's travels, only the differences matter. */
	private void recentre() {
		float ox = x[0], oy = y[0], oz = z[0];
		if (Math.abs(ox) < 1000f && Math.abs(oy) < 1000f && Math.abs(oz) < 1000f) return;
		for (int i = 0; i < POINTS; i++) {
			x[i] -= ox;
			y[i] -= oy;
			z[i] -= oz;
			lastX[i] -= ox;
			lastY[i] -= oy;
			lastZ[i] -= oz;
		}
	}

	/** Point i between the last tick and this one (delta 0 to 1): {x, y, z}. */
	void at(int i, float delta, float[] out) {
		out[0] = MathHelper.lerp(delta, lastX[i], x[i]);
		out[1] = MathHelper.lerp(delta, lastY[i], y[i]);
		out[2] = MathHelper.lerp(delta, lastZ[i], z[i]);
	}
}
