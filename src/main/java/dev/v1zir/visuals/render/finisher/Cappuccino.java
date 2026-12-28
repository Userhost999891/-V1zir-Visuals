package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.model.CharacterPose;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Spring;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * Cappuccino Assassino steps out of the smoke, is through the victim five times before they know it, and stands with
 * his back to them. A breath later they fall to pieces along his cuts.
 */
public final class Cappuccino extends Finisher {
	private static final int DASHES = 5;
	private static final float FIRST = 0.62f;
	private static final float STEP = 0.15f;
	private static final float DASH = 0.06f;
	private static final float PARTS = 1.86f;
	private static final float LEAVES = 2.78f;
	/** How far up the body each cut goes through, and how it slants (degrees). */
	private static final float[] HEIGHT = {0.68f, 0.4f, 0.86f, 0.54f, 0.24f};
	private static final float[] SLANT = {28f, -34f, 20f, 42f, -18f};
	/** Where round the victim each dash starts, and the last ends (degrees: 0 is right in the view, 90 the back of it). */
	private static final float[] STOPS = {168f, 6f, 178f, 24f, 196f, 24f};
	private static final int SMOKE = 0xFF2A2428;

	private Actor ninja;
	/** Where he stands before each dash, and after the last. */
	private final Vec3d[] stops = new Vec3d[DASHES + 1];
	private final float[][] planes = new float[DASHES][];
	private float white;
	private final Spring lean = new Spring(2.4f, 0.32f, 0f);
	private Vec3d knocked = new Vec3d(1, 0, 0);

	public Cappuccino(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return 3.9f;
	}

	@Override
	protected void begin() {
		ninja = Actor.of("capuccinoassassino", 1.32f * unit);
		float r = 1.95f * unit + (body == null ? 0f : Math.max(0f, body.width * 0.5f - 0.3f * unit));
		stops[0] = beside(r, 1.7f * unit, 0.2f);
		// To and fro through the victim, most of it in the back of the view, and out on the other side.
		Vec3d right = across(), away = new Vec3d(right.z, 0, -right.x), from = stops[0].subtract(x, 0, z);
		double side = (from.x * right.x + from.z * right.z) / Math.max(0.1, r);
		for (int i = 1; i <= DASHES; i++) {
			// With no room on either side he stays behind them, from one shoulder to the other.
			double a = Math.toRadians(side < -0.25 ? STOPS[i] : side > 0.25 ? 180.0 - STOPS[i] : i % 2 == 0 ? 122.0 : 58.0);
			double px = x + (right.x * Math.cos(a) + away.x * Math.sin(a)) * r, pz = z + (right.z * Math.cos(a) + away.z * Math.sin(a)) * r;
			stops[i] = new Vec3d(px, Ground.below(px, ground + 1.3, pz, 3, ground), pz);
		}
		if (ninja != null) {
			ninja.x = stops[0].x;
			ninja.y = stops[0].y;
			ninja.z = stops[0].z;
			ninja.face(x, z);
		}
		fx.poof(stops[0].x, stops[0].y + 0.8 * unit, stops[0].z, 1.05f * unit, 20, 0.8f, SMOKE);
		sound(Cue.POOF, stops[0].x, stops[0].y + 1, stops[0].z, 0.8f, 0.8f);
	}

	private double height() {
		return body == null ? victim.getHeight() : body.height;
	}

	@Override
	protected void act(float dt) {
		white = Math.max(0f, white - dt * 8f);
		lean.step(dt);
		mover();
		if (at(0.4f)) sound(Cue.DRAW, ninja == null ? x : ninja.x, y + 1, ninja == null ? z : ninja.z, 0.8f, 1f);
		for (int i = 0; i < DASHES; i++) if (at(FIRST + i * STEP + DASH * 0.5f)) cut(i);
		if (at(PARTS)) fall();
		pose();
		trails(0.4f);
		landings();
		vanish(PARTS + 1.15f, 0.7f);
	}

