package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.world.Draw3D;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.render.world.WorldLens;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Spring;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * A black hole opens over the victim. The light bends round it, the ground crumbles up into it, and the victim is
 * lifted, drawn out and torn off limb by limb, round and round and in; then it has had enough, shuts and bursts.
 */
public final class BlackHole extends Finisher {
	private static final float TAU = (float) (Math.PI * 2);
	private static final float OPENS = 0.08f;
	private static final float LIFTS = 0.42f;
	private static final float TEARS = 1.0f;
	/** How long each limb falls, and when the last of them starts at the latest. */
	private static final float FALL = 0.82f;
	private static final float LAST = 1.78f;
	private static final float SHUTS = 2.66f;
	private static final float BURSTS = 2.9f;
	private static final int CRUMBS = 22;
	private static final int STREAMS = 40;

	/** A limb on its way in: where it was let go, about the hole, and how it tumbles. */
	private static final class Fall {
		final Puppet.Part part;
		final float start;
		float radius, angle, high;
		final Vector3f axis = new Vector3f(Puppet.spread(), Puppet.spread(), Puppet.spread() + 0.1f).normalize();

		Fall(Puppet.Part part, float start) {
			this.part = part;
			this.start = start;
		}
	}

	private double hx, hy, hz;
	/** Its radius when it is open. */
	private float size;
	/** The plane of the light that turns round it: two axes in it, and the one it turns about. */
	private Vec3d a = new Vec3d(1, 0, 0), b = new Vec3d(0, 0, 1), n = new Vec3d(0, 1, 0);
	private final Spring swell = new Spring(3.2f, 0.32f, 0f);
	private final List<Fall> falls = new ArrayList<>();
	private final Quaternionf tumble = new Quaternionf();
	private int[] crumbs;
	private SceneSound.Held hum;
	private double lift;
	private float spun;
	/** 1 as it swallows a limb, going down to 0: its light flares up. */
	private float fed;

	public BlackHole(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return BURSTS + 1.35f;
	}

	@Override
	protected void begin() {
		double tall = body == null ? victim.getHeight() : body.height;
		size = 0.5f * unit;
		double room = headroom(2.0 * unit);
		hx = x;
		hy = y + tall + 0.95 * unit;
		hz = z;
		if (room < 1.7 * unit) {
			// No room overhead: at the victim's back.
			Vec3d right = across();
			size *= 0.75f;
			hy = y + tall * 0.7;
			hx = x + right.z * 0.95 * unit;
			hz = z - right.x * 0.95 * unit;
		}
		lift = Math.max(0.12 * unit, hy - size * 1.35 - (y + tall));
		// Its disc is seen at a slant, wherever it is seen from.
		Vec3d to = camera().subtract(hx, hy, hz).normalize(), up = new Vec3d(0, 1, 0).subtract(to.multiply(to.y)).normalize(), side = up.crossProduct(to);
		double roll = Math.toRadians(-15);
		n = to.multiply(0.34).add(up.multiply(Math.cos(roll) * 0.94)).add(side.multiply(Math.sin(roll) * 0.94)).normalize();
		a = n.crossProduct(to).normalize();
		b = n.crossProduct(a).normalize();
		crumbs = Ground.crumbs(x, ground, z);
		if (body != null) {
			// What it holds goes first, its body last.
			List<Puppet.Part> order = new ArrayList<>(body.parts);
			order.sort(Comparator.comparingInt(part -> part.name.startsWith("item") ? 0 : part.is("arm") ? 1 : part.is("leg") ? 2 : part == body.trunk() ? 5 : part.is("head") ? 4 : 3));
			float step = Math.min(0.15f, (LAST - TEARS) / Math.max(1, order.size() - 1));
			for (int i = 0; i < order.size(); i++) falls.add(new Fall(order.get(i), TEARS + step * i));
		}
		hum = held(Cue.HOLE, hx, hy, hz);
	}

	/** How large it is now. */
	private float radius() {
		float open = Motion.Ease.BACK.of(since(OPENS, 0.45f)), full = Motion.Ease.BOTH.of(since(SHUTS - 0.3f, 0.3f)), shut = since(SHUTS, BURSTS - SHUTS);
		return Math.max(0f, size * open * (1f + 0.35f * full + 0.12f * swell.value) * (1f - shut * shut * shut) + 0.012f * (float) Math.sin(time * 31f) * open * (1f - shut));
	}

