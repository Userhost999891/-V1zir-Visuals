package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.world.Draw3D;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Frost creeps over the ground, spikes of ice break out of it, and the victim, shivering, freezes from its feet to
 * its head. Then it cracks, light in every crack, and bursts to pieces of ice.
 */
public final class Freeze extends Finisher {
	private static final float TAU = (float) (Math.PI * 2);
	private static final float CLIMBS = 0.2f;
	private static final float FROZEN = 1.0f;
	private static final float[] CRACKS = {1.3f, 1.5f};
	private static final float BREAKS = 1.78f;
	private static final int SPIKES = 11;
	private static final int FLAKES = 34;

	private static final int ICE = 0xFF7CCBFF;
	private static final int PALE = 0xFFD6F1FF;

	/** The ice round a limb: its box (in body space), and the part it turns with. */
	private record Shell(Puppet.Part part, Vector3f middle, Vector3f half) {
	}

	private final List<Shell> shells = new ArrayList<>();
	/** How far the cracks stand open, and how brightly the light comes out of them. */
	private float gap;
	private float heat;

	public Freeze(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return 3.9f;
	}

	@Override
	protected void begin() {
		if (body != null) {
			for (Puppet.Part part : body.parts) {
				if (part.name.startsWith("item")) continue;
				float more = 0.035f * unit;
				shells.add(new Shell(part, new Vector3f(part.middle), new Vector3f(part.half).add(more, more, more)));
			}
			body.dice(0.16f * unit, 190);
		}
		sound(Cue.FROST, x, y + 0.5 * unit, z, 1f, 1f);
	}

	@Override
	protected void act(float dt) {
		double tall = body == null ? victim.getHeight() : body.height;
		heat = Math.max(0f, heat - dt * (time < BREAKS ? 2.6f : 1.5f));
		if (every(0.05f, 0.075f, BREAKS)) {
			double angle = Fx.hash(time * 91f) * TAU, far = (0.35 + 0.9 * Fx.hash(time * 53f)) * unit;
			double px = x + Math.cos(angle) * far, pz = z + Math.sin(angle) * far;
			fx.puff(px, ground + 0.1, pz, Math.cos(angle) * 0.7 * unit, 0.18 * unit, Math.sin(angle) * 0.7 * unit, 0.14f * unit, 0.42f * unit, 1f, Ground.shade(px, ground + 0.3, pz, PALE), 0.4f);
		}
		if (body != null) pose(tall);
		for (int i = 0; i < CRACKS.length; i++) {
			if (!at(CRACKS[i])) continue;
			gap = 0.035f + 0.05f * i;
			heat = 1f;
			sound(Cue.CRACK, x, y + tall * 0.5, z, 0.7f + 0.2f * i, 1.1f - 0.12f * i);
			fx.sparks(x, y + tall * 0.55, z, 0, 0.2, 0, 1f, 14, 3.6f * unit, 0.018f * unit, 0.45f, ground, main(), second());
			shake(x, y + tall * 0.5, z, 0.18f + 0.1f * i);
		}
		if (at(CLIMBS + 0.28f)) sound(Cue.FROST, x, y + tall * 0.7, z, 0.75f, 1.2f);
		if (at(BREAKS)) shatter(tall);
		landings(Cue.CLINK, 0.8f);
		vanish(2.95f, 0.85f);
	}

