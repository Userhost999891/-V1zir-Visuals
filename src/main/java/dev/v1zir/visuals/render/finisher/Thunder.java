package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.world.Draw3D;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A little storm gathers over the victim, with a rain of its own, and strikes: once, again, and then with all it has.
 * Its bones light up through it as in a cartoon. What is left standing there is charcoal, which smokes for a moment
 * and falls to ash.
 */
public final class Thunder extends Finisher {
	private static final float TAU = (float) (Math.PI * 2);
	private static final float[] STRIKES = {0.72f, 1.04f, 1.5f};
	/** How long the body is lit by each of them. */
	private static final float[] LASTS = {0.17f, 0.2f, 0.46f};
	private static final float CRUMBLES = 2.45f;
	private static final int CLOUDS = 24;
	private static final int DROPS = 26;
	/** How long the body stays white, then dark, while it is lit. */
	private static final float BLINK = 0.05f;

	private double top;
	private boolean open;
	private float reach;
	/** 1 as lightning runs through the cloud, going out. */
	private float lit;
	private float jolt;

	public Thunder(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return 4.0f;
	}

	@Override
	protected void begin() {
		double tall = body == null ? victim.getHeight() : body.height, room = headroom(2.2 * unit);
		// Indoors it has no cloud: the ceiling strikes.
		open = room > 1.3 * unit;
		top = y + tall + (open ? 1.3 * unit : Math.max(room, 0.3));
		reach = 1.15f * unit;
		sound("rumble", x, top, z, 0.9f, 1f);
	}

	/** Which strike lights the body now, or -1. */
	private int struck() {
		for (int i = 0; i < STRIKES.length; i++) if (time >= STRIKES[i] && time < STRIKES[i] + LASTS[i]) return i;
		return -1;
	}

	/** Whether the lit body shows its bones right now. */
	private boolean bones() {
		int i = struck();
		return i >= 0 && (int) ((time - STRIKES[i]) / BLINK) % 2 == 1;
	}

	@Override
	protected void act(float dt) {
		lit = Math.max(0f, lit - dt * 6f);
		jolt = Math.max(0f, jolt - dt * 3f);
		double tall = body == null ? victim.getHeight() : body.height;
		if (every(0.3f, 0.17f, 0.7f)) lit = Math.max(lit, 0.35f + 0.35f * Fx.hash(time * 13f));
		for (int i = 0; i < STRIKES.length; i++) if (at(STRIKES[i])) strike(i, tall);
		int now = struck();
		if (now >= 0 && every(STRIKES[now], 0.055f, STRIKES[now] + LASTS[now])) crawl(tall);
		if (body == null) return;
		pose(now);
		if (time > STRIKES[2] + LASTS[2] && every(STRIKES[2] + LASTS[2], 0.055f, CRUMBLES + 0.25f)) {
			// It smokes from the head and the shoulders.
			double side = Puppet.spread() * 0.35 * body.width;
			Vec3d p = body.point((float) side, body.height * (0.72f + 0.26f * Fx.hash(time * 7f)), 0f);
			fx.puff(p.x, p.y, p.z, 0.25 * Puppet.spread(), 1.2 * unit, 0.25 * Puppet.spread(), 0.07f * unit, 0.3f * unit, 1.1f, Ground.shade(p.x, p.y + 0.5, p.z, 0xFF38353A), 0.75f);
		}
		if (at(CRUMBLES)) crumble();
		landings("ash", 0.3f);
		vanish(3.05f, 0.8f);
	}

	private void strike(int i, double tall) {
		boolean last = i == 2;
		float power = last ? 1f : 0.6f + 0.12f * i;
		lit = 1f;
		jolt = 1f;
		Vec3d head = new Vec3d(x, y + tall * 0.96, z);
		int bolts = last ? 3 : 1;
		for (int k = 0; k < bolts; k++) {
			double angle = Fx.hash(time * 31f + k * 7f) * TAU, far = (open ? 0.75 : 0.3) * reach * Fx.hash(time * 17f + k * 3f);
			fx.lightning(new Vec3d(x + Math.cos(angle) * far, top - 0.1 * unit, z + Math.sin(angle) * far), head, 0.05f * unit * (last && k == 0 ? 1.6f : 1f), last ? 0.5f : 0.3f, main(), second());
		}
		fx.star(head.x, head.y, head.z, (0.6f + 0.5f * power) * unit, 0.3f, 12, main(), second());
		fx.glow(x, y + tall * 0.5, z, 1.5f * unit * power, 0.3f, 0.9f, second());
		fx.sparks(head.x, head.y, head.z, 0, 0.4, 0, 0.85f, last ? 44 : 18, (6f + 4f * power) * unit, 0.024f * unit, 0.8f, ground, main(), second());
		fx.shockwave(x, ground, z, (1.5f + 1.7f * power) * unit, 0.12f * unit, 0.5f, main(), second());
		stage.flash(x, y + tall * 0.5, z, 0.3f + 0.4f * power, second());
		sound("thunder", x, y + tall, z, 0.55f + 0.45f * power, last ? 0.92f : 1.12f - 0.05f * i);
		shake(x, y + tall * 0.5, z, last ? 1.3f : 0.5f);
		if (last) {
			fx.wave(x, y + tall * 0.5, z, 4f * unit, 0.6f, 1f);
			fx.ring(x, y + tall * 0.5, z, 0.2f, 2.6f * unit, 0.13f * unit, 0.45f, main(), second());
			sound("zap", x, y + tall * 0.5, z, 0.8f, 1f);
			word("ZAP!", x, y + tall + 0.35 * unit, z, 0.95f * unit, -7f, 1.05f);
			hold(0.05f);
		}
	}