	@Override
	protected void act(float dt) {
		swell.step(dt);
		fed = Math.max(0f, fed - dt * 4.5f);
		if (at(OPENS)) {
			sound(Cue.OPEN, hx, hy, hz, 1f, 1f);
			fx.star(hx, hy, hz, 0.7f * unit, 0.3f, 12, main(), second());
			fx.ring(hx, hy, hz, 0.1f, 1.7f * unit, 0.09f * unit, 0.45f, main(), second());
			fx.wave(hx, hy, hz, 2.4f * unit, 0.5f, 0.7f);
		}
		if (every(LIFTS - 0.2f, 0.09f, SHUTS)) {
			shake(hx, hy, hz, 0.1f);
			// The dust on the ground is drawn together under it.
			double angle = Fx.hash(time * 91f) * TAU, far = (1.1 + 1.1 * Fx.hash(time * 53f)) * unit;
			double px = x + Math.cos(angle) * far, pz = z + Math.sin(angle) * far;
			fx.puff(px, ground + 0.08, pz, (hx - px) * 1.9, 1.5 * unit, (hz - pz) * 1.9, 0.12f * unit, 0.3f * unit, 0.75f, Ground.shade(px, ground + 0.3, pz, 0xFFD9D2C6), 0.45f);
		}
		// It hums higher as it fills, and is gone with a rush as it shuts.
		carry(hum, hx, hy, hz, since(OPENS, 0.3f) * (1f - since(SHUTS, BURSTS - SHUTS)), 0.8f + 0.25f * since(LIFTS, SHUTS - LIFTS) + 0.6f * since(SHUTS, BURSTS - SHUTS));
		pose(dt);
		for (Fall fall : falls) fall(fall, dt);
		if (at(SHUTS)) sound(Cue.IMPLODE, hx, hy, hz, 1f, 1f);
		if (at(BURSTS)) burst();
	}

	/** The body before it goes: up on its toes, off the ground, drawn out towards the hole. */
	private void pose(float dt) {
		if (body == null) return;
		float pull = Motion.Ease.IN.of(since(LIFTS, TEARS + 0.2f - LIFTS)), fear = since(OPENS + 0.1f, 0.2f);
		spun += dt * 2.4f * pull;
		float[] to = toBody(hx - x, hz - z);
		float tremble = 0.02f * fear + 0.02f * pull, tall = 1f + 0.26f * pull;
		body.y = y + lift * pull;
		body.x = x + (hx - x) * 0.3 * pull;
		body.z = z + (hz - z) * 0.3 * pull;
		body.pose.identity().translate(tremble * (float) Math.sin(time * 87f), 0f, tremble * (float) Math.sin(time * 73f + 2f)).rotate(0.3f * pull, to[1], 0f, -to[0] + 1e-4f).rotateY(spun)
			.scale(1f / (float) Math.sqrt(tall), tall, 1f / (float) Math.sqrt(tall));
		body.glow = Math.round(6f * pull);
		for (Puppet.Part part : body.parts) {
			if (part.loose || part.parent != null) continue;
			float own = Fx.hash(part.joint.x * 7f + part.joint.y * 3f) * 6.28f, w = (float) Math.sin(time * 13f + own), side = part.right() ? 1f : part.left() ? -1f : 0f;
			// Its arms are drawn up, its legs kick, it looks up at what is coming.
			if (part.is("arm")) part.turn.identity().rotateZ(side * (0.18f + 0.14f * w) * pull).rotateX((2.75f + 0.2f * w) * Math.min(1f, pull * 1.5f));
			else if (part.is("leg")) part.turn.identity().rotateX(0.55f * w * pull).rotateZ(side * 0.12f * pull);
			else if (part.is("head")) part.turn.identity().rotateX(0.85f * fear);
		}
	}

