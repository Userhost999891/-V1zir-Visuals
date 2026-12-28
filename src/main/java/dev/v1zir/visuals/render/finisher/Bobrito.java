package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.finisher.Motion.Ease;
import dev.v1zir.visuals.render.model.BedrockAnimation;
import dev.v1zir.visuals.render.model.CharacterPose;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Bobrito Bandito strolls in, empties the magazine of his tommy gun into the victim, who loses limb after limb, blows
 * the smoke off the muzzle, ends it with one shot from the hip without looking, and is gone in a cloud of smoke.
 */
public final class Bobrito extends Finisher {
	private static final float ARRIVES = 0.42f;
	private static final float FIRST = 0.66f;
	private static final float STEP = 0.078f;
	private static final int SHOTS = 17;
	private static final float LAST = 2.62f;
	private static final float LEAVES = 3.42f;
	/** Where the muzzle is, in the gun's own bone. */
	private static final float[] MUZZLE = {-5f, 13.6f, -20.5f};
	/** The moment of his attack clip in which he takes aim. */
	private static final float AIM = 0.24f;

	/** On top of the aim: raising the gun to blow the smoke away, the shot from the hip, a hand to the hat. */
	private static final Motion MOVES = new Motion()
		.at(0f, Ease.LINEAR).turn("right_arm", 0, 0, 0).turn("left_arm", 0, 0, 0).turn("head", 0, 0, 0).turn("torso", 0, 0, 0)
		.at(2.02f, Ease.LINEAR).turn("right_arm", 0, 0, 0).turn("left_arm", 0, 0, 0).turn("head", 0, 0, 0).turn("torso", 0, 0, 0)
		.at(2.24f, Ease.BOTH).turn("right_arm", -38, 0, 0).turn("left_arm", 24, 0, 0).turn("head", 12, 0, 0).turn("torso", -5, 0, 0)
		.at(2.44f, Ease.LINEAR).turn("right_arm", -38, 0, 0).turn("left_arm", 24, 0, 0).turn("head", 14, 0, 0).turn("torso", -5, 0, 0)
		.at(2.56f, Ease.BOTH).turn("right_arm", 10, 0, 0).turn("left_arm", 34, 0, 0).turn("head", 0, 58, 0).turn("torso", 0, 0, 0)
		.at(2.62f, Ease.LINEAR).turn("right_arm", 10, 0, 0).turn("left_arm", 34, 0, 0).turn("head", 0, 58, 0).turn("torso", 0, 0, 0)
		.at(2.67f, Ease.OUT).turn("right_arm", -16, 0, 0).turn("torso", -9, 0, 0)
		.at(2.86f, Ease.BOTH).turn("right_arm", 12, 0, 0).turn("torso", 0, 0, 0).turn("left_arm", 34, 0, 0).turn("head", 0, 58, 0)
		.at(3.08f, Ease.BOTH).turn("left_arm", -92, 0, 24).turn("head", 16, 50, 0)
		.at(3.24f, Ease.BOTH).turn("left_arm", -104, 0, 24).turn("head", 4, 50, 0);

	private Actor bobrito;
	private Vec3d dir = new Vec3d(1, 0, 0);
	private Vec3d spot = Vec3d.ZERO;
	private float faces;
	private float kick;
	private double pushed;
	private int shot;
	private final Spring lean = new Spring(2.2f, 0.3f, 0f);
	private final Spring twist = new Spring(2.0f, 0.3f, 0f);
	private final Spring arms = new Spring(2.6f, 0.24f, 0f);
	private final Spring nod = new Spring(3.0f, 0.26f, 0f);
	private float white;
	private float red;

	public Bobrito(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return 4.3f;
	}

	@Override
	protected void begin() {
		bobrito = Actor.of("bobritobandito", 1.16f * unit);
		spot = beside(2.5f * unit + (body == null ? 0f : Math.max(0f, body.width * 0.5f - 0.3f * unit)), 2.1f * unit, 0.42f);
		double dx = x - spot.x, dz = z - spot.z, d = Math.max(1e-3, Math.sqrt(dx * dx + dz * dz));
		dir = new Vec3d(dx / d, 0, dz / d);
		if (bobrito == null) return;
		bobrito.x = spot.x;
		bobrito.y = spot.y;
		bobrito.z = spot.z;
		bobrito.face(x, z);
		// So that the barrel, not the shoulders, points at the victim.
		bobrito.play("attack", AIM);
		Vec3d back = bobrito.point("weapon", MUZZLE[0], MUZZLE[1], -4f), muzzle = muzzle();
		double gx = muzzle.x - back.x, gz = muzzle.z - back.z, vx = x - muzzle.x, vz = z - muzzle.z;
		faces = bobrito.yaw + (float) Math.toDegrees(Math.atan2(vz * gx - vx * gz, vx * gx + vz * gz));
		bobrito.yaw = faces;
		Vec3d from = spot.subtract(dir.multiply(1.5 * unit));
		fx.poof(from.x, from.y + 0.9 * unit, from.z, 0.9f * unit, 16, 0.7f, 0xFFDCD6CC);
		sound("poof", from.x, from.y + 1, from.z, 0.6f, 0.95f);
	}

