package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.world.Draw3D;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.render.world.WorldLens;
import dev.v1zir.visuals.render.world.WorldText;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The lights of a finisher: flashes, rings, sparks, dust and words, each put on at a moment and drawn until it has
 * burnt out. They lay their colour down alpha blended under the light they add, so that they keep it in daylight.
 */
final class Fx {
	private static final float TAU = (float) (Math.PI * 2);

	/** Something that shines for a while: age in seconds, u from 0 to 1 over its life. */
	interface Light {
		void draw(float age, float u);
	}

	private record Lit(float born, float life, Light light) {
	}

	private final List<Lit> lights = new ArrayList<>();
	private final WorldText.Style style = new WorldText.Style();
	private final Vector3f right = new Vector3f();
	private final Vector3f up = new Vector3f();
	private int solid;
	private float now;

	void add(float delay, float life, Light light) {
		lights.add(new Lit(now + delay, life, light));
	}

	void draw(float time) {
		now = time;
		for (int i = lights.size() - 1; i >= 0; i--) {
			Lit lit = lights.get(i);
			float age = now - lit.born;
			if (age < 0f) continue;
			if (age >= lit.life) lights.remove(i);
			else lit.light.draw(age, age / lit.life);
		}
	}

	boolean dark() {
		return lights.isEmpty();
	}

	/** The time lights put on from now on count from. */
	void clock(float time) {
		now = time;
	}

	private static WorldEffectRenderer.Mesh fill() {
		return WorldEffectRenderer.translucent();
	}

	private static WorldEffectRenderer.Mesh glow() {
		return WorldEffectRenderer.glow();
	}

	static int hot(int color) {
		return ColorUtil.lerp(color, 0xFFFFFFFF, 0.72f);
	}

	private static float random() {
		return ThreadLocalRandom.current().nextFloat();
	}

	// ------------------------------------------------------------------ lights

	/** A soft ball of light that swells and goes out. */
	void glow(double x, double y, double z, float size, float life, float strength, int color) {
		add(0f, life, (age, u) -> {
			float near = Draw3D.cameraFade(x, y, z, 0.8f, 2.4f), out = 1f - u;
			fill().orb(x, y, z, size * (0.8f + 0.5f * u), ColorUtil.fade(color, 0.5f * strength * out * near));
			glow().orb(x, y, z, size * (0.7f + 0.4f * u), ColorUtil.fade(hot(color), strength * out * out * near));
		});
	}

	/** The star of a blow: a hard white heart, and rays that shoot out of it, long and short in turn. */
	void star(double x, double y, double z, float size, float life, int rays, int color, int second) {
		float seed = random() * 100f;
		add(0f, life, (age, u) -> {
			float near = Draw3D.cameraFade(x, y, z, 0.8f, 2.4f);
			if (near <= 0.01f) return;
			float out = 1f - u, reach = Anim.easeOutQuart(u);
			int hot = hot(second);
			fill().orb(x, y, z, size * (0.75f + 0.6f * reach), ColorUtil.fade(color, 0.6f * out * near));
			glow().orb(x, y, z, size * (0.5f + 0.45f * reach), ColorUtil.fade(hot, out * out * near));
			glow().orb(x, y, z, size * 0.26f * out, ColorUtil.fade(0xFFFFFFFF, out * near));
			for (int i = 0; i < rays; i++) {
				float jitter = hash(seed + i * 3.7f);
				double angle = seed + (i + (jitter - 0.5f) * 0.6f) * TAU / rays;
				float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
				double dx = WorldEffectRenderer.RIGHT.x * c + WorldEffectRenderer.UP.x * s;
				double dy = WorldEffectRenderer.RIGHT.y * c + WorldEffectRenderer.UP.y * s;
				double dz = WorldEffectRenderer.RIGHT.z * c + WorldEffectRenderer.UP.z * s;
				float length = size * ((i % 2 == 0 ? 1.55f : 0.95f) + 0.5f * jitter) * reach;
				float from = length * Math.max(0.12f, u * 1.15f - 0.25f);
				float wide = size * (i % 2 == 0 ? 0.062f : 0.042f) * out;
				Draw3D.line(fill(), x + dx * from, y + dy * from, z + dz * from, x + dx * length, y + dy * length, z + dz * length, wide * 2.6f,
					ColorUtil.fade(color, 0.75f * out * near), ColorUtil.fade(color, 0f));
				Draw3D.line(glow(), x + dx * from, y + dy * from, z + dz * from, x + dx * length, y + dy * length, z + dz * length, wide * 1.3f,
					ColorUtil.fade(hot, out * near), ColorUtil.fade(second, 0f));
			}
		});
	}

	/** A ring that runs out from (x, y, z) in the plane of a and b (unit vectors), growing thinner as it goes. */
	void ring(double x, double y, double z, Vec3d a, Vec3d b, float from, float to, float width, float life, int color, int second) {
		add(0f, life, (age, u) -> {
			float out = 1f - u;
			double radius = from + (to - from) * Anim.easeOutQuart(u);
			double w = width * (1f - 0.75f * u);
			solid = ColorUtil.fade(color, 0.65f * out);
			Draw3D.ring(fill(), x, y, z, a.x, a.y, a.z, b.x, b.y, b.z, radius, w * 1.6, 56, i -> solid);
			solid = ColorUtil.fade(hot(second), out * out);
			Draw3D.ring(glow(), x, y, z, a.x, a.y, a.z, b.x, b.y, b.z, radius, w * 0.7, 56, i -> solid);
		});
	}

	/** A ring turned to the camera. */
	void ring(double x, double y, double z, float from, float to, float width, float life, int color, int second) {
		add(0f, life, (age, u) -> {
			float out = 1f - u;
			double radius = from + (to - from) * Anim.easeOutQuart(u);
			double w = width * (1f - 0.75f * u);
			Vector3f r = WorldEffectRenderer.RIGHT, v = WorldEffectRenderer.UP;
			solid = ColorUtil.fade(color, 0.6f * out);
			Draw3D.ring(fill(), x, y, z, r.x, r.y, r.z, v.x, v.y, v.z, radius, w * 1.6, 56, i -> solid);
			solid = ColorUtil.fade(hot(second), out * out);
			Draw3D.ring(glow(), x, y, z, r.x, r.y, r.z, v.x, v.y, v.z, radius, w * 0.7, 56, i -> solid);
		});
	}