	/** Small arcs that run over the body down to the ground. */
	private void crawl(double tall) {
		double wide = (body == null ? victim.getWidth() : body.width) * 0.62;
		for (int k = 0; k < 2; k++) {
			double angle = Math.random() * TAU, turned = angle + (Math.random() - 0.5) * 2.2, high = y + tall * (0.35 + 0.65 * Math.random());
			Vec3d from = new Vec3d(x + Math.cos(angle) * wide, high, z + Math.sin(angle) * wide);
			double far = wide * (1.0 + 1.1 * Math.random());
			Vec3d to = k == 0 ? new Vec3d(x + Math.cos(turned) * far, ground + 0.03, z + Math.sin(turned) * far)
				: new Vec3d(x + Math.cos(turned) * wide, high - tall * (0.2 + 0.2 * Math.random()), z + Math.sin(turned) * wide);
			fx.lightning(from, to, 0.018f * unit, 0.11f, main(), second());
		}
	}

	private void pose(int now) {
		float fear = since(0.15f, 0.25f) * (1f - since(STRIKES[0], 0.05f)), burnt = since(STRIKES[2] + LASTS[2] - 0.05f, 0.06f), t = time;
		boolean bones = bones();
		body.white = now >= 0 && !bones ? 1f : 0f;
		body.glow = now >= 0 ? 15 : 0;
		body.tint = now >= 0 && bones ? 0xFF08080C : burnt > 0f ? 0xFF242024 : -1;
		float buzz = now >= 0 ? 1f : 0f, stiff = Math.max(buzz, jolt * 0.8f) * (1f - burnt);
		body.pose.identity().translate(0.035f * unit * buzz * (float) Math.sin(t * 171f), 0.07f * unit * buzz, 0.035f * unit * buzz * (float) Math.sin(t * 139f + 1f));
		for (Puppet.Part part : body.parts) {
			if (part.loose || part.parent != null) continue;
			float own = Fx.hash(part.joint.x * 7f + part.joint.y * 3f) * 6.28f, side = part.right() ? 1f : part.left() ? -1f : 0f, w = (float) Math.sin(t * 97f + own);
			// Arms and legs flung out, stiff and shaking; then it hangs its arms and its head, burnt.
			if (part.is("arm")) part.turn.identity().rotateZ(side * ((1.45f + 0.2f * w) * stiff + 0.12f * burnt)).rotateX(0.25f * w * stiff + 0.1f * burnt);
			else if (part.is("leg")) part.turn.identity().rotateZ(side * (0.3f + 0.05f * w) * stiff);
			else if (part.is("head")) part.turn.identity().rotateX(0.55f * fear + 0.2f * w * stiff - 0.3f * burnt).rotateZ(0.12f * w * stiff);
		}
	}

	private void crumble() {
		body.dice(0.15f * unit, 170);
		sound("crumble", x, y + body.height * 0.5, z, 0.9f, 1f);
		for (Puppet.Part part : body.parts.toArray(new Puppet.Part[0])) {
			part.shift.set((part.middle.x) * 0.03f, 0f, part.middle.z * 0.03f);
			body.release(part, 0.55 * unit * (part.middle.x + 0.35 * Puppet.spread()), 0.25 * unit * Puppet.spread(), 0.55 * unit * (part.middle.z + 0.35 * Puppet.spread()),
				3f * Puppet.spread(), 3f * Puppet.spread(), 3f * Puppet.spread());
		}
		Vec3d heart = new Vec3d(x, y + body.height * 0.5, z);
		fx.poof(heart.x, y + body.height * 0.45, heart.z, 0.75f * unit, 14, 1.2f, 0xFF4A464A);
		fx.dust(x, ground, z, 12, 1.1f * unit, 0.4f * unit, 0.9f);
		fx.motes(heart.x, heart.y, heart.z, 0.45f * unit, 26, 1.1f * unit, 0.026f * unit, 1.3f, 0xFFFF7A2E, 0xFFFFC76B);
	}