	private void mover() {
		if (ninja == null) return;
		int n = MathHelper.clamp((int) Math.floor((time - FIRST) / STEP), -1, DASHES - 1);
		float u = n < 0 ? 0f : MathHelper.clamp((time - FIRST - n * STEP) / DASH, 0f, 1f);
		Vec3d a = stops[Math.max(0, n)], b = stops[Math.max(0, n) + (n < 0 ? 0 : 1)], p = a.lerp(b, u);
		ninja.x = p.x;
		ninja.y = p.y;
		ninja.z = p.z;
		boolean done = n == DASHES - 1 && u >= 1f;
		float grow = Motion.Ease.BACK.of(since(0.04f, 0.16f));
		ninja.grow = grow * (1f - since(LEAVES + 0.03f, 0.1f));
		if (n < 0) ninja.face(x, z);
		else if (u < 1f || done) ninja.yaw = (float) Math.toDegrees(Math.atan2(-(b.x - a.x), b.z - a.z));
		else ninja.face(x, z);
		// He gathers himself before the first, and rests bent low after the last.
		float low = n < 0 ? Motion.Ease.BOTH.of(since(FIRST - 0.2f, 0.16f)) : done ? 1f - 0.8f * Motion.Ease.BOTH.of(since(PARTS + 0.05f, 0.4f)) : 0.5f;
		ninja.pitch = -11f * low;
		ninja.stretch = 1f - 0.12f * low;
		var idle = ninja.asset.clip("idle");
		var hit = ninja.asset.clip("attack");
		float swing = n < 0 ? 0.02f + 0.1f * low : done ? 0.42f : 0.16f + 0.13f * (n % 3) + 0.1f * u;
		float into = n < 0 ? low : done ? 1f - Motion.Ease.BOTH.of(since(PARTS - 0.18f, 0.24f)) : 1f;
		ninja.pose(bone -> Actor.mix(CharacterPose.bone(idle, bone, time), CharacterPose.bone(hit, bone, swing), into));
		if (done && time > PARTS + 0.3f) {
			// Over his shoulder to the viewer.
			Vec3d camera = camera();
			float to = (float) Math.toDegrees(Math.atan2(-(camera.x - ninja.x), camera.z - ninja.z));
			ninja.yaw += MathHelper.wrapDegrees(to - ninja.yaw) * 0.7f * Motion.Ease.BOTH.of(since(PARTS + 0.3f, 0.35f));
		}
		if (at(LEAVES)) {
			fx.poof(ninja.x, ninja.y + 0.8 * unit, ninja.z, 1.15f * unit, 24, 1f, SMOKE);
			fx.motes(ninja.x, ninja.y + 0.8 * unit, ninja.z, 0.8f * unit, 16, 0.8f * unit, 0.045f * unit, 0.9f, main(), second());
			sound(Cue.POOF, ninja.x, ninja.y + 1, ninja.z, 0.8f, 0.75f);
		}
	}

	private void cut(int i) {
		Vec3d a = stops[i], b = stops[i + 1], way = new Vec3d(b.x - a.x, 0, b.z - a.z).normalize();
		double slant = Math.toRadians(SLANT[i]);
		// The plane of the stroke: along his way, leaning over to the side of it.
		Vec3d side = new Vec3d(-way.z, 0, way.x), normal = new Vec3d(side.x * Math.sin(slant), Math.cos(slant), side.z * Math.sin(slant));
		double cy = y + height() * HEIGHT[i];
		if (body != null) {
			float[] s = toBody(normal.x, normal.z);
			float nx = s[0], ny = (float) normal.y, nz = s[1];
			Vector3f m = body.trunk().middle;
			float d = nx * m.x + ny * (float) (body.height * HEIGHT[i]) + nz * m.z;
			planes[i] = new float[]{nx, ny, nz, d};
			// What is over the cut lifts by a hair, and the light in it shows.
			for (Puppet.Part part : body.cut(nx, ny, nz, d)) part.shift.add(nx * 0.016f * unit, ny * 0.016f * unit, nz * 0.016f * unit);
		}
		// The stroke as the viewer sees it: along his way and up its slant.
		Vec3d across = across();
		double lean = SLANT[i] * 0.9, c = Math.cos(Math.toRadians(lean)), s = Math.sin(Math.toRadians(lean)), sign = way.dotProduct(across) >= 0 ? 1 : -1;
		Vec3d d = new Vec3d(across.x * c * sign, s, across.z * c * sign), n = new Vec3d(-across.x * s * sign, c, -across.z * s * sign);
		// In front of the body, where it can be seen.
		Vec3d front = camera().subtract(x, cy, z);
		double near = Math.min(0.6 * unit, front.length() * 0.4) / Math.max(0.1, front.length());
		fx.slash(x + front.x * near, cy + front.y * near, z + front.z * near, d, n, 3.1f * unit, 0.1f * unit, (i % 2 == 0 ? 0.3f : -0.3f) * unit, 0.34f, main(), second());
		fx.sparks(x, cy, z, way.x, 0.3, way.z, 0.35f, 9, 8f * unit, 0.02f * unit, 0.4f, ground, main(), second());
		fx.glow(x, cy, z, 0.7f * unit, 0.14f, 0.8f, second());
		fx.dust(a.x, a.y, a.z, 4, 0.5f * unit, 0.2f * unit, 0.4f);
		white = 0.75f;
		knocked = way;
		lean(i);
		sound(Cue.SLASH, x, cy, z, 0.85f, 0.9f + 0.07f * i);
		shake(x, cy, z, 0.24f);
		stage.flash(x, cy, z, 0.12f, main());
	}

	private void lean(int i) {
		lean.value = 0f;
		lean.knock(1.3f + 0.1f * i);
	}