	/** The front of a blast: it runs out from the point and bends what is seen through it. */
	void wave(double x, double y, double z, float to, float life, float strength) {
		add(0f, life, (age, u) -> {
			float out = (1f - u) * (1f - u);
			WorldLens.wave(x, y, z, 0.12f * to + 0.88f * to * Anim.easeOutCubic(u), to * (0.12f + 0.1f * u), strength * out * Draw3D.cameraFade(x, y, z, 0.8f, 2.2f));
		});
	}

	/** A shockwave over the ground, with the ground lit under it. */
	void shockwave(double x, double ground, double z, float to, float width, float life, int color, int second) {
		ring(x, ground + 0.04, z, new Vec3d(1, 0, 0), new Vec3d(0, 0, 1), 0.2f, to, width, life, color, second);
		add(0f, life * 1.2f, (age, u) -> {
			float out = (1f - u) * (1f - u), pool = to * (0.45f + 0.35f * Anim.easeOutCubic(u));
			Draw3D.flatOrb(fill(), x, ground + 0.02, z, pool, 0f, 0f, pool, ColorUtil.fade(color, 0.32f * out));
			Draw3D.flatOrb(glow(), x, ground + 0.025, z, pool * 0.8f, 0f, 0f, pool * 0.8f, ColorUtil.fade(second, 0.45f * out));
		});
	}

	/**
	 * Sparks thrown from a point: along (dx, dy, dz) spread by cone (0 a beam, 1 every way), at up to speed blocks a
	 * second, slowed by the air, falling, and skidding along the ground.
	 */
	void sparks(double x, double y, double z, double dx, double dy, double dz, float cone, int count, float speed, float size, float life, double ground,
				int color, int second) {
		float[] d = new float[count * 5];
		double length = Math.max(1e-6, Math.sqrt(dx * dx + dy * dy + dz * dz));
		for (int i = 0; i < count; i++) {
			// A random direction, drawn towards the way they are thrown.
			double sy = random() * 2.0 - 1.0, angle = random() * TAU, side = Math.sqrt(1.0 - sy * sy);
			double vx = Math.cos(angle) * side * cone + dx / length * (1f - cone);
			double vy = sy * cone + dy / length * (1f - cone);
			double vz = Math.sin(angle) * side * cone + dz / length * (1f - cone);
			double n = Math.max(1e-6, Math.sqrt(vx * vx + vy * vy + vz * vz));
			float v = speed * (0.35f + 0.65f * random());
			d[i * 5] = (float) (vx / n) * v;
			d[i * 5 + 1] = (float) (vy / n) * v;
			d[i * 5 + 2] = (float) (vz / n) * v;
			d[i * 5 + 3] = life * (0.55f + 0.45f * random());
			d[i * 5 + 4] = size * (0.6f + 0.6f * random());
		}
		add(0f, life, (age, u) -> {
			int hot = hot(second);
			for (int o = 0; o < d.length; o += 5) {
				if (age >= d[o + 3]) continue;
				float t = age / d[o + 3], fade = 1f - t * t, before = Math.max(0f, age - 0.045f);
				double x1 = x + d[o] * travel(age), y1 = height(y, d[o + 1], age, ground), z1 = z + d[o + 2] * travel(age);
				double x0 = x + d[o] * travel(before), y0 = height(y, d[o + 1], before, ground), z0 = z + d[o + 2] * travel(before);
				float w = d[o + 4];
				Draw3D.line(fill(), x1, y1, z1, x0, y0, z0, w * 2.2f, ColorUtil.fade(color, 0.7f * fade), ColorUtil.fade(color, 0f));
				Draw3D.line(glow(), x1, y1, z1, x0, y0, z0, w, ColorUtil.fade(ColorUtil.lerp(hot, second, t), fade), ColorUtil.fade(second, 0f));
				glow().orb(x1, y1, z1, w * 1.9f, ColorUtil.fade(hot, 0.7f * fade));
			}
		});
	}

	private static final float DRAG = 2.6f;

	/** How far something thrown at one block a second gets in t seconds through the air. */
	private static float travel(float t) {
		return (1f - (float) Math.exp(-DRAG * t)) / DRAG;
	}

	private static double height(double y, float v, float t, double ground) {
		return Math.max(ground + 0.03, y + v * travel(t) - 13f / DRAG * (t - travel(t)));
	}

	/** Clouds of dust rolling out over the ground from a point, up to radius blocks. */
	void dust(double x, double y, double z, int count, float radius, float size, float life) {
		float[] d = new float[count * 5];
		for (int i = 0; i < count; i++) {
			d[i * 5] = (i + random() * 0.8f) * TAU / count;
			d[i * 5 + 1] = radius * (0.55f + 0.45f * random());
			d[i * 5 + 2] = size * (0.6f + 0.6f * random());
			d[i * 5 + 3] = 0.1f + 0.45f * random();
			d[i * 5 + 4] = 0.7f + 0.3f * random();
		}
		int shade = Ground.shade(x, y + 0.3, z, 0xFFD9D2C6);
		add(0f, life, (age, u) -> {
			for (int o = 0; o < d.length; o += 5) {
				float t = Math.min(1f, u / d[o + 4]);
				if (t >= 1f) continue;
				float out = Anim.easeOutCubic(t), r = d[o + 1] * out;
				double px = x + Math.cos(d[o]) * r, pz = z + Math.sin(d[o]) * r, py = y + d[o + 2] * 0.35 + d[o + 3] * out;
				float alpha = 0.5f * Math.min(1f, t * 8f) * (1f - t) * (1f - t) * Draw3D.cameraFade(px, py, pz, 0.6f, 2f);
				fill().orb(px, py, pz, d[o + 2] * (0.5f + 0.9f * out), ColorUtil.fade(shade, alpha));
			}
		});
	}

