package dev.v1zir.visuals.render.winter;

import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadTransform;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkRendererRegion;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.Arrays;
import java.util.function.Predicate;

/**
 * Builds the snow lying on a block into the mesh of the chunk that is being built, one mesher for each thread that builds
 * chunks. The snow is one skin over the world: where four blocks meet, all of them work out the same height, light and
 * shade for the corner from what is round it, so the skin has no seams; it swells and sinks gently from block to block,
 * rounds off and hangs over open edges, drifts up against walls, thins out beside what stays bare, and runs down steps of
 * natural ground, so a hillside is white and not striped.
 */
final class SnowMesher {
	/** The texture runs over this many blocks. */
	private static final int TEXTURE_BLOCKS = 4;

	private static final ThreadLocal<SnowMesher> THREAD = ThreadLocal.withInitial(SnowMesher::new);
	/** A section of 16 with the columns round it. */
	private static final int SPAN = 18;

	// What is at a corner or an edge of the snow, seen from its own height.
	/** More snow, at the same height. */
	private static final int LEVEL = 0;
	/** Something the snow ends against. */
	private static final int WALL = 1;
	/** Nothing: the block ends there. */
	private static final int OPEN = 2;
	/** Ground without snow (under a roof, round a fire). */
	private static final int BARE = 3;
	/** Thin snow (under rails). */
	private static final int THIN = 4;

	/** Tops this close in height are one surface. */
	private static final float SAME = 0.11f;
	/** How far the snow hangs over an open edge. */
	private static final float OVERHANG = 0.035f;
	/** The height of the snow at an open edge and beside bare ground, of its depth. */
	private static final float EDGE = 0.58f;
	private static final float BARE_EDGE = 0.3f;
	/** How wide the rounding towards an edge is. */
	private static final float ROUND = 0.26f;
	/** How high the snow drifts up a wall. */
	private static final float DRIFT = 0.055f;
	/** The snow under rails and round pressure plates. */
	private static final float THIN_HEIGHT = 0.03f;

	// The bank of snow down a step of natural ground: how far out and how far down it is in its middle and at its foot, and
	// how far below the top it is at the edge itself, by how many of the blocks round the corner are up there.
	private static final float BANK_OUT = 0.17f;
	private static final float BANK_DOWN = 0.52f;
	private static final float FOOT_OUT = 0.44f;
	private static final float[] SHOULDER = {0f, 0.15f, 0.08f, 0.02f};
	/** How far a bank stands out round an outer corner, of what it does along its sides. */
	private static final float ROUND_CORNER = 0.75f;

	/** The gentle swell of the snow (-1 to 1) and how the light falls on it (-1 to 1), repeating after 64 blocks. */
	private static final int WAVES = 64;
	private static final float[] SWELL = new float[WAVES * WAVES];
	private static final float[] SLOPE = new float[WAVES * WAVES];
	/** How far the snow hangs down over an edge, different at every corner. */
	private static final float[] LIP = new float[WAVES * WAVES];

	static {
		int[][] waves = {{2, 1}, {-1, 3}, {5, 3}, {-4, 7}, {9, -2}, {3, -11}, {13, 6}, {-8, 14}};
		java.util.Random random = new java.util.Random(7);
		double[] phases = random.doubles(waves.length).map(p -> p * Math.PI * 2).toArray();
		float highest = 0f;
		float steepest = 0f;
		for (int i = 0; i < SWELL.length; i++) {
			double height = 0;
			double slope = 0;
			for (int w = 0; w < waves.length; w++) {
				double length = Math.hypot(waves[w][0], waves[w][1]);
				double angle = Math.PI * 2 * (waves[w][0] * (i % WAVES) + waves[w][1] * (i / WAVES)) / WAVES + phases[w];
				double amount = Math.pow(length, -0.7);
				height += Math.sin(angle) * amount;
				// Lit from the south-east.
				slope -= Math.cos(angle) * amount * (waves[w][0] * 0.8 + waves[w][1] * 0.6);
			}
			SWELL[i] = (float) height;
			SLOPE[i] = (float) slope;
			LIP[i] = 0.05f + 0.05f * random.nextFloat();
			highest = Math.max(highest, Math.abs(SWELL[i]));
			steepest = Math.max(steepest, Math.abs(SLOPE[i]));
		}
		for (int i = 0; i < SWELL.length; i++) {
			SWELL[i] /= highest;
			SLOPE[i] /= steepest;
		}
	}

