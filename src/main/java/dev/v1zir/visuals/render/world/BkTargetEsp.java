package dev.v1zir.visuals.render.world;

import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * bkclient's Target ESP modes, ported as they are: Souls (glowing worms winding round the target), Circles (a dashed
 * ring of light rising and falling), Ring 2 (a ring of points bouncing up and down with a tail), Ghost Orbits (three
 * tilted orbits of fading sparks), Glass Ghosts (the same, softer and larger), Ring Band (a band of light gliding up
 * and down), Crystal Ring (crystals round it pointing at it), Cubes (cubes rising off it, tumbling) and Gravity (motes
 * held round it on springs that a hit scatters). Each sprite is one of this mod's glowing orbs, added to the scene as
 * bkclient adds its bloom sprites.
 * <p>
 * Ported from bkclient's TargetESP, TargetCubesRenderer, TargetGravityRenderer and CrystalRenderer (Copyright (c)
 * 2026 bkclient, used under its licence, see THIRD_PARTY_NOTICES.md). Changes: drawn with this mod's meshes and the
 * theme's two colours; speeds in seconds instead of per frame; Glass Ghosts and Crystal Ring without bkclient's lens
 * and light post-processing; the texture designs of its Marker mode are not included.
 */
public final class BkTargetEsp {
	private static final double TAU = Math.PI * 2;
	/** bkclient's crystal: a long double pyramid, and how bright each of its eight faces is. */
	private static final float[][] CRYSTAL = {{0f, 1.5f, 0f}, {0f, -1.5f, 0f}, {1f, 0f, 0f}, {-1f, 0f, 0f}, {0f, 0f, 1f}, {0f, 0f, -1f}};
	private static final int[][] CRYSTAL_FACES = {{0, 2, 4}, {0, 4, 3}, {0, 3, 5}, {0, 5, 2}, {1, 4, 2}, {1, 3, 4}, {1, 5, 3}, {1, 2, 5}};
	private static final float[] CRYSTAL_LIGHT = {1f, 0.8f, 0.6f, 0.9f, 0.7f, 0.5f, 0.4f, 0.6f};
	private static final byte[][] CUBE_EDGES = {
		{-1, -1, -1, 1, -1, -1}, {1, -1, -1, 1, -1, 1}, {1, -1, 1, -1, -1, 1}, {-1, -1, 1, -1, -1, -1},
		{-1, 1, -1, 1, 1, -1}, {1, 1, -1, 1, 1, 1}, {1, 1, 1, -1, 1, 1}, {-1, 1, 1, -1, 1, -1},
		{-1, -1, -1, -1, 1, -1}, {1, -1, -1, 1, 1, -1}, {1, -1, 1, 1, 1, 1}, {-1, -1, 1, -1, 1, 1}};

	private WorldEffectRenderer.Mesh glow;
	private WorldEffectRenderer.Mesh solid;
	private float fade;
	private int c1;
	private int c2;

	private final List<Cube> cubes = new ArrayList<>();
	private LivingEntity cubesOf;
	private float spawn;
	private long lastCubes;
	private final Mote[] motes = new Mote[64];
	private LivingEntity motesOf;
	private long lastMotes;
	private int lastHurt;
	private float presence;
	private final float[] axis = new float[9];

	public BkTargetEsp() {
		for (int i = 0; i < motes.length; i++) motes[i] = new Mote();
	}

	/** This frame's meshes, opacity (fade, distance and brightness together) and colours. */
	public void begin(WorldEffectRenderer.Mesh glow, WorldEffectRenderer.Mesh solid, float fade, int c1, int c2) {
		this.glow = glow;
		this.solid = solid;
		this.fade = fade;
		this.c1 = c1;
		this.c2 = c2;
	}

	public void clear() {
		cubes.clear();
		cubesOf = null;
		motesOf = null;
		presence = 0f;
		for (Mote m : motes) m.placed = false;
	}

	private int alpha(int color, float a) {
		return ColorUtil.withAlpha(color, Math.round(MathHelper.clamp(255f * a * fade, 0f, 255f)));
	}

	/** bkclient colours its sprites by their angle round the target; here that runs between the theme's two colours. */
	private int at(int degrees) {
		float f = (float) (0.5 - 0.5 * Math.cos(Math.toRadians(degrees)));
		return ColorUtil.lerp(c1, c2, f);
	}