	private void fall(Fall f, float dt) {
		Puppet.Part part = f.part;
		if (time < f.start || part.gone) return;
		if (!part.loose) {
			body.release(part, 0, 0, 0, 0f, 0f, 0f);
			// From here on it goes where the hole takes it.
			part.resting = true;
			double dx = part.x - hx, dy = part.y - hy, dz = part.z - hz;
			double pa = dx * a.x + dy * a.y + dz * a.z, pb = dx * b.x + dy * b.y + dz * b.z;
			f.high = (float) (dx * n.x + dy * n.y + dz * n.z);
			f.radius = (float) Math.sqrt(pa * pa + pb * pb);
			f.angle = (float) Math.atan2(pb, pa);
			swell.knock(5f);
			fx.sparks(part.x, part.y, part.z, 0, 1, 0, 0.8f, 6, 3.5f * unit, 0.018f * unit, 0.4f, ground, main(), second());
			if (!part.name.startsWith("item")) sound(Cue.SNAP, part.x, part.y, part.z, 0.75f, 0.85f + 0.3f * Fx.hash(f.start * 17f));
		}
		float u = since(f.start, FALL);
		if (u >= 1f) {
			part.gone = true;
			swell.knock(9f);
			fed = 1f;
			sound(Cue.GULP, hx, hy, hz, 1f, 0.85f + 0.35f * Fx.hash(f.start * 29f));
			return;
		}
		// Out onto the disc, round it faster and faster, and in.
		double out = f.radius + (2.5 * size - f.radius) * Motion.Ease.BOTH.of(Math.min(1f, u * 2.1f)), far = out * Math.pow(1.0 - u, 0.7);
		double up = f.high * (1.0 - u) * (1.0 - u), angle = f.angle + TAU * 1.35 * Math.pow(u, 1.45), c = Math.cos(angle) * far, s = Math.sin(angle) * far;
		double px = hx + a.x * c + b.x * s + n.x * up, py = hy + a.y * c + b.y * s + n.y * up, pz = hz + a.z * c + b.z * s + n.z * up;
		double dx = px - part.x, dy = py - part.y, dz = pz - part.z, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (d > 1e-4) part.along.lerp(new Vector3f((float) (dx / d), (float) (dy / d), (float) (dz / d)), Math.min(1f, dt * 14f)).normalize();
		part.stretch = 1f + 1.5f * u * u;
		part.x = px;
		part.y = py;
		part.z = pz;
		float turn = dt * (2f + 11f * u);
		part.rotation.premul(tumble.rotationAxis(turn, f.axis)).normalize();
		part.scale = (1f - 0.5f * u) * (1f - Motion.Ease.IN.of(MathHelper.clamp((u - 0.78f) / 0.22f, 0f, 1f)));
		double tx = px - part.tx, ty = py - part.ty, tz = pz - part.tz;
		if (tx * tx + ty * ty + tz * tz > 0.002) {
			fx.trail(part.tx, part.ty, part.tz, px, py, pz, Math.min(0.12f * unit, part.size() * 0.3f) * (1f - 0.5f * u), 0.34f, main(), second());
			part.tx = px;
			part.ty = py;
			part.tz = pz;
		}
	}

	private void burst() {
		fx.star(hx, hy, hz, 1.45f * unit, 0.45f, 18, main(), second());
		fx.ring(hx, hy, hz, 0.2f, 3f * unit, 0.15f * unit, 0.55f, main(), second());
		fx.ring(hx, hy, hz, a, b, 0.2f, 3.6f * unit, 0.2f * unit, 0.7f, main(), second());
		fx.ring(hx, hy, hz, a, n, 0.2f, 2.3f * unit, 0.09f * unit, 0.5f, main(), second());
		fx.wave(hx, hy, hz, 4.6f * unit, 0.7f, 1f);
		fx.shockwave(x, ground, z, 3f * unit, 0.16f * unit, 0.65f, main(), second());
		fx.sparks(hx, hy, hz, 0, 0.2, 0, 1f, 60, 10f * unit, 0.028f * unit, 1f, ground, main(), second());
		fx.motes(hx, hy, hz, 1.1f * unit, 34, -1.1f * unit, 0.045f * unit, 1.25f, main(), second());
		sound(Cue.BOOM, hx, hy, hz, 1f, 0.85f);
		stage.flash(hx, hy, hz, 0.6f, main());
		shake(hx, hy, hz, 1.2f);
		hold(0.06f);
	}

	// ------------------------------------------------------------------ its light

	@Override
	protected void lights() {
		float r = radius();
		if (time < BURSTS && r > 0.004f) {
			float strength = Math.min(1f, r / size);
			WorldLens.hole(hx, hy, hz, r, Math.min(1f, strength * 1.2f));
			streams(r, strength);
			disc(r, strength);
			Fx.shadow(hx, ground, hz, 1.9f * unit, 0.4f * strength);
		}
		crumbs(r);
	}