	// The section being built.
	private Class<?> viewClass;
	private boolean builds;
	private boolean columnsLast;
	private int sectionX;
	private int sectionY = Integer.MIN_VALUE;
	private int sectionZ;
	private int last;
	private int epoch = -1;
	private boolean ready;
	private float depth;
	private float minU, minV, sizeU, sizeV;
	private final int[] open = new int[SPAN * SPAN];
	private final int[] ground = new int[SPAN * SPAN];
	// Its columns at the height last looked at.
	private final int[] cellY = new int[SPAN * SPAN];
	private final SnowShape[] here = new SnowShape[SPAN * SPAN];
	private final SnowShape[] above = new SnowShape[SPAN * SPAN];
	private final int[] light = new int[SPAN * SPAN];
	private final BlockPos.Mutable at = new BlockPos.Mutable();

	// The block being built: where it is, and the light and shade at its four corners (north-west, north-east, south-west, south-east).
	private QuadEmitter out;
	private int blockX, blockY, blockZ;
	private final float[] skyLight = new float[4];
	private final float[] blockLight = new float[4];
	private final float[] walls = new float[4];

	// The piece of snow being built: its corners, their heights and what the snow would be there without an edge.
	private float fromX, fromZ, toX, toZ;
	private final float[] cornerX = new float[4];
	private final float[] cornerZ = new float[4];
	private final float[] height = new float[4];
	private final float[] full = new float[4];
	private final float[] shade = new float[4];
	private final float[] lip = new float[4];
	private final boolean[] low = new boolean[4];

	// The columns round a block of natural ground, 3 x 3 with itself in the middle: how far down the snow lies where it is one
	// step lower (0: it is not), whether natural ground goes on at the same height, and whether anything reaches up to it.
	private final float[] steps = new float[9];
	private final boolean[] upper = new boolean[9];
	private final boolean[] tall = new boolean[9];
	/** Which sides of the block are under a bank of snow. */
	private int banks;
	/** Leaves out the top of a block whose model draws it whatever is on it: at a bank it would stick out of the snow. */
	private static final QuadTransform WITHOUT_TOP = quad -> quad.nominalFace() != Direction.UP;

	// Points of its mesh.
	private final float[] px = new float[40];
	private final float[] py = new float[40];
	private final float[] pz = new float[40];
	private final float[] pu = new float[40];
	private final float[] pv = new float[40];
	private final float[] ps = new float[40];
	private final float[] pk = new float[40];
	private final float[] pb = new float[40];
	private int points;
	private final int[] core = new int[12];

	private SnowMesher() {
	}

	/** The mesher for a block that is being built into a chunk, null for anything else (blocks in the hand, on screens, moving). */
	static SnowMesher at(BlockRenderView view, BlockPos pos) {
		SnowMesher mesher = THREAD.get();
		return mesher.enter(view, pos) ? mesher : null;
	}

	private boolean enter(BlockRenderView view, BlockPos pos) {
		if (view.getClass() != viewClass) {
			viewClass = view.getClass();
			columnsLast = view instanceof ChunkRendererRegion;
			// The chunks of the game and of Sodium, and the cracks of a block being broken (drawn over the same shape).
			builds = columnsLast || view instanceof ClientWorld || viewClass.getName().startsWith("net.caffeinemc.");
		}
		if (!builds) return false;
		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();
		// Blocks come in order; one that does not follow the last begins another build, maybe of the same section again.
		int order = columnsLast ? (z & 15) << 8 | (y & 15) << 4 | x & 15 : (y & 15) << 8 | (z & 15) << 4 | x & 15;
		int now = SnowCover.epoch;
		if (order <= last || x >> 4 != sectionX || y >> 4 != sectionY || z >> 4 != sectionZ || now != epoch) {
			sectionX = x >> 4;
			sectionY = y >> 4;
			sectionZ = z >> 4;
			epoch = now;
			ready = begin();
		}
		last = order;
		return ready;
	}

