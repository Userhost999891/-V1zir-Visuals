package dev.v1zir.visuals.render.winter;

import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;
import org.jetbrains.annotations.Nullable;

import java.util.BitSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * How far down snow falls in each column of a chunk: to the first block it cannot pass. Leaves catch some of it and let
 * the rest through to the ground under them; fences, panes, signs, plants and the like let it by. Worked out on the render
 * thread when a chunk arrives and kept up as blocks change; the threads that build chunks only read it.
 */
final class SnowColumns {
	private static final ConcurrentHashMap<Long, SnowColumns> CHUNKS = new ConcurrentHashMap<>();
	private static final BlockPos.Mutable AT = new BlockPos.Mutable();

	/** The first free Y above what stops the snow, leaves included, by x + z * 16. */
	private final int[] open = new int[256];
	/** The same with the leaves passed: where the ground under a tree is. */
	private final int[] ground = new int[256];
	/** The chunk's sections with something under the open sky, counted from the bottom of the world. */
	final BitSet sections = new BitSet();
	/** Whether the server sent the chunk's height map; some send none, and every column then seems to be empty. */
	private boolean mapped;

	private SnowColumns() {
	}

	/** A chunk's columns, null while they are not worked out; any thread. */
	@Nullable
	static SnowColumns of(int chunkX, int chunkZ) {
		return CHUNKS.get(ChunkPos.toLong(chunkX, chunkZ));
	}

	int open(int x, int z) {
		return open[x & 15 | (z & 15) << 4];
	}

	int ground(int x, int z) {
		return ground[x & 15 | (z & 15) << 4];
	}

	/** The columns of a loaded chunk, worked out now if they are not yet; null for a chunk that is not loaded. Render thread. */
	@Nullable
	static SnowColumns get(ClientWorld world, int chunkX, int chunkZ) {
		SnowColumns known = of(chunkX, chunkZ);
		if (known != null) return known;
		return world.getChunkManager().isChunkLoaded(chunkX, chunkZ) ? make(world.getChunk(chunkX, chunkZ)) : null;
	}

	/** The first free Y above the ground of a column (under any leaves); the bottom of the world while it is not loaded. */
	static int groundTop(ClientWorld world, int x, int z) {
		SnowColumns columns = get(world, x >> 4, z >> 4);
		return columns == null ? world.getBottomY() : columns.ground(x, z);
	}

	/** Works out a chunk that arrived (or arrived again). */
	static SnowColumns make(WorldChunk chunk) {
		SnowColumns columns = new SnowColumns();
		for (int i = 0; i < 256 && !columns.mapped; i++) {
			columns.mapped = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, i & 15, i >> 4) >= chunk.getBottomY();
		}
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) columns.fall(chunk, x, z);
		}
		CHUNKS.put(chunk.getPos().toLong(), columns);
		return columns;
	}

	/** Lets the snow fall down one column. */
	private void fall(WorldChunk chunk, int x, int z) {
		int bottom = chunk.getBottomY();
		// The highest section with blocks counts from the bottom of the world (-1: there is none).
		int from = mapped ? chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, x, z)
			: bottom + chunk.getHighestNonEmptySection() * 16 + 15;
		int leaves = Integer.MIN_VALUE;
		boolean tree = false;
		int y = from;
		for (; y >= bottom; y--) {
			BlockState state = chunk.getBlockState(AT.set(x, y, z));
			if (state.isAir()) continue;
			SnowShape shape = SnowShape.of(state);
			if (shape.leaves) {
				if (leaves == Integer.MIN_VALUE) leaves = y + 1;
				tree |= !state.getOrEmpty(LeavesBlock.PERSISTENT).orElse(true);
			} else if (shape.closed && !(tree && state.isIn(BlockTags.LOGS))) {
				// The wind carries the snow in under the branches of a grown tree; anything else keeps it off.
				break;
			}
		}
		int i = x | z << 4;
		ground[i] = y + 1;
		open[i] = leaves == Integer.MIN_VALUE ? y + 1 : leaves;
		if (from >= bottom) sections.set(Math.max(0, y - bottom) >> 4, (from - bottom >> 4) + 1);
	}

	/**
	 * A block changed: its column is worked out again. Returns the heights of the blocks the snow lay on and lies on now
	 * (on the leaves before and after, on the ground before and after), null when nothing moved.
	 */
	static int @Nullable [] changed(WorldChunk chunk, BlockPos pos) {
		SnowColumns columns = CHUNKS.get(chunk.getPos().toLong());
		if (columns == null) return null;
		int x = pos.getX() & 15;
		int z = pos.getZ() & 15;
		int i = x | z << 4;
		int wasOpen = columns.open[i];
		int wasGround = columns.ground[i];
		columns.fall(chunk, x, z);
		if (columns.open[i] == wasOpen && columns.ground[i] == wasGround) return null;
		return new int[] {wasOpen - 1, columns.open[i] - 1, wasGround - 1, columns.ground[i] - 1};
	}

	static void forget(ChunkPos pos) {
		CHUNKS.remove(pos.toLong());
	}

	static void clear() {
		CHUNKS.clear();
	}
}
