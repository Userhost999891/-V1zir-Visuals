package dev.v1zir.visuals.render.world;

import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ThreadLocalRandom;

/**
 * A body turned to glowing motes where it stood, each starting at one of its cells and keeping a little of that
 * cell's colour. Scatter lets them drift apart and go out one by one; Gravity throws them up to fall, bounce off the
 * blocks they meet and go out. Without a body to start from they fill its shape: a head, a chest, two arms and two
 * legs.
 * <p>
 * Adapted from bkclient's BodyDissolveParticles (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): the number of motes, the drift, the throw, gravity, the bounces and the lifetimes, here in
 * blocks per second; the motes starting from the body's own cells and colours are this mod's.
 */
public final class DeathMotes {
	/** As many as bkclient's: 25 for the head, 62 for the chest, 31 per arm and 41 per leg. */
	public static final int COUNT = 231;
	/** Floats per mote: position, velocity, gravity (blocks per second squared, 0 for none), life (seconds), size. */
	private static final int STRIDE = 9;
	/** bkclient's speeds and damping are per frame at 60 frames a second. */
	private static final float FPS = 60f;
	private static final float SUBSTEP = 1f / 60f;

	private final float[] m = new float[COUNT * STRIDE];
	private final int[] colors = new int[COUNT];
	private final boolean gravity;
	private final float damping;
	private final Long2ByteOpenHashMap blocked = new Long2ByteOpenHashMap();
	private final BlockPos.Mutable probe = new BlockPos.Mutable();
	private float age;

	private DeathMotes(boolean gravity) {
		this.gravity = gravity;
		// Per second: 0.999 a frame with gravity, 0.995 without.
		this.damping = (float) Math.pow(gravity ? 0.999 : 0.995, FPS);
		blocked.defaultReturnValue((byte) -1);
	}

	/**
	 * Motes for a body that died at (x, y, z), facing yaw (degrees), from its cells when there are some; tint is the
	 * effect's colour, two of them by height.
	 */
	public static DeathMotes of(@Nullable PixelBody body, double x, double y, double z, float width, float height, float yaw,
								boolean gravity, int tint, int tint2) {
		DeathMotes motes = new DeathMotes(gravity);
		ThreadLocalRandom random = ThreadLocalRandom.current();
		if (body != null && body.count > 0) {
			for (int i = 0; i < COUNT; i++) {
				int cell = random.nextInt(body.count);
				int o = cell * PixelBody.STRIDE;
				float up = body.cells[o + 13];
				int own = body.textured ? body.colors[cell] : 0xFFFFFFFF;
				motes.add(i, x + body.cells[o], y + body.cells[o + 1], z + body.cells[o + 2],
					ColorUtil.lerp(ColorUtil.lerp(tint, tint2, up), own, 0.4f), random);
			}
		} else {
			motes.shape(x, y, z, width, height, yaw, tint, tint2, random);
		}
		return motes;
	}

	/** bkclient's layout of a body: a ball for the head, a box for the chest, a column for each arm and leg. */
	private void shape(double x, double y, double z, float width, float height, float yaw, int tint, int tint2, ThreadLocalRandom random) {
		double turn = Math.toRadians(-yaw + 90.0);
		double cos = Math.cos(turn);
		double sin = Math.sin(turn);
		int i = 0;
		for (int n = 0; n < 25; n++) {
			double azimuth = random.nextDouble() * Math.PI * 2.0;
			double polar = Math.acos(2.0 * random.nextDouble() - 1.0);
			double radius = width * 0.4 * Math.cbrt(random.nextDouble());
			add(i++, x + radius * Math.sin(polar) * Math.cos(azimuth), y + height - 0.2 + radius * Math.sin(polar) * Math.sin(azimuth),
				z + radius * Math.cos(polar), tint2, random);
		}
		for (int n = 0; n < 62; n++) {
			double across = (random.nextDouble() - 0.5) * width * 0.8;
			double deep = (random.nextDouble() - 0.5) * width * 0.4;
			add(i++, x + across * cos - deep * sin, y + height * (0.4 + random.nextDouble() * 0.45), z + across * sin + deep * cos,
				ColorUtil.lerp(tint, tint2, 0.6f), random);
		}
		for (int side = -1; side <= 1; side += 2) {
			double sx = x + Math.sin(turn) * width * 0.5 * side;
			double sz = z + Math.cos(turn) * width * 0.5 * side;
			for (int n = 0; n < 31; n++) {
				add(i++, sx + (random.nextDouble() - 0.5) * width * 0.3, y + height * 0.75 - random.nextDouble() * height * 0.4,
					sz + (random.nextDouble() - 0.5) * width * 0.3, ColorUtil.lerp(tint, tint2, 0.55f), random);
			}
			double hx = x + Math.sin(turn) * width * 0.15 * side;
			double hz = z + Math.cos(turn) * width * 0.15 * side;
			for (int n = 0; n < 41; n++) {
				add(i++, hx + (random.nextDouble() - 0.5) * width * 0.3, y + height * 0.4 - random.nextDouble() * height * 0.45,
					hz + (random.nextDouble() - 0.5) * width * 0.3, tint, random);
			}
		}
	}