	private void sprite(double x, double y, double z, float size, int color, float a) {
		if (a <= 0.003f) return;
		glow.orb(x, y, z, size * 0.5f, alpha(color, a));
	}

	// ------------------------------------------------------------------ Souls

	/** Worms of light, 50 degrees long with 100 degree gaps, winding round the target and up and down it. */
	public void souls(Vec3d pos, float w, float h, float t, float s) {
		float width = w * 1.5f;
		float spread = Math.max(0.5f, 1.2f - 0.5f * fade);
		double turn = t * 150.0;
		int worm = 0;
		int gap = 0;
		for (int i = 0; i < 360; i += 2) {
			if (gap > 0) {
				gap -= 2;
				continue;
			}
			if ((worm += 2) > 50) {
				gap = 100;
				worm = 0;
				continue;
			}
			float core = (0.13f + 0.005f * worm) * s;
			float halo = (0.7f + 0.005f * worm) * s;
			double a = Math.toRadians(i + turn);
			double x = pos.x + Math.sin(a) * width * spread;
			double z = pos.z + Math.cos(a) * width * spread;
			double y = pos.y + h / 1.5 + h / 3.0 * Math.sin(Math.toRadians(i / 2.0 + turn / 5.0));
			int color = at(i);
			sprite(x, y, z, halo, color, 0.05f);
			sprite(x, y, z, core, color, 1f);
		}
	}

	// ------------------------------------------------------------------ Circles

	/** A dashed ring of light round the target, turning as it rises to its top and sinks to its feet. */
	public void circles(Vec3d pos, float w, float h, float t, float s) {
		float width = w * 1.45f * s;
		float spread = Math.max(0.5f, 0.8f - 0.1f * fade);
		double moving = t * 180.0;
		float wave = (float) ((1.0 - Math.cos(Math.toRadians(moving))) / 2.0);
		double y = pos.y + h * wave;
		for (int i = 0; i < 360; i += 3) {
			if ((i / 45) % 2 == 0) continue;
			double a = Math.toRadians(i + moving);
			double x = pos.x + Math.sin(a) * width * spread;
			double z = pos.z + Math.cos(a) * width * spread;
			int color = at(i);
			sprite(x, y, z, 0.8f * s, color, 0.1f);
			sprite(x, y, z, 0.4f * s, color, 1f);
		}
	}

	// ------------------------------------------------------------------ Ring 2

	/** 138 points round the target bouncing to its top and back, each with a tail of 16 behind it. */
	public void ring2(Vec3d pos, float w, float h, float t, float s, float thickness) {
		float width = w * 0.9f * s;
		double head = Math.abs(Math.sin(t)) * h;
		double tail = Math.abs(Math.sin(t - 0.4)) * h;
		float headSize = 0.12f * s * thickness;
		float tailSize = 0.08f * s * thickness;
		int points = 138;
		int segments = 16;
		for (int i = 0; i < points; i++) {
			double a = TAU * i / points;
			double x = pos.x + Math.cos(a) * width;
			double z = pos.z + Math.sin(a) * width;
			int color = at(i * 360 / points);
			sprite(x, pos.y + head, z, headSize, color, 0.9f);
			for (int k = 1; k <= segments; k++) {
				float along = (float) k / (segments + 1);
				sprite(x, pos.y + head + (tail - head) * along, z, tailSize, color, (1f - along) * 0.6f);
			}
		}
	}

	// ------------------------------------------------------------------ Ghost Orbits, Glass Ghosts

	/** Three tilted orbits round the target's middle, a trail of 25 sparks fading along each. */
	public void ghostOrbits(Vec3d pos, float w, float h, float t, float s, float speed) {
		double radius = Math.max(0.45, w * 0.95) * s;
		float size = 0.32f * s;
		double ax = pos.x, ay = pos.y + h * 0.5 + 0.05, az = pos.z;
		for (int orbit = 0; orbit < 3; orbit++) {
			for (int i = 0; i < 25; i++) {
				double angle = 5.556 * t - 0.0833 * speed * i;
				double sn = Math.sin(angle) * radius;
				double cs = Math.cos(angle) * radius;
				float a = MathHelper.clamp(255 - i * 15, 0, 255) / 255f;
				if (a <= 0f) continue;
				int color = at(i * 360 / 25);
				switch (orbit) {
					case 0 -> sprite(ax + sn, ay + cs, az - cs, size, color, a);
					case 1 -> sprite(ax - sn, ay + sn, az - cs, size, color, a);
					default -> sprite(ax - sn, ay - sn, az + cs, size, color, a);
				}
			}
		}
	}

