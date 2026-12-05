package dev.v1zir.visuals.render.winter;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Where the ground is under the leaves: the top of the highest block of a column that is neither air nor leaves. The
 * server does not send the client that height map (it stays empty there, every column at the bottom of the world),
 * so it is worked out here, once for each chunk the first time it is asked for, and the game keeps it up to date as
 * blocks change from then on. Winter's snow falls through the leaves to it and lies on it under the trees.
 */
public final class Canopy {
	private static final Set<Heightmap.Type> TYPES = EnumSet.of(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES);
	/** The chunks whose height map is worked out (a chunk sent again is worked out again: forget(chunk)). */
	private static final Map<WorldChunk, Boolean> READY = new WeakHashMap<>();

	private Canopy() {
	}

	/** A chunk loaded (or sent again): its height map is worked out anew the next time it is asked for. */
	public static void forget(WorldChunk chunk) {
		READY.remove(chunk);
	}

	/** The first free Y above the ground of a column under any leaves, in a loaded chunk; the world's bottom if not loaded. */
	public static int groundTop(ClientWorld world, int x, int z) {
		int cx = x >> 4;
		int cz = z >> 4;
		if (!world.isChunkLoaded(cx, cz)) return world.getBottomY();
		return groundTop(world.getChunk(cx, cz), x, z);
	}

	public static int groundTop(WorldChunk chunk, int x, int z) {
		if (READY.put(chunk, Boolean.TRUE) == null) Heightmap.populateHeightmaps(chunk, TYPES);
		return chunk.sampleHeightmap(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
	}
}
