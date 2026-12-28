package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.finisher.Motion.Ease;
import dev.v1zir.visuals.render.model.BedrockAnimation;
import dev.v1zir.visuals.render.model.CharacterPose;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Tung Tung Tung Sahur drops in beside the victim, beats them with his bat (tung, tung, tung), winds up and hits a
 * home run (sahur!) that knocks the body to pieces, rejoices and leaps out of sight.
 */
public final class TungSahur extends Finisher {
	private static final float[] HITS = {0.52f, 0.96f, 1.40f};
	private static final float HOME_RUN = 2.16f;
	/** When the bat leaves a trail: from, to. */
	private static final float[][] SWINGS = {{0.42f, 0.66f}, {0.85f, 1.12f}, {1.28f, 1.52f}, {2.06f, 2.42f}};
	private static final float LEAVES = 3.44f;

	/** All his moves; facing the victim, his right hand has the bat. */
	private static final Motion MOVES = new Motion()
		// He falls in with the bat raised, and lands.
		.at(0f, Ease.LINEAR).turn("right_arm", -120, 0, 14).turn("left_arm", -110, 0, -30).turn("torso", 6, 0, 0).turn("head", 0, 0, 0).turn("all", 0, 0, 0)
		.shift("all", 0, 0, 0).turn("left_leg", -14, 0, 0).turn("right_leg", 16, 0, 0)
		.at(0.22f, Ease.IN).turn("right_arm", -70, 0, 14).turn("left_arm", -30, 0, -34).turn("torso", 16, 0, 0).turn("left_leg", -4, 0, 0).turn("right_leg", 6, 0, 0)
		// Tung: down from over the shoulder.
		.at(0.40f, Ease.OUT).turn("right_arm", -158, 0, 12).turn("torso", -12, 24, 0).turn("left_arm", -48, 0, -14).turn("head", 6, -18, 0).turn("right_leg", 14, 0, 0)
		.at(0.52f, Ease.IN).turn("right_arm", -48, 0, 2).turn("torso", 24, -16, 0).turn("left_arm", 34, 0, -26).turn("head", -10, 10, 0)
		.at(0.62f, Ease.OUT).turn("right_arm", -14, 0, 0).turn("torso", 30, -22, 0).turn("left_leg", -10, 0, 0).turn("right_leg", 12, 0, 0)
		// Tung: back across from his left.
		.at(0.83f, Ease.BOTH).turn("right_arm", -52, 0, -30).turn("torso", 4, -78, 0).turn("left_arm", 20, 0, -40).turn("head", 0, 54, 0).turn("all", 0, -12, 0)
		.at(0.96f, Ease.IN).turn("right_arm", -44, 0, 12).turn("torso", 8, 6, 0).turn("left_arm", -10, 0, -50).turn("head", -6, 0, 0)
		.at(1.08f, Ease.OUT).turn("right_arm", -38, 0, 46).turn("torso", 4, 62, 0).turn("left_arm", -30, 0, -30).turn("head", 0, -44, 0).turn("all", 0, 8, 0)
		// Tung: with both hands from above, off the ground.
		.at(1.12f, Ease.LINEAR).shift("all", 0, 0, 0)
		.at(1.27f, Ease.OUT).turn("right_arm", -168, 0, 4).turn("torso", -18, 0, 0).turn("left_arm", -158, 0, 10).turn("head", 14, 0, 0).turn("all", 0, 0, 0)
		.shift("all", 0, 7, 0).turn("left_leg", 16, 0, 0).turn("right_leg", 22, 0, 0)
		.at(1.40f, Ease.IN).turn("right_arm", -34, 0, -4).turn("torso", 40, 0, 0).turn("left_arm", -30, 0, 14).turn("head", -18, 0, 0).shift("all", 0, 0, 0)
		.turn("left_leg", -8, 0, 0).turn("right_leg", 8, 0, 0)
		.at(1.50f, Ease.OUT).turn("right_arm", -6, 0, -4).turn("torso", 46, 0, 0).turn("left_arm", -4, 0, 10)
		// The big wind-up, turned right away from the victim.
		.at(1.84f, Ease.BOTH).turn("right_arm", -66, 0, 34).turn("torso", -8, 88, 8).turn("left_arm", -72, 30, 26).turn("head", 0, -66, 0).turn("all", 0, 26, 0)
		.shift("all", 0, -0.6f, 2f).turn("left_leg", -26, 0, 0).turn("right_leg", 14, 0, 0)
		.at(2.06f, Ease.LINEAR).turn("right_arm", -72, 0, 38).turn("torso", -10, 100, 10).turn("left_arm", -76, 34, 28).turn("head", 2, -76, 0).turn("all", 0, 32, 0)
		// Sahur!
		.at(2.16f, Ease.IN).turn("right_arm", -42, 0, 16).turn("torso", 8, -10, -4).turn("left_arm", -30, 0, -30).turn("head", -4, 4, 0).turn("all", 0, -8, 0)
		.shift("all", 0, -0.3f, -3f).turn("left_leg", -18, 0, 0).turn("right_leg", 20, 0, 0)
		.at(2.34f, Ease.OUT).turn("right_arm", -74, 0, -6).turn("torso", 10, -112, -8).turn("left_arm", 24, 0, -46).turn("head", 0, 70, 0).turn("all", 0, -30, 0)
		// He turns round and rejoices with two hops, the bat in the air.
		.at(2.46f, Ease.LINEAR).turn("torso", 10, -112, -8).turn("right_arm", -74, 0, -6).turn("head", 0, 70, 0).turn("all", 0, -30, 0).turn("left_arm", 24, 0, -46)
		.turn("left_leg", -18, 0, 0).turn("right_leg", 20, 0, 0).shift("all", 0, -0.3f, -3f)
		.at(2.74f, Ease.BOTH).turn("torso", 10, 0, 0).turn("right_arm", -132, 0, 20).turn("head", 6, 0, 0).turn("all", 0, 0, 0).turn("left_arm", -120, 0, -30)
		.turn("left_leg", 0, 0, 0).turn("right_leg", 0, 0, 0).shift("all", 0, -0.6f, 0)
		.at(2.87f, Ease.OUT).shift("all", 0, 5f, 0).turn("head", -14, 0, 9).turn("torso", -6, 0, 6).turn("right_arm", -176, 0, 14).turn("left_arm", -166, 0, -24)
		.turn("left_leg", -16, 0, -6).turn("right_leg", 12, 0, 6)
		.at(3.00f, Ease.IN).shift("all", 0, 0, 0).turn("head", 4, 0, 0).turn("torso", 6, 0, 0).turn("right_arm", -138, 0, 22).turn("left_arm", -124, 0, -34)
		.turn("left_leg", 0, 0, 0).turn("right_leg", 0, 0, 0)
		.at(3.13f, Ease.OUT).shift("all", 0, 5f, 0).turn("head", -14, 0, -9).turn("torso", -6, 0, -6).turn("right_arm", -176, 0, 14).turn("left_arm", -166, 0, -24)
		.turn("left_leg", 12, 0, -6).turn("right_leg", -16, 0, 6)
		// He crouches and leaps out of sight.
		.at(3.26f, Ease.IN).shift("all", 0, 0, 0).turn("head", 0, 0, 0).turn("torso", 10, 0, 0).turn("right_arm", -60, 0, 20).turn("left_arm", -40, 0, -30)
		.turn("left_leg", 0, 0, 0).turn("right_leg", 0, 0, 0)
		.at(3.42f, Ease.OUT).shift("all", 0, -1f, 0).turn("head", -16, 0, 0).turn("torso", 30, 0, 0).turn("right_arm", 26, 0, 24).turn("left_arm", 34, 0, -30)
		.at(3.52f, Ease.OUT).shift("all", 0, 0, 0).turn("head", -22, 0, 0).turn("torso", -6, 0, 0).turn("right_arm", -172, 0, 6).turn("left_arm", 10, 0, -14);