	/** 0 where something behind the hole is hidden by it from the camera, 1 where it can be seen. */
	private float seen(double px, double py, double pz, float r) {
		double cx = WorldEffectRenderer.camX, cy = WorldEffectRenderer.camY, cz = WorldEffectRenderer.camZ;
		double ux = hx - cx, uy = hy - cy, uz = hz - cz, d = Math.sqrt(ux * ux + uy * uy + uz * uz);
		double vx = px - cx, vy = py - cy, vz = pz - cz, along = (vx * ux + vy * uy + vz * uz) / d;
		if (along <= d) return 1f;
		double off = Math.sqrt(Math.max(0.0, vx * vx + vy * vy + vz * vz - along * along)) * d / along;
		return MathHelper.clamp((float) ((off - r) / (0.14 * r)), 0f, 1f);
	}

	/** The light that turns round it: a disc in bands, brighter where it comes towards you, and its far side bent up over the hole. */
	private void disc(float r, float strength) {
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent(), glow = WorldEffectRenderer.glow();
		int main = main(), second = second(), hot = Fx.hot(second), segments = 72;
		// Solid black under all of it, a hair inside the lens's own edge.
		Vector3f right = WorldEffectRenderer.RIGHT, up = WorldEffectRenderer.UP;
		for (int i = 0; i < 40; i += 2) {
			double a0 = i * TAU / 40, a1 = (i + 1) * TAU / 40, a2 = (i + 2) * TAU / 40;
			fill.vertex(hx, hy, hz, 3f, 0f, 0xFF000000);
			for (double at : new double[]{a0, a1, a2}) {
				double c = Math.cos(at) * r * 0.985, s = Math.sin(at) * r * 0.985;
				fill.vertex(hx + right.x * c + up.x * s, hy + right.y * c + up.y * s, hz + right.z * c + up.z * s, 3f, 0f, 0xFF000000);
			}
		}
		for (int band = 0; band < 6; band++) {
			double radius = r * (1.5 + 0.4 * band), width = r * (0.34 + 0.05 * band);
			float bright = strength * (1f - band / 7.5f), turned = time * 16.5f / (float) Math.pow(1.5 + 0.4 * band, 1.5) - band * 2.4f;
			int arms = 2 + band % 3;
			int color = ColorUtil.lerp(hot, main, band / 5f);
			IntUnaryOperator light = i -> {
				double angle = i * TAU / segments, c = Math.cos(angle), s = Math.sin(angle);
				double px = hx + (a.x * c + b.x * s) * radius, py = hy + (a.y * c + b.y * s) * radius, pz = hz + (a.z * c + b.z * s) * radius;
				float streak = 0.62f + 0.38f * (float) Math.sin(angle * arms - turned), toward = 1f + 0.5f * (float) c;
				return ColorUtil.fade(color, Math.min(1f, bright * streak * toward * seen(px, py, pz, r)));
			};
			Draw3D.ring(fill, hx, hy, hz, a.x, a.y, a.z, b.x, b.y, b.z, radius, width * 1.15, segments, i -> ColorUtil.fade(light.applyAsInt(i), 0.6f));
			float lit = 0.85f - 0.09f * band + 0.4f * fed;
			Draw3D.ring(glow, hx, hy, hz, a.x, a.y, a.z, b.x, b.y, b.z, radius, width * 0.8, segments, i -> ColorUtil.fade(light.applyAsInt(i), lit));
		}
		// What is behind the hole comes round over it (and a little under it).
		IntUnaryOperator over = i -> ColorUtil.fade(second, strength * (0.22f + 0.6f * Math.max(0f, (float) Math.sin(i * TAU / 56))));
		Draw3D.ring(fill, hx, hy, hz, right.x, right.y, right.z, up.x, up.y, up.z, r * 1.32, r * 0.42, 56, i -> ColorUtil.fade(over.applyAsInt(i), 0.55f));
		Draw3D.ring(glow, hx, hy, hz, right.x, right.y, right.z, up.x, up.y, up.z, r * 1.3, r * 0.34, 56, over);
		int edge = ColorUtil.fade(ColorUtil.lerp(hot, 0xFFFFFFFF, 0.6f), strength);
		Draw3D.ring(glow, hx, hy, hz, right.x, right.y, right.z, up.x, up.y, up.z, r * 1.06, r * (0.1 + 0.12 * fed), 56, i -> edge);
	}

