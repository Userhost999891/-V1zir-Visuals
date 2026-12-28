package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.world.Draw3D;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * The victim lifts its hands and looks at them, and they are already going: grain by grain, in its own colours, it
 * turns to dust and is carried away on the wind, until nothing is left.
 */
public final class Dust extends Finisher {
	private static final float TAU = (float) (Math.PI * 2);
	private static final float STARTS = 0.62f;
	/** How long it takes to run over the body, and how long a grain is on the wind. */
	private static final float GOES = 1.55f;
	private static final float FLIES = 1.35f;
	private static final int GRAINS = 2600;
	/** Floats per grain: where it came loose, about the victim's feet, when, and three numbers of its own. */
	private static final int GRAIN = 7;

	/** The wind, along the ground: across the view and a little away. */
	private Vec3d wind = new Vec3d(1, 0, 0);
	private final float[] grains = new float[GRAINS * GRAIN];
	private final int[] colors = new int[GRAINS];
	private int count;
	/** How many of them every block of the body goes to. */
	private int each;
	private final double[] where = new double[24 * 3];
	private final int[] own = new int[24];
	private int ash;
	private float tall;

	public Dust(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return STARTS + GOES + FLIES + 0.1f;
	}

	@Override
	protected void begin() {
		Vec3d right = across(), away = new Vec3d(right.z, 0, -right.x);
		wind = right.multiply(0.94).add(away.multiply(0.34)).normalize();
		ash = Ground.shade(x, y + 0.5, z, 0xFF6E635C);
		if (body == null) return;
		tall = body.height;
		body.dice(0.125f * unit, 330);
		each = Math.clamp(Math.round((float) GRAINS / body.parts.size()), 3, 24);
		sound(Cue.DOOM, x, y + tall * 0.6, z, 1f, 1f);
	}

	/** When the front comes to a point (from the feet, in the world's axes), 0 to 1: first where the wind leaves it, and the top. */
	private float key(double px, double py, double pz) {
		double half = Math.max(0.3, body.width * 0.5), down = MathHelper.clamp((px * wind.x + pz * wind.z) / half * 0.5 + 0.5, 0.0, 1.0);
		return (float) MathHelper.clamp(0.44 * (1.0 - down) + 0.56 * (1.0 - py / tall), 0.0, 1.0);
	}

	@Override
	protected void act(float dt) {
		if (body == null) return;
		float look = Motion.Ease.BOTH.of(since(0.05f, 0.5f)), t = time;
		body.pose.identity().rotateX(0.05f * look).translate(0f, 0f, 0.012f * (float) Math.sin(t * 2.1f) * look);
		float[] to = toBody(wind.x, wind.z);
		float wx = to[0], wz = to[1];
		for (Puppet.Part part : body.parts) {
			if (part.gone) continue;
			if (part.parent == null) {
				float side = part.right() ? 1f : part.left() ? -1f : 0f, w = 0.03f * (float) Math.sin(t * 23f + side);
				if (part.is("arm")) part.turn.identity().rotateZ(-side * 0.16f * look).rotateX((1.02f + w) * look);
				else if (part.is("head")) part.turn.identity().rotateX(-0.42f * look).rotateY(0.1f * (float) Math.sin(t * 1.9f) * look);
			}
			Vec3d p = body.middle(part);
			float start = STARTS + GOES * key(p.x - x, p.y - y, p.z - z) - 0.02f;
			if (part.name.startsWith("item")) {
				// What it held falls to the ground.
				if (!part.loose && time > start + 0.1f) body.release(part, 0.3 * wind.x, 0.4, 0.3 * wind.z, 2f, 1f, 2f);
				continue;
			}
			if (at(start)) crumble(part);
			// Dark at the edge just before it goes.
			float dark = MathHelper.clamp((time - start + 0.2f) / 0.24f, 0f, 1f), u = MathHelper.clamp((time - start) / 0.32f, 0f, 1f);
			part.tint = ColorUtil.lerp(0xFFFFFFFF, 0xFF7A6A60, dark);
			if (u <= 0f) continue;
			part.scale = 1f - u;
			// (Its own turn is left out: a small error for something so nearly gone.)
			part.shift.set(wx * 0.3f * u * u, 0.1f * u * u, wz * 0.3f * u * u);
			if (u >= 1f) part.gone = true;
		}
		if (every(STARTS + 0.1f, 0.07f, STARTS + GOES)) {
			double high = y + tall * (1.0 - since(STARTS, GOES)) + 0.2 * unit * Puppet.spread(), side = 0.3 * unit * Puppet.spread();
			double px = x + wind.x * 0.25 * unit - wind.z * side, pz = z + wind.z * 0.25 * unit + wind.x * side;
			fx.puff(px, high, pz, wind.x * 2.2 * unit, 0.45 * unit, wind.z * 2.2 * unit, 0.1f * unit, 0.42f * unit, 1.1f, ash, 0.3f);
		}
		if (every(STARTS - 0.1f, 0.55f, STARTS + GOES)) sound(Cue.WIND, x, y + tall * 0.6, z, 1f - 0.4f * since(STARTS, GOES), 0.9f + 0.2f * Fx.hash(time * 11f));
		if (every(STARTS, 0.09f, STARTS + GOES)) {
			// Handful by handful, from the top down.
			float gone = since(STARTS, GOES);
			sound(Cue.DUST, x, y + tall * (1f - gone), z, 0.45f + 0.35f * (1f - gone), 0.8f + 0.35f * Fx.hash(time * 37f));
		}
		vanish(STARTS + GOES + 0.35f, 0.7f);
		if (at(STARTS + GOES + 0.1f)) fx.motes(x, y + 0.4 * unit, z, 0.5f * unit, 16, 1f * unit, 0.024f * unit, 1.2f, main(), second());
	}