	private Actor tung;
	/** From him to the victim, flat. */
	private Vec3d dir = new Vec3d(1, 0, 0);
	private double stands;
	/** How the victim takes it, in radians: leaning away, turning about, flinging the arms, nodding; and its height. */
	private final Spring lean = new Spring(1.9f, 0.26f, 0f);
	private final Spring twist = new Spring(1.5f, 0.3f, 0f);
	private final Spring arms = new Spring(2.2f, 0.2f, 0f);
	private final Spring nod = new Spring(2.6f, 0.24f, 0f);
	private final Spring squash = new Spring(3.8f, 0.3f, 1f);
	private final Spring landing = new Spring(4.6f, 0.32f, 1f);
	private float white;
	private float red;
	private float faced;

	public TungSahur(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return 4.0f;
	}

	@Override
	protected void begin() {
		tung = Actor.of("tungtungtungsahur", 1.26f * unit);
		Vec3d spot = beside(1.3f * unit + (body == null ? 0f : Math.max(0f, body.width * 0.5f - 0.3f * unit)), 2.3f * unit, -0.12f);
		if (tung == null) return;
		tung.x = spot.x;
		tung.y = spot.y;
		tung.z = spot.z;
		tung.face(x, z);
		stands = spot.y;
		double dx = x - spot.x, dz = z - spot.z, d = Math.max(1e-3, Math.sqrt(dx * dx + dz * dz));
		dir = new Vec3d(dx / d, 0, dz / d);
		faced = tung.yaw;
		tung.grow = 0f;
		sound("whoosh", spot.x, spot.y + 1, spot.z, 0.5f, 0.8f);
	}