	/** A cloud that puffs up around a point and drifts apart; shade is its colour in full daylight. */
	void poof(double x, double y, double z, float radius, int count, float life, int shade) {
		float[] d = new float[count * 6];
		for (int i = 0; i < count; i++) {
			double up = random() * 1.6 - 0.6, angle = (i + random()) * TAU / count, side = Math.sqrt(Math.max(0.0, 1.0 - up * up));
			d[i * 6] = (float) (Math.cos(angle) * side);
			d[i * 6 + 1] = (float) up;
			d[i * 6 + 2] = (float) (Math.sin(angle) * side);
			d[i * 6 + 3] = radius * (0.55f + 0.55f * random());
			d[i * 6 + 4] = radius * (0.34f + 0.3f * random());
			d[i * 6 + 5] = 0.6f + 0.4f * random();
		}
		int lit = Ground.shade(x, y, z, shade);
		add(0f, life, (age, u) -> {
			for (int o = 0; o < d.length; o += 6) {
				float t = u / d[o + 5];
				if (t >= 1f) continue;
				float out = Anim.easeOutCubic(t);
				double px = x + d[o] * d[o + 3] * out, py = y + d[o + 1] * d[o + 3] * out * 0.8f + 0.25f * radius * t, pz = z + d[o + 2] * d[o + 3] * out;
				float alpha = Math.min(1f, t * 10f) * (1f - t) * Draw3D.cameraFade(px, py, pz, 0.5f, 1.8f);
				fill().orb(px, py, pz, d[o + 4] * (0.6f + 0.8f * out), ColorUtil.fade(lit, 0.75f * alpha));
			}
		});
	}

	/** One puff of smoke let go at a point with a speed (blocks a second), growing from one size to another. */
	void puff(double x, double y, double z, double vx, double vy, double vz, float from, float to, float life, int argb, float strength) {
		float wind = random() * TAU;
		add(0f, life, (age, u) -> {
			double slow = travel(age), curl = 0.05 * Math.sin(wind + age * 5f) * u;
			float alpha = Math.min(1f, u * 8f) * (1f - u);
			fill().orb(x + vx * slow + curl, y + vy * slow, z + vz * slow - curl, from + (to - from) * Anim.easeOutCubic(u), ColorUtil.fade(argb, strength * alpha));
		});
	}

	/** A ball of fire that turns to smoke: white hot, then second, then main, then dark. */
	void blast(double x, double y, double z, float size, int count, float life, int color, int second) {
		float[] d = new float[count * 6];
		for (int i = 0; i < count; i++) {
			double up = random() * 1.5 - 0.35, angle = (i + random()) * TAU / count, side = Math.sqrt(Math.max(0.0, 1.0 - Math.min(1.0, up * up)));
			float far = size * (0.25f + 0.75f * random());
			d[i * 6] = (float) (Math.cos(angle) * side) * far;
			d[i * 6 + 1] = (float) up * far;
			d[i * 6 + 2] = (float) (Math.sin(angle) * side) * far;
			d[i * 6 + 3] = size * (0.3f + 0.32f * random());
			d[i * 6 + 4] = 0.55f + 0.45f * random();
			d[i * 6 + 5] = random();
		}
		int smoke = Ground.shade(x, y + 0.5, z, 0xFF4A4648);
		glow(x, y, z, size * 1.5f, 0.28f, 1f, second);
		add(0f, life, (age, u) -> {
			for (int o = 0; o < d.length; o += 6) {
				float t = u / d[o + 4];
				if (t >= 1f) continue;
				float out = Anim.easeOutQuart(Math.min(1f, t * 1.4f)), cool = Math.min(1f, t * (2.4f + 1.2f * d[o + 5]));
				double px = x + d[o] * out, py = y + d[o + 1] * out + size * 0.9f * t * t, pz = z + d[o + 2] * out;
				float near = Draw3D.cameraFade(px, py, pz, 0.5f, 2f), r = d[o + 3] * (0.5f + 1.1f * out);
				int fire = cool < 0.3f ? ColorUtil.lerp(0xFFFFFFFF, hot(second), cool / 0.3f) : cool < 0.6f ? ColorUtil.lerp(hot(second), color, (cool - 0.3f) / 0.3f)
					: ColorUtil.lerp(color, smoke, (cool - 0.6f) / 0.4f);
				fill().orb(px, py, pz, r, ColorUtil.fade(fire, 0.9f * Math.min(1f, (1f - t) * 1.6f) * near));
				if (cool < 0.85f) glow().orb(px, py, pz, r * 0.8f, ColorUtil.fade(fire, 0.75f * (1f - cool / 0.85f) * near));
			}
		});
	}