	/** The same three orbits with 17 sparks each, larger towards the front, in a wide soft glow and whiter cores. */
	public void glassGhosts(Vec3d pos, float w, float h, float t, float s, float speed) {
		double radius = Math.max(0.45, w * 0.95) * s;
		double ax = pos.x, ay = pos.y + h * 0.5 + 0.05, az = pos.z;
		for (int orbit = 0; orbit < 3; orbit++) {
			for (int i = 0; i < 17; i++) {
				double angle = 5.556 * t - 0.0833 * speed * i;
				double sn = Math.sin(angle) * radius;
				double cs = Math.cos(angle) * radius;
				float opacity = (255 - i * 15) / 255f;
				float size = 0.32f * s * (0.45f + 0.55f * opacity);
				double x, y, z;
				switch (orbit) {
					case 0 -> {
						x = ax + sn;
						y = ay + cs;
						z = az - cs;
					}
					case 1 -> {
						x = ax - sn;
						y = ay + sn;
						z = az - cs;
					}
					default -> {
						x = ax - sn;
						y = ay - sn;
						z = az + cs;
					}
				}
				int color = at(i * 360 / 17);
				sprite(x, y, z, size * 2.2f, color, opacity * 0.18f);
				sprite(x, y, z, size, ColorUtil.lerp(color, 0xFFFFFFFF, 0.25f * opacity), opacity);
			}
		}
	}

	// ------------------------------------------------------------------ Ring Band

	/** A band of light round the target gliding up and down it, bright at its edge and fading the way it came from. */
	public void ringBand(Vec3d pos, float w, float h, float t, float s, float fadeIn) {
		float radius = w * 0.85f * Math.max(0.35f, s);
		double duration = 2.0;
		double elapsed = t % duration;
		boolean down = elapsed > duration / 2.0;
		double progress = elapsed / (duration / 2.0);
		progress = down ? progress - 1.0 : 1.0 - progress;
		progress = MathHelper.clamp(progress, 0.0, 1.0);
		progress = progress < 0.5 ? 2.0 * progress * progress : 1.0 - Math.pow(-2.0 * progress + 2.0, 2.0) / 2.0;
		double trail = h / 2.0 * (progress > 0.5 ? 1.0 - progress : progress) * (down ? -1.0 : 1.0);
		double y0 = pos.y + h * progress;
		double y1 = y0 + trail * 1.5;
		float shown = 1f - (float) Math.pow(1f - fadeIn, 3);
		int segments = 72;
		for (int i = 0; i < segments; i++) {
			double a0 = TAU * i / segments;
			double a1 = TAU * (i + 1) / segments;
			double x0 = pos.x + Math.cos(a0) * radius, z0 = pos.z + Math.sin(a0) * radius;
			double x1 = pos.x + Math.cos(a1) * radius, z1 = pos.z + Math.sin(a1) * radius;
			int color = at(i * 360 / segments);
			int edge = alpha(color, 145f / 255f * shown);
			int far = alpha(color, 17f / 255f * shown);
			glow.vertex(x0, y0, z0, 3f, 0f, edge);
			glow.vertex(x1, y0, z1, 3f, 0f, edge);
			glow.vertex(x1, y1, z1, 3f, 0f, far);
			glow.vertex(x0, y1, z0, 3f, 0f, far);
			// The band's sharp edge.
			int line = alpha(color, 0.45f * shown);
			glow.vertex(x0, y0 - 0.01, z0, 3f, 0f, line);
			glow.vertex(x1, y0 - 0.01, z1, 3f, 0f, line);
			glow.vertex(x1, y0 + 0.01, z1, 3f, 0f, line);
			glow.vertex(x0, y0 + 0.01, z0, 3f, 0f, line);
		}
	}

	// ------------------------------------------------------------------ Crystal Ring