	private BedrockAnimation.Pose sample(String bone, float t) {
		// He breathes under it all.
		return MOVES.over(CharacterPose.bone(tung.asset.clip("idle"), bone, t), bone, t, 0.5f);
	}

	@Override
	protected void act(float dt) {
		lean.step(dt);
		twist.step(dt);
		squash.step(dt);
		arms.step(dt);
		nod.step(dt);
		landing.step(dt);
		white = Math.max(0f, white - dt * 7f);
		red = Math.max(0f, red - dt);
		actor();
		if (at(HITS[0])) blow(0, 0.94f, 6.5f, 2f, 5f);
		if (at(HITS[1])) blow(1, 0.72f, 8.5f, 9f, 1.5f);
		if (at(HITS[2])) blow(2, 0.98f, 4.5f, -2f, 14f);
		if (time > HITS[2] + 0.2f && time < HOME_RUN) charge();
		if (at(HOME_RUN)) homeRun();
		pose();
		trails(0.7f);
		landings();
		vanish(3.2f, 0.75f);
	}

	private void actor() {
		if (tung == null) return;
		// He drops in from above, lands with a thud and stands; at the end he leaps up out of sight.
		float fall = MathHelper.clamp(time / 0.22f, 0f, 1f), leap = Math.max(0f, time - LEAVES);
		tung.y = stands + (1f - fall * fall) * 1.9 * unit + leap * (13f + 22f * leap) * unit;
		tung.grow = Math.min(1f, time / 0.12f) * (1f - since(LEAVES + 0.16f, 0.16f));
		landing.rest = time > 3.28f && time < LEAVES ? 0.78f : time >= LEAVES ? 1.3f : 1f;
		tung.stretch = Math.max(0.4f, landing.value) * (1f + 0.25f * (1f - fall));
		if (at(0.22f)) {
			landing.knock(-9f);
			fx.dust(tung.x, stands, tung.z, 12, 1.1f * unit, 0.32f * unit, 0.7f);
			fx.shockwave(tung.x, stands, tung.z, 1.3f * unit, 0.09f * unit, 0.45f, main(), second());
			sound("thud", tung.x, stands, tung.z, 0.8f, 0.85f);
			shake(tung.x, stands, tung.z, 0.25f);
		}
		if (time > 2.46f) {
			// Round to the viewer.
			Vec3d camera = camera();
			float to = (float) Math.toDegrees(Math.atan2(-(camera.x - tung.x), camera.z - tung.z)), u = since(2.46f, 0.3f);
			tung.yaw = faced + MathHelper.wrapDegrees(to - faced) * 0.82f * u * u * (3f - 2f * u);
		}
		if (at(3.00f) || at(3.26f)) {
			landing.knock(-3f);
			fx.dust(tung.x, stands, tung.z, 6, 0.6f * unit, 0.2f * unit, 0.5f);
			sound("thud", tung.x, stands, tung.z, 0.3f, 1.25f);
		}
		if (at(LEAVES)) {
			fx.dust(tung.x, stands, tung.z, 14, 1.2f * unit, 0.36f * unit, 0.7f);
			fx.shockwave(tung.x, stands, tung.z, 1.2f * unit, 0.09f * unit, 0.4f, main(), second());
			sound("whoosh", tung.x, tung.y + 1, tung.z, 0.8f, 0.75f);
		}
		if (time > LEAVES && every(LEAVES, 0.02f, LEAVES + 0.3f)) {
			fx.motes(tung.x, tung.y + 0.6 * unit, tung.z, 0.4f * unit, 4, 0.3f * unit, 0.045f * unit, 0.6f, main(), second());
		}
		for (float hit : HITS) if (at(hit - 0.13f)) sound("whoosh", tung.x, tung.y + 1.2 * unit, tung.z, 0.55f, 1.05f + 0.1f * hit);
		tung.pose(bone -> sample(bone, time));
	}