	private Vec3d muzzle() {
		return bobrito.point("weapon", MUZZLE[0], MUZZLE[1], MUZZLE[2]);
	}

	private boolean firing() {
		return time >= FIRST - 0.02f && time < FIRST + SHOTS * STEP;
	}

	@Override
	protected void act(float dt) {
		lean.step(dt);
		twist.step(dt);
		arms.step(dt);
		nod.step(dt);
		white = Math.max(0f, white - dt * 10f);
		red = Math.max(0f, red - dt);
		kick = Math.max(0f, kick - dt * 11f);
		actor();
		for (int i = 0; i < SHOTS; i++) if (at(FIRST + i * STEP)) shoot(i);
		if (time > FIRST + SHOTS * STEP && time < 2.42f && every(FIRST + SHOTS * STEP, 0.045f, 2.42f)) smoke();
		if (at(2.3f)) sound("blow", spot.x, spot.y + 1.6 * unit, spot.z, 0.7f, 1f);
		if (at(LAST)) last();
		pose();
		trails(0.5f);
		landings();
		vanish(3.35f, 0.7f);
	}

	private BedrockAnimation.Pose sample(String bone) {
		// Walks in, then takes aim.
		float aim = Motion.Ease.BOTH.of(since(0.3f, 0.26f));
		BedrockAnimation.Pose walk = CharacterPose.bone(bobrito.asset.clip("walk"), bone, time * 1.7f);
		BedrockAnimation.Pose aimed = CharacterPose.bone(bobrito.asset.clip("attack"), bone, AIM);
		BedrockAnimation.Pose idle = CharacterPose.bone(bobrito.asset.clip("idle"), bone, time);
		// The rest of him goes on breathing.
		if (bone.endsWith("leg") || bone.equals("all")) aimed = idle;
		return MOVES.over(Actor.mix(walk, aimed, aim), bone, time, 1f);
	}

	private void actor() {
		if (bobrito == null) return;
		float in = since(0f, ARRIVES), gone = since(LEAVES + 0.03f, 0.1f);
		double back = 1.5 * unit * (1f - in) * (1f - 0.35f * in);
		bobrito.grow = Math.min(1f, time / 0.1f) * (1f - gone);
		bobrito.x = spot.x - dir.x * (back + 0.045 * unit * kick);
		bobrito.z = spot.z - dir.z * (back + 0.045 * unit * kick);
		bobrito.pitch = 2.6f * kick;
		bobrito.roll = firing() ? 1.1f * (float) Math.sin(time * 130f) : 0f;
		if (at(LEAVES)) {
			fx.poof(bobrito.x, bobrito.y + 0.9 * unit, bobrito.z, 1.05f * unit, 22, 0.9f, 0xFFDCD6CC);
			fx.motes(bobrito.x, bobrito.y + 0.9 * unit, bobrito.z, 0.8f * unit, 18, 0.8f * unit, 0.045f * unit, 0.9f, main(), second());
			sound("poof", bobrito.x, bobrito.y + 1, bobrito.z, 0.8f, 1f);
		}
		bobrito.pose(this::sample);
	}

	private Vec3d target() {
		if (body == null) return new Vec3d(x, y + victim.getHeight() * 0.6, z);
		return body.heart().add(Puppet.spread() * body.width * 0.18, Puppet.spread() * body.height * 0.22, Puppet.spread() * body.width * 0.18);
	}

	private void flare(Vec3d muzzle, Vec3d to, float size) {
		Vec3d way = to.subtract(muzzle).normalize();
		Vec3d tip = muzzle.add(way.multiply(0.12 * unit));
		fx.star(tip.x, tip.y, tip.z, 0.36f * size, 0.085f, 7, main(), 0xFFFFE9B8);
		fx.glow(tip.x, tip.y, tip.z, 0.62f * size, 0.1f, 1f, second());
		fx.bolt(muzzle, to.add(way.multiply(0.5 * unit)), 0.03f * size, 0.1f, main(), second());
		fx.sparks(to.x, to.y, to.z, -way.x, 0.35, -way.z, 0.6f, 4, 4.5f * unit, 0.016f * unit, 0.3f, ground, main(), second());
		fx.glow(to.x, to.y, to.z, 0.22f * size, 0.12f, 0.9f, second());
	}