	/** Little solid bits thrown from a point that fall, bounce once or twice and lie there until they are gone. */
	void bits(double x, double y, double z, double dx, double dy, double dz, float cone, int count, float speed, float half, float life, double ground, int... colors) {
		float[] d = new float[count * 7];
		for (int i = 0; i < count; i++) {
			float v = speed * (0.5f + 0.5f * random());
			d[i * 7] = (float) (dx + (random() * 2f - 1f) * cone) * v;
			d[i * 7 + 1] = (float) (dy + (random() * 2f - 1f) * cone * 0.6f) * v;
			d[i * 7 + 2] = (float) (dz + (random() * 2f - 1f) * cone) * v;
			d[i * 7 + 3] = random() * 2f - 1f;
			d[i * 7 + 4] = random() * 2f - 1f;
			d[i * 7 + 5] = 6f + 14f * random();
			d[i * 7 + 6] = half * (0.6f + 0.8f * random());
		}
		int[] lit = new int[colors.length];
		for (int i = 0; i < lit.length; i++) lit[i] = Ground.shade(x, y + 0.2, z, colors[i]);
		add(0f, life, (age, u) -> {
			float out = u > 0.75f ? (1f - u) * 4f : 1f;
			for (int i = 0; i < count; i++) {
				int o = i * 7;
				// Thrown, then bouncing with less each time.
				double h = Math.max(0.0, y - ground), v = d[o + 1], g = 18.0, t = age, py = 0;
				double land = (v + Math.sqrt(v * v + 2 * g * h)) / g, flat = 0, still = 0;
				if (t < land) {
					py = h + v * t - g * t * t * 0.5;
					flat = t;
				} else {
					double hit = Math.sqrt(v * v + 2 * g * h);
					flat = land;
					t -= land;
					float keep = 0.5f;
					for (int b = 0; b < 3 && t > 0; b++) {
						hit *= 0.38;
						double air = 2 * hit / g;
						if (t < air) {
							py = hit * t - g * t * t * 0.5;
							flat += t * keep;
							t = 0;
							break;
						}
						t -= air;
						flat += air * keep;
						keep *= 0.5f;
					}
					still = t;
				}
				float ax = d[o + 3], ay = 0.6f, az = d[o + 4], n = (float) Math.sqrt(ax * ax + ay * ay + az * az);
				Draw3D.rotation(BASIS, ax / n, ay / n, az / n, (float) (d[o + 5] * (age - still)));
				float s = d[o + 6] * out * Draw3D.cameraFade(x + d[o] * flat, ground + py, z + d[o + 2] * flat, 0.5f, 1.4f);
				if (s > 0.001f) brick(x + d[o] * flat, ground + py + s, z + d[o + 2] * flat, s, lit[i % lit.length]);
			}
		});
	}

	/** A small solid cube turned by {@link #BASIS}, its faces shaded by which way they look. */
	static void brick(double x, double y, double z, float half, int argb) {
		WorldEffectRenderer.Mesh mesh = fill();
		for (int axis = 0; axis < 3; axis++) {
			int n = axis * 3, a = (axis + 1) % 3 * 3, b = (axis + 2) % 3 * 3;
			float ax = BASIS[a] * half, ay = BASIS[a + 1] * half, az = BASIS[a + 2] * half, bx = BASIS[b] * half, by = BASIS[b + 1] * half, bz = BASIS[b + 2] * half;
			for (int side = -1; side <= 1; side += 2) {
				double fx = x + BASIS[n] * half * side, fy = y + BASIS[n + 1] * half * side, fz = z + BASIS[n + 2] * half * side;
				int c = ColorUtil.darken(argb, 0.32f - 0.32f * BASIS[n + 1] * side);
				mesh.vertex(fx - ax - bx, fy - ay - by, fz - az - bz, 3f, 0f, c);
				mesh.vertex(fx + ax - bx, fy + ay - by, fz + az - bz, 3f, 0f, c);
				mesh.vertex(fx + ax + bx, fy + ay + by, fz + az + bz, 3f, 0f, c);
				mesh.vertex(fx - ax + bx, fy - ay + by, fz - az + bz, 3f, 0f, c);
			}
		}
	}

	/** The axes a {@link #brick} is turned to. */
	static final float[] BASIS = new float[9];

	/** Motes of light that rise from a ball of radius r around the point and go out. */
	void motes(double x, double y, double z, float r, int count, float rise, float size, float life, int color, int second) {
		float seed = random() * 100f;
		add(0f, life, (age, u) -> {
			for (int i = 0; i < count; i++) {
				float h1 = hash(seed + i * 1.7f), h2 = hash(seed + i * 2.9f + 5f), h3 = hash(seed + i * 4.3f + 11f), h4 = hash(seed + i * 6.1f + 17f);
				float t = (u - h4 * 0.35f) / 0.65f;
				if (t <= 0f || t >= 1f) continue;
				float alpha = (float) Math.sin(Math.PI * 0.5 * Math.min(1f, t * 4f)) * (1f - t);
				double angle = h1 * TAU + t * 1.6f, far = r * (0.25f + 0.75f * h2) + 0.25f * t;
				double px = x + Math.cos(angle) * far, pz = z + Math.sin(angle) * far, py = y + (h3 - 0.5f) * r * 1.4f + rise * (0.5f + 0.5f * h4) * Anim.easeOutCubic(t);
				float s = size * (0.6f + 0.7f * h2);
				fill().orb(px, py, pz, s * 2.6f, ColorUtil.fade(color, 0.4f * alpha));
				glow().orb(px, py, pz, s * 1.3f, ColorUtil.fade(hot(second), 0.9f * alpha));
			}
		});
	}

	/** The light of a blade's stroke through a point: a long thin crescent along d, bowed towards n, that flashes and thins out. */
	void slash(double x, double y, double z, Vec3d d, Vec3d n, float length, float width, float bow, float life, int color, int second) {
		int parts = 18;
		add(0f, life, (age, u) -> {
			// It runs along its line, then closes on itself.
			float head = Math.min(1f, u * 5f), out = (1f - u) * (1f - u), w = width * (0.35f + 0.65f * out);
			int hot = hot(second);
			for (int i = 0; i < parts; i++) {
				float a = (float) i / parts, b = (float) (i + 1) / parts;
				if (a >= head) break;
				float wide = w * (float) Math.sin(Math.PI * (a + b) * 0.5);
				double sa = a - 0.5, sb = b - 0.5, ba = bow * (1 - 4 * sa * sa), bb = bow * (1 - 4 * sb * sb);
				double x0 = x + d.x * sa * length + n.x * ba, y0 = y + d.y * sa * length + n.y * ba, z0 = z + d.z * sa * length + n.z * ba;
				double x1 = x + d.x * sb * length + n.x * bb, y1 = y + d.y * sb * length + n.y * bb, z1 = z + d.z * sb * length + n.z * bb;
				Draw3D.line(fill(), x0, y0, z0, x1, y1, z1, wide * 2.6f, ColorUtil.fade(color, 0.8f * out), ColorUtil.fade(color, 0.8f * out));
				Draw3D.line(glow(), x0, y0, z0, x1, y1, z1, wide * 1.4f, ColorUtil.fade(hot, out), ColorUtil.fade(hot, out));
				Draw3D.line(glow(), x0, y0, z0, x1, y1, z1, wide * 0.6f, ColorUtil.fade(0xFFFFFFFF, out), ColorUtil.fade(0xFFFFFFFF, out));
			}
		});
	}