	/** Where the bat meets the victim: on their near side, this far up. */
	private Vec3d meet(float up) {
		if (body == null) return new Vec3d(x - dir.x * 0.25 * unit, y + victim.getHeight() * up, z - dir.z * 0.25 * unit);
		double near = Math.min(0.3 * unit, body.width * 0.35);
		return new Vec3d(x - dir.x * near, y + body.height * up, z - dir.z * near);
	}

	/** Tung: the nth blow, this far up on the body; how hard it pushes it over, turns it and presses it down. */
	private void blow(int n, float up, float push, float turn, float press) {
		Vec3d p = meet(up);
		boolean down = n != 1;
		lean.knock(push);
		twist.knock(turn);
		squash.knock(-press);
		arms.knock(11f + 4f * n);
		nod.knock(down ? 13f : 6f);
		white = 1f;
		red = 0.16f;
		float s = unit * (1f + 0.14f * n);
		fx.star(p.x, p.y, p.z, 0.62f * s, 0.26f, 10 + n * 2, main(), second());
		if (n == 1) fx.ring(p.x, p.y, p.z, 0.1f, 1.0f * s, 0.075f * s, 0.32f, main(), second());
		else fx.ring(p.x, p.y, p.z, new Vec3d(1, 0, 0), new Vec3d(0, 0, 1), 0.1f, 1.15f * s, 0.08f * s, 0.34f, main(), second());
		fx.sparks(p.x, p.y, p.z, dir.x, down ? 0.7 : 0.35, dir.z, 0.62f, 14 + 4 * n, 6.5f * s, 0.024f * s, 0.5f, ground, main(), second());
		if (n == 2) fx.shockwave(x, ground, z, 1.6f * s, 0.1f * s, 0.5f, main(), second());
		Vec3d right = across();
		double side = n == 0 ? -0.72 : n == 1 ? 0.78 : 0.0;
		word("TUNG", x + right.x * side * unit, y + height() + (0.36 + 0.2 * n) * unit, z + right.z * side * unit, (0.46f + 0.07f * n) * unit, n == 0 ? 10f : n == 1 ? -9f : 4f,
			n == 2 ? 0.7f : 0.62f);
		sound("tung", p.x, p.y, p.z, 1f, 0.94f + 0.06f * n);
		stage.flash(p.x, p.y, p.z, 0.16f + 0.05f * n, main());
		shake(p.x, p.y, p.z, 0.4f + 0.14f * n);
		hold(0.035f + 0.012f * n);
	}

	private double height() {
		return body == null ? victim.getHeight() : body.height;
	}

	/** The bat gathers light as he winds up. */
	private void charge() {
		if (tung == null) return;
		if (at(1.62f)) sound("charge", tung.x, tung.y + unit, tung.z, 0.6f, 1.1f);
		if (every(1.66f, 0.05f, HOME_RUN - 0.06f)) {
			Vec3d tip = tung.point("right_arm", -5.5f, 9.5f, -16f);
			fx.glow(tip.x, tip.y, tip.z, (0.16f + 0.3f * since(1.66f, 0.5f)) * unit, 0.16f, 0.75f, main());
		}
	}