	private void add(int i, double x, double y, double z, int color, ThreadLocalRandom random) {
		int o = i * STRIDE;
		m[o] = (float) x;
		m[o + 1] = (float) y;
		m[o + 2] = (float) z;
		float spread = gravity ? 0.04f : 0.03f;
		m[o + 3] = (random.nextFloat() - 0.5f) * spread * FPS;
		m[o + 4] = gravity ? (0.025f + random.nextFloat() * 0.035f) * FPS : (random.nextFloat() - 0.5f) * 0.03f * FPS;
		m[o + 5] = (random.nextFloat() - 0.5f) * spread * FPS;
		m[o + 6] = gravity ? (0.005f + random.nextFloat() * 0.005f) * FPS * FPS : 0f;
		m[o + 7] = 1.5f + random.nextFloat() * 1.5f;
		m[o + 8] = 0.8f + random.nextFloat() * 0.4f;
		colors[i] = color;
	}

	/** Moves the motes on by dt seconds, in steps of a frame at 60 fps as bkclient's do. */
	public void advance(float dt) {
		ClientWorld world = MinecraftClient.getInstance().world;
		blocked.clear();
		float left = Math.min(dt, 0.1f);
		while (left > 1e-5f) {
			float step = Math.min(SUBSTEP, left);
			left -= step;
			age += step;
			float keep = (float) Math.pow(damping, step);
			for (int o = 0; o < m.length; o += STRIDE) {
				if (age >= m[o + 7]) continue;
				m[o + 4] -= m[o + 6] * step;
				m[o + 3] *= keep;
				m[o + 4] *= keep;
				m[o + 5] *= keep;
				float x = m[o], y = m[o + 1], z = m[o + 2];
				float nx = x + m[o + 3] * step;
				float ny = y + m[o + 4] * step;
				float nz = z + m[o + 5] * step;
				if (gravity && world != null) {
					// A block in the way sends it back at half the speed, one axis at a time.
					if (blocked(world, x, ny - 0.05f, z)) {
						m[o + 4] *= -0.5f;
						ny = y;
					}
					if (blocked(world, nx, y, z)) {
						m[o + 3] *= -0.5f;
						nx = x;
					}
					if (blocked(world, x, y, nz)) {
						m[o + 5] *= -0.5f;
						nz = z;
					}
				}
				m[o] = nx;
				m[o + 1] = ny;
				m[o + 2] = nz;
			}
		}
	}

	private boolean blocked(ClientWorld world, float x, float y, float z) {
		probe.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
		long key = probe.asLong();
		byte known = blocked.get(key);
		if (known >= 0) return known != 0;
		boolean solid = !world.getBlockState(probe).getCollisionShape(world, probe).isEmpty();
		blocked.put(key, solid ? (byte) 1 : 0);
		return solid;
	}

	/** Whether any mote is still alight. */
	public boolean alive() {
		for (int o = 7; o < m.length; o += STRIDE) {
			if (age < m[o]) return true;
		}
		return false;
	}

	/** Each mote: a small bright core in a wide faint glow, going out over its life; fade dims them all. */
	public void draw(WorldEffectRenderer.Mesh glow, float size, float fade) {
		if (fade <= 0.004f) return;
		for (int i = 0; i < COUNT; i++) {
			int o = i * STRIDE;
			float life = m[o + 7];
			if (age >= life) continue;
			float left = (1f - age / life) * fade;
			// Lit at once, but not in the very first frame's flash of all of them together.
			left *= Anim.clamp01(age / 0.08f);
			if (left <= 0.004f) continue;
			float s = m[o + 8] * size;
			int color = colors[i];
			glow.orb(m[o], m[o + 1], m[o + 2], 0.25f * s, ColorUtil.fade(color, 0.15f * left));
			glow.orb(m[o], m[o + 1], m[o + 2], 0.05f * s, ColorUtil.fade(ColorUtil.lerp(color, 0xFFFFFFFF, 0.35f), 0.9f * left));
		}
	}
}