	/** A star that lights up far away, shines and goes out. */
	void ting(double x, double y, double z, float size, float life, int color, int second) {
		add(0f, life, (age, u) -> {
			float s = size * (u < 0.25f ? Anim.easeOutBack(u / 0.25f) : (1f - (u - 0.25f) / 0.75f) * (1f - (u - 0.25f) / 0.75f));
			twinkle(x, y, z, s, u * 1.6f, color, second);
			twinkle(x, y, z, s * 0.55f, (float) Math.PI / 4 + u * 1.6f, color, second);
		});
	}

	/** A bolt of light from one point to another that is gone at once, its tail running after its head. */
	void bolt(Vec3d from, Vec3d to, float width, float life, int color, int second) {
		add(0f, life, (age, u) -> {
			float head = Math.min(1f, u * 2.2f), tail = Math.max(0f, u * 1.7f - 0.7f), out = 1f - u;
			Vec3d a = from.lerp(to, tail), b = from.lerp(to, head);
			Draw3D.line(fill(), a.x, a.y, a.z, b.x, b.y, b.z, width * 2.8f, ColorUtil.fade(color, 0.15f * out), ColorUtil.fade(color, 0.85f * out));
			Draw3D.line(glow(), a.x, a.y, a.z, b.x, b.y, b.z, width * 1.5f, ColorUtil.fade(second, 0.2f * out), ColorUtil.fade(second, out));
			Draw3D.line(glow(), a.x, a.y, a.z, b.x, b.y, b.z, width * 0.55f, ColorUtil.fade(0xFFFFFFFF, 0.2f * out), ColorUtil.fade(0xFFFFFFFF, out));
		});
	}

	/** A bolt of lightning from one point to another: it forks, jumps to a new way every moment, and flickers out. */
	void lightning(Vec3d from, Vec3d to, float width, float life, int color, int second) {
		float seed = random() * 100f;
		add(0f, life, (age, u) -> {
			int jump = (int) (age / 0.055f);
			float out = (float) Math.sqrt(1f - u) * (jump == 0 ? 1f : 0.45f + 0.55f * hash(seed + jump * 3.1f));
			fork(from, to, seed + jump * 17.3f, 13, width, out, 2, color, second);
		});
	}