	private void homeRun() {
		Vec3d p = meet(0.6f);
		Vec3d heart = body == null ? p : body.heart();
		white = 1f;
		if (body != null) {
			body.white = 1f;
			for (Puppet.Part part : body.parts.toArray(new Puppet.Part[0])) {
				// Away from the bat and up, the upper parts farther; each a little its own way.
				Vec3d at = body.middle(part);
				double high = MathHelper.clamp((at.y - y) / Math.max(0.3, body.height), 0.0, 1.2);
				double speed = (3.0 + 2.4 * high + 1.2 * Puppet.spread()) * Math.sqrt(unit);
				double wide = 1.6 * Puppet.spread(), up = (4.6 + 3.8 * high + 1.4 * Puppet.spread()) * Math.sqrt(unit);
				double ox = at.x - heart.x, oz = at.z - heart.z;
				fling(part, dir.x * speed - dir.z * wide + ox * 2.2, up, dir.z * speed + dir.x * wide + oz * 2.2,
					(float) dir.z * 13f + 6f * Puppet.spread(), 7f * Puppet.spread(), (float) -dir.x * 13f + 6f * Puppet.spread());
			}
		}
		fx.star(p.x, p.y, p.z, 1.35f * unit, 0.4f, 18, main(), second());
		fx.ring(p.x, p.y, p.z, 0.2f, 2.3f * unit, 0.13f * unit, 0.45f, main(), second());
		fx.wave(x, y + unit, z, 3.6f * unit, 0.6f, 1f);
		fx.shockwave(x, ground, z, 3.4f * unit, 0.2f * unit, 0.7f, main(), second());
		fx.sparks(p.x, p.y, p.z, dir.x, 0.35, dir.z, 0.42f, 46, 13f * unit, 0.034f * unit, 0.95f, ground, main(), second());
		fx.dust(x, ground, z, 12, 1.6f * unit, 0.36f * unit, 0.8f);
		Vec3d right = across();
		word("SAHUR!", x + right.x * 0.1 * unit, y + height() + 0.72 * unit, z + right.z * 0.1 * unit, 0.82f * unit, 6f, 1.25f);
		sound("tung", p.x, p.y, p.z, 1f, 0.78f);
		sound("homerun", p.x, p.y, p.z, 1f, 1f);
		stage.flash(p.x, p.y, p.z, 0.55f, main());
		shake(p.x, p.y, p.z, 1.15f);
		hold(0.085f);
	}