	/** Eighteen crystals round the target at their own heights, each pointing at its middle, in a soft glow. */
	public void crystalRing(LivingEntity target, Vec3d pos, float w, float h, float t, float s) {
		float width = w * 1.5f * s;
		float spread = 1.2f - 0.5f * fade;
		double turn = t * 40.0;
		double mx = pos.x, my = pos.y + h / 2.0, mz = pos.z;
		float size = 0.1f * s;
		for (int i = 0; i < 360; i += 20) {
			double a = Math.toRadians(i + turn);
			double x = pos.x + Math.sin(a) * width * spread;
			double z = pos.z + Math.cos(a) * width * spread;
			// bkclient's heights: the sine of the angle's number taken as radians, which scatters them.
			double y = pos.y + 0.1 + h * Math.abs(Math.sin(i));
			int color = at(i);
			crystal(x, y, z, mx - x, my - y, mz - z, size, color);
			sprite(x, y, z, s, color, 0.2f);
		}
	}

	/** bkclient's crystal at (x, y, z), its long axis along (dx, dy, dz), each face shaded on its own. */
	private void crystal(double x, double y, double z, double dx, double dy, double dz, float size, int color) {
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (length < 1e-4) return;
		float ux = (float) (dx / length), uy = (float) (dy / length), uz = (float) (dz / length);
		// Two axes across the long one.
		float px, py, pz;
		if (Math.abs(uy) < 0.9f) {
			px = uz;
			py = 0f;
			pz = -ux;
		} else {
			px = 0f;
			py = -uz;
			pz = uy;
		}
		float pl = (float) Math.sqrt(px * px + py * py + pz * pz);
		px /= pl;
		py /= pl;
		pz /= pl;
		float qx = uy * pz - uz * py, qy = uz * px - ux * pz, qz = ux * py - uy * px;
		axis[0] = px;
		axis[1] = py;
		axis[2] = pz;
		axis[3] = ux;
		axis[4] = uy;
		axis[5] = uz;
		axis[6] = qx;
		axis[7] = qy;
		axis[8] = qz;
		for (int f = 0; f < CRYSTAL_FACES.length; f++) {
			int[] face = CRYSTAL_FACES[f];
			int shaded = alpha(shade(color, CRYSTAL_LIGHT[f]), 1f);
			for (int k = 0; k < 4; k++) {
				float[] v = CRYSTAL[face[Math.min(k, 2)]];
				double vx = x + (axis[0] * v[0] + axis[3] * v[1] + axis[6] * v[2]) * size;
				double vy = y + (axis[1] * v[0] + axis[4] * v[1] + axis[7] * v[2]) * size;
				double vz = z + (axis[2] * v[0] + axis[5] * v[1] + axis[8] * v[2]) * size;
				glow.vertex(vx, vy, vz, 3f, 0f, shaded);
			}
		}
	}

	/** The colour's channels times k (bkclient's face brightness). */
	private static int shade(int argb, float k) {
		int r = Math.min(255, Math.round((argb >> 16 & 0xFF) * k));
		int g = Math.min(255, Math.round((argb >> 8 & 0xFF) * k));
		int b = Math.min(255, Math.round((argb & 0xFF) * k));
		return argb & 0xFF000000 | r << 16 | g << 8 | b;
	}

	// ------------------------------------------------------------------ Cubes

