package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.model.BedrockAnimation;
import dev.v1zir.visuals.render.model.CharacterPose;
import dev.v1zir.visuals.util.Spring;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * A target lights up under the victim, who looks up: Bombardino Coccodrillo flies over and lets go of three bombs. Two
 * fall wide, the third does not; the bomber climbs away, rolling.
 */
public final class Bombardino extends Finisher {
	private static final int BOMBS = 3;
	/** When each bomb is let go and when it hits. */
	private static final float[] DROP = {0.95f, 1.06f, 1.16f};
	private static final float[] HIT = {1.5f, 1.68f, 1.92f};
	private static final float PASS = 1.2f;
	private static final float BIG = HIT[BOMBS - 1];

	private Actor plane;
	private SceneSound.Held engine;
	private final Actor[] bombs = new Actor[BOMBS];
	private final Vec3d[] from = new Vec3d[BOMBS];
	private final Vec3d[] to = new Vec3d[BOMBS];
	private Vec3d way = new Vec3d(1, 0, 0);
	private Vec3d away = new Vec3d(0, 0, 1);
	private final Spring lean = new Spring(2.0f, 0.28f, 0f);
	private float side;
	private float white;

	public Bombardino(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return BIG + 2.1f;
	}

	@Override
	protected void begin() {
		Vec3d right = across();
		away = new Vec3d(right.z, 0, -right.x);
		// Out of the distance on the left, over the victim and past the viewer: you see him come, jaws first.
		way = right.multiply(0.66).subtract(away.multiply(0.75)).normalize();
		plane = Actor.of("bombardinococodrilo", 2.7f * Math.max(0.8f, unit));
		for (int i = 0; i < BOMBS; i++) {
			bombs[i] = Actor.of("bombardinococodrilo", 1.55f * Math.max(0.7f, unit));
			if (bombs[i] == null) continue;
			bombs[i].only = bone -> bone.name().equals("delete");
			bombs[i].play("idle", 0f);
			double off = i == 0 ? -1.75 : i == 1 ? 1.65 : 0.0, deep = i == 0 ? 0.7 : i == 1 ? 0.35 : 0.0;
			double px = x + (right.x * off + away.x * deep) * unit, pz = z + (right.z * off + away.z * deep) * unit;
			to[i] = new Vec3d(px, i == 2 ? y + (body == null ? 1f : body.height) * 0.75 : Ground.below(px, ground + 1.5, pz, 4, ground), pz);
		}
		engine = held(Cue.PLANE, x, y + 4, z);
	}

	/** Where the bomber is at t: down out of the distance, low over the victim and up again. */
	private Vec3d path(float t) {
		double s = (t - PASS) * 13.5 * Math.max(0.85, unit), over = 2.6 * Math.max(0.8, unit) + (body == null ? 1.8 : body.height) * 0.6;
		double up = s < 0 ? s * s * 0.012 : s * s * 0.085;
		return new Vec3d(x + way.x * s + away.x * 0.9, y + over + up, z + way.z * s + away.z * 0.9);
	}

	/** His engine: louder and higher as he comes, deeper as he goes. */
	private void engine() {
		Vec3d at = path(time), ear = camera();
		double far = at.distanceTo(ear), parting = (path(time + 0.03f).distanceTo(ear) - far) / 0.03;
		float loud = since(0f, 0.2f) * (1f - since(BIG + 0.35f, 0.7f)) / (float) (1.0 + 0.12 * Math.max(0.0, far - 3.0));
		carry(engine, at.x, at.y, at.z, loud, 1f - 0.22f * (float) MathHelper.clamp(parting / 14.0, -1.0, 1.0));
	}

	@Override
	protected void act(float dt) {
		lean.step(dt);
		white = Math.max(0f, white - dt * 6f);
		engine();
		bomber();
		for (int i = 0; i < BOMBS; i++) bomb(i);
		pose();
		trails(0.7f);
		if (body != null && time > BIG && time < BIG + 1.1f) burning();
		landings();
		vanish(BIG + 1.25f, 0.75f);
	}