	private void shoot(int n) {
		Vec3d to = target();
		if (bobrito != null) {
			Vec3d muzzle = muzzle();
			flare(muzzle, to, unit);
			// The empty case flies out to his right.
			fx.bits(muzzle.x - dir.x * 0.55 * unit, muzzle.y + 0.03, muzzle.z - dir.z * 0.55 * unit, -dir.z * 0.8, 1.1, dir.x * 0.8, 0.25f, 1, 2.6f * unit, 0.022f * unit, 1.6f, spot.y,
				0xFFE0A83C, 0xFFF2C65A);
			sound("gun", muzzle.x, muzzle.y, muzzle.z, 0.8f, 0.96f + 0.08f * Fx.hash(n * 3.1f));
			shake(muzzle.x, muzzle.y, muzzle.z, 0.17f);
		}
		kick = 1f;
		shot = n;
		pushed += 0.026 * unit;
		float side = n % 2 == 0 ? 1f : -1f;
		lean.knock(1.9f);
		twist.knock(side * (2.4f + 1.5f * Fx.hash(n)));
		arms.knock(4.5f);
		nod.knock(2.8f);
		white = 0.7f;
		red = 0.09f;
		// From the sixth on every third takes a limb.
		if (body != null && n >= 5 && n % 3 == 2) limb();
	}

	private void limb() {
		List<Puppet.Part> limbs = new ArrayList<>();
		Puppet.Part trunk = body.trunk();
		for (Puppet.Part part : body.parts) {
			if (!part.loose && !part.gone && part != trunk && !part.is("head") && part.parent == null && !(part.is("leg") && time < FIRST + 0.75f)) limbs.add(part);
		}
		if (limbs.isEmpty()) return;
		Puppet.Part part = limbs.get(ThreadLocalRandom.current().nextInt(limbs.size()));
		Vec3d p = body.middle(part);
		fling(part, dir.x * 2.6 * unit + Puppet.spread(), (3.6 + Puppet.spread()) * Math.sqrt(unit), dir.z * 2.6 * unit + Puppet.spread(), 9f * Puppet.spread(), 5f * Puppet.spread(), 9f * Puppet.spread());
		for (Puppet.Part held : body.parts.toArray(new Puppet.Part[0])) {
			if (held.parent == part && !held.loose) fling(held, dir.x * 1.8 + Puppet.spread() * 2, 4.2, dir.z * 1.8 + Puppet.spread() * 2, 7f, 6f * Puppet.spread(), 5f);
		}
		fx.sparks(p.x, p.y, p.z, dir.x, 0.6, dir.z, 0.7f, 9, 4.5f * unit, 0.02f * unit, 0.5f, ground, main(), second());
		sound("snap", p.x, p.y, p.z, 0.55f, 0.95f + 0.1f * Puppet.spread());
	}

	private void smoke() {
		if (bobrito == null) return;
		Vec3d m = muzzle();
		// Blown away: it leaves faster and to the side.
		boolean blown = time > 2.3f;
		int shade = Ground.shade(m.x, m.y, m.z, 0xFFE6E2DC);
		double wx = blown ? dir.x * 1.6 : 0.08 * Puppet.spread(), wz = blown ? dir.z * 1.6 : 0.08 * Puppet.spread();
		fx.puff(m.x, m.y, m.z, wx, blown ? 0.35 : 0.75, wz, 0.07f * unit, 0.2f * unit, 0.7f, shade, 0.5f);
	}

