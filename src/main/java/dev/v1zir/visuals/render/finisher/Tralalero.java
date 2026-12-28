package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.model.CharacterPose;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Tralalero Tralala comes running, tosses the victim into the sky, where they are soon no more than a star, does a
 * little dance in his sneakers and runs off. Something of theirs falls back down.
 */
public final class Tralalero extends Finisher {
	private static final float HIT = 0.62f;
	private static final float STAR = 1.72f;
	private static final float DANCE = 1.18f;
	private static final float LEAVES = 2.72f;
	private static final double SPEED = 11.5;

	private Actor shark;
	private Vec3d dir = new Vec3d(1, 0, 0);
	private Vec3d away = new Vec3d(0, 0, 1);
	private double nose;
	/** The victim's flight: its middle and speed. */
	private double fx0, fy0, fz0, vx, vy, vz;
	private Vec3d before;
	private Puppet.Part keeps;
	private float faced;

	public Tralalero(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return 4.1f;
	}

	@Override
	protected void begin() {
		Vec3d right = across();
		away = new Vec3d(right.z, 0, -right.x);
		// From beside the viewer, slantwise into the view.
		dir = right.multiply(0.86).add(away.multiply(0.5)).normalize();
		if (blocked(dir)) {
			Vec3d other = right.multiply(-0.86).add(away.multiply(0.5)).normalize();
			if (!blocked(other)) dir = other;
		}
		shark = Actor.of("tralalerotralala", 1.4f * unit);
		// How far his nose is ahead of his middle.
		nose = 1.45 * unit + (body == null ? 0.3 : body.width * 0.3);
		if (shark != null) shark.yaw = faced = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
		if (body != null) {
			keeps = null;
			for (Puppet.Part part : body.parts) if (part.name.startsWith("item") && keeps == null) keeps = part;
			if (keeps == null) keeps = body.find("leg");
		}
		sound("run", x - dir.x * 4, y, z - dir.z * 4, 0.9f, 1f);
	}

	private boolean blocked(Vec3d way) {
		for (double d = 1.0; d < 5.0; d += 0.5) if (Ground.solid(x - way.x * d * unit, ground + 1.05, z - way.z * d * unit)) return true;
		return false;
	}

	/** How far along his way he is, from the victim. */
	private double along(float t) {
		if (t < HIT) return -nose + (t - HIT) * SPEED * unit;
		// He brakes hard.
		double u = Math.min(1.0, (t - HIT) / 0.5);
		return -nose + 1.35 * unit * (1.0 - (1.0 - u) * (1.0 - u) * (1.0 - u));
	}

	@Override
	protected void act(float dt) {
		runner(dt);
		if (at(HIT)) toss();
		flight(dt);
		if (at(STAR)) star();
		landings();
		if (keeps != null && time > 3.45f) {
			float u = since(3.45f, 0.35f);
			if (at(3.45f)) {
				Vec3d p = body.middle(keeps);
				fx.motes(p.x, p.y, p.z, 0.25f * unit, 10, 0.7f * unit, 0.035f * unit, 0.6f, main(), second());
			}
			keeps.scale = 1f - u * u;
			if (u >= 1f) keeps.gone = true;
		}
	}

