package dev.v1zir.visuals.render.finisher;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The victim is lifted into the air in a column of light, circles of light open around them and shoot them limb from
 * limb, faster and faster; a breath of silence, then all of them at once, and nothing is left but pieces.
 */
public final class FiringSquad extends Finisher {
	private static final int GATES = 8;
	private static final int SHOTS = 15;
	private static final float OPEN = 0.5f;
	private static final float FIRST = 1.12f;
	/** When each shot is fired, the charge begins and all of them fire. */
	private static final float[] AT = new float[SHOTS];
	private static final float CHARGE;
	private static final float VOLLEY;

	static {
		float t = FIRST;
		for (int i = 0; i < SHOTS; i++) {
			AT[i] = t;
			t += 0.135f - 0.085f * i / (SHOTS - 1);
		}
		CHARGE = t + 0.12f;
		VOLLEY = CHARGE + 0.42f;
	}

	private final Vec3d[] gates = new Vec3d[GATES];
	private final float[] recoil = new float[GATES];
	private double high;
	private float spun;
	private final Spring jx = new Spring(2.6f, 0.34f, 0f);
	private final Spring jy = new Spring(2.6f, 0.34f, 0f);
	private final Spring jz = new Spring(2.6f, 0.34f, 0f);
	private final Spring tiltX = new Spring(1.9f, 0.3f, 0f);
	private final Spring tiltZ = new Spring(1.9f, 0.3f, 0f);
	private float white;
	private float glare;

	public FiringSquad(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return VOLLEY + 1.9f;
	}

	@Override
	protected void begin() {
		high = headroom(1.25 * unit);
		Vec3d right = across(), away = new Vec3d(right.z, 0, -right.x);
		double tall = body == null ? victim.getHeight() : body.height, wide = body == null ? victim.getWidth() : body.width;
		double cy = y + high + tall * 0.5;
		for (int i = 0; i < GATES; i++) {
			// On a fan behind the victim as you see it, from side to side, high and low in turn.
			double angle = Math.toRadians(-108 + 216.0 * i / (GATES - 1)), r = 2.35 * unit + wide * 0.5;
			double up = (i % 2 == 0 ? 0.95 : -0.35) * unit + 0.25 * unit * Math.cos(angle);
			for (int nearer = 0; nearer < 5; nearer++) {
				double px = x + (away.x * Math.cos(angle) + right.x * Math.sin(angle)) * r, pz = z + (away.z * Math.cos(angle) + right.z * Math.sin(angle)) * r;
				gates[i] = new Vec3d(px, Math.max(cy + up, ground + 0.5 * unit), pz);
				if (!Ground.solid(px, gates[i].y, pz)) break;
				r *= 0.78;
			}
		}
		fx.shockwave(x, ground, z, 1.7f * unit, 0.1f * unit, 0.6f, main(), second());
		sound("lift", x, y + 1, z, 0.9f, 1f);
	}

	private Vec3d target(int shot) {
		if (body == null) return new Vec3d(x, y + high + victim.getHeight() * 0.5, z);
		return body.heart().add(Puppet.spread() * body.width * 0.16, Puppet.spread() * body.height * 0.2, Puppet.spread() * body.width * 0.16);
	}

	@Override
	protected void act(float dt) {
		for (Spring spring : new Spring[]{jx, jy, jz, tiltX, tiltZ}) spring.step(dt);
		white = Math.max(0f, white - dt * 9f);
		glare = Math.max(0f, glare - dt * 5f);
		for (int i = 0; i < GATES; i++) {
			recoil[i] = Math.max(0f, recoil[i] - dt * 5.5f);
			if (at(OPEN + i * 0.055f)) {
				sound("gate", gates[i].x, gates[i].y, gates[i].z, 0.45f, 0.8f + 0.09f * i);
				fx.glow(gates[i].x, gates[i].y, gates[i].z, 0.55f * unit, 0.25f, 0.9f, main());
			}
		}
		pose(dt);
		for (int i = 0; i < SHOTS; i++) if (at(AT[i])) shoot(i);
		if (at(CHARGE - 0.05f)) sound("charge", x, y + high + 1, z, 0.9f, 1f);
		if (at(VOLLEY)) volley();
		trails(0.55f);
		landings();
		vanish(VOLLEY + 1.0f, 0.75f);
	}