	private void pose(double tall) {
		float front = since(CLIMBS, FROZEN - CLIMBS) * 1.2f, cold = since(0.05f, 0.25f), t = time;
		float shiver = cold * (1f - MathHelper.clamp(front * 1.1f - 0.1f, 0f, 1f));
		if (time < BREAKS) body.pose.identity().translate(0.016f * unit * shiver * (float) Math.sin(t * 77f), 0f, 0.016f * unit * shiver * (float) Math.sin(t * 63f + 1f));
		// It hugs itself against the cold, until that holds it fast.
		float hug = Motion.Ease.OUT.of(cold);
		Vec3d heart = new Vec3d(0, tall * 0.5, 0);
		for (Puppet.Part part : body.parts) {
			float high = part.middle.y / (float) tall, k = MathHelper.clamp((front - high - 0.05f * Fx.hash(part.middle.x * 9f + part.middle.z * 5f)) / 0.16f, 0f, 1f);
			part.tint = ColorUtil.lerp(0xFFFFFFFF, ColorUtil.lerp(ICE, 0xFFFFFFFF, 0.3f), k);
			// White where the frost has just come to, clearer behind it.
			part.white = 0.55f * k + 0.45f * (float) Math.sin(Math.PI * k);
			if (part.loose || part.gone) continue;
			float side = part.right() ? 1f : part.left() ? -1f : 0f, w = (float) Math.sin(t * 58f + side) * 0.05f * shiver;
			if (part.parent == null) {
				if (part.is("arm")) part.turn.identity().rotateZ(-side * 0.42f * hug + w).rotateX((1.2f + w) * hug);
				else if (part.is("head")) part.turn.identity().rotateX(-0.24f * hug + w);
				else if (part.is("leg")) part.turn.identity().rotateZ(-side * 0.03f * hug);
			}
			part.shift.set((float) (part.middle.x - heart.x) * gap, (float) (part.middle.y - heart.y) * gap, (float) (part.middle.z - heart.z) * gap);
		}
		body.glow = Math.round(5f * MathHelper.clamp(front, 0f, 1f) + 8f * heat);
	}

	private void shatter(double tall) {
		Vec3d heart = new Vec3d(x, y + tall * 0.5, z);
		if (body != null) burst(heart, 5.6 * unit, 3.4 * unit, 11f);
		heat = 1f;
		fx.star(heart.x, heart.y, heart.z, 1.25f * unit, 0.35f, 16, main(), PALE);
		fx.ring(heart.x, heart.y, heart.z, 0.2f, 2.5f * unit, 0.1f * unit, 0.45f, main(), second());
		fx.wave(heart.x, heart.y, heart.z, 3.8f * unit, 0.55f, 0.9f);
		fx.shockwave(x, ground, z, 2.8f * unit, 0.14f * unit, 0.6f, main(), second());
		fx.sparks(heart.x, heart.y, heart.z, 0, 0.3, 0, 1f, 46, 9f * unit, 0.024f * unit, 0.9f, ground, ICE, PALE);
		fx.bits(heart.x, heart.y, heart.z, 0, 0.55, 0, 1f, 34, 5.4f * unit, 0.03f * unit, 1.7f, ground, PALE, ICE, ColorUtil.lerp(ICE, 0xFFFFFFFF, 0.35f));
		for (int i = 0; i < SPIKES; i++) {
			double angle = angle(i), far = far(i);
			fx.bits(x + Math.cos(angle) * far, ground + 0.3 * unit, z + Math.sin(angle) * far, 0, 0.8, 0, 0.8f, 5, 3.4f * unit, 0.035f * unit, 1.4f, ground, PALE, ICE);
		}
		fx.poof(heart.x, heart.y, heart.z, 1.1f * unit, 16, 0.9f, PALE);
		fx.motes(heart.x, heart.y, heart.z, 1.2f * unit, 40, 0.4f * unit, 0.03f * unit, 1.7f, ICE, 0xFFFFFFFF);
		sound(Cue.SHATTER, heart.x, heart.y, heart.z, 1f, 1f);
		stage.flash(heart.x, heart.y, heart.z, 0.45f, ICE);
		shake(heart.x, heart.y, heart.z, 0.9f);
		hold(0.06f);
	}

	private static double angle(int i) {
		return (i + 0.55 * Fx.hash(i * 3.7f + 2f)) * TAU / SPIKES;
	}

	private double far(int i) {
		return ((body == null ? victim.getWidth() : body.width) * 0.42 + (0.18 + 0.34 * Fx.hash(i * 5.3f + 1f)) * unit);
	}

	// ------------------------------------------------------------------ its light