	private void runner(float dt) {
		if (shark == null) return;
		double s = along(time);
		float turn = Motion.Ease.BOTH.of(since(HIT + 0.42f, 0.4f)), off = Math.max(0f, time - LEAVES);
		Vec3d camera = camera();
		shark.x = x + dir.x * s;
		shark.z = z + dir.z * s;
		float to = (float) Math.toDegrees(Math.atan2(-(camera.x - shark.x), camera.z - shark.z)) + 38f;
		shark.yaw = faced + MathHelper.wrapDegrees(to - faced) * turn;
		if (off > 0f) {
			// Off he goes, the way he looks.
			double run = 3.0 * off + 9.0 * off * off;
			double heading = Math.toRadians(faced - 25f);
			shark.yaw = shark.yaw + MathHelper.wrapDegrees(faced - 25f - shark.yaw) * Motion.Ease.OUT.of(since(LEAVES, 0.25f));
			shark.x += -Math.sin(heading) * run * unit;
			shark.z += Math.cos(heading) * run * unit;
		}
		double floor = Ground.below(shark.x, ground + 1.3, shark.z, 5, ground);
		boolean dancing = time > DANCE && time < LEAVES;
		float beat = (time - DANCE) * 3.4f;
		shark.y = floor + (dancing ? Math.abs(Math.sin(beat * Math.PI)) * 0.24 * unit * since(DANCE, 0.15f) : 0);
		shark.roll = dancing ? 13f * (float) Math.sin(beat * Math.PI) * since(DANCE, 0.15f) * (1f - since(LEAVES - 0.12f, 0.12f)) : 0f;
		shark.pitch = time > HIT - 0.14f && time < HIT + 0.4f ? 12f * (float) Math.sin(Math.PI * MathHelper.clamp((time - HIT + 0.14f) / 0.54f, 0f, 1f)) : 0f;
		shark.grow = Math.min(1f, time / 0.1f) * (1f - since(LEAVES + 0.62f, 0.14f));
		// Running, then the toss, then tapping his sneakers.
		float swing = time - (HIT - 0.12f), into = Motion.Ease.BOTH.of(MathHelper.clamp(swing / 0.06f, 0f, 1f)), out = since(HIT + 0.42f, 0.2f);
		float walk = dancing ? time * 1.5f : time * 2.1f;
		var run = shark.asset.clip("walk");
		var hit = shark.asset.clip("attack");
		shark.pose(bone -> Actor.mix(Actor.mix(CharacterPose.bone(run, bone, walk), CharacterPose.bone(hit, bone, MathHelper.clamp(swing * 1.15f, 0f, 0.74f)), into),
			CharacterPose.bone(run, bone, walk), out));
		boolean running = time < HIT + 0.35f || off > 0f;
		if (running && every(0f, 0.045f, 10f) && shark.grow > 0.3f) {
			boolean brakes = time > HIT && off <= 0f;
			fx.dust(shark.x + 0.35 * unit * Puppet.spread(), floor, shark.z + 0.35 * unit * Puppet.spread(), brakes ? 5 : 3, (brakes ? 0.7f : 0.45f) * unit, 0.24f * unit, 0.6f);
		}
		if (dancing) {
			for (int i = 0; i < 6; i++) {
				if (at(DANCE + (i + 1) / 3.4f)) {
					sound("tap", shark.x, floor, shark.z, 0.5f, i % 2 == 0 ? 1f : 1.18f);
					fx.dust(shark.x, floor, shark.z, 4, 0.6f * unit, 0.16f * unit, 0.4f);
				}
			}
		}
		if (at(LEAVES)) sound("run", shark.x, shark.y, shark.z, 0.8f, 1.1f);
		if (at(LEAVES + 0.66f)) fx.poof(shark.x, floor + 0.5 * unit, shark.z, 0.9f * unit, 14, 0.6f, 0xFFDCD6CC);
	}

	private void toss() {
		double h = body == null ? victim.getHeight() : body.height;
		Vec3d p = new Vec3d(x - dir.x * 0.25 * unit, y + h * 0.35, z - dir.z * 0.25 * unit);
		if (body != null) {
			Vec3d m = body.point(0, h > 0 ? (float) h * 0.55f : 0.5f, 0);
			fx0 = m.x;
			fy0 = m.y;
			fz0 = m.z;
			before = m;
			body.white = 1f;
		}
		// Into the distance, so that you see them go.
		Vec3d go = dir.multiply(0.35).add(away.multiply(0.94)).normalize();
		vx = go.x * 11.5;
		vz = go.z * 11.5;
		vy = 10.4;
		fx.star(p.x, p.y, p.z, 1.15f * unit, 0.36f, 15, main(), second());
		fx.ring(p.x, p.y, p.z, 0.2f, 2.1f * unit, 0.13f * unit, 0.42f, main(), second());
		fx.wave(p.x, p.y, p.z, 3.2f * unit, 0.55f, 0.9f);
		fx.shockwave(x, ground, z, 2.8f * unit, 0.16f * unit, 0.6f, main(), second());
		fx.sparks(p.x, p.y, p.z, go.x * 0.5, 1, go.z * 0.5, 0.45f, 34, 11f * unit, 0.03f * unit, 0.85f, ground, main(), second());
		fx.dust(x, ground, z, 14, 1.7f * unit, 0.36f * unit, 0.8f);
		word("TRALALA!", x, y + h + 0.45 * unit, z, 0.74f * unit, 6f, 1.05f);
		sound("homerun", p.x, p.y, p.z, 1f, 1.08f);
		sound("fly", p.x, p.y, p.z, 0.9f, 1f);
		stage.flash(p.x, p.y, p.z, 0.45f, main());
		shake(p.x, p.y, p.z, 1f);
		hold(0.08f);
	}