	private void last() {
		Vec3d to = body == null ? target() : body.heart();
		if (bobrito != null) {
			Vec3d muzzle = muzzle();
			flare(muzzle, to, 1.9f * unit);
			sound("gun", muzzle.x, muzzle.y, muzzle.z, 1f, 0.7f);
		}
		kick = 1.8f;
		if (body != null) {
			Puppet.Part trunk = body.trunk();
			float tilt = 0.5f * Puppet.spread();
			float n = (float) Math.sqrt(1 + tilt * tilt);
			body.cut(tilt / n, 1f / n, 0f, (trunk.middle.x * tilt + trunk.middle.y) / n);
			body.white = 0f;
			burst(to.subtract(dir.multiply(0.5 * unit)), 4.6 * Math.sqrt(unit), 3.6 * Math.sqrt(unit), 12f);
		}
		fx.star(to.x, to.y, to.z, 1.15f * unit, 0.36f, 16, main(), second());
		fx.ring(to.x, to.y, to.z, 0.2f, 2.2f * unit, 0.12f * unit, 0.45f, main(), second());
		fx.wave(to.x, to.y, to.z, 3f * unit, 0.5f, 0.8f);
		fx.shockwave(x, ground, z, 2.8f * unit, 0.16f * unit, 0.6f, main(), second());
		fx.sparks(to.x, to.y, to.z, dir.x, 0.4, dir.z, 0.55f, 40, 10f * unit, 0.03f * unit, 0.9f, ground, main(), second());
		word("BANG!", x, y + (body == null ? victim.getHeight() : body.height) + 0.5 * unit, z, 0.85f * unit, 7f, 1.05f);
		sound("burst", to.x, to.y, to.z, 1f, 1.1f);
		stage.flash(to.x, to.y, to.z, 0.5f, main());
		shake(to.x, to.y, to.z, 1f);
		hold(0.075f);
	}

	private void pose() {
		if (body == null) return;
		body.white = 0.8f * white;
		body.hurt = red > 0f;
		if (time > LAST) return;
		body.x = x + dir.x * pushed;
		body.z = z + dir.z * pushed;
		body.y = Ground.below(body.x, y + 0.6, body.z, 2, y);
		if (Ground.solid(body.x + dir.x * 0.3, body.y + 0.7, body.z + dir.z * 0.3)) pushed = Math.max(0.0, pushed - 0.05);
		float turned = (float) Math.toRadians(180f - body.yaw), c = MathHelper.cos(turned), s = MathHelper.sin(turned);
		float bx = (float) (dir.x * c - dir.z * s), bz = (float) (dir.x * s + dir.z * c);
		// After the last of the magazine what is left of it totters.
		float dizzy = since(FIRST + SHOTS * STEP, 0.3f), sway = (float) Math.sin(time * 6.5f) * 0.16f * dizzy, roll = (float) Math.cos(time * 5.3f) * 0.1f * dizzy;
		float fear = time < FIRST ? (float) Math.sin(time * 90f) * 0.016f * since(0.25f, 0.1f) : 0f;
		float over = MathHelper.clamp(lean.value, -0.7f, 0.7f) + sway, spin = MathHelper.clamp(twist.value, -0.9f, 0.9f);
		// Without its legs it lies lower.
		boolean legs = body.hips > 0f && body.find("leg") == null;
		float low = legs ? -body.hips * 0.94f : 0f;
		body.pose.identity().translate(0f, low, 0f).rotate(over * 0.45f, bz, 0f, -bx).rotate(roll, bx, 0f, bz).rotateY(spin).translate(fear * bz, 0f, -fear * bx);
		float cb = MathHelper.cos(-spin), sb = MathHelper.sin(-spin), fx = bx * cb + bz * sb, fz = -bx * sb + bz * cb;
		body.bend.identity().rotateAxis(over * 0.6f, fz, 0f, -fx);
		for (Puppet.Part part : body.parts) {
			if (part.loose || part.parent != null) continue;
			float a = arms.value;
			if (part.is("arm")) {
				float out = Math.min(1.3f, Math.abs(a) * 0.7f);
				part.turn.identity().rotateZ(part.right() ? out : part.left() ? -out : 0f).rotateAxis(MathHelper.clamp(-a * 0.5f, -1.2f, 1.2f), fz, 0f, -fx);
			} else if (part.is("head")) {
				part.turn.identity().rotateAxis(MathHelper.clamp(nod.value, -0.7f, 0.7f) + sway, fz, 0f, -fx).rotateY(spin * 0.5f);
				float look = since(0.2f, 0.16f) * (1f - since(FIRST, 0.1f));
				if (look > 0f) part.turn.rotateY(MathHelper.clamp((float) Math.atan2(bx, bz), -1.3f, 1.3f) * look);
			}
		}
	}

	@Override
	protected void models(MatrixStack matrices, OrderedRenderCommandQueue queue, double cx, double cy, double cz) {
		super.models(matrices, queue, cx, cy, cz);
		if (bobrito != null) {
			bobrito.glow = Math.round(14f * Math.min(1f, kick));
			bobrito.submit(matrices, queue, cx, cy, cz);
		}
	}

	@Override
	protected void lights() {
		if (bobrito != null) shadow(bobrito.x, spot.y, bobrito.z, 0.6f * unit * bobrito.grow);
		if (body != null) body.embers(1f - since(LAST + 0.1f, 1.0f) * 0.85f, main(), second());
	}
}