	/**
	 * Small cubes rise off the target, one every 22 ms up to 72, from a ring at its feet, tumbling, and go out over a
	 * third of a second at the top or after about half a second: faint faces, brighter edges and a soft glow.
	 */
	public void cubes(LivingEntity target, float tickDelta) {
		long now = System.currentTimeMillis();
		if (lastCubes == 0L) lastCubes = now;
		float dt = Math.min((now - lastCubes) / 1000f, 0.1f);
		lastCubes = now;
		boolean has = target != null && target.isAlive() && !target.isRemoved();
		if (has) {
			cubesOf = target;
			spawn += dt;
			ThreadLocalRandom random = ThreadLocalRandom.current();
			while (spawn >= 0.022f) {
				spawn -= 0.022f;
				if (cubes.size() >= 72) break;
				double angle = random.nextDouble() * TAU;
				cubes.add(new Cube(target, Math.cos(angle) * 0.7, 0.02 + random.nextDouble() * 0.1, Math.sin(angle) * 0.7, now, random));
			}
		} else {
			spawn = 0f;
		}
		for (int i = cubes.size() - 1; i >= 0; i--) {
			Cube cube = cubes.get(i);
			cube.update(dt, now, has ? target : null, tickDelta);
			if (cube.fading && now - cube.fadeStart >= 320L) cubes.remove(i);
		}
		for (Cube cube : cubes) {
			float a = cube.opacity(now);
			if (a <= 0.001f) continue;
			double[] at = cube.position(tickDelta);
			if (at == null) continue;
			float shrink = cube.fading ? MathHelper.lerp(MathHelper.clamp((now - cube.fadeStart) / 320f, 0f, 1f), 1f, 0.45f) : 1f;
			float half = 0.12f * shrink * 0.5f;
			cubeBasis(cube.rotX, cube.rotY, cube.rotZ);
			int color = c1;
			// Faces at a sixth of the colour, edges at seven tenths, and a soft glow round it.
			for (int f = 0; f < 3; f++) {
				for (int side = -1; side <= 1; side += 2) {
					double fx = at[0] + axis[f * 3] * half * side, fy = at[1] + axis[f * 3 + 1] * half * side, fz = at[2] + axis[f * 3 + 2] * half * side;
					int u = (f + 1) % 3;
					int v = (f + 2) % 3;
					float ux = axis[u * 3] * half, uy = axis[u * 3 + 1] * half, uz = axis[u * 3 + 2] * half;
					float vx = axis[v * 3] * half, vy = axis[v * 3 + 1] * half, vz = axis[v * 3 + 2] * half;
					int face = alpha(color, a * 0.16f);
					glow.vertex(fx - ux - vx, fy - uy - vy, fz - uz - vz, 3f, 0f, face);
					glow.vertex(fx + ux - vx, fy + uy - vy, fz + uz - vz, 3f, 0f, face);
					glow.vertex(fx + ux + vx, fy + uy + vy, fz + uz + vz, 3f, 0f, face);
					glow.vertex(fx - ux + vx, fy - uy + vy, fz - uz + vz, 3f, 0f, face);
				}
			}
			int edge = alpha(color, a * 0.7f);
			for (byte[] e : CUBE_EDGES) {
				double x0 = at[0] + (axis[0] * e[0] + axis[3] * e[1] + axis[6] * e[2]) * half;
				double y0 = at[1] + (axis[1] * e[0] + axis[4] * e[1] + axis[7] * e[2]) * half;
				double z0 = at[2] + (axis[2] * e[0] + axis[5] * e[1] + axis[8] * e[2]) * half;
				double x1 = at[0] + (axis[0] * e[3] + axis[3] * e[4] + axis[6] * e[5]) * half;
				double y1 = at[1] + (axis[1] * e[3] + axis[4] * e[4] + axis[7] * e[5]) * half;
				double z1 = at[2] + (axis[2] * e[3] + axis[5] * e[4] + axis[8] * e[5]) * half;
				Draw3D.line(glow, x0, y0, z0, x1, y1, z1, 0.008f, edge, edge);
			}
			float bloom = 0.95f * (cube.fading ? MathHelper.lerp(MathHelper.clamp((now - cube.fadeStart) / 320f, 0f, 1f), 1f, 0.55f) : 1f);
			sprite(at[0], at[1], at[2], bloom, c2, a * 0.15f);
		}
	}

	/** A cube's turn as three axes (rotations about x, then y, then z, in degrees), into axis. */
	private void cubeBasis(float rx, float ry, float rz) {
		double x = Math.toRadians(rx), y = Math.toRadians(ry), z = Math.toRadians(rz);
		float cx = (float) Math.cos(x), sx = (float) Math.sin(x);
		float cy = (float) Math.cos(y), sy = (float) Math.sin(y);
		float cz = (float) Math.cos(z), sz = (float) Math.sin(z);
		// R = Rx * Ry * Rz; its columns are where the unit axes go.
		float m00 = cy * cz, m01 = -cy * sz, m02 = sy;
		float m10 = sx * sy * cz + cx * sz, m11 = -sx * sy * sz + cx * cz, m12 = -sx * cy;
		float m20 = -cx * sy * cz + sx * sz, m21 = cx * sy * sz + sx * cz, m22 = cx * cy;
		axis[0] = m00;
		axis[1] = m10;
		axis[2] = m20;
		axis[3] = m01;
		axis[4] = m11;
		axis[5] = m21;
		axis[6] = m02;
		axis[7] = m12;
		axis[8] = m22;
	}