	private void pose() {
		if (body == null) return;
		body.white = 0.95f * white;
		body.hurt = red > 0f;
		if (time > HOME_RUN) return;
		// The way he hits, in the body's own space.
		float turned = (float) Math.toRadians(180f - body.yaw);
		float c = MathHelper.cos(turned), s = MathHelper.sin(turned);
		float bx = (float) (dir.x * c - dir.z * s), bz = (float) (dir.x * s + dir.z * c);
		float tall = MathHelper.clamp(squash.value, 0.55f, 1.35f), wide = 1f / (float) Math.sqrt(tall);
		// In fear before the first blow, a tremble.
		float fear = time < HITS[0] ? (float) Math.sin(time * 90f) * 0.018f * since(0.2f, 0.1f) : 0f;
		// Dizzy after the third, it sways.
		float dizzy = since(HITS[2] + 0.3f, 0.25f), sway = (float) Math.sin((time - HITS[2]) * 9f) * 0.13f * dizzy, roll = (float) Math.cos((time - HITS[2]) * 9f) * 0.09f * dizzy;
		float over = MathHelper.clamp(lean.value, -0.8f, 0.8f) + sway;
		body.pose.identity().rotate(over * 0.4f, bz, 0f, -bx).rotate(roll * 0.4f, bx, 0f, bz).rotateY(MathHelper.clamp(twist.value, -1.4f, 1.4f))
			.translate(fear * bz, 0f, -fear * bx).scale(wide, tall, wide);
		// The blows come from one side whichever way it has been turned.
		float back = -MathHelper.clamp(twist.value, -1.4f, 1.4f), cb = MathHelper.cos(back), sb = MathHelper.sin(back);
		float fx = bx * cb + bz * sb, fz = -bx * sb + bz * cb;
		body.bend.identity().rotateAxis(over * 0.75f, fz, 0f, -fx).rotateAxis(roll * 0.8f, fx, 0f, fz);
		for (Puppet.Part part : body.parts) {
			if (part.loose || part.parent != null) continue;
			float a = arms.value;
			if (part.is("arm")) {
				float out = Math.min(1.5f, Math.abs(a) * 0.55f) + 0.25f * dizzy;
				part.turn.identity().rotateZ(part.right() ? out : part.left() ? -out : 0f).rotateAxis(MathHelper.clamp(-a * 0.45f, -1.2f, 1.2f) - sway, fz, 0f, -fx);
			} else if (part.is("head")) {
				part.turn.identity().rotateAxis(MathHelper.clamp(nod.value, -0.8f, 0.8f) + sway * 1.6f, fz, 0f, -fx).rotateAxis(roll * 2.2f, fx, 0f, fz);
				// It sees him come.
				float look = since(0.16f, 0.16f) * (1f - since(HITS[0], 0.1f));
				if (look > 0f) part.turn.rotateY(MathHelper.clamp((float) Math.atan2(bx, bz), -1.3f, 1.3f) * look);
			} else if (part.is("leg")) {
				part.turn.identity().rotateAxis(-over * (part.right() ? 0.42f : 0.2f), fz, 0f, -fx);
			}
		}
	}

	@Override
	protected void models(MatrixStack matrices, OrderedRenderCommandQueue queue, double cx, double cy, double cz) {
		super.models(matrices, queue, cx, cy, cz);
		if (tung != null) tung.submit(matrices, queue, cx, cy, cz);
	}

	/** The swoosh behind the bat. */
	@Override
	protected void lights() {
		if (tung == null) return;
		for (int i = 0; i < SWINGS.length; i++) {
			float from = SWINGS[i][0], to = SWINGS[i][1];
			if (time <= from || time >= to + 0.1f) continue;
			boolean big = i == SWINGS.length - 1;
			int n = 18;
			Vec3d[] inner = new Vec3d[n], tip = new Vec3d[n];
			float step = (big ? 0.15f : 0.11f) / n;
			for (int k = 0; k < n; k++) {
				float t = MathHelper.clamp(time - k * step, from, to);
				tung.pose(bone -> sample(bone, t));
				inner[k] = tung.point("right_arm", -5.5f, 9.5f, big ? -4f : -8f);
				tip[k] = tung.point("right_arm", -5.5f, 9.5f, -19.5f);
			}
			tung.pose(bone -> sample(bone, time));
			fx.sweep(inner, tip, (big ? 1f : 0.8f) * (1f - since(to, 0.1f)), main(), second());
		}
		shadow(tung.x, stands, tung.z, 0.62f * unit * tung.grow / (1f + (float) Math.max(0.0, tung.y - stands)));
		dizzy();
	}

	/** Little stars going round the victim's head while he winds up. */
	private void dizzy() {
		float shown = since(HITS[2] + 0.12f, 0.2f) * (1f - since(HOME_RUN - 0.04f, 0.04f));
		if (body == null || shown <= 0f) return;
		Puppet.Part head = body.find("head");
		Vec3d at = head == null ? body.point(0f, body.height, 0f) : body.middle(head).add(0, head.half.y + 0.16 * unit, 0);
		float r = (head == null ? 0.4f : Math.max(head.half.x, head.half.z) + 0.16f) * (0.9f + 0.1f * (float) Math.sin(time * 7f));
		for (int i = 0; i < 5; i++) {
			double angle = time * 7.5 + i * Math.PI * 2.0 / 5;
			double px = at.x + Math.cos(angle) * r, pz = at.z + Math.sin(angle) * r, py = at.y + Math.sin(angle * 2.0 + time * 3.0) * 0.05 * unit;
			fx.twinkle(px, py, pz, 0.1f * unit * shown, time * 3f + i, main(), second());
		}
	}
}