	/** One jagged way of lightning, with depth more generations of branches off it, for this frame only. */
	void fork(Vec3d from, Vec3d to, float seed, int parts, float width, float strength, int depth, int color, int second) {
		if (strength <= 0.02f) return;
		Vec3d way = to.subtract(from);
		double length = way.length();
		if (length < 1e-3) return;
		Vec3d a = way.crossProduct(Math.abs(way.y) > 0.8 * length ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize(), b = way.crossProduct(a).normalize();
		WorldEffectRenderer.Mesh fill = fill(), glow = glow();
		int hot = hot(second);
		double sway = length * 0.55 / parts;
		Vec3d last = from;
		for (int i = 1; i <= parts; i++) {
			double t = (double) i / parts, off = i == parts ? 0 : sway;
			Vec3d p = from.add(way.multiply(t)).add(a.multiply((hash(seed + i * 1.71f) * 2 - 1) * off)).add(b.multiply((hash(seed + i * 2.93f + 7f) * 2 - 1) * off));
			float w = width * (depth == 2 ? 1f : 1f - 0.75f * (float) t);
			Draw3D.line(fill, last.x, last.y, last.z, p.x, p.y, p.z, w * 5f, ColorUtil.fade(color, 0.42f * strength), ColorUtil.fade(color, 0.42f * strength));
			Draw3D.line(fill, last.x, last.y, last.z, p.x, p.y, p.z, w * 2.2f, ColorUtil.fade(color, 0.95f * strength), ColorUtil.fade(color, 0.95f * strength));
			Draw3D.line(glow, last.x, last.y, last.z, p.x, p.y, p.z, w * 1.7f, ColorUtil.fade(hot, strength), ColorUtil.fade(hot, strength));
			Draw3D.line(glow, last.x, last.y, last.z, p.x, p.y, p.z, w * 0.8f, ColorUtil.fade(0xFFFFFFFF, strength), ColorUtil.fade(0xFFFFFFFF, strength));
			if (depth > 0 && i > 1 && i < parts - 1 && hash(seed + i * 5.9f) > 0.68f) {
				double far = length * (0.16 + 0.2 * hash(seed + i * 4.3f)), side = (hash(seed + i * 6.7f) * 2 - 1) * 0.9, back = (hash(seed + i * 8.1f) * 2 - 1) * 0.9;
				Vec3d end = p.add(way.normalize().add(a.multiply(side)).add(b.multiply(back)).normalize().multiply(far));
				fork(p, end, seed + i * 7.7f, Math.max(4, parts / 2), w * 0.55f, strength * 0.8f, depth - 1, color, second);
			}
			last = p;
		}
	}

	/** A spike of clear crystal for this frame: from its foot along d (a unit vector), six sided, ending in a point. */
	static void crystal(double x, double y, double z, Vec3d d, float length, float radius, float turn, float strength, int argb, int light) {
		if (length <= 0.01f || strength <= 0.01f) return;
		Vec3d a = d.crossProduct(Math.abs(d.y) > 0.8 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize(), b = d.crossProduct(a).normalize();
		WorldEffectRenderer.Mesh fill = fill(), glow = glow();
		double shoulder = length * 0.66;
		int edge = ColorUtil.fade(light, 0.7f * strength), none = ColorUtil.fade(light, 0f);
		for (int i = 0; i < 6; i++) {
			double t0 = turn + i * TAU / 6, t1 = turn + (i + 1) * TAU / 6;
			Vec3d n0 = a.multiply(Math.cos(t0)).add(b.multiply(Math.sin(t0))), n1 = a.multiply(Math.cos(t1)).add(b.multiply(Math.sin(t1)));
			// Each side catches the light its own way.
			float lit = (float) (0.5 + 0.35 * n0.add(n1).multiply(0.5).dotProduct(new Vec3d(0.45, 0.8, 0.3)) + 0.15 * hash(turn * 3f + i));
			int low = ColorUtil.fade(ColorUtil.lerp(ColorUtil.darken(argb, 0.45f), 0xFFFFFFFF, lit * 0.35f), 0.62f * strength), high = ColorUtil.fade(ColorUtil.lerp(argb, 0xFFFFFFFF, lit * 0.8f), 0.82f * strength);
			double x0 = x + n0.x * radius, y0 = y + n0.y * radius, z0 = z + n0.z * radius, x1 = x + n1.x * radius, y1 = y + n1.y * radius, z1 = z + n1.z * radius;
			double sx = d.x * shoulder, sy = d.y * shoulder, sz = d.z * shoulder, w = 0.86;
			double u0 = x + n0.x * radius * w + sx, v0 = y + n0.y * radius * w + sy, w0 = z + n0.z * radius * w + sz, u1 = x + n1.x * radius * w + sx, v1 = y + n1.y * radius * w + sy, w1 = z + n1.z * radius * w + sz;
			double tx = x + d.x * length, ty = y + d.y * length, tz = z + d.z * length;
			fill.vertex(x0, y0, z0, 3f, 0f, low);
			fill.vertex(x1, y1, z1, 3f, 0f, low);
			fill.vertex(u1, v1, w1, 3f, 0f, high);
			fill.vertex(u0, v0, w0, 3f, 0f, high);
			fill.vertex(u0, v0, w0, 3f, 0f, high);
			fill.vertex(u1, v1, w1, 3f, 0f, high);
			fill.vertex(tx, ty, tz, 3f, 0f, high);
			fill.vertex(tx, ty, tz, 3f, 0f, high);
			Draw3D.line(glow, u0, v0, w0, x0, y0, z0, radius * 0.13f, edge, none);
			Draw3D.line(glow, u0, v0, w0, tx, ty, tz, radius * 0.13f, edge, edge);
		}
	}

	/** A bone for this frame: a white shaft with a knob at each end. */
	static void bone(Vec3d from, Vec3d to, float width, int argb) {
		WorldEffectRenderer.Mesh fill = fill();
		Draw3D.line(fill, from.x, from.y, from.z, to.x, to.y, to.z, width * 1.25f, argb, argb);
		Draw3D.line(fill, from.x, from.y, from.z, to.x, to.y, to.z, width * 0.7f, argb, argb);
		for (Vec3d end : new Vec3d[]{from, to}) {
			fill.orb(end.x, end.y, end.z, width * 1.15f, argb);
			fill.orb(end.x, end.y, end.z, width * 0.8f, argb);
		}
	}

	/** The swoosh of something swung: from now (0) back in time, between the inner and the outer end of it. */
	void sweep(Vec3d[] inner, Vec3d[] outer, float strength, int color, int second) {
		int n = inner.length;
		WorldEffectRenderer.Mesh fill = fill(), glow = glow();
		int hot = hot(second);
		for (int k = 0; k + 1 < n; k++) {
			float a = 1f - (float) k / (n - 1), b = 1f - (float) (k + 1) / (n - 1);
			float fa = strength * a * a, fb = strength * b * b;
			Vec3d i0 = inner[k], i1 = inner[k + 1], o0 = outer[k], o1 = outer[k + 1];
			strip(fill, i0, i1, o0, o1, ColorUtil.fade(color, 0.05f * fa), ColorUtil.fade(color, 0.05f * fb), ColorUtil.fade(color, 0.7f * fa), ColorUtil.fade(color, 0.7f * fb));
			strip(glow, i0, i1, o0, o1, ColorUtil.fade(second, 0f), ColorUtil.fade(second, 0f), ColorUtil.fade(second, 0.5f * fa), ColorUtil.fade(second, 0.5f * fb));
			// Its edge is the hottest.
			Vec3d e0 = i0.lerp(o0, 0.86), e1 = i1.lerp(o1, 0.86);
			strip(glow, e0, e1, o0, o1, ColorUtil.fade(hot, 0f), ColorUtil.fade(hot, 0f), ColorUtil.fade(hot, 0.8f * fa), ColorUtil.fade(hot, 0.8f * fb));
		}
	}

	private static void strip(WorldEffectRenderer.Mesh mesh, Vec3d i0, Vec3d i1, Vec3d o0, Vec3d o1, int ci0, int ci1, int co0, int co1) {
		mesh.vertex(i0.x, i0.y, i0.z, 3f, 0f, ci0);
		mesh.vertex(i1.x, i1.y, i1.z, 3f, 0f, ci1);
		mesh.vertex(o1.x, o1.y, o1.z, 3f, 0f, co1);
		mesh.vertex(o0.x, o0.y, o0.z, 3f, 0f, co0);
	}

	/** A little four pointed star turned to the camera, for this frame only. */
	void twinkle(double x, double y, double z, float size, float turn, int color, int second) {
		WorldEffectRenderer.Mesh fill = fill(), glow = glow();
		fill.orb(x, y, z, size * 1.3f, ColorUtil.fade(color, 0.6f));
		glow.orb(x, y, z, size * 0.75f, ColorUtil.fade(hot(second), 0.9f));
		for (int i = 0; i < 4; i++) {
			double angle = turn + i * Math.PI / 2;
			float c = (float) Math.cos(angle), s = (float) Math.sin(angle), length = size * 1.8f;
			double dx = (WorldEffectRenderer.RIGHT.x * c + WorldEffectRenderer.UP.x * s) * length;
			double dy = (WorldEffectRenderer.RIGHT.y * c + WorldEffectRenderer.UP.y * s) * length;
			double dz = (WorldEffectRenderer.RIGHT.z * c + WorldEffectRenderer.UP.z * s) * length;
			Draw3D.line(fill, x, y, z, x + dx, y + dy, z + dz, size * 0.42f, ColorUtil.fade(color, 0.8f), ColorUtil.fade(color, 0f));
			Draw3D.line(glow, x, y, z, x + dx, y + dy, z + dz, size * 0.24f, hot(second), ColorUtil.fade(second, 0f));
		}
	}

	/**
	 * A circle of light drawn in the air for this frame: two rings, a turning star between them, and a heart; (nx, ny,
	 * nz) is the way it faces. charge (0 to 1) heats its heart.
	 */
	void sigil(double x, double y, double z, double nx, double ny, double nz, float radius, float turn, float strength, float charge, int color, int second) {
		if (strength <= 0.01f || radius <= 0.01f) return;
		double n = Math.max(1e-6, Math.sqrt(nx * nx + ny * ny + nz * nz));
		nx /= n;
		ny /= n;
		nz /= n;
		// Two axes in its plane.
		double ax = nz, ay = 0, az = -nx, al = Math.sqrt(ax * ax + az * az);
		if (al < 1e-3) {
			ax = 1;
			az = 0;
			al = 1;
		}
		ax /= al;
		az /= al;
		double bx = ny * az - nz * ay, by = nz * ax - nx * az, bz = nx * ay - ny * ax;
		WorldEffectRenderer.Mesh fill = fill(), glow = glow();
		int hot = hot(second), deep = ColorUtil.fade(color, 0.75f * strength), light = ColorUtil.fade(hot, 0.9f * strength);
		solid = deep;
		Draw3D.ring(fill, x, y, z, ax, ay, az, bx, by, bz, radius, radius * 0.13, 48, i -> solid);
		Draw3D.ring(fill, x, y, z, ax, ay, az, bx, by, bz, radius * 0.72, radius * 0.08, 40, i -> solid);
		solid = light;
		Draw3D.ring(glow, x, y, z, ax, ay, az, bx, by, bz, radius, radius * 0.055, 48, i -> solid);
		Draw3D.ring(glow, x, y, z, ax, ay, az, bx, by, bz, radius * 0.72, radius * 0.035, 40, i -> solid);
		for (int i = 0; i < 6; i++) {
			// Two triangles, turning.
			double a = turn + i * TAU / 6, b = a + TAU / 3;
			double c0 = Math.cos(a) * radius * 0.72, s0 = Math.sin(a) * radius * 0.72, c1 = Math.cos(b) * radius * 0.72, s1 = Math.sin(b) * radius * 0.72;
			Draw3D.line(fill, x + ax * c0 + bx * s0, y + ay * c0 + by * s0, z + az * c0 + bz * s0, x + ax * c1 + bx * s1, y + ay * c1 + by * s1, z + az * c1 + bz * s1,
				radius * 0.05f, ColorUtil.fade(deep, 0.7f), ColorUtil.fade(deep, 0.7f));
			Draw3D.line(glow, x + ax * c0 + bx * s0, y + ay * c0 + by * s0, z + az * c0 + bz * s0, x + ax * c1 + bx * s1, y + ay * c1 + by * s1, z + az * c1 + bz * s1,
				radius * 0.022f, ColorUtil.fade(light, 0.65f), ColorUtil.fade(light, 0.65f));
		}
		for (int i = 0; i < 12; i++) {
			// Marks between the rings, turning the other way.
			double a = -turn * 0.7 + i * TAU / 12, from = radius * 0.8, to = radius * (i % 3 == 0 ? 1.14 : 0.93);
			double c = Math.cos(a), s = Math.sin(a);
			Draw3D.line(glow, x + (ax * c + bx * s) * from, y + (ay * c + by * s) * from, z + (az * c + bz * s) * from,
				x + (ax * c + bx * s) * to, y + (ay * c + by * s) * to, z + (az * c + bz * s) * to, radius * 0.03f, light, light);
		}
		float near = Draw3D.cameraFade(x, y, z, 0.6f, 2f);
		fill.orb(x, y, z, radius * (0.55f + 0.5f * charge), ColorUtil.fade(color, (0.4f + 0.3f * charge) * strength * near));
		glow.orb(x, y, z, radius * (0.3f + 0.45f * charge), ColorUtil.fade(hot, (0.7f + 0.3f * charge) * strength * near));
		if (charge > 0f) glow.orb(x, y, z, radius * 0.3f * charge, ColorUtil.fade(0xFFFFFFFF, charge * strength * near));
	}

	/** A ring turned to the camera, for this frame only. */
	void hoop(double x, double y, double z, float radius, float width, float strength, int color, int second) {
		if (strength <= 0.01f || radius <= 0.01f) return;
		Vector3f r = WorldEffectRenderer.RIGHT, v = WorldEffectRenderer.UP;
		solid = ColorUtil.fade(color, 0.6f * strength);
		Draw3D.ring(fill(), x, y, z, r.x, r.y, r.z, v.x, v.y, v.z, radius, width * 1.7, 48, i -> solid);
		solid = ColorUtil.fade(hot(second), strength);
		Draw3D.ring(glow(), x, y, z, r.x, r.y, r.z, v.x, v.y, v.z, radius, width * 0.7, 48, i -> solid);
	}

	/** A ring lying flat in the air, for this frame only. */
	void band(double x, double y, double z, float radius, float width, float strength, int color, int second) {
		if (strength <= 0.01f || radius <= 0.01f) return;
		solid = ColorUtil.fade(color, 0.6f * strength);
		Draw3D.ring(fill(), x, y, z, 1, 0, 0, 0, 0, 1, radius, width * 1.7, 48, i -> solid);
		solid = ColorUtil.fade(hot(second), strength);
		Draw3D.ring(glow(), x, y, z, 1, 0, 0, 0, 0, 1, radius, width * 0.7, 48, i -> solid);
	}

	/** A column of light standing on the ground up to top, for this frame only: brightest at its foot, soft at the edges. */
	void shaft(double x, double y, double z, double top, float radius, float strength, int color, int second) {
		if (strength <= 0.01f) return;
		int n = 28;
		WorldEffectRenderer.Mesh fill = fill(), glow = glow();
		for (int i = 0; i < n; i++) {
			double a = i * TAU / n, b = (i + 1) * TAU / n;
			double x0 = x + Math.cos(a) * radius, z0 = z + Math.sin(a) * radius, x1 = x + Math.cos(b) * radius, z1 = z + Math.sin(b) * radius;
			int low = ColorUtil.fade(color, 0.2f * strength), none = ColorUtil.fade(color, 0f), hot = ColorUtil.fade(second, 0.2f * strength), out = ColorUtil.fade(second, 0f);
			fill.vertex(x0, y, z0, 3f, 0f, low);
			fill.vertex(x1, y, z1, 3f, 0f, low);
			fill.vertex(x1, top, z1, 3f, 0f, none);
			fill.vertex(x0, top, z0, 3f, 0f, none);
			glow.vertex(x0, y, z0, 3f, 0f, hot);
			glow.vertex(x1, y, z1, 3f, 0f, hot);
			glow.vertex(x1, top, z1, 3f, 0f, out);
			glow.vertex(x0, top, z0, 3f, 0f, out);
		}
		// The light itself, soft towards its edges.
		Draw3D.line(fill, x, y, z, x, top, z, radius * 1.25f, ColorUtil.fade(color, 0.5f * strength), ColorUtil.fade(color, 0f));
		Draw3D.line(glow, x, y, z, x, top, z, radius * 0.95f, ColorUtil.fade(second, 0.62f * strength), ColorUtil.fade(second, 0f));
		Draw3D.flatOrb(fill, x, y, z, radius * 1.7f, 0f, 0f, radius * 1.7f, ColorUtil.fade(color, 0.55f * strength));
		Draw3D.flatOrb(glow, x, y + 0.005, z, radius * 1.4f, 0f, 0f, radius * 1.4f, ColorUtil.fade(second, 0.8f * strength));
	}

	/** A soft dark spot on the ground under something. */
	static void shadow(double x, double y, double z, float radius, float strength) {
		if (radius <= 0.02f || strength <= 0.01f) return;
		Draw3D.flatOrb(fill(), x, y + 0.012, z, radius, 0f, 0f, radius, ColorUtil.withAlpha(0xFF000000, Math.round(255 * strength)));
	}

	/** A line of light for this frame: a soft wide one, a hot one in it. */
	static void beam(double x0, double y0, double z0, double x1, double y1, double z1, float width, float from, float to, int color, int second) {
		if (from <= 0.01f && to <= 0.01f) return;
		Draw3D.line(fill(), x0, y0, z0, x1, y1, z1, width * 2.4f, ColorUtil.fade(color, 0.75f * from), ColorUtil.fade(color, 0.75f * to));
		Draw3D.line(glow(), x0, y0, z0, x1, y1, z1, width, ColorUtil.fade(hot(second), from), ColorUtil.fade(hot(second), to));
	}

	/** A stretch of a trail behind something that flies: it thins and goes out where it was drawn. */
	void trail(double x0, double y0, double z0, double x1, double y1, double z1, float width, float life, int color, int second) {
		add(0f, life, (age, u) -> {
			float out = (1f - u) * (1f - u), w = width * (1f - 0.6f * u);
			Draw3D.line(fill(), x0, y0, z0, x1, y1, z1, w * 1.6f, ColorUtil.fade(color, 0.42f * out), ColorUtil.fade(color, 0.42f * out));
			Draw3D.line(glow(), x0, y0, z0, x1, y1, z1, w * 0.6f, ColorUtil.fade(hot(second), 0.6f * out), ColorUtil.fade(hot(second), 0.6f * out));
		});
	}

	// ------------------------------------------------------------------ words

	/**
	 * A word that springs up at the point as in a comic, tilted by tilt degrees, hangs and drifts up, and goes out.
	 */
	void word(String text, double x, double y, double z, float size, float tilt, float life, int color, int second) {
		add(0f, life, (age, u) -> {
			float in = Math.min(1f, age / 0.16f);
			float grow = in < 1f ? 0.3f + 0.7f * Anim.easeOutBack(in) : 1f;
			float out = u > 0.72f ? 1f - (u - 0.72f) / 0.28f : 1f;
			// A last tremble of the blow.
			float shake = (float) Math.sin(age * 58f) * 5f * Math.max(0f, 1f - age / 0.2f);
			double angle = Math.toRadians(tilt + shake);
			float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
			Vector3f r = WorldEffectRenderer.RIGHT, v = WorldEffectRenderer.UP;
			right.set(r).mul(c).fma(s, v);
			up.set(v).mul(c).fma(-s, r);
			float h = size * grow * (0.85f + 0.15f * out);
			style.font(Fonts.bold()).size(h).basis(right, up).weight(0.09f).spacing(h * 0.015f).color(ColorUtil.lerp(second, 0xFFFFFFFF, 0.88f)).gradient(ColorUtil.lerp(color, 0xFFFFFFFF, 0.3f)).outline(0xF0101014, 0.09f)
				.extrude(0.16f, 9).extrudeColor(ColorUtil.darken(color, 0.25f)).glow(color, 0.55f * out).shadow(0).alpha(out * out).seeThrough(false);
			WorldText.draw(text, x, y + 0.22 * Anim.easeOutCubic(u), z, style);
		});
	}

	static float hash(float n) {
		double s = Math.sin(n * 127.1) * 43758.5453;
		return (float) (s - Math.floor(s));
	}
}
