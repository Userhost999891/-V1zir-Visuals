package dev.v1zir.visuals.render.cosmetic;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

/**
 * How a cape moves: a chain of points down its middle from the shoulders, one per sixteenth of its height. Seen from
 * the side, the top one goes where the wearer's motion takes it and the rest follow, pulled down by their weight, each
 * one unit from the next and bent no more than a few degrees at each joint, so the cape waves in one smooth curve.
 * Walking or running leaves it trailing behind, falling lifts it, crouching flicks it out, and under water it hangs
 * lighter. Sideways steps sway it, and the sway dies away on its own. Ticked with the game (CosmeticsFeature.tick) and
 * drawn between its last two ticks (TextureCape).
 * <p>
 * Seen from the side it behaves as bkclient's cape does (bkclient's cape motion is the WaveyCapes mod's): the same
 * number of points, weight (bkclient's Gravity setting, 2 by default), bend limit and response to the wearer's motion.
 * Two things are this mod's own, against that motion's glitches: no joint is left folded by more than JOINT degrees
 * (walking backwards after running folded the cape up like a fan), and the sideways sway is kept apart from the side
 * view and settles (in the same chain it left the cape sticking out to the side, crumpled). The code is this mod's own.
 * <p>
 * Its space: x forward (the way the wearer's body faces), y up, z to the wearer's left, in sixteenths of the cape.
 */
public final class CapeChain {
	public static final int POINTS = 16;
	/** How far a joint may bend from straight before it is brought back (degrees), and to how far it is brought back. */
	private static final double BEND = 5.0;
	private static final double BEND_BACK = 4.0;
	/** The most a joint is left folded after a tick (degrees): beyond it, the rest of the cape turns back with it. */
	private static final double JOINT = 25.0;
	/** The cape's weight unless set otherwise (bkclient's Gravity): its points sink by WEIGHT * TICK each tick. */
	public static final float WEIGHT = 2.0f;
	private static final float TICK = 0.05f;
	/** Passes over the lengths each tick. */
	private static final int RELAX = 3;
	/** The game's own cape eases after its wearer by this much of the way each tick. */
	private static final double EASE = 0.25;
	/**
	 * The sideways sway: how much of the way each point comes after the one above each tick, how much of the sway dies
	 * away each tick, and how far it may go (the sine of its widest angle from hanging, 25 degrees).
	 */
	private static final float FOLLOW = 0.35f;
	private static final float SETTLE = 0.08f;
	private static final float SWAY = (float) Math.sin(Math.toRadians(25.0));

	final float[] x = new float[POINTS];
	final float[] y = new float[POINTS];
	/** Each point's sway to the wearer's left of the top point (which has none). */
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

	/** One tick of the wearer, the cape weighing gravity (bkclient's Gravity, 2 to 10): the top point follows their motion, the rest follow it. */
	void tick(PlayerEntity wearer, long tick, float gravity) {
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
		sway((float) aside);
		float weight = wearer.isSubmergedInWater() ? gravity / 10f : gravity;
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

	/**
	 * Sideways: the top point went aside by this much, the points below stay where they were and so lag behind by as
	 * much, then each comes part of the way after the one above, the sway dying away, never wider than SWAY.
	 */
	private void sway(float aside) {
		for (int i = 1; i < POINTS; i++) z[i] -= aside;
		for (int i = 1; i < POINTS; i++) {
			z[i] += (z[i - 1] - z[i]) * FOLLOW;
			z[i] *= 1f - SETTLE;
			float most = i * SWAY;
			z[i] = MathHelper.clamp(z[i], -most, most);
		}
	}

	/** One step of the points seen from the side: they sink, stay behind the shoulders, bend gently and keep their lengths. */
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
			float dx = x[s] - x[s + 1], dy = y[s] - y[s + 1];
			float length = (float) Math.sqrt(dx * dx + dy * dy);
			if (length < 1.0e-4f) continue;
			x[s + 1] = x[s] - dx / length;
			y[s + 1] = y[s] - dy / length;
		}
		unfold();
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
		float mx = (x[a] + x[b]) * 0.5f, my = (y[a] + y[b]) * 0.5f;
		float dx = x[a] - x[b], dy = y[a] - y[b];
		float length = (float) Math.sqrt(dx * dx + dy * dy);
		if (length < 1.0e-4f) return;
		dx /= length;
		dy /= length;
		if (a != 0) {
			x[a] = mx + dx * 0.5f;
			y[a] = my + dy * 0.5f;
		}
		x[b] = mx - dx * 0.5f;
		y[b] = my - dy * 0.5f;
	}

	/**
	 * From the top down: where a length turns from the one above by more than JOINT degrees, it and all below it are
	 * turned back about its top point until it turns by JOINT, their lengths kept. The cape still curls, but never folds.
	 */
	private void unfold() {
		double above = band(0);
		for (int s = 1; s < POINTS - 1; s++) {
			double turn = MathHelper.wrapDegrees(band(s) - above);
			if (turn > JOINT) turnBelow(s, JOINT - turn);
			else if (turn < -JOINT) turnBelow(s, -JOINT - turn);
			above = band(s);
		}
	}

	/** Length s's angle from hanging straight down, seen from the side, in degrees (positive behind, out from the back). */
	private double band(int s) {
		return Math.toDegrees(Math.atan2(x[s] - x[s + 1], y[s] - y[s + 1]));
	}

	/** The points below point i turned about it by this many degrees (seen from the side; positive towards behind). */
	private void turnBelow(int i, double degrees) {
		double a = Math.toRadians(degrees);
		float c = (float) Math.cos(a), s = (float) Math.sin(a);
		for (int k = i + 1; k < POINTS; k++) {
			float dx = x[k] - x[i], dy = y[k] - y[i];
			x[k] = x[i] + dx * c + dy * s;
			y[k] = y[i] - dx * s + dy * c;
		}
	}

	/** Keeps the numbers small: the top point drifts with the wearer's travels, only the differences matter. */
	private void recentre() {
		float ox = x[0], oy = y[0];
		if (Math.abs(ox) < 1000f && Math.abs(oy) < 1000f) return;
		for (int i = 0; i < POINTS; i++) {
			x[i] -= ox;
			y[i] -= oy;
			lastX[i] -= ox;
			lastY[i] -= oy;
		}
	}

	/** Point i between the last tick and this one (delta 0 to 1): {x, y, z}. */
	void at(int i, float delta, float[] out) {
		out[0] = MathHelper.lerp(delta, lastX[i], x[i]);
		out[1] = MathHelper.lerp(delta, lastY[i], y[i]);
		out[2] = MathHelper.lerp(delta, lastZ[i], z[i]);
	}
}