	private void bomber() {
		if (plane == null) return;
		Vec3d at = path(time), next = path(time + 0.03f), d = next.subtract(at);
		plane.x = at.x;
		plane.y = at.y;
		plane.z = at.z;
		plane.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		plane.pitch = (float) Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
		// Rolling over once he is past.
		float turn = since(PASS + 0.35f, 0.9f);
		plane.roll = 6f * (float) Math.sin(time * 3f) - 360f * turn * turn * (3f - 2f * turn);
		plane.grow = Math.min(1f, time / 0.2f) * (1f - since(BIG + 0.35f, 0.4f));
		boolean gone = time >= DROP[0] - 0.05f;
		BedrockAnimation.Clip fly = plane.asset.clip("walk"), attack = plane.asset.clip("attack");
		float open = Math.min(since(DROP[0] - 0.3f, 0.2f), 1f - since(BIG, 0.3f));
		plane.pose(bone -> {
			if (gone && bone.equals("delete")) return new BedrockAnimation.Pose(new float[3], new float[3], new float[3]);
			BedrockAnimation.Pose a = CharacterPose.bone(fly, bone, time * 1.6f);
			// His jaws come open as he lets the bombs go.
			return bone.equals("mouth") || bone.equals("h") ? Actor.mix(a, CharacterPose.bone(attack, bone, 0.33f), open) : a;
		});
		if (every(0.05f, 0.03f, BIG + 0.5f)) {
			for (int s = -1; s <= 1; s += 2) {
				Vec3d p = plane.point("all", 11.5f * s, 23f, 2f);
				fx.puff(p.x, p.y, p.z, 0, 0.1, 0, 0.09f * unit, 0.26f * unit, 0.7f, Ground.shade(p.x, p.y, p.z, 0xFFF2F0EC), 0.4f);
			}
		}
	}

	private void bomb(int i) {
		Actor bomb = bombs[i];
		if (bomb == null || time < DROP[i] || time >= HIT[i] + 0.05f) return;
		if (at(DROP[i])) {
			Vec3d belly = plane == null ? path(time) : plane.point("bomb", 0f, 12f, -2f);
			from[i] = belly;
			// Its whistle ends as it hits: the longer it falls, the deeper.
			sound(Cue.WHISTLE, x, y + 2, z, 1f, 0.67f / (HIT[i] - DROP[i]) * stage.pace());
		}
		if (from[i] == null) from[i] = path(DROP[i]);
		float u = since(DROP[i], HIT[i] - DROP[i]);
		// On with the plane at first, then more and more straight down.
		double flat = 1.0 - (1.0 - u) * (1.0 - u), down = u * u * 0.85 + u * 0.15;
		double px = from[i].x + (to[i].x - from[i].x) * flat, pz = from[i].z + (to[i].z - from[i].z) * flat, py = from[i].y + (to[i].y - from[i].y) * down;
		float s = bomb.size * 0.8f * 0.0625f;
		bomb.grow = u >= 1f ? 0f : 1f;
		bomb.yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
		bomb.pitch = 0f;
		bomb.x = px;
		bomb.z = pz;
		bomb.y = py - 8.5 * s;
		bomb.nose = -78f * Motion.Ease.BOTH.of(Math.min(1f, u * 1.3f));
		bomb.roll = 40f * u;
		if (every(DROP[i], 0.025f, HIT[i])) fx.puff(px, py + 0.25 * unit, pz, 0, 0.2, 0, 0.06f * unit, 0.18f * unit, 0.4f, Ground.shade(px, py, pz, 0xFFE8E4DE), 0.4f);
		if (at(HIT[i])) hit(i);
	}

	private void hit(int i) {
		boolean big = i == BOMBS - 1;
		Vec3d p = to[i];
		double floor = Ground.below(p.x, p.y + 0.5, p.z, 4, ground);
		float s = (big ? 1.55f : 0.8f) * unit;
		fx.blast(p.x, floor + 0.35 * s, p.z, 0.85f * s, big ? 30 : 14, big ? 1.5f : 1.0f, main(), second());
		fx.star(p.x, floor + 0.45 * s, p.z, 1.0f * s, 0.34f, 14, main(), second());
		fx.shockwave(p.x, floor, p.z, 2.6f * s, 0.15f * s, 0.65f, main(), second());
		fx.dust(p.x, floor, p.z, big ? 18 : 10, 1.8f * s, 0.42f * s, 1f);
		fx.sparks(p.x, floor + 0.3 * s, p.z, 0, 1, 0, 0.75f, big ? 60 : 18, 9f * s, 0.028f * s, 1f, floor, main(), second());
		fx.bits(p.x, floor + 0.15, p.z, 0, 1.1, 0, 0.75f, big ? 22 : 10, 5.5f * s, 0.038f * s, 1.8f, floor, Ground.crumbs(p.x, floor, p.z));
		fx.wave(p.x, floor + 0.5 * s, p.z, 3f * s, big ? 0.7f : 0.45f, big ? 1f : 0.6f);
		sound(big ? Cue.BOOM : Cue.BLAST, p.x, floor + 1, p.z, 1f, big ? 1f : 0.95f + 0.1f * i);
		stage.flash(p.x, floor, p.z, big ? 0.65f : 0.2f, main());
		shake(p.x, floor, p.z, big ? 1.35f : 0.5f);
		if (!big) {
			// The victim is thrown about by the ones that miss.
			lean.knock(i == 0 ? 5.5f : -7f);
			white = 0.6f;
			return;
		}
		hold(0.09f);
		if (body == null) return;
		Puppet.Part trunk = body.trunk();
		for (int k = 0; k < 2; k++) {
			float a = Puppet.spread() * 0.8f, b = Puppet.spread() * 0.8f, n = (float) Math.sqrt(1 + a * a + b * b);
			body.cut(a / n, 1f / n, b / n, (trunk.middle.x * a + trunk.middle.y + (k * 2 - 1) * trunk.half.y * 0.4f + trunk.middle.z * b) / n);
		}
		burst(new Vec3d(x, y + 0.2 * body.height, z), 4.2 * Math.sqrt(unit), 7.4 * Math.sqrt(unit), 14f);
	}