	@Override
	protected void lights() {
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent(), glow = WorldEffectRenderer.glow();
		float out = 1f - since(length() - 0.9f, 0.9f), spread = Motion.Ease.OUT.of(since(0f, 0.8f)), grown = time < BREAKS ? 1f : 0f;
		int white = Ground.shade(x, ground + 0.5, z, ColorUtil.lerp(PALE, 0xFFFFFFFF, 0.4f));
		// Frost on the ground, drawn in branches as on a window.
		float wide = 1.75f * unit * spread;
		Draw3D.flatOrb(fill, x, ground + 0.014, z, wide * 1.15f, 0f, 0f, wide * 1.15f, ColorUtil.fade(white, 0.5f * out));
		for (int i = 0; i < 12; i++) {
			double angle = i * TAU / 12 + 0.2, c = Math.cos(angle), s = Math.sin(angle), length = wide * (i % 2 == 0 ? 1.0 : 0.72);
			frost(fill, 0, 0, c * length, s * length, 0.03f * unit, white, out);
			for (int k = 1; k <= 3; k++) {
				double at = length * (0.32 + 0.2 * k), arm = length * 0.26 * (1.15 - 0.24 * k);
				for (int side = -1; side <= 1; side += 2) {
					double turned = angle + side * 0.95;
					frost(fill, c * at, s * at, c * at + Math.cos(turned) * arm, s * at + Math.sin(turned) * arm, 0.02f * unit, white, out);
				}
			}
		}
		int lit = ColorUtil.lerp(PALE, 0xFFFFFFFF, 0.5f), clear = Ground.shade(x, ground + 0.5, z, ICE);
		if (grown > 0f) {
			for (int i = 0; i < SPIKES; i++) {
				float h = Fx.hash(i * 7.1f + 3f), up = Motion.Ease.BACK.of(since(0.16f + 0.5f * Fx.hash(i * 2.9f), 0.3f));
				if (up <= 0f) continue;
				double angle = angle(i), far = far(i), lean = 0.22 + 0.4 * h;
				Vec3d d = new Vec3d(Math.cos(angle) * lean, 1.0, Math.sin(angle) * lean).normalize();
				double px = x + Math.cos(angle) * far, pz = z + Math.sin(angle) * far;
				float tall = (0.4f + 0.62f * Fx.hash(i * 4.3f + 6f)) * unit * up;
				Fx.shadow(px, ground, pz, 0.2f * unit * up, 0.3f);
				Fx.crystal(px, ground - 0.04, pz, d, tall, (0.075f + 0.06f * h) * unit * Math.min(1f, up), h * 6f, 1f, clear, ColorUtil.lerp(lit, 0xFFFFFFFF, heat));
			}
		}
		// Snow hangs in the air round it.
		for (int i = 0; i < FLAKES; i++) {
			float h1 = Fx.hash(i * 1.7f), h2 = Fx.hash(i * 2.9f + 4f), h3 = Fx.hash(i * 4.3f + 8f), cycle = time * (0.4f + 0.3f * h1) + h2, u = cycle - (int) cycle;
			float alpha = Math.min(1f, time * 3f) * out * (float) Math.sin(Math.PI * u) * 0.9f;
			double angle = h3 * TAU + time * (0.5 + 0.6 * h1), far = (0.5 + 1.1 * h2) * unit, py = ground + (2.1 - 2.0 * u) * unit * (0.6 + 0.5 * h3);
			double px = x + Math.cos(angle) * far, pz = z + Math.sin(angle) * far;
			float s = (0.018f + 0.018f * h2) * unit;
			fill.orb(px, py, pz, s * 1.8f, ColorUtil.fade(white, alpha));
			glow.orb(px, py, pz, s, ColorUtil.fade(0xFFFFFFFF, 0.55f * alpha));
		}
		if (body == null) return;
		if (gap > 0f && time < BREAKS) body.embers(Math.max(0.3f, heat), main(), second());
		else if (gap > 0f) body.embers(Math.max(0.35f, heat), ICE, PALE);
		if (time < BREAKS) for (Shell shell : shells) shell(shell);
	}

