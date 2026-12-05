package dev.v1zir.visuals.render.world;

import dev.v1zir.visuals.util.Anim;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/**
 * A body that comes apart: its cells (PixelBody, in its own colours) are split into pieces, a player's into the head,
 * chest, arms and legs and anything else's into chunks, and each piece flies off on its own, tumbling, falling, bouncing
 * off the ground and the blocks it meets, and coming to rest, until it fades.
 * <p>
 * Adapted from bkclient's DismemberedBody (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): the throw, spin, gravity, bounces and friction, a tick at a time as there; here the pieces
 * are made of the body's coloured cells, lit by how they turn, and other mobs break into chunks too.
 */
public final class DeathPieces {
	private static final float TICK = 0.05f;
	private static final float GRAVITY = 0.04f;
	/** The light the pieces' faces turn to (normalised). */
	private static final float LIGHT_X = 0.37f;
	private static final float LIGHT_Y = 0.86f;
	private static final float LIGHT_Z = 0.35f;

	private final PixelBody body;
	/** The cells by piece: piece p's are order[start[p]] to order[start[p + 1] - 1]. */
	private final int[] order;
	private final int[] start;
	private final Piece[] pieces;
	private final Matrix3f turn = new Matrix3f();
	private final Quaternionf between = new Quaternionf();
	private final BlockPos.Mutable probe = new BlockPos.Mutable();
	private float pending;

	private DeathPieces(PixelBody body, int[] pieceOf, Piece[] pieces) {
		this.body = body;
		this.pieces = pieces;
		start = new int[pieces.length + 1];
		for (int piece : pieceOf) start[piece + 1]++;
		for (int p = 0; p < pieces.length; p++) start[p + 1] += start[p];
		order = new int[pieceOf.length];
		int[] next = java.util.Arrays.copyOf(start, pieces.length);
		for (int i = 0; i < pieceOf.length; i++) order[next[pieceOf[i]]++] = i;
	}

	/**
	 * Breaks the body that died with its feet at (x, y, z), facing yaw (degrees); player says it has a player's
	 * build. force scales the throw.
	 */
	public static DeathPieces of(PixelBody body, double x, double y, double z, float yaw, boolean player, float force) {
		int n = body.count;
		float[] c = body.cells;
		double rad = Math.toRadians(yaw);
		// Facing yaw, ahead is (-sin, cos) and the right hand side (-cos, -sin).
		float rightX = (float) -Math.cos(rad), rightZ = (float) -Math.sin(rad);
		float aheadX = (float) -Math.sin(rad), aheadZ = (float) Math.cos(rad);
		float height = Math.max(0.2f, body.height);
		int[] raw = new int[n];
		for (int i = 0; i < n; i++) {
			int o = i * PixelBody.STRIDE;
			float side = c[o] * rightX + c[o + 2] * rightZ;
			float ahead = c[o] * aheadX + c[o + 2] * aheadZ;
			float up = c[o + 1] / height;
			raw[i] = player ? limb(side / height, up) : chunk(side, ahead, up);
		}
		// Only the pieces that got cells.
		int[] index = new int[16];
		java.util.Arrays.fill(index, -1);
		int count = 0;
		for (int i = 0; i < n; i++) if (index[raw[i]] < 0) index[raw[i]] = count++;
		int[] pieceOf = new int[n];
		float[] sum = new float[count * 4];
		for (int i = 0; i < n; i++) {
			int p = index[raw[i]];
			pieceOf[i] = p;
			int o = i * PixelBody.STRIDE;
			sum[p * 4] += c[o];
			sum[p * 4 + 1] += c[o + 1];
			sum[p * 4 + 2] += c[o + 2];
			sum[p * 4 + 3]++;
		}
		Piece[] pieces = new Piece[count];
		for (int p = 0; p < count; p++) {
			float k = 1f / Math.max(1f, sum[p * 4 + 3]);
			pieces[p] = new Piece(sum[p * 4] * k, sum[p * 4 + 1] * k, sum[p * 4 + 2] * k);
		}
		// Each piece's size, for its collisions: about as far as its cells reach, within bkclient's 0.12 to 0.24.
		for (int i = 0; i < n; i++) {
			Piece piece = pieces[pieceOf[i]];
			int o = i * PixelBody.STRIDE;
			float dx = c[o] - piece.cx, dy = c[o + 1] - piece.cy, dz = c[o + 2] - piece.cz;
			piece.radius = Math.max(piece.radius, (float) Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.55f);
		}
		// The middle the pieces fly out from: the chest's for a player, the whole body's for the rest.
		float mx = 0f, mz = 0f;
		if (player && index[1] >= 0) {
			mx = pieces[index[1]].cx;
			mz = pieces[index[1]].cz;
		}
		ThreadLocalRandom random = ThreadLocalRandom.current();
		float scale = height / 1.8f;
		for (int p = 0; p < count; p++) {
			Piece piece = pieces[p];
			piece.radius = MathHelper.clamp(piece.radius, 0.12f * scale, 0.24f * scale);
			piece.x = piece.lastX = x + piece.cx;
			piece.y = piece.lastY = y + piece.cy;
			piece.z = piece.lastZ = z + piece.cz;
			double ox = piece.cx - mx, oz = piece.cz - mz;
			double flat = Math.sqrt(ox * ox + oz * oz);
			if (flat < 1e-3) {
				double angle = random.nextDouble() * Math.PI * 2.0;
				ox = Math.cos(angle);
				oz = Math.sin(angle);
			} else {
				ox /= flat;
				oz /= flat;
			}
			double out = force * (0.12 + random.nextDouble() * 0.12);
			boolean head = player && p == index[0];
			double up = force * (0.22 + random.nextDouble() * 0.16) + (head ? force * 0.08 : 0.0);
			piece.vx = ox * out + (random.nextDouble() - 0.5) * 0.06 * force;
			piece.vy = up;
			piece.vz = oz * out + (random.nextDouble() - 0.5) * 0.06 * force;
			float spin = force * 0.45f;
			piece.spin.set((random.nextFloat() - 0.5f) * 2f * spin, (random.nextFloat() - 0.5f) * 2f * spin, (random.nextFloat() - 0.5f) * 2f * spin);
		}
		return new DeathPieces(body, pieceOf, pieces);
	}

