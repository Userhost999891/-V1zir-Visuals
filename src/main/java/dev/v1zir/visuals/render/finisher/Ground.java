package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.LightType;

/** What the finishers ask of the world: where the ground is and how light it is. */
final class Ground {
	private static final BlockPos.Mutable AT = new BlockPos.Mutable();

	private Ground() {
	}

	/** The top of the collision box that holds the point, or NaN where there is none. */
	static double top(ClientWorld world, BlockPos.Mutable at, double x, double y, double z) {
		at.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
		BlockState state = world.getBlockState(at);
		if (state.isAir()) return Double.NaN;
		VoxelShape shape = state.getCollisionShape(world, at);
		if (shape.isEmpty()) return Double.NaN;
		double lx = x - at.getX(), ly = y - at.getY(), lz = z - at.getZ();
		double top = Double.NaN;
		for (Box box : shape.getBoundingBoxes()) {
			if (lx >= box.minX && lx <= box.maxX && ly >= box.minY && ly <= box.maxY && lz >= box.minZ && lz <= box.maxZ && !(top >= at.getY() + box.maxY)) {
				top = at.getY() + box.maxY;
			}
		}
		return top;
	}

	/** Whether the point is inside something solid. */
	static boolean solid(double x, double y, double z) {
		ClientWorld world = V1zir.mc().world;
		return world != null && !Double.isNaN(top(world, AT, x, y, z));
	}

	/** The surface at or below the point, looking down at most depth blocks; fallback where there is none. */
	static double below(double x, double y, double z, double depth, double fallback) {
		ClientWorld world = V1zir.mc().world;
		if (world == null) return fallback;
		int from = MathHelper.floor(y);
		int bx = MathHelper.floor(x), bz = MathHelper.floor(z);
		double lx = x - bx, lz = z - bz;
		for (int by = from; by >= from - depth; by--) {
			AT.set(bx, by, bz);
			BlockState state = world.getBlockState(AT);
			if (state.isAir()) continue;
			VoxelShape shape = state.getCollisionShape(world, AT);
			if (shape.isEmpty()) continue;
			double best = Double.NaN;
			for (Box box : shape.getBoundingBoxes()) {
				if (lx < box.minX || lx > box.maxX || lz < box.minZ || lz > box.maxZ || by + box.maxY > y + 0.05) continue;
				if (!(best >= by + box.maxY)) best = by + box.maxY;
			}
			if (!Double.isNaN(best)) return best;
		}
		return fallback;
	}

	/** The colour a map would give the block at the point, or fallback where there is none. */
	static int color(double x, double y, double z, int fallback) {
		ClientWorld world = V1zir.mc().world;
		if (world == null) return fallback;
		AT.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
		int rgb = world.getBlockState(AT).getMapColor(world, AT).color;
		return rgb == 0 ? fallback : 0xFF000000 | rgb;
	}

	/** Colours for crumbs of the ground at the point: what it is covered with, what is under that, and a darker one. */
	static int[] crumbs(double x, double floor, double z) {
		int top = color(x, floor - 0.1, z, 0xFF8A6B4A), under = color(x, floor - 1.1, z, top);
		return new int[]{under, ColorUtil.darken(under, 0.22f), top, ColorUtil.darken(top, 0.18f)};
	}

	/** A colour as the light at the point shows it (dust in the dark is dark). */
	static int shade(double x, double y, double z, int argb) {
		ClientWorld world = V1zir.mc().world;
		if (world == null) return argb;
		AT.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
		int light = Math.max(world.getLightLevel(LightType.BLOCK, AT), world.getLightLevel(LightType.SKY, AT) - world.getAmbientDarkness());
		float bright = 0.12f + 0.88f * Math.clamp(light / 15f, 0f, 1f);
		return ColorUtil.darken(argb, 1f - bright);
	}

	/** The light at the point as the game packs it, with at least own block light. */
	static int light(double x, double y, double z, int own) {
		ClientWorld world = V1zir.mc().world;
		if (world == null) return LightmapTextureManager.MAX_LIGHT_COORDINATE;
		AT.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
		return LightmapTextureManager.pack(Math.max(own, world.getLightLevel(LightType.BLOCK, AT)), world.getLightLevel(LightType.SKY, AT));
	}
}