	private void pose(float dt) {
		if (body == null) return;
		float up = since(0.06f, 0.95f), eased = 1f - (1f - up) * (1f - up) * (1f - up);
		float weight = MathHelper.clamp(eased * 1.3f, 0f, 1f), lean = 0.3f * weight;
		spun += dt * (0.25f + 0.9f * weight + (time > CHARGE ? 1.6f * since(CHARGE, 0.4f) : 0f));
		body.x = x + jx.value;
		body.y = y + high * eased + jy.value + Math.sin(time * 2.6) * 0.05 * unit * weight;
		body.z = z + jz.value;
		// Turned about its middle: it hangs there.
		float middle = body.height * 0.55f;
		float turned = (float) Math.toRadians(180f - body.yaw), c = MathHelper.cos(turned), s = MathHelper.sin(turned);
		float tx = tiltX.value * c + tiltZ.value * s, tz = -tiltX.value * s + tiltZ.value * c;
		float tremble = time > CHARGE && time < VOLLEY ? 0.035f * since(CHARGE, VOLLEY - CHARGE) : 0f;
		body.pose.identity().translate(tremble * (float) Math.sin(time * 83f), middle + tremble * (float) Math.sin(time * 71f + 1f), 0f)
			.rotateX(tx).rotateZ(tz).rotateY(spun).rotateX(lean).translate(0f, -middle, 0f);
		limp(weight, lean);
		float charged = time > CHARGE ? since(CHARGE, VOLLEY - CHARGE) : 0f;
		body.white = Math.min(1f, 0.85f * white + 0.8f * charged * charged);
		body.glow = Math.round(Math.max(charged * 15f, Math.max(glare * 14f, 5f * weight)));
	}

	private void shoot(int n) {
		int i = n * 3 % GATES;
		Vec3d from = gates[i], to = target(n), way = to.subtract(from).normalize();
		// Right through.
		fx.bolt(from, to.add(way.multiply(0.75 * unit)), 0.05f * unit, 0.13f, main(), second());
		fx.star(to.x, to.y, to.z, 0.34f * unit, 0.18f, 7, main(), second());
		fx.sparks(to.x, to.y, to.z, way.x, way.y + 0.15, way.z, 0.45f, 9, 6.5f * unit, 0.02f * unit, 0.45f, ground, main(), second());
		fx.glow(from.x, from.y, from.z, 0.6f * unit, 0.16f, 1f, main());
		recoil[i] = 1f;
		white = 1f;
		glare = 1f;
		jx.knock((float) way.x * 3.4f * unit);
		jy.knock((float) way.y * 2.2f * unit);
		jz.knock((float) way.z * 3.4f * unit);
		tiltX.knock((float) way.z * 5.5f);
		tiltZ.knock((float) -way.x * 5.5f);
		sound("shot", from.x, from.y, from.z, 0.75f, 0.92f + 0.035f * n);
		shake(to.x, to.y, to.z, 0.16f + 0.012f * n);
		stage.flash(to.x, to.y, to.z, 0.1f, main());
		// From the sixth on, every second takes a limb.
		if (body != null && n >= 5 && n % 2 == 1) limb(way);
	}

	private void limb(Vec3d way) {
		List<Puppet.Part> limbs = new ArrayList<>();
		Puppet.Part trunk = body.trunk();
		for (Puppet.Part part : body.parts) {
			if (!part.loose && !part.gone && part != trunk && !part.is("head") && part.parent == null) limbs.add(part);
		}
		if (limbs.isEmpty()) return;
		Puppet.Part part = limbs.get(ThreadLocalRandom.current().nextInt(limbs.size()));
		Vec3d p = body.middle(part);
		fling(part, way.x * 3.2 * unit + Puppet.spread(), 3.4 * unit + 0.8 * Puppet.spread(), way.z * 3.2 * unit + Puppet.spread(), 9f * Puppet.spread(), 5f * Puppet.spread(),
			9f * Puppet.spread());
		for (Puppet.Part held : body.parts.toArray(new Puppet.Part[0])) {
			if (held.parent == part && !held.loose) fling(held, way.x * 2.0 + Puppet.spread() * 2, 4.5, way.z * 2.0 + Puppet.spread() * 2, 8f, 6f * Puppet.spread(), 5f);
		}
		fx.sparks(p.x, p.y, p.z, way.x, 0.6, way.z, 0.7f, 12, 5f * unit, 0.024f * unit, 0.55f, ground, main(), second());
		sound("snap", p.x, p.y, p.z, 0.6f, 0.95f + 0.1f * Puppet.spread());
	}