	private void flight(float dt) {
		if (body == null) return;
		if (time < HIT) {
			// It hears him, and turns its head.
			float[] b = toBody(-dir.x, -dir.z);
			float look = since(0.15f, 0.2f);
			for (Puppet.Part part : body.parts) if (part.is("head")) part.turn.identity().rotateY(MathHelper.clamp((float) Math.atan2(-b[0], -b[1]), -1.3f, 1.3f) * look);
			body.pose.identity().translate((float) Math.sin(time * 90f) * 0.014f * look, 0f, 0f);
			return;
		}
		body.white = Math.max(0f, 1f - (time - HIT) * 6f);
		if (time >= STAR) return;
		vy -= 9.0 * dt;
		fx0 += vx * dt;
		fy0 += vy * dt;
		fz0 += vz * dt;
		float t = time - HIT, middle = body.height * 0.55f, small = 1f - 0.45f * since(HIT + 0.35f, STAR - HIT - 0.35f);
		body.x = fx0;
		body.y = fy0 - middle;
		body.z = fz0;
		float[] b = toBody(vx, vz);
		float n = Math.max(0.01f, (float) Math.sqrt(b[0] * b[0] + b[1] * b[1]));
		// Head over heels, arms and legs flying.
		body.pose.identity().translate(0f, middle, 0f).rotate(-9.5f * t, b[1] / n, 0f, -b[0] / n).rotateY(2.3f * t).scale(small).translate(0f, -middle, 0f);
		for (Puppet.Part part : body.parts) {
			if (part.parent != null) continue;
			float own = Fx.hash(part.joint.x * 7f + part.joint.y * 3f) * 6.28f, w = (float) Math.sin(time * 21f + own), v = (float) Math.cos(time * 17f + own);
			if (part.is("arm")) part.turn.identity().rotateZ((part.right() ? 1f : -1f) * (1.25f + 0.5f * w)).rotateX(0.7f * v);
			else if (part.is("leg")) part.turn.identity().rotateZ((part.right() ? 1f : -1f) * 0.25f).rotateX(0.75f * w);
			else if (part.is("head")) part.turn.identity().rotateX(0.25f * w);
		}
		Vec3d now = new Vec3d(fx0, fy0, fz0);
		if (before != null && now.squaredDistanceTo(before) > 0.02) {
			fx.trail(before.x, before.y, before.z, now.x, now.y, now.z, 0.3f * unit * small, 0.55f, main(), second());
			if (every(HIT, 0.03f, STAR)) fx.puff(now.x, now.y, now.z, 0, 0, 0, 0.16f * unit, 0.36f * unit, 0.8f, Ground.shade(now.x, now.y, now.z, 0xFFF2EFEA), 0.4f);
			before = now;
		}
	}

	private void star() {
		Vec3d p = body == null ? new Vec3d(x + away.x * 12, y + 7, z + away.z * 12) : new Vec3d(fx0, fy0, fz0);
		fx.ting(p.x, p.y, p.z, 1.5f, 0.75f, main(), second());
		fx.ring(p.x, p.y, p.z, 0.2f, 2.4f, 0.09f, 0.5f, main(), second());
		fx.glow(p.x, p.y, p.z, 2.2f, 0.3f, 1f, second());
		sound("ting", x + (p.x - x) * 0.3, y + (p.y - y) * 0.3, z + (p.z - z) * 0.3, 1f, 1f);
		if (body == null) return;
		for (Puppet.Part part : body.parts) if (part != keeps) part.gone = true;
		if (keeps == null) return;
		// It comes down where it all began.
		body.x = x;
		body.y = y + 6.5;
		body.z = z;
		body.pose.identity();
		body.white = 0f;
		keeps.turn.identity();
		body.release(keeps, 0.5 * Puppet.spread(), -1.5, 0.5 * Puppet.spread(), 7f, 3f * Puppet.spread(), 5f);
	}

	@Override
	protected void models(MatrixStack matrices, OrderedRenderCommandQueue queue, double cx, double cy, double cz) {
		super.models(matrices, queue, cx, cy, cz);
		if (shark != null) shark.submit(matrices, queue, cx, cy, cz);
	}

	@Override
	protected void lights() {
		if (shark != null) {
			double floor = Ground.below(shark.x, ground + 1.3, shark.z, 5, ground);
			shadow(shark.x, floor, shark.z, 0.95f * unit * shark.grow);
		}
	}
}