	// ------------------------------------------------------------------ its light

	@Override
	protected void lights() {
		// The ground is scorched.
		float burnt = since(STRIKES[0], 0.1f) * (0.5f + 0.5f * since(STRIKES[2], 0.1f)) * (1f - since(length() - 0.7f, 0.7f));
		Fx.shadow(x, ground, z, 1.25f * unit, 0.62f * burnt);
		if (open) {
			rain();
			cloud();
		}
		if (body == null) return;
		if (bones()) skeleton();
		if (time > CRUMBLES) body.embers(Math.max(0.012f, 1f - since(CRUMBLES + 0.1f, 1f)), 0xFFFF6A22, 0xFFFFC46B);
	}

	private void rain() {
		float strength = since(0.35f, 0.3f) * (1f - since(CRUMBLES - 0.45f, 0.5f));
		if (strength <= 0.01f) return;
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		double fall = Math.max(0.5, top - ground);
		int color = Ground.shade(x, top, z, 0xFFC4DAF0);
		for (int i = 0; i < DROPS; i++) {
			float h1 = Fx.hash(i * 3.1f + 1f), h2 = Fx.hash(i * 5.7f + 2f), cycle = time * (float) (7.5 / fall) * (0.85f + 0.3f * h2) + h1 * 5f, u = cycle - (int) cycle;
			double angle = (Fx.hash(i * 1.9f + (int) cycle * 2.3f)) * TAU, far = Math.sqrt(Fx.hash(i * 2.7f + (int) cycle * 1.1f)) * reach * 0.95;
			double px = x + Math.cos(angle) * far, pz = z + Math.sin(angle) * far, py = top - 0.15 * unit - (fall - 0.15 * unit) * u;
			float alpha = strength * 0.6f * Math.min(1f, u * 6f);
			Draw3D.line(fill, px, py, pz, px, Math.min(top, py + 0.34 * unit), pz, 0.011f * unit, ColorUtil.fade(color, alpha), ColorUtil.fade(color, 0f));
			if (u > 0.93f) Draw3D.flatOrb(fill, px, ground + 0.03, pz, 0.12f * unit, 0f, 0f, 0.12f * unit, ColorUtil.fade(color, 0.6f * strength));
		}
	}