	/** A block of the body goes: its pixels are on the wind from here on. */
	private void crumble(Puppet.Part part) {
		int n = body.pixels(part, Math.min(each, GRAINS - count), where, own);
		for (int i = 0; i < n; i++, count++) {
			int o = count * GRAIN;
			grains[o] = (float) (where[i * 3] - x);
			grains[o + 1] = (float) (where[i * 3 + 1] - y);
			grains[o + 2] = (float) (where[i * 3 + 2] - z);
			grains[o + 3] = time + 0.3f * Fx.hash(count * 0.77f);
			grains[o + 4] = Fx.hash(count * 1.7f);
			grains[o + 5] = Fx.hash(count * 2.9f + 3f);
			grains[o + 6] = Fx.hash(count * 4.3f + 7f);
			colors[count] = Ground.shade(where[i * 3], where[i * 3 + 1] + 0.1, where[i * 3 + 2], own[i]);
		}
	}

	// ------------------------------------------------------------------ the dust

	@Override
	protected void lights() {
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent(), glow = WorldEffectRenderer.glow();
		Vector3f right = WorldEffectRenderer.RIGHT, up = WorldEffectRenderer.UP;
		int main = main(), hot = Fx.hot(second());
		for (int i = 0; i < count; i++) {
			int o = i * GRAIN;
			float age = time - grains[o + 3];
			if (age <= 0f) continue;
			float h1 = grains[o + 4], h2 = grains[o + 5], h3 = grains[o + 6], life = FLIES * (0.6f + 0.4f * h1), u = age / life;
			if (u >= 1f) continue;
			// Slowly off the body, then with the wind, which curls.
			double blown = (1.1 + 1.5 * h2) * unit * (age * age * 1.5 / (0.35 + age)), rise = (0.12 + 0.6 * h3) * unit * age * age;
			double curl = 0.22 * unit * u * Math.sin(age * 4.2f + h1 * TAU + grains[o + 1] * 2.2f), lift = 0.16 * unit * u * Math.sin(age * 5.3f + h3 * TAU);
			double px = x + grains[o] + wind.x * blown - wind.z * curl, py = y + grains[o + 1] + rise + lift, pz = z + grains[o + 2] + wind.z * blown + wind.x * curl;
			float out = u > 0.55f ? 1f - (u - 0.55f) / 0.45f : 1f, s = (0.019f + 0.014f * h2) * unit * (1f - 0.55f * u) * Draw3D.cameraFade(px, py, pz, 0.4f, 1.3f);
			if (s <= 0.001f) continue;
			int color = ColorUtil.fade(ColorUtil.lerp(colors[i], ash, Math.min(1f, u * 1.2f)), out);
			// A little square turned to the camera, tumbling.
			double turn = age * (3 + 7 * h1) + h2 * TAU, c = Math.cos(turn) * s, d = Math.sin(turn) * s;
			double ax = right.x * c + up.x * d, ay = right.y * c + up.y * d, az = right.z * c + up.z * d, bx = up.x * c - right.x * d, by = up.y * c - right.y * d, bz = up.z * c - right.z * d;
			fill.vertex(px - ax - bx, py - ay - by, pz - az - bz, 3f, 0f, color);
			fill.vertex(px + ax - bx, py + ay - by, pz + az - bz, 3f, 0f, color);
			fill.vertex(px + ax + bx, py + ay + by, pz + az + bz, 3f, 0f, color);
			fill.vertex(px - ax + bx, py - ay + by, pz - az + bz, 3f, 0f, color);
			// Every few of them glow as they come loose.
			if (i % 4 == 0 && age < 0.3f) {
				float lit = 1f - age / 0.3f;
				fill.orb(px, py, pz, 0.075f * unit, ColorUtil.fade(main, 0.45f * lit));
				glow.orb(px, py, pz, 0.045f * unit, ColorUtil.fade(hot, lit));
			}
		}
		if (body != null) {
			body.embers(0.03f, ash, ash);
			shadow(x, ground, z, body.width * 0.8f * (1f - since(STARTS + GOES * 0.4f, GOES * 0.6f)));
		}
	}
}