	/** Clear ice round a limb, as far up as the frost has come: more to be seen of it the more it is looked at from the side. */
	private void shell(Shell shell) {
		float front = since(CLIMBS, FROZEN - CLIMBS) * 1.2f * body.height - 0.1f * unit, low = shell.middle.y - shell.half.y, high = Math.min(shell.middle.y + shell.half.y, front);
		if (high - low < 0.01f || shell.part.gone) return;
		Matrix4f m = body.place(shell.part, WorldEffectRenderer.camX, WorldEffectRenderer.camY, WorldEffectRenderer.camZ);
		Vector3f[] c = new Vector3f[8];
		for (int i = 0; i < 8; i++) {
			c[i] = m.transformPosition((i & 1) == 0 ? shell.middle.x - shell.half.x : shell.middle.x + shell.half.x, (i & 2) == 0 ? low : high,
				(i & 4) == 0 ? shell.middle.z - shell.half.z : shell.middle.z + shell.half.z, new Vector3f());
		}
		int clear = Ground.shade(x, y + 0.5, z, ICE), white = Ground.shade(x, y + 0.5, z, 0xFFFFFFFF);
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent(), glow = WorldEffectRenderer.glow();
		Vector3f n = new Vector3f(), e = new Vector3f();
		for (int[] f : FACES) {
			c[f[1]].sub(c[f[0]], n).cross(c[f[3]].sub(c[f[0]], e)).normalize();
			c[f[0]].add(c[f[2]], e).mul(0.5f);
			float slant = 1f - Math.abs(n.dot(e)) / Math.max(0.01f, e.length()), solid = 0.3f + 0.45f * slant * slant, lit = 0.5f + 0.5f * Math.abs(n.y);
			int below = ColorUtil.fade(clear, solid), above = ColorUtil.fade(ColorUtil.lerp(clear, white, 0.35f + 0.4f * lit), solid);
			for (int k = 0; k < 4; k++) vertex(fill, c[f[k]], (f[k] & 2) == 0 ? below : above);
			// A streak of light across it.
			for (int k = 0; k < 2; k++) {
				float a = 0.18f + 0.22f * k, b = a + 0.12f - 0.05f * k;
				int shine = ColorUtil.fade(white, 0.3f * lit);
				vertex(fill, c[f[0]].lerp(c[f[1]], a, e), shine);
				vertex(fill, c[f[0]].lerp(c[f[1]], b, e), shine);
				vertex(fill, c[f[3]].lerp(c[f[2]], Math.min(1f, b + 0.25f), e), shine);
				vertex(fill, c[f[3]].lerp(c[f[2]], Math.min(1f, a + 0.25f), e), shine);
			}
		}
		int edge = ColorUtil.fade(PALE, 0.5f);
		for (int i = 0; i < 8; i++) {
			for (int bit = 1; bit < 8; bit <<= 1) {
				if ((i & bit) != 0) continue;
				Vector3f p = c[i], q = c[i | bit];
				Draw3D.line(glow, WorldEffectRenderer.camX + p.x, WorldEffectRenderer.camY + p.y, WorldEffectRenderer.camZ + p.z,
					WorldEffectRenderer.camX + q.x, WorldEffectRenderer.camY + q.y, WorldEffectRenderer.camZ + q.z, 0.011f * unit, edge, edge);
			}
		}
	}

	/** The faces of a box by its corners (bit 0: x, bit 1: y, bit 2: z). */
	private static final int[][] FACES = {{0, 1, 3, 2}, {5, 4, 6, 7}, {4, 0, 2, 6}, {1, 5, 7, 3}, {2, 3, 7, 6}, {0, 4, 5, 1}};

	private static void vertex(WorldEffectRenderer.Mesh mesh, Vector3f p, int color) {
		mesh.vertex(WorldEffectRenderer.camX + p.x, WorldEffectRenderer.camY + p.y, WorldEffectRenderer.camZ + p.z, 3f, 0f, color);
	}

	private void frost(WorldEffectRenderer.Mesh fill, double x0, double z0, double x1, double z1, float width, int color, float strength) {
		double dx = x1 - x0, dz = z1 - z0, l = Math.sqrt(dx * dx + dz * dz);
		if (l < 1e-4) return;
		double nx = -dz / l * width, nz = dx / l * width, h = ground + 0.018;
		int from = ColorUtil.fade(color, 0.85f * strength), to = ColorUtil.fade(color, 0f);
		fill.vertex(x + x0 - nx, h, z + z0 - nz, -1f, 0f, from);
		fill.vertex(x + x0 + nx, h, z + z0 + nz, 1f, 0f, from);
		fill.vertex(x + x1 + nx, h, z + z1 + nz, 1f, 1f, to);
		fill.vertex(x + x1 - nx, h, z + z1 - nz, -1f, 1f, to);
	}
}