	/** Threads of light on their way in from all round. */
	private void streams(float r, float strength) {
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent(), glow = WorldEffectRenderer.glow();
		int main = main(), hot = Fx.hot(second());
		float out = 1f - since(SHUTS - 0.1f, 0.25f);
		for (int i = 0; i < STREAMS; i++) {
			float h1 = Fx.hash(i * 1.37f), h2 = Fx.hash(i * 2.71f + 3f), h3 = Fx.hash(i * 4.19f + 7f), cycle = time * (0.75f + 0.55f * h2) + h3;
			int round = (int) cycle;
			float u = cycle - round, own = Fx.hash(i * 3.3f + round * 1.9f);
			float alpha = strength * out * Math.min(1f, u * 5f) * Math.min(1f, (1f - u) * 6f);
			if (alpha <= 0.01f) continue;
			Vec3d p = stream(u, h1 * TAU + own * 3f, own, r), q = stream(Math.max(0f, u - 0.07f), h1 * TAU + own * 3f, own, r);
			float seen = seen(p.x, p.y, p.z, r), wide = 0.016f * unit * (0.6f + 0.8f * h2);
			Draw3D.line(fill, p.x, p.y, p.z, q.x, q.y, q.z, wide * 2.4f, ColorUtil.fade(main, 0.7f * alpha * seen), ColorUtil.fade(main, 0f));
			Draw3D.line(glow, p.x, p.y, p.z, q.x, q.y, q.z, wide, ColorUtil.fade(hot, alpha * seen), ColorUtil.fade(hot, 0f));
		}
	}

	private Vec3d stream(float u, float angle, float own, float r) {
		double far = r + (2.7 + 1.6 * own) * unit * Math.pow(1.0 - u, 1.35), at = angle + 2.6 * u * u, up = (own - 0.5) * 1.7 * far * (1.0 - u);
		double c = Math.cos(at) * far, s = Math.sin(at) * far;
		return new Vec3d(hx + a.x * c + b.x * s + n.x * up, hy + a.y * c + b.y * s + n.y * up, hz + a.z * c + b.z * s + n.z * up);
	}

	/** Crumbs of the ground that come loose and rise into it. */
	private void crumbs(float r) {
		for (int i = 0; i < CRUMBS; i++) {
			float h1 = Fx.hash(i * 5.1f + 2f), h2 = Fx.hash(i * 7.7f + 4f), h3 = Fx.hash(i * 3.9f + 9f), start = LIFTS - 0.15f + 1.35f * i / CRUMBS, u = since(start, 0.95f);
			if (time < start - 0.25f || u >= 1f || time > BURSTS) continue;
			double angle = h1 * TAU, far = (0.35 + 1.75 * h2) * unit, gx = x + Math.cos(angle) * far, gz = z + Math.sin(angle) * far;
			// It trembles on the ground first.
			double gy = ground + (u <= 0f ? 0.03 * Math.abs(Math.sin(time * 40f + i)) : 0), in = Math.pow(u, 2.1), swirl = angle + 2.8 * u * u, round = far * (1.0 - in);
			double px = x + (hx - x) * in + Math.cos(swirl) * round, pz = z + (hz - z) * in + Math.sin(swirl) * round, py = gy + (hy - gy) * Math.pow(u, 1.7);
			float half = (0.03f + 0.045f * h3) * unit * Math.min(1f, (time - start + 0.25f) * 6f) * (1f - 0.75f * (float) in) * (seen(px, py, pz, Math.max(0.01f, r)) * 0.999f + 0.001f);
			float ax = h2 - 0.5f, az = h3 - 0.5f, l = (float) Math.sqrt(ax * ax + az * az + 0.36f);
			Draw3D.rotation(Fx.BASIS, ax / l, 0.6f / l, az / l, u * (7f + 9f * h1) + h2 * 6f);
			Fx.brick(px, py + half, pz, half, Ground.shade(gx, ground + 0.4, gz, crumbs[i % crumbs.length]));
		}
	}
}