	/** The pieces smoke as they fly. */
	private void burning() {
		if (!every(BIG, 0.035f, BIG + 1.1f)) return;
		for (Puppet.Part part : body.parts) {
			if (!part.loose || part.gone || part.resting) continue;
			fx.puff(part.x, part.y, part.z, 0, 0.35, 0, 0.07f * unit, 0.2f * unit, 0.55f, Ground.shade(part.x, part.y, part.z, 0xFF5A5558), 0.45f);
		}
	}

	private void pose() {
		if (body == null) return;
		body.white = 0.7f * white;
		if (time > BIG) return;
		float turned = (float) Math.toRadians(180f - body.yaw), c = MathHelper.cos(turned), s = MathHelper.sin(turned);
		float bx = (float) (way.x * c - way.z * s), bz = (float) (way.x * s + way.z * c);
		float over = MathHelper.clamp(lean.value, -0.8f, 0.8f), fear = (float) Math.sin(time * 88f) * 0.016f * since(0.25f, 0.2f);
		body.pose.identity().rotate(over * 0.5f, bz, 0f, -bx).translate(fear * bz, 0f, -fear * bx);
		body.bend.identity().rotateAxis(over * 0.6f, bz, 0f, -bx);
		float look = since(0.12f, 0.25f);
		for (Puppet.Part part : body.parts) {
			if (part.loose || part.parent != null) continue;
			// It looks up and follows the bomber, then throws its arms over its head.
			if (part.is("head")) {
				float follow = MathHelper.clamp((time - PASS) * 1.6f, -0.7f, 0.7f) * look;
				part.turn.identity().rotateY(-follow * Math.signum(bx == 0 ? 1 : bx)).rotateX(0.75f * look);
			} else if (part.is("arm")) {
				float up = Motion.Ease.OUT.of(since(HIT[0] - 0.1f, 0.2f)), out = part.right() ? 1f : part.left() ? -1f : 0f;
				float shaken = (float) Math.sin(time * 30f + out) * 0.07f * up;
				part.turn.identity().rotateZ(out * (0.2f * Math.abs(over) + 0.32f * up)).rotateX(2.55f * up + shaken);
			}
		}
	}

	@Override
	protected void models(MatrixStack matrices, OrderedRenderCommandQueue queue, double cx, double cy, double cz) {
		super.models(matrices, queue, cx, cy, cz);
		if (plane != null) plane.submit(matrices, queue, cx, cy, cz);
		for (int i = 0; i < BOMBS; i++) if (bombs[i] != null && time >= DROP[i] && time < HIT[i]) bombs[i].submit(matrices, queue, cx, cy, cz);
	}

	@Override
	protected void lights() {
		target();
		if (body != null) body.embers(1f - since(BIG + 0.1f, 1.2f) * 0.85f, main(), second());
	}

	/** The target on the ground, closing in on the victim. */
	private void target() {
		float in = Motion.Ease.OUT.of(since(0f, 0.35f)), out = since(BIG - 0.02f, 0.12f), close = since(0.2f, BIG - 0.3f);
		float strength = in * (1f - out) * (0.75f + 0.25f * (float) Math.sin(time * (10f + 22f * close)));
		if (strength <= 0.01f) return;
		float r = (1.9f - 0.95f * close + 1.2f * (1f - in)) * unit;
		double gy = ground + 0.03;
		fx.band(x, gy, z, r, 0.075f * unit, strength, main(), second());
		fx.band(x, gy, z, r * 0.52f, 0.05f * unit, strength, main(), second());
		for (int i = 0; i < 4; i++) {
			double a = time * 1.1 + i * Math.PI / 2, c = Math.cos(a), s = Math.sin(a);
			Fx.beam(x + c * r * 0.7, gy, z + s * r * 0.7, x + c * r * 1.3, gy, z + s * r * 1.3, 0.03f * unit, strength, strength, main(), second());
		}
	}
}