	/** A player's limbs, by where the cell is across the body (in body heights) and how high up. */
	private static int limb(float side, float up) {
		if (up >= 0.75f) return 0;
		if (up >= 0.375f) {
			if (side >= 0.125f) return 2;
			if (side <= -0.125f) return 3;
			return 1;
		}
		return side >= 0f ? 4 : 5;
	}

	/** Anything else: twelve chunks, two across, three up and two deep. */
	private static int chunk(float side, float ahead, float up) {
		int across = side >= 0f ? 0 : 1;
		int level = up < 0.33f ? 0 : up < 0.66f ? 1 : 2;
		int deep = ahead >= 0f ? 0 : 1;
		return across + level * 2 + deep * 6;
	}

	/** Moves the pieces on by dt seconds, a tick at a time. */
	public void advance(float dt) {
		ClientWorld world = MinecraftClient.getInstance().world;
		if (world == null) return;
		pending += Math.min(dt, 0.25f);
		while (pending >= TICK) {
			pending -= TICK;
			for (Piece piece : pieces) tick(piece, world);
		}
	}

	private void tick(Piece p, ClientWorld world) {
		p.lastX = p.x;
		p.lastY = p.y;
		p.lastZ = p.z;
		p.lastRotation.set(p.rotation);
		p.vy -= GRAVITY;
		p.vx *= 0.98;
		p.vy *= 0.98;
		p.vz *= 0.98;
		double x = p.x, y = p.y, z = p.z;
		double ny = y + p.vy;
		if (p.vy <= 0.0) {
			double top = solidTop(world, x, ny - p.radius, z);
			if (!Double.isNaN(top)) {
				ny = top + p.radius;
				if (p.vy < -0.12) {
					p.vy = -p.vy * 0.3;
					p.grounded = false;
				} else {
					p.vy = 0.0;
					p.grounded = true;
				}
				p.spin.mul(0.6f);
			} else {
				p.grounded = false;
			}
		} else if (solid(world, x, ny + p.radius, z)) {
			ny = y;
			p.vy = -p.vy * 0.2;
		}
		y = ny;
		double nx = x + p.vx;
		if (solid(world, nx + Math.copySign(p.radius, p.vx), y, z)) {
			p.vx = -p.vx * 0.35;
			nx = x;
			p.spin.mul(0.7f);
		}
		x = nx;
		double nz = z + p.vz;
		if (solid(world, x, y, nz + Math.copySign(p.radius, p.vz))) {
			p.vz = -p.vz * 0.35;
			nz = z;
			p.spin.mul(0.7f);
		}
		z = nz;
		if (p.grounded) {
			p.vx *= 0.6;
			p.vz *= 0.6;
			p.spin.mul(0.7f);
		} else {
			p.spin.mul(0.98f);
		}
		p.x = x;
		p.y = y;
		p.z = z;
		float magnitude = p.spin.length();
		if (magnitude > 1e-4f) {
			between.rotationAxis(magnitude, p.spin.x / magnitude, p.spin.y / magnitude, p.spin.z / magnitude);
			p.rotation.premul(between).normalize();
		}
	}