	private void cloud() {
		float gone = since(2.05f, 0.85f), out = 1f - gone * gone;
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent(), glow = WorldEffectRenderer.glow();
		int main = main(), hot = Fx.hot(second());
		// Its dark underside is drawn last: that is what is seen from below.
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i < CLOUDS; i++) {
				float h1 = Fx.hash(i * 2.3f + 5f), h2 = Fx.hash(i * 4.9f + 1f), r = (float) Math.sqrt((i + 0.5f) / CLOUDS), in = Motion.Ease.BACK.of(since(0.02f + 0.3f * r + 0.08f * h1, 0.4f));
				if (in <= 0.01f) continue;
				double angle = i * 2.39996 + time * (0.45f - 0.2f * r), far = r * reach * (0.55 + 0.45 * in + 0.5 * gone);
				double px = x + Math.cos(angle) * far, pz = z + Math.sin(angle) * far;
				double py = top + (pass == 0 ? 0.26 + 0.3 * (1 - r) : 0.06 + 0.1 * (1 - r)) * unit + 0.035 * unit * Math.sin(time * 1.7f + i) + 0.35 * gone * unit;
				float size = (1.05f - 0.42f * r + 0.16f * h2) * unit * in * (1f + 0.35f * gone);
				float shine = lit * (0.35f + 0.65f * Fx.hash(i * 7.3f + (int) (time * 22f)));
				int base = Ground.shade(px, py + 0.5, pz, pass == 0 ? 0xFF7C8494 : 0xFF333844);
				float near = Draw3D.cameraFade(px, py, pz, 0.5f, 1.6f);
				fill.orb(px, py, pz, size, ColorUtil.fade(ColorUtil.lerp(base, hot, 0.75f * shine), (pass == 0 ? 0.5f : 0.42f) * out * near));
				if (pass == 1 && shine > 0.25f) {
					fill.orb(px, py, pz, size * 0.8f, ColorUtil.fade(main, 0.4f * shine * out * near));
					glow.orb(px, py, pz, size * 0.75f, ColorUtil.fade(hot, 0.5f * shine * out * near));
				}
			}
		}
	}

	/** Its bones, a little in front of it as seen from the camera, so that the dark body does not hide them. */
	private void skeleton() {
		int white = 0xFFF6FCFF, dark = 0xFF0A0A10;
		Vec3d camera = camera(), to = new Vec3d(camera.x - x, 0, camera.z - z);
		to = to.lengthSquared() < 1e-4 ? new Vec3d(0, 0, 0) : to.normalize();
		Vector3f p = new Vector3f(), q = new Vector3f();
		Vec3d right = new Vec3d(WorldEffectRenderer.RIGHT.x, WorldEffectRenderer.RIGHT.y, WorldEffectRenderer.RIGHT.z), up = new Vec3d(WorldEffectRenderer.UP.x, WorldEffectRenderer.UP.y, WorldEffectRenderer.UP.z);
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		for (Puppet.Part part : body.parts) {
			if (part.loose || part.gone || part.name.startsWith("item")) continue;
			Matrix4f m = body.place(part, x, y, z);
			Vector3f h = part.half;
			float front = (float) Math.sqrt(h.x * h.x + h.z * h.z) + 0.07f * unit;
			Vec3d off = to.multiply(front);
			if (part.is("head")) {
				// A skull: round, with dark eyes and teeth.
				m.transformPosition(part.middle, p);
				Vec3d at = new Vec3d(x + p.x, y + p.y, z + p.z).add(off);
				float s = Math.min(h.x, h.y) * 1.05f;
				for (int k = 0; k < 3; k++) fill.orb(at.x, at.y + 0.12 * s, at.z, s * (1.25f - 0.12f * k), white);
				Vec3d jaw = at.add(up.multiply(-0.62 * s));
				for (int k = 0; k < 2; k++) fill.orb(jaw.x, jaw.y, jaw.z, s * 0.75f, white);
				for (int side = -1; side <= 1; side += 2) {
					Vec3d eye = at.add(right.multiply(0.36 * side * s)).add(up.multiply(0.06 * s)).add(to.multiply(0.02));
					for (int k = 0; k < 3; k++) fill.orb(eye.x, eye.y, eye.z, s * 0.34f, dark);
				}
				for (int k = -1; k <= 1; k++) {
					Vec3d tooth = jaw.add(right.multiply(0.24 * k * s)).add(to.multiply(0.02));
					Draw3D.line(fill, tooth.x, tooth.y - 0.24 * s, tooth.z, tooth.x, tooth.y + 0.12 * s, tooth.z, 0.05f * s, dark, dark);
				}
				continue;
			}
			// One long bone through the middle of the limb; ribs across a body.
			int axis = h.y >= h.x && h.y >= h.z ? 1 : h.x >= h.z ? 0 : 2;
			float along = (axis == 1 ? h.y : axis == 0 ? h.x : h.z) * 0.8f, thick = MathHelper.clamp(along * 0.16f, 0.03f, 0.09f * unit);
			m.transformPosition(part.middle.x + (axis == 0 ? along : 0), part.middle.y + (axis == 1 ? along : 0), part.middle.z + (axis == 2 ? along : 0), p);
			m.transformPosition(part.middle.x - (axis == 0 ? along : 0), part.middle.y - (axis == 1 ? along : 0), part.middle.z - (axis == 2 ? along : 0), q);
			Vec3d a = new Vec3d(x + p.x, y + p.y, z + p.z).add(off), b = new Vec3d(x + q.x, y + q.y, z + q.z).add(off);
			Fx.bone(a, b, thick, white);
			if (!part.is("body")) continue;
			Vec3d spine = a.subtract(b), across = spine.crossProduct(to).normalize();
			double wide = (axis == 1 ? Math.max(h.x, h.z) : h.y) * 0.8;
			for (int k = 0; k < 4; k++) {
				Vec3d c = b.add(spine.multiply(0.38 + 0.17 * k));
				double w = wide * (k == 3 ? 0.8 : 1.0);
				Vec3d l = c.add(across.multiply(-w)).add(spine.normalize().multiply(-0.05 * unit)), r = c.add(across.multiply(w)).add(spine.normalize().multiply(-0.05 * unit));
				Draw3D.line(fill, l.x, l.y, l.z, c.x, c.y, c.z, thick * 0.8f, white, white);
				Draw3D.line(fill, c.x, c.y, c.z, r.x, r.y, r.z, thick * 0.8f, white, white);
			}
			Fx.bone(b.add(across.multiply(-wide * 0.7)), b.add(across.multiply(wide * 0.7)), thick * 0.9f, white);
		}
	}
}