	private static final class Cube {
		double x, y, z;
		double worldX, worldY, worldZ;
		final long born;
		LivingEntity entity;
		boolean fading;
		long fadeStart;
		float vx, vy, vz;
		float rotX, rotY, rotZ;
		final float spinX, spinY, spinZ;

		Cube(LivingEntity entity, double x, double y, double z, long now, ThreadLocalRandom random) {
			this.entity = entity;
			this.x = x;
			this.y = y;
			this.z = z;
			this.born = now;
			rotX = random.nextFloat() * 360f;
			rotY = random.nextFloat() * 360f;
			rotZ = random.nextFloat() * 360f;
			spinX = 1.4f + random.nextFloat() * 3.4f;
			spinY = 1.4f + random.nextFloat() * 3.4f;
			spinZ = 1.4f + random.nextFloat() * 3.4f;
			vx = (float) ((random.nextDouble() - 0.5) * 0.0022);
			vy = 0.031f + random.nextFloat() * 0.02f;
			vz = (float) ((random.nextDouble() - 0.5) * 0.0022);
		}

		/** bkclient's steps are per 60th of a second. */
		void update(float dt, long now, LivingEntity current, float tickDelta) {
			float k = dt * 60f;
			rotX += spinX * k;
			rotY += spinY * k;
			rotZ += spinZ * k;
			if (fading) return;
			x += vx * k;
			y += vy * k;
			z += vz * k;
			// The same drag at any frame rate: bkclient's per-step factors raised to the steps this frame is long.
			float side = (float) Math.pow(0.992, k);
			vx *= side;
			vz *= side;
			vy *= (float) Math.pow(0.989, k);
			double top = entity != null ? Math.max(2.2, entity.getHeight() * 1.85) : 2.2;
			if (y >= top) {
				y = top;
				fade(now, tickDelta);
				return;
			}
			if (current == null || entity == null || !entity.isAlive() || entity != current || now - born >= 560L) fade(now, tickDelta);
		}

		private void fade(long now, float tickDelta) {
			if (fading) return;
			double[] at = position(tickDelta);
			if (at != null) {
				worldX = at[0];
				worldY = at[1];
				worldZ = at[2];
			}
			fadeStart = now;
			fading = true;
			entity = null;
		}

		float opacity(long now) {
			if (!fading) {
				float in = MathHelper.clamp((now - born) / 140f, 0f, 1f);
				float out = 1f - MathHelper.clamp((now - born - 440L) / 120f, 0f, 0.35f);
				return in * out;
			}
			return 1f - MathHelper.clamp((now - fadeStart) / 320f, 0f, 1f);
		}

		double[] position(float tickDelta) {
			if (!fading && entity != null) {
				return new double[]{MathHelper.lerp(tickDelta, entity.lastRenderX, entity.getX()) + x,
					MathHelper.lerp(tickDelta, entity.lastRenderY, entity.getY()) + y,
					MathHelper.lerp(tickDelta, entity.lastRenderZ, entity.getZ()) + z};
			}
			return fading ? new double[]{worldX, worldY, worldZ} : null;
		}
	}

	// ------------------------------------------------------------------ Gravity