	/** The top of the block's collision box at (x, y, z), or NaN where there is none. */
	private double solidTop(ClientWorld world, double x, double y, double z) {
		probe.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
		BlockState state = world.getBlockState(probe);
		if (state.isAir()) return Double.NaN;
		VoxelShape shape = state.getCollisionShape(world, probe);
		if (shape.isEmpty()) return Double.NaN;
		double lx = x - probe.getX(), ly = y - probe.getY(), lz = z - probe.getZ();
		for (Box box : shape.getBoundingBoxes()) {
			if (box.contains(lx, ly, lz)) return probe.getY() + box.maxY;
		}
		return Double.NaN;
	}

	private boolean solid(ClientWorld world, double x, double y, double z) {
		return !Double.isNaN(solidTop(world, x, y, z));
	}

	/**
	 * Draws the pieces where they are this frame, their cells in their own colours lit by how they face, the faces
	 * turned away from the camera left out; alpha fades them.
	 */
	public void draw(WorldEffectRenderer.Mesh fill, float alpha) {
		if (alpha <= 0.004f) return;
		float t = pending / TICK;
		float[] c = body.cells;
		int[] colors = body.colors;
		int a = Math.round(255f * Anim.clamp01(alpha));
		for (int p = 0; p < pieces.length; p++) {
			Piece piece = pieces[p];
			double px = MathHelper.lerp(t, piece.lastX, piece.x);
			double py = MathHelper.lerp(t, piece.lastY, piece.y);
			double pz = MathHelper.lerp(t, piece.lastZ, piece.z);
			piece.lastRotation.slerp(piece.rotation, t, between);
			turn.set(between);
			float camX = (float) (WorldEffectRenderer.camX - px), camY = (float) (WorldEffectRenderer.camY - py), camZ = (float) (WorldEffectRenderer.camZ - pz);
			for (int k = start[p]; k < start[p + 1]; k++) {
				int i = order[k];
				int o = i * PixelBody.STRIDE;
				float nx = rx(c[o + 9], c[o + 10], c[o + 11]), ny = ry(c[o + 9], c[o + 10], c[o + 11]), nz = rz(c[o + 9], c[o + 10], c[o + 11]);
				float lx = c[o] - piece.cx, ly = c[o + 1] - piece.cy, lz = c[o + 2] - piece.cz;
				float x = rx(lx, ly, lz), y = ry(lx, ly, lz), z = rz(lx, ly, lz);
				// Turned away from the camera: hidden behind the piece's own front.
				if ((camX - x) * nx + (camY - y) * ny + (camZ - z) * nz <= 0f) continue;
				float lit = 0.55f + 0.45f * Math.max(0f, nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z);
				int own = body.textured ? colors[i] : 0xFFE6E8EE;
				int r = Math.min(255, Math.round((own >> 16 & 0xFF) * lit));
				int g = Math.min(255, Math.round((own >> 8 & 0xFF) * lit));
				int b = Math.min(255, Math.round((own & 0xFF) * lit));
				int argb = a << 24 | r << 16 | g << 8 | b;
				float ax = rx(c[o + 3], c[o + 4], c[o + 5]), ay = ry(c[o + 3], c[o + 4], c[o + 5]), az = rz(c[o + 3], c[o + 4], c[o + 5]);
				float bx = rx(c[o + 6], c[o + 7], c[o + 8]), by = ry(c[o + 6], c[o + 7], c[o + 8]), bz = rz(c[o + 6], c[o + 7], c[o + 8]);
				double cx = px + x, cy = py + y, cz = pz + z;
				fill.vertex(cx - ax - bx, cy - ay - by, cz - az - bz, 3f, 0f, argb);
				fill.vertex(cx + ax - bx, cy + ay - by, cz + az - bz, 3f, 0f, argb);
				fill.vertex(cx + ax + bx, cy + ay + by, cz + az + bz, 3f, 0f, argb);
				fill.vertex(cx - ax + bx, cy - ay + by, cz - az + bz, 3f, 0f, argb);
			}
		}
	}

	// The piece's turn applied to a vector (JOML's mXY is column X, row Y).
	private float rx(float x, float y, float z) {
		return turn.m00 * x + turn.m10 * y + turn.m20 * z;
	}

	private float ry(float x, float y, float z) {
		return turn.m01 * x + turn.m11 * y + turn.m21 * z;
	}

	private float rz(float x, float y, float z) {
		return turn.m02 * x + turn.m12 * y + turn.m22 * z;
	}

	private static final class Piece {
		/** The middle of its cells, from the body's feet. */
		final float cx, cy, cz;
		float radius;
		double x, y, z, lastX, lastY, lastZ;
		double vx, vy, vz;
		final Quaternionf rotation = new Quaternionf();
		final Quaternionf lastRotation = new Quaternionf();
		/** Radians a tick about each axis. */
		final Vector3f spin = new Vector3f();
		boolean grounded;

		Piece(float cx, float cy, float cz) {
			this.cx = cx;
			this.cy = cy;
			this.cz = cz;
		}
	}
}