	/** Reads the columns of a section and round it. */
	private boolean begin() {
		Sprite sprite = SnowTexture.sprite();
		if (sprite == null || SnowCover.world == null) return false;
		minU = sprite.getMinU();
		minV = sprite.getMinV();
		sizeU = sprite.getMaxU() - minU;
		sizeV = sprite.getMaxV() - minV;
		depth = SnowCover.depth;
		Arrays.fill(cellY, Integer.MIN_VALUE);
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				SnowColumns columns = SnowColumns.of(sectionX + dx, sectionZ + dz);
				if (columns == null && dx == 0 && dz == 0) return false;
				int x0 = dx < 0 ? 15 : 0, x1 = dx > 0 ? 0 : 15;
				int z0 = dz < 0 ? 15 : 0, z1 = dz > 0 ? 0 : 15;
				for (int z = z0; z <= z1; z++) {
					for (int x = x0; x <= x1; x++) {
						int cell = dx * 16 + x + 1 + (dz * 16 + z + 1) * SPAN;
						open[cell] = columns == null ? Integer.MAX_VALUE : columns.open(x, z);
						ground[cell] = columns == null ? Integer.MAX_VALUE : columns.ground(x, z);
					}
				}
			}
		}
		return true;
	}

	/** Draws a block, and the snow on it when it lies on this one. */
	void build(BlockStateModel model, QuadEmitter emitter, BlockRenderView view, BlockPos pos, BlockState state, Random random,
			   Predicate<Direction> cull) {
		SnowShape shape = SnowShape.of(state);
		if (shape.buried && SnowCover.buries) return;
		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();
		int cell = (x & 15) + 1 + ((z & 15) + 1) * SPAN;
		boolean covered = shape.kind != SnowShape.NONE && y + 1 >= (shape.leaves ? open[cell] : ground[cell]);
		if (covered) {
			look(view, x, y, z, cell);
			covered = !above[cell].wall && !above[cell].bare;
		}
		if (!covered) {
			model.emitQuads(emitter, view, pos, state, random, cull);
			return;
		}
		out = emitter;
		blockX = x;
		blockY = y;
		blockZ = z;
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				if (dx != 0 || dz != 0) look(view, x + dx, y, z + dz, cell + dx + dz * SPAN);
			}
		}
		light(view, cell);
		if (shape.kind == SnowShape.FLAT) {
			flat(view, shape, cell);
			// Its top is under the snow, and so are the sides with a bank; grass blocks get their snowy sides.
			int hidden = banks | 1 << Direction.UP.getIndex();
			if (shape.loose) emitter.pushTransform(WITHOUT_TOP);
			(shape.snowySides == null ? model : shape.snowySides).emitQuads(emitter, view, pos, state, random,
				side -> side != null && (hidden & 1 << side.getIndex()) != 0 || cull.test(side));
			if (shape.loose) emitter.popTransform();
		} else {
			for (int cap = 0; cap < shape.caps.length; cap += 4) cap(shape, cap, cell);
			model.emitQuads(emitter, view, pos, state, random, cull);
		}
		out = null;
	}

	/** The blocks of a column at a height and right above it. */
	private void look(BlockRenderView view, int x, int y, int z, int cell) {
		if (cellY[cell] == y) return;
		cellY[cell] = y;
		here[cell] = SnowShape.of(view.getBlockState(at.set(x, y, z)));
		above[cell] = SnowShape.of(view.getBlockState(at.set(x, y + 1, z)));
		light[cell] = -1;
	}

	/** The light over the block's four corners: the mean of the open columns that meet there. */
	private void light(BlockRenderView view, int cell) {
		for (int corner = 0; corner < 4; corner++) {
			float sky = 0f;
			float block = 0f;
			int lit = 0;
			for (int q = 0; q < 4; q++) {
				int dx = (corner & 1) - 1 + (q & 1);
				int dz = (corner >> 1) - 1 + (q >> 1);
				int c = cell + dx + dz * SPAN;
				if (above[c].wall) continue;
				int packed = light[c];
				if (packed < 0) {
					packed = WorldRenderer.getLightmapCoordinates(view, at.set(blockX + dx, blockY + 1, blockZ + dz));
					light[c] = packed;
				}
				sky += packed >>> 16;
				block += packed & 0xFFFF;
				lit++;
			}
			skyLight[corner] = sky / Math.max(1, lit);
			blockLight[corner] = block / Math.max(1, lit);
			walls[corner] = 4 - lit;
		}
	}

	/** What a column is to snow at a height of the block: at one of its sixteenths, for blocks with parts. */
	private int kind(int cell, float level, int x, int z) {
		SnowShape shape = here[cell];
		SnowShape over = above[cell];
		float top = shape.kind == SnowShape.CAPS ? shape.tops[x + z * 16]
			: shape.kind == SnowShape.FLAT || shape.closed ? shape.level : 0f;
		boolean same = Math.abs(top - level) < SAME;
		if (same && shape.kind != SnowShape.NONE && !over.wall && blockY + 1 >= (shape.leaves ? open[cell] : ground[cell])) {
			return over.bare ? BARE : over.thin ? THIN : LEVEL;
		}
		if (same && over.bare) return BARE;
		if (top > level + SAME || over.wall && level > 0.9f) return WALL;
		return same ? BARE : OPEN;
	}

	/** Snow over the whole top of a block. */
	private void flat(BlockRenderView view, SnowShape shape, int cell) {
		float level = shape.level;
		int north = cell - SPAN, south = cell + SPAN, west = cell - 1, east = cell + 1;
		int self = above[cell].thin ? THIN : LEVEL;
		int n0 = kind(north, level, 0, 15), n1 = kind(north, level, 15, 15);
		int s0 = kind(south, level, 0, 0), s1 = kind(south, level, 15, 0);
		int w0 = kind(west, level, 15, 0), w1 = kind(west, level, 15, 15);
		int e0 = kind(east, level, 0, 0), e1 = kind(east, level, 0, 15);
		int nw = kind(north - 1, level, 15, 15), ne = kind(north + 1, level, 0, 15);
		int sw = kind(south - 1, level, 15, 0), se = kind(south + 1, level, 0, 0);
		banks = 0;
		boolean open = n0 == OPEN || n1 == OPEN || s0 == OPEN || s1 == OPEN || w0 == OPEN || w1 == OPEN || e0 == OPEN || e1 == OPEN
			|| nw == OPEN || ne == OPEN || sw == OPEN || se == OPEN;
		boolean slopes = open && shape.ground && self == LEVEL && steps(view, cell, level);
		fromX = 0f;
		fromZ = 0f;
		toX = 1f;
		toZ = 1f;
		points = 0;
		corner(0, depth, nw, n0, w0, self);
		corner(1, depth, n1, ne, self, e0);
		corner(2, depth, w1, self, sw, s0);
		corner(3, depth, self, e1, s1, se);
		if (slopes) for (int c = 0; c < 4; c++) shoulder(c);
		if (self == THIN) {
			for (int c = 0; c < 4; c++) point(cornerX[c], level + height[c], cornerZ[c], shade[c], c);
			quad(0, 2, 3, 1);
		} else {
			top(level, n0 >= OPEN || n1 >= OPEN, s0 >= OPEN || s1 >= OPEN, w0 >= OPEN || w1 >= OPEN, e0 >= OPEN || e1 >= OPEN, ROUND, ROUND);
		}
		// Down the sides, wherever this skin is not the neighbour's too.
		side(level, north, n0, n1, 1, 0, Direction.NORTH, slopes);
		side(level, south, s0, s1, 2, 3, Direction.SOUTH, slopes);
		side(level, west, w0, w1, 0, 2, Direction.WEST, slopes);
		side(level, east, e0, e1, 3, 1, Direction.EAST, slopes);
	}

	/** Looks for steps of natural ground down from a block of it; false when there is none. */
	private boolean steps(BlockRenderView view, int cell, float level) {
		boolean any = false;
		for (int i = 0; i < 9; i++) {
			int dx = i % 3 - 1;
			int dz = i / 3 - 1;
			int c = cell + dx + dz * SPAN;
			int kind = kind(c, level, 8, 8);
			upper[i] = kind == LEVEL && here[c].ground;
			tall[i] = kind != OPEN;
			steps[i] = kind == OPEN ? step(view, c, dx, dz, level) : 0f;
			any |= steps[i] > 0f;
		}
		return any;
	}

	/** How far below a height of the block the snow beside it lies; 0 when that is no single step, or there is none. */
	private float step(BlockRenderView view, int cell, int dx, int dz, float level) {
		SnowShape beside = here[cell];
		float step = 0f;
		if (beside.kind == SnowShape.FLAT) {
			SnowShape over = above[cell];
			if (!beside.leaves && !over.wall && !over.bare && !over.thin && blockY + 1 >= ground[cell]) step = level - beside.level;
		} else if (beside.kind == SnowShape.NONE && beside.level == 0f && !beside.closed && !beside.thin && !beside.bare && blockY >= ground[cell]) {
			SnowShape below = SnowShape.of(view.getBlockState(at.set(blockX + dx, blockY - 1, blockZ + dz)));
			if (below.kind == SnowShape.FLAT && !below.leaves) step = level + 1f - below.level;
		}
		return step > SAME ? step : 0f;
	}

	/** A corner where natural ground goes down a step and all of it is under snow: the edge is lost in the slope. */
	private void shoulder(int c) {
		int base = (c & 1) + (c >> 1) * 3;
		int uppers = 0;
		float step = 2f;
		int downX = 0;
		int downZ = 0;
		for (int q = 0; q < 4; q++) {
			int i = base + (q & 1) + (q >> 1) * 3;
			if (upper[i]) {
				uppers++;
			} else if (steps[i] > 0f) {
				step = Math.min(step, steps[i]);
				downX += (q & 1) * 2 - 1;
				downZ += (q >> 1) * 2 - 1;
			} else {
				return;
			}
		}
		if (uppers == 4) return;
		low[c] = true;
		height[c] = -SHOULDER[uppers] * Math.min(1f, step);
		cornerX[c] = c % 2;
		cornerZ[c] = c / 2;
		shade[c] += 0.5f * slope(downX, downZ);
	}

	/** How light the snow is on a slope that goes down one way: brighter to the south-east than to the north-west. */
	private static float slope(float x, float z) {
		float length = (float) Math.sqrt(x * x + z * z);
		return length == 0f ? -0.05f : -0.085f + 0.07f * (x * 0.8f + z * 0.6f) / length;
	}

	/** Snow on one piece of the top of a block with parts. */
	private void cap(SnowShape shape, int cap, int cell) {
		int x0 = shape.caps[cap], z0 = shape.caps[cap + 1], x1 = shape.caps[cap + 2], z1 = shape.caps[cap + 3];
		float level = shape.tops[x0 + z0 * 16];
		float size = Math.min(x1 - x0, z1 - z0) / 16f;
		boolean small = size < 0.3f;
		float deep = Math.min(depth, size * 0.5f + 0.02f);
		int n0 = part(cell, level, x0, z0 - 1), n1 = part(cell, level, x1 - 1, z0 - 1);
		int s0 = part(cell, level, x0, z1), s1 = part(cell, level, x1 - 1, z1);
		int w0 = part(cell, level, x0 - 1, z0), w1 = part(cell, level, x0 - 1, z1 - 1);
		int e0 = part(cell, level, x1, z0), e1 = part(cell, level, x1, z1 - 1);
		fromX = x0 / 16f;
		fromZ = z0 / 16f;
		toX = x1 / 16f;
		toZ = z1 / 16f;
		points = 0;
		corner(0, deep, part(cell, level, x0 - 1, z0 - 1), n0, w0, LEVEL);
		corner(1, deep, n1, part(cell, level, x1, z0 - 1), LEVEL, e0);
		corner(2, deep, w1, LEVEL, part(cell, level, x0 - 1, z1), s0);
		corner(3, deep, LEVEL, e1, s1, part(cell, level, x1, z1));
		if (small) {
			// A ridge along a fence or a pane: its sides are the rounding itself, from below the top of the block.
			for (int c = 0; c < 4; c++) {
				if (!low[c]) continue;
				height[c] = -0.03f;
				shade[c] -= 0.08f;
			}
		}
		float roundX = Math.min(ROUND / (toX - fromX), small ? 0.32f : 0.4f);
		float roundZ = Math.min(ROUND / (toZ - fromZ), small ? 0.32f : 0.4f);
		top(level, n0 >= OPEN || n1 >= OPEN, s0 >= OPEN || s1 >= OPEN, w0 >= OPEN || w1 >= OPEN, e0 >= OPEN || e1 >= OPEN, roundX, roundZ);
		if (small) return;
		if (n0 >= OPEN || n1 >= OPEN) lip(level, 1, 0, Direction.NORTH);
		if (s0 >= OPEN || s1 >= OPEN) lip(level, 2, 3, Direction.SOUTH);
		if (w0 >= OPEN || w1 >= OPEN) lip(level, 0, 2, Direction.WEST);
		if (e0 >= OPEN || e1 >= OPEN) lip(level, 3, 1, Direction.EAST);
	}

	/** What is at a sixteenth of the block itself or, just outside it, of the block next to it. */
	private int part(int cell, float level, int x, int z) {
		return kind(cell + (x >> 4) + (z >> 4) * SPAN, level, x & 15, z & 15);
	}

	/** Works out one corner from what is round it: north-west, north-east, south-west and south-east of it. */
	private void corner(int c, float deep, int nw, int ne, int sw, int se) {
		float x = (c & 1) == 0 ? fromX : toX;
		float z = c < 2 ? fromZ : toZ;
		int wave = wave(c);
		boolean thin = nw == THIN || ne == THIN || sw == THIN || se == THIN;
		boolean edge = nw == OPEN || ne == OPEN || sw == OPEN || se == OPEN;
		boolean bare = nw == BARE || ne == BARE || sw == BARE || se == BARE;
		boolean wall = nw == WALL || ne == WALL || sw == WALL || se == WALL;
		float swelled = deep * (1f + 0.24f * SWELL[wave]);
		low[c] = thin || edge || bare;
		full[c] = low[c] || !wall ? swelled : swelled + DRIFT;
		height[c] = thin ? THIN_HEIGHT : edge ? deep * EDGE : bare ? deep * BARE_EDGE : full[c];
		float sideX = 0f;
		float sideZ = 0f;
		if (edge && !thin) {
			if (nw == OPEN && ne == LEVEL || sw == OPEN && se == LEVEL) sideX--;
			if (ne == OPEN && nw == LEVEL || se == OPEN && sw == LEVEL) sideX++;
			if (nw == OPEN && sw == LEVEL || ne == OPEN && se == LEVEL) sideZ--;
			if (sw == OPEN && nw == LEVEL || se == OPEN && ne == LEVEL) sideZ++;
		}
		cornerX[c] = x + sideX * OVERHANG;
		cornerZ[c] = z + sideZ * OVERHANG;
		lip[c] = LIP[wave];
		shade[c] = 0.965f + 0.035f * SLOPE[wave];
	}

	/**
	 * The upper side of a piece: its middle, a strip along every open edge that rounds down to it, and a small quad at
	 * every corner that is low although both its edges go on. The border to a neighbour has the same points from both
	 * sides, whatever either of them looks like further in.
	 */
	private void top(float level, boolean north, boolean south, boolean west, boolean east, float roundX, float roundZ) {
		for (int c = 0; c < 4; c++) point(cornerX[c], level + height[c], cornerZ[c], shade[c] - (low[c] ? 0.02f : 0f), c);
		float farX = 1f - roundX;
		float farZ = 1f - roundZ;
		int count = 0;
		int fan = 0;
		// Round the middle: north-west, south-west, south-east, north-east.
		int nw, sw, se, ne;
		if (!low[0]) {
			core[count++] = nw = 0;
		} else if (north || west) {
			core[count++] = nw = inner(level, west ? roundX : 0f, north ? roundZ : 0f);
		} else {
			int a = inner(level, roundX, 0f), b = inner(level, roundX, roundZ), d = inner(level, 0f, roundZ);
			quad(0, d, b, a);
			core[count++] = a;
			fan = count;
			core[count++] = nw = b;
			core[count++] = d;
		}
		if (!low[2]) {
			core[count++] = sw = 2;
		} else if (south || west) {
			core[count++] = sw = inner(level, west ? roundX : 0f, south ? farZ : 1f);
		} else {
			int a = inner(level, 0f, farZ), b = inner(level, roundX, farZ), d = inner(level, roundX, 1f);
			quad(a, 2, d, b);
			core[count++] = a;
			fan = count;
			core[count++] = sw = b;
			core[count++] = d;
		}
		if (!low[3]) {
			core[count++] = se = 3;
		} else if (south || east) {
			core[count++] = se = inner(level, east ? farX : 1f, south ? farZ : 1f);
		} else {
			int a = inner(level, farX, 1f), b = inner(level, farX, farZ), d = inner(level, 1f, farZ);
			quad(b, a, 3, d);
			core[count++] = a;
			fan = count;
			core[count++] = se = b;
			core[count++] = d;
		}
		if (!low[1]) {
			core[count++] = ne = 1;
		} else if (north || east) {
			core[count++] = ne = inner(level, east ? farX : 1f, north ? roundZ : 0f);
		} else {
			int a = inner(level, 1f, roundZ), b = inner(level, farX, roundZ), d = inner(level, farX, 0f);
			quad(d, b, a, 1);
			core[count++] = a;
			fan = count;
			core[count++] = ne = b;
			core[count++] = d;
		}
		if (count == 4) {
			quad(core[0], core[1], core[2], core[3]);
		} else {
			int middle = inner(level, 0.5f, 0.5f);
			for (int i = 0; i < count; i += 2) {
				quad(middle, core[(fan + i) % count], core[(fan + i + 1) % count], core[(fan + i + 2) % count]);
			}
		}
		if (north) quad(0, nw, ne, 1);
		if (south) quad(sw, 2, 3, se);
		if (west) quad(0, 2, sw, nw);
		if (east) quad(ne, se, 3, 1);
	}

	/** A point of the piece away from its open edges, x and z as shares of its size. */
	private int inner(float level, float x, float z) {
		float a = (1f - x) * (1f - z), b = x * (1f - z), c = (1f - x) * z, d = x * z;
		int point = points++;
		px[point] = fromX + (toX - fromX) * x;
		pz[point] = fromZ + (toZ - fromZ) * z;
		pu[point] = (blockX & TEXTURE_BLOCKS - 1) + px[point];
		pv[point] = (blockZ & TEXTURE_BLOCKS - 1) + pz[point];
		py[point] = level + full[0] * a + full[1] * b + full[2] * c + full[3] * d;
		light(point, shade[0] * a + shade[1] * b + shade[2] * c + shade[3] * d);
		return point;
	}

	/** A point at a corner. */
	private int point(float x, float y, float z, float bright, int c) {
		int point = points++;
		px[point] = x;
		py[point] = y;
		pz[point] = z;
		pu[point] = (blockX & TEXTURE_BLOCKS - 1) + x;
		pv[point] = (blockZ & TEXTURE_BLOCKS - 1) + z;
		light(point, bright);
		return point;
	}

	/** The light at a point, from the corners of the block, and a little darkness beside walls. */
	private void light(int point, float bright) {
		float x = Math.min(1f, Math.max(0f, px[point]));
		float z = Math.min(1f, Math.max(0f, pz[point]));
		float a = (1f - x) * (1f - z), b = x * (1f - z), c = (1f - x) * z, d = x * z;
		pk[point] = skyLight[0] * a + skyLight[1] * b + skyLight[2] * c + skyLight[3] * d;
		pb[point] = blockLight[0] * a + blockLight[1] * b + blockLight[2] * c + blockLight[3] * d;
		ps[point] = bright - 0.045f * (walls[0] * a + walls[1] * b + walls[2] * c + walls[3] * d);
	}

	/** What the snow does at one side of a block: goes on, ends, hangs over the edge, or runs down the step. */
	private void side(float level, int next, int kind0, int kind1, int from, int to, Direction out, boolean slopes) {
		if (kind0 < OPEN && kind1 < OPEN && here[next].kind != SnowShape.CAPS || kind0 == WALL && kind1 == WALL) return;
		if (kind0 == THIN && kind1 == THIN) return;
		float step = slopes ? steps[4 + out.getOffsetX() + out.getOffsetZ() * 3] : 0f;
		if (step > 0f) {
			bank(level, step, from, to, out);
		} else {
			lip(level, from, to, out);
		}
	}

	/** The snow hanging a little over an open edge. */
	private void lip(float level, int from, int to, Direction out) {
		float dark = 0.5f * slope(out.getOffsetX(), out.getOffsetZ());
		int a = from, b = to;
		row(0, a, b, cornerX[a], level + height[a], cornerZ[a], shade[a] - 0.02f, cornerX[b], level + height[b], cornerZ[b], shade[b] - 0.02f, out);
		row(1, a, b, cornerX[a], level - lip[a], cornerZ[a], shade[a] - 0.09f + dark, cornerX[b], level - lip[b], cornerZ[b], shade[b] - 0.09f + dark, out);
	}

	/** A bank of snow down a step of natural ground, from the edge to under the snow below; it goes on along the step and round its corners. */
	private void bank(float level, float step, int from, int to, Direction out) {
		banks |= 1 << out.getIndex();
		row(0, from, to, cornerX[from], level + height[from], cornerZ[from], shade[from] - 0.02f,
			cornerX[to], level + height[to], cornerZ[to], shade[to] - 0.02f, out);
		int fromEnd = end(from, step, out);
		int toEnd = end(to, step, out);
		for (int row = 1; row <= 2; row++) {
			bankPoint(0, row, level, step, from, fromEnd, out);
			bankPoint(1, row, level, step, to, toEnd, out);
			row(row, from, to, endX[0], endY[0], endZ[0], endS[0], endX[1], endY[1], endZ[1], endS[1], out);
		}
	}

	private static final int PULLED_IN = 0;
	private static final int STRAIGHT = 1;
	private static final int ROUND_THE_CORNER = 2;

	/** How a bank ends at a corner: it goes on straight, round the corner, or is pulled in to the block so that nothing shows behind it. */
	private int end(int c, float step, Direction out) {
		int along = along(c, out);
		int beyond = along + out.getOffsetX() + out.getOffsetZ() * 3;
		if (tall[beyond]) return STRAIGHT;
		if (steps[along] > 0f && steps[beyond] > 0f) return ROUND_THE_CORNER;
		return upper[along] && Math.abs(steps[beyond] - step) < SAME ? STRAIGHT : PULLED_IN;
	}

	/** The column next to the block along one of its sides, past a corner (of the 3 x 3 round it). */
	private static int along(int c, Direction out) {
		return out.getOffsetX() == 0 ? 3 + (c & 1) * 2 : 1 + (c >> 1) * 6;
	}

	private final float[] endX = new float[2];
	private final float[] endY = new float[2];
	private final float[] endZ = new float[2];
	private final float[] endS = new float[2];

	private void bankPoint(int side, int row, float level, float step, int c, int end, Direction out) {
		if (end == ROUND_THE_CORNER) step = Math.max(step, steps[along(c, out)]);
		float reach = end == PULLED_IN ? 0f : (row == 1 ? BANK_OUT : FOOT_OUT) * Math.min(1f, step);
		float x = out.getOffsetX();
		float z = out.getOffsetZ();
		if (end == ROUND_THE_CORNER) {
			x = (c & 1) * 2 - 1;
			z = (c >> 1) * 2 - 1;
			reach *= ROUND_CORNER;
		}
		endX[side] = cornerX[c] + x * reach;
		endZ[side] = cornerZ[c] + z * reach;
		endY[side] = row == 1 ? level - BANK_DOWN * step : level - step + depth * 0.6f;
		endS[side] = plain(c) + (row == 1 ? slope(x, z) : 0.5f * slope(x, z) - 0.03f);
	}

	/** How light the snow is at a corner of the block without the slope there. */
	private float plain(int c) {
		return 0.965f + 0.035f * SLOPE[wave(c)];
	}

	/** Where in the tables of waves a corner of the piece is. */
	private int wave(int c) {
		// Corners inside a block (stairs) swell like the nearest corner of it.
		int x = blockX + Math.round((c & 1) == 0 ? fromX : toX);
		int z = blockZ + Math.round(c < 2 ? fromZ : toZ);
		return (z & WAVES - 1) * WAVES + (x & WAVES - 1);
	}

	private final int[] rows = new int[6];

	/** One row of points down a side of the snow, joined to the one above it. The texture goes on over the edge. */
	private void row(int row, int from, int to, float x0, float y0, float z0, float s0, float x1, float y1, float z1, float s1, Direction out) {
		int a = point(x0, y0, z0, s0, from);
		int b = point(x1, y1, z1, s1, to);
		rows[row * 2] = a;
		rows[row * 2 + 1] = b;
		boolean alongX = out.getOffsetX() == 0;
		int sign = alongX ? out.getOffsetZ() : out.getOffsetX();
		if (row == 0) {
			// Moved over by two blocks where it would run out of the texture.
			float base = ((alongX ? blockZ : blockX) & TEXTURE_BLOCKS - 1) + (alongX ? z0 : x0);
			float shift = sign > 0 ? base > 2.5f ? -2f : 0f : base < 1.5f ? 2f : 0f;
			if (alongX) {
				pv[a] += shift;
				pv[b] += shift;
			} else {
				pu[a] += shift;
				pu[b] += shift;
			}
			return;
		}
		int c = rows[row * 2 - 2];
		int d = rows[row * 2 - 1];
		float down = 0.5f * (distance(a, c) + distance(b, d)) * sign;
		if (alongX) {
			pu[a] = pu[c];
			pu[b] = pu[d];
			pv[a] = pv[c] + down;
			pv[b] = pv[d] + down;
		} else {
			pv[a] = pv[c];
			pv[b] = pv[d];
			pu[a] = pu[c] + down;
			pu[b] = pu[d] + down;
		}
		quad(c, a, b, d);
	}

	private float distance(int a, int b) {
		float x = px[a] - px[b];
		float y = py[a] - py[b];
		float z = pz[a] - pz[b];
		return (float) Math.sqrt(x * x + y * y + z * z);
	}

	private void quad(int a, int b, int c, int d) {
		vertex(0, a);
		vertex(1, b);
		vertex(2, c);
		vertex(3, d);
		out.renderLayer(BlockRenderLayer.SOLID).ambientOcclusion(TriState.FALSE).diffuseShade(false).cullFace(null);
		out.emit();
	}

	private void vertex(int i, int point) {
		out.pos(i, px[point], py[point], pz[point]);
		// Faintly blue where it is darker, as snow is.
		float dark = Math.max(0f, 1f - ps[point]);
		int red = channel(0.975f - dark * 1.25f);
		int green = channel(0.99f - dark);
		int blue = channel(1f - dark * 0.62f);
		out.color(i, 0xFF000000 | red << 16 | green << 8 | blue);
		out.lightmap(i, Math.round(pb[point]) | Math.round(pk[point]) << 16);
		// The texture lies over several blocks, so nothing in it repeats from block to block.
		out.uv(i, minU + sizeU * Math.min(1f, Math.max(0f, pu[point] / TEXTURE_BLOCKS)), minV + sizeV * Math.min(1f, Math.max(0f, pv[point] / TEXTURE_BLOCKS)));
	}

	private static int channel(float value) {
		return Math.min(255, Math.max(0, Math.round(value * 255f)));
	}
}