	private void volley() {
		Vec3d heart = body == null ? new Vec3d(x, y + high + victim.getHeight() * 0.5, z) : body.heart();
		for (int i = 0; i < GATES; i++) {
			Vec3d way = heart.subtract(gates[i]).normalize();
			fx.bolt(gates[i], heart.add(way.multiply(1.1 * unit)), 0.11f * unit, 0.26f, main(), second());
			fx.glow(gates[i].x, gates[i].y, gates[i].z, 1.0f * unit, 0.24f, 1f, main());
			recoil[i] = 1.3f;
		}
		if (body != null) {
			// What is left of it is blown to bits.
			Puppet.Part trunk = body.trunk();
			for (int i = 0; i < 3; i++) {
				float ax = Puppet.spread(), ay = 0.4f + 0.6f * Math.abs(Puppet.spread()), az = Puppet.spread(), n = (float) Math.sqrt(ax * ax + ay * ay + az * az);
				float at = (trunk.middle.x * ax + (trunk.middle.y + (i - 1) * trunk.half.y * 0.7f) * ay + trunk.middle.z * az) / n;
				body.cut(ax / n, ay / n, az / n, at);
			}
			body.white = 0f;
			burst(heart, 5.2 * Math.sqrt(unit), 3.4 * Math.sqrt(unit), 13f);
		}
		fx.star(heart.x, heart.y, heart.z, 1.5f * unit, 0.45f, 22, main(), second());
		fx.ring(heart.x, heart.y, heart.z, 0.2f, 3.2f * unit, 0.17f * unit, 0.55f, main(), second());
		fx.ring(heart.x, heart.y, heart.z, new Vec3d(1, 0, 0), new Vec3d(0, 0, 1), 0.2f, 4.2f * unit, 0.16f * unit, 0.65f, main(), second());
		fx.wave(x, y + high + 1, z, 4f * unit, 0.65f, 1f);
		fx.shockwave(x, ground, z, 3.6f * unit, 0.2f * unit, 0.75f, main(), second());
		fx.sparks(heart.x, heart.y, heart.z, 0, 1, 0, 0.94f, 70, 12f * unit, 0.034f * unit, 1.1f, ground, main(), second());
		fx.motes(heart.x, heart.y, heart.z, 1.1f * unit, 40, 0.7f * unit, 0.045f * unit, 1.5f, main(), second());
		word("BOOM!", heart.x, heart.y + 0.62 * unit, heart.z, 0.85f * unit, -5f, 1.1f);
		sound("burst", heart.x, heart.y, heart.z, 1f, 1f);
		sound("boom", heart.x, heart.y, heart.z, 1f, 1f);
		stage.flash(heart.x, heart.y, heart.z, 0.62f, main());
		shake(heart.x, heart.y, heart.z, 1.25f);
		hold(0.08f);
	}

	@Override
	protected void lights() {
		float gone = since(VOLLEY + 0.2f, 0.35f);
		double cy = body == null ? y + high + victim.getHeight() * 0.5 : body.y + body.height * 0.5;
		for (int i = 0; i < GATES; i++) {
			float in = since(OPEN + i * 0.055f, 0.3f);
			if (in <= 0f || gone >= 1f) continue;
			float grow = Motion.Ease.BACK.of(in) * (1f + 0.25f * recoil[i]) * (1f - gone * gone), charge = Math.max(recoil[i] * 0.9f, time > CHARGE ? since(CHARGE, VOLLEY - CHARGE) : 0f);
			double nx = x - gates[i].x, ny = cy - gates[i].y, nz = z - gates[i].z, n = Math.max(1e-3, Math.sqrt(nx * nx + ny * ny + nz * nz));
			double back = 0.22 * unit * recoil[i];
			double gx = gates[i].x - nx / n * back, gy = gates[i].y - ny / n * back, gz = gates[i].z - nz / n * back;
			float strength = in * (1f - gone);
			fx.sigil(gx, gy, gz, nx, ny, nz, 0.46f * unit * grow, time * (1.6f + 5f * charge) * (i % 2 == 0 ? 1f : -1f) + i, strength, charge, main(), second());
			// It takes aim, and as they gather themselves the light runs to the victim.
			float aim = since(OPEN + 0.25f + i * 0.055f, 0.2f) * (time < VOLLEY ? 1f : 0f) * (0.2f + 0.1f * (float) Math.sin(time * 40f + i));
			if (time > CHARGE) aim = 0.25f + 0.6f * charge * charge;
			if (time < VOLLEY) Fx.beam(gx, gy, gz, x + jx.value, cy + jy.value, z + jz.value, (time > CHARGE ? 0.012f + 0.03f * charge : 0.009f) * unit, aim, aim * 0.5f, main(), second());
		}
		column();
		if (body != null) body.embers(1f - since(VOLLEY + 0.15f, 1.3f) * 0.85f, main(), second());
		if (time > CHARGE && time < VOLLEY) {
			// The light gathering in the victim, and rings falling into them.
			float u = since(CHARGE, VOLLEY - CHARGE);
			Vec3d heart = body == null ? new Vec3d(x, cy, z) : body.heart();
			fx.twinkle(heart.x, heart.y, heart.z, 0.55f * unit * u * u, time * 4f, main(), second());
			for (int i = 0; i < 3; i++) {
				float in = (u * 2.4f + i / 3f) % 1f;
				fx.hoop(heart.x, heart.y, heart.z, (1.9f * (1f - in) + 0.1f) * unit, 0.05f * unit, 0.75f * in * u, main(), second());
			}
		}
	}

	/** The column of light that carries them, with rings climbing in it. */
	private void column() {
		float shown = since(0f, 0.25f) * (1f - since(FIRST - 0.1f, 0.5f) * 0.55f) * (1f - since(CHARGE, 0.25f));
		if (shown <= 0.01f) return;
		double top = y + high + (body == null ? 1.8 : body.height) * 0.6;
		float r = (0.5f + (body == null ? 0.3f : body.width * 0.4f)) * (0.75f + 0.25f * unit);
		fx.shaft(x, ground + 0.02, z, top, r, 0.5f * shown, main(), second());
		for (int i = 0; i < 4; i++) {
			float u = (time * 0.75f + i * 0.25f) % 1f;
			fx.band(x, ground + 0.05 + (top - ground) * u, z, r * (1.05f - 0.2f * u), 0.035f * unit, shown * (float) Math.sin(Math.PI * u), main(), second());
		}
	}
}