	private void fall() {
		double mid = y + height() * 0.55;
		if (body != null) {
			for (Puppet.Part part : body.parts.toArray(new Puppet.Part[0])) {
				if (part.loose || part.gone) continue;
				// Down the slant of the cuts it lies on, each the other way from its neighbour.
				double sx = 0, sz = 0;
				for (float[] plane : planes) {
					if (plane == null) continue;
					float over = plane[0] * part.middle.x + plane[1] * part.middle.y + plane[2] * part.middle.z - plane[3];
					float sign = over > 0 ? 1f : -0.35f;
					sx += plane[0] * sign;
					sz += plane[2] * sign;
				}
				float turned = (float) Math.toRadians(180f - body.yaw), c = MathHelper.cos(turned), s = MathHelper.sin(turned);
				double wx = sx * c + sz * s, wz = -sx * s + sz * c;
				double up = 0.5 + 0.9 * part.middle.y / Math.max(0.3, body.height);
				fling(part, (wx * 1.25 + 0.35 * Puppet.spread()) * unit, up, (wz * 1.25 + 0.35 * Puppet.spread()) * unit, (float) wz * 1.6f + Puppet.spread() * 1.4f, Puppet.spread(),
					(float) -wx * 1.6f + Puppet.spread() * 1.4f);
			}
			body.white = 0f;
		}
		fx.star(x, mid, z, 0.95f * unit, 0.32f, 12, main(), second());
		fx.ring(x, mid, z, 0.2f, 1.9f * unit, 0.1f * unit, 0.42f, main(), second());
		fx.wave(x, mid, z, 2.6f * unit, 0.45f, 0.6f);
		fx.shockwave(x, ground, z, 2.3f * unit, 0.13f * unit, 0.55f, main(), second());
		fx.sparks(x, mid, z, 0, 1, 0, 0.9f, 26, 6.5f * unit, 0.024f * unit, 0.8f, ground, main(), second());
		sound(Cue.SHEATH, x, mid, z, 1f, 1f);
		sound(Cue.SLASH, x, mid, z, 0.9f, 0.7f);
		sound(Cue.BURST, x, mid, z, 0.45f, 1.2f);
		stage.flash(x, mid, z, 0.4f, main());
		shake(x, mid, z, 0.6f);
		hold(0.05f);
	}

	private void pose() {
		if (body == null) return;
		body.white = 0.8f * white;
		if (time > PARTS) return;
		float[] b = toBody(knocked.x, knocked.z);
		float over = MathHelper.clamp(lean.value, -0.4f, 0.4f);
		float still = since(FIRST + DASHES * STEP, 0.2f), tremble = still * 0.006f * (float) Math.sin(time * 95f);
		body.pose.identity().rotate(over * 0.5f, b[1], 0f, -b[0]).translate(tremble, 0f, 0f);
	}

	@Override
	protected void models(MatrixStack matrices, OrderedRenderCommandQueue queue, double cx, double cy, double cz) {
		super.models(matrices, queue, cx, cy, cz);
		if (ninja == null) return;
		ninja.submit(matrices, queue, cx, cy, cz);
		// What the eye still sees of the last dash.
		int n = (int) Math.floor((time - FIRST) / STEP);
		if (n < 0 || n >= DASHES) return;
		float since = (time - FIRST - n * STEP) / STEP;
		Vec3d a = stops[n], b = stops[n + 1];
		double hx = ninja.x, hy = ninja.y, hz = ninja.z;
		ninja.ghost = true;
		ninja.white = 0.7f;
		for (int i = 0; i < 4; i++) {
			float at = (i + 0.5f) / 4f;
			if (at > since * STEP / DASH) break;
			Vec3d p = a.lerp(b, at);
			ninja.x = p.x;
			ninja.y = p.y;
			ninja.z = p.z;
			ninja.tint = ColorUtil.withAlpha(second(), Math.round(170f * at * (1f - since)));
			ninja.submit(matrices, queue, cx, cy, cz);
		}
		ninja.ghost = false;
		ninja.white = 0f;
		ninja.tint = -1;
		ninja.x = hx;
		ninja.y = hy;
		ninja.z = hz;
	}

	@Override
	protected void lights() {
		if (ninja != null) {
			shadow(ninja.x, ninja.y, ninja.z, 0.58f * unit * ninja.grow);
			// A glint along the blade as he draws it.
			float g = since(0.36f, 0.3f);
			if (g > 0f && g < 1f) {
				Vec3d p = ninja.point("right_arm", MathHelper.lerp(g, -15f, -43f), 11f, -3f);
				fx.twinkle(p.x, p.y, p.z, 0.2f * unit * (float) Math.sin(Math.PI * g), time * 5f, main(), second());
			}
			// And as the last cut is closed.
			float e = since(PARTS + 0.75f, 0.35f);
			if (e > 0f && e < 1f) {
				Vec3d p = ninja.point("right_arm", -43f, 11f, -3f);
				fx.twinkle(p.x, p.y, p.z, 0.2f * unit * (float) Math.sin(Math.PI * e), time * 5f, main(), second());
			}
		}
		if (body != null) {
			float heat = time < PARTS ? 0.75f + 0.25f * (float) Math.sin(time * 26f) : 1f - since(PARTS + 0.15f, 1.1f) * 0.88f;
			body.embers(heat, main(), second());
		}
	}
}