	/**
	 * 64 motes held round the target on springs, turning with its body and drifting a little; a hard hit throws them
	 * out and up, and they spring back, trailing light while they are fast.
	 */
	public void gravity(LivingEntity target, float tickDelta, float speed, float size, float thickness) {
		long now = System.nanoTime();
		float dt = lastMotes == 0L ? 0.016f : MathHelper.clamp((now - lastMotes) / 1.0e9f, 0f, 0.05f);
		lastMotes = now;
		presence = MathHelper.clamp(presence + (target != null ? dt * 3.5f : -dt * 2.5f), 0f, 1f);
		ThreadLocalRandom random = ThreadLocalRandom.current();
		if (target != null && target != motesOf) {
			motesOf = target;
			for (Mote m : motes) m.anchor(random, target);
		}
		if (motesOf == null || presence <= 0.001f) return;
		LivingEntity t = motesOf;
		double bx = MathHelper.lerp(tickDelta, t.lastRenderX, t.getX());
		double by = MathHelper.lerp(tickDelta, t.lastRenderY, t.getY());
		double bz = MathHelper.lerp(tickDelta, t.lastRenderZ, t.getZ());
		float yaw = (float) Math.toRadians(-MathHelper.lerpAngleDegrees(tickDelta, t.lastBodyYaw, t.bodyYaw));
		float time = now / 1.0e9f * Math.max(0.1f, speed);
		if (t.hurtTime > lastHurt && t.hurtTime >= 8) {
			for (Mote m : motes) {
				if (!m.placed) continue;
				double ox = m.x - bx, oz = m.z - bz;
				double length = Math.max(0.001, Math.sqrt(ox * ox + oz * oz));
				m.vx += ox * 2.0 / length;
				m.vy += 0.6 + random.nextDouble() * 0.5;
				m.vz += oz * 2.0 / length;
			}
		}
		lastHurt = t.hurtTime;
		double cos = Math.cos(yaw), sin = Math.sin(yaw);
		int light = ColorUtil.lerp(c1, 0xFFFFFFFF, 0.25f);
		for (Mote m : motes) {
			double drift = time * m.driftSpeed + m.phase;
			double lx = (m.ax + Math.cos(drift) * 0.05) * size;
			double lz = (m.az + Math.sin(drift) * 0.05) * size;
			double ly = MathHelper.clamp(m.ay + Math.sin(drift * 0.7) * 0.04, 0.04, 1.0);
			double tx = bx + lx * cos - lz * sin;
			double ty = by + ly * t.getHeight();
			double tz = bz + lx * sin + lz * cos;
			if (!m.placed) {
				m.x = tx;
				m.y = ty;
				m.z = tz;
				m.vx = m.vy = m.vz = 0.0;
				m.placed = true;
			}
			double stiff = m.stiffness * Math.max(0.3f, speed);
			double damp = 2.0 * Math.sqrt(stiff);
			for (float left = dt; left > 0f; ) {
				float h = Math.min(left, 1f / 240f);
				left -= h;
				double ax = (tx - m.x) * stiff - m.vx * damp;
				double ay = (ty - m.y) * stiff - m.vy * damp;
				double az = (tz - m.z) * stiff - m.vz * damp;
				m.vx += ax * h;
				m.vy += ay * h;
				m.vz += az * h;
				m.x += m.vx * h;
				m.y += m.vy * h;
				m.z += m.vz * h;
			}
			if (m.y < by + 0.03) {
				m.y = by + 0.03;
				if (m.vy < 0.0) m.vy = 0.0;
			}
			float twinkle = 0.75f + 0.25f * MathHelper.sin(time * 6f + m.phase);
			float a = presence * twinkle;
			float ms = m.size * size;
			sprite(m.x, m.y, m.z, ms, light, a);
			sprite(m.x, m.y, m.z, ms * 3.2f * thickness, c1, a * 0.22f * Math.min(1.5f, thickness));
			double speedNow = Math.sqrt(m.vx * m.vx + m.vy * m.vy + m.vz * m.vz);
			if (speedNow <= 0.6) continue;
			for (int k = 1; k <= 3; k++) {
				double d = Math.min(0.35, speedNow * 0.03) * k;
				sprite(m.x - m.vx / speedNow * d, m.y - m.vy / speedNow * d, m.z - m.vz / speedNow * d,
					ms * (1f - k * 0.2f) * thickness, c2, a * (0.5f - k * 0.12f));
			}
		}
	}

	private static final class Mote {
		boolean placed;
		double x, y, z, vx, vy, vz;
		float ax, ay, az, size, phase, stiffness, driftSpeed;

		void anchor(ThreadLocalRandom random, LivingEntity target) {
			double angle = random.nextDouble() * TAU;
			double radius = target.getWidth() * (0.45 + random.nextDouble() * 0.2);
			ax = (float) (Math.cos(angle) * radius);
			az = (float) (Math.sin(angle) * radius);
			ay = 0.05f + random.nextFloat() * 0.95f;
			size = 0.07f + random.nextFloat() * 0.07f;
			phase = random.nextFloat() * 6.28f;
			stiffness = 60f + random.nextFloat() * 40f;
			driftSpeed = 0.6f + random.nextFloat() * 0.9f;
			placed = false;
		}
	}
}
