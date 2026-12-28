package dev.v1zir.visuals.render.winter;

import net.minecraft.block.AbstractCandleBlock;
import net.minecraft.block.AbstractCauldronBlock;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.AbstractPressurePlateBlock;
import net.minecraft.block.AbstractRailBlock;
import net.minecraft.block.AbstractRedstoneGateBlock;
import net.minecraft.block.AbstractTorchBlock;
import net.minecraft.block.AmethystClusterBlock;
import net.minecraft.block.BigDripleafBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.BrewingStandBlock;
import net.minecraft.block.CampfireBlock;
import net.minecraft.block.CarpetBlock;
import net.minecraft.block.ComposterBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FlowerPotBlock;
import net.minecraft.block.GrindstoneBlock;
import net.minecraft.block.HopperBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.LecternBlock;
import net.minecraft.block.LilyPadBlock;
import net.minecraft.block.MagmaBlock;
import net.minecraft.block.PaleMossCarpetBlock;
import net.minecraft.block.PointedDripstoneBlock;
import net.minecraft.block.RedstoneWireBlock;
import net.minecraft.block.RodBlock;
import net.minecraft.block.SeaPickleBlock;
import net.minecraft.block.SnowBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.TripwireBlock;
import net.minecraft.block.TurtleEggBlock;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.EmptyBlockView;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * How Winter's snow lies on a block, one for every block state, worked out from its model the first time it is asked for:
 * over the whole of its top at one height (cubes, leaves, glass, slabs), as caps on the parts of its top (stairs, fences,
 * walls, panes) or not at all; and what the block does to the snow round it: whether it stops the snow falling, whether
 * snow drifts up against it, whether it is under the snow itself. Read on the threads that build chunks and on the
 * render thread; all of it is final once made.
 */
final class SnowShape {
	/** No snow on it. */
	static final int NONE = 0;
	/** Snow over the whole of its top, at {@link #level}. */
	static final int FLAT = 1;
	/** Snow on the parts of its top ({@link #caps}). */
	static final int CAPS = 2;

	/** The plants under the snow (not drawn), by their registry path. */
	private static final Set<String> BURIED = Set.of("short_grass", "tall_grass", "fern", "large_fern", "bush", "short_dry_grass",
		"tall_dry_grass", "dead_bush", "leaf_litter", "wildflowers", "pink_petals");
	/** A model with more tops than this (sixteenths wide pieces of a detailed model) gets no caps. */
	private static final int MOST_CAPS = 12;

	/** The game's models by the raw id of their state (what the snow lies on), and the shapes made from them. */
	private static BlockStateModel[] models = new BlockStateModel[0];
	private static SnowShape[] shapes = new SnowShape[0];

	final int kind;
	/** FLAT: how high in the block the snow lies. Otherwise how high the block reaches (0 for air, plants and flowers). */
	final float level;
	/** Nothing falls past it: its column has no snow further down. */
	final boolean closed;
	/** Its foot fills its whole block: snow lying beside it ends against it. */
	final boolean wall;
	/** Leaves: snow lies on them and still falls through to the ground under them. */
	final boolean leaves;
	/** A plant under the snow. */
	final boolean buried;
	/** Lies on the ground and has to stay visible (rails, pressure plates): the snow round it is thin. */
	final boolean thin;
	/** The ground under it has no snow at all (redstone, fire). */
	final boolean bare;
	/** Natural ground: a step of one block down from it is snowed over. */
	final boolean ground;
	/** FLAT: its model draws the top whatever is on it, because it is not at the edge of the block (paths, farmland, slabs). */
	final boolean loose;
	/** CAPS: the height of the top in each sixteenth of the block (x + z * 16), -1 where there is none. */
	final float @Nullable [] tops;
	/** CAPS: the pieces of the top, four numbers each: from x, from z, to x, to z in sixteenths. */
	final int @Nullable [] caps;
	/** The model with snowy sides (grass blocks, podzol, mycelium), null for others. */
	@Nullable
	final BlockStateModel snowySides;

	private SnowShape(int kind, float level, boolean closed, boolean wall, boolean leaves, boolean buried, boolean thin, boolean bare,
					  boolean ground, boolean loose, float @Nullable [] tops, int @Nullable [] caps, @Nullable BlockStateModel snowySides) {
		this.kind = kind;
		this.level = level;
		this.closed = closed;
		this.wall = wall;
		this.leaves = leaves;
		this.buried = buried;
		this.thin = thin;
		this.bare = bare;
		this.ground = ground;
		this.loose = loose;
		this.tops = tops;
		this.caps = caps;
		this.snowySides = snowySides;
	}

	private static SnowShape none(float level, boolean closed, boolean wall) {
		return new SnowShape(NONE, level, closed, wall, false, false, false, false, false, false, null, null, null);
	}

	private static final SnowShape AIR = none(0f, false, false);
	private static final SnowShape FLUID = none(0f, true, true);
	private static final SnowShape PLANT = new SnowShape(NONE, 0f, false, false, false, true, false, false, false, false, null, null, null);
	private static final SnowShape THIN = new SnowShape(NONE, 0f, false, false, false, false, true, false, false, false, null, null, null);
	private static final SnowShape BARE = new SnowShape(NONE, 0f, false, false, false, false, false, true, false, false, null, null, null);

	/** The model a state was baked with, before it is wrapped (every resource reload; on the threads that bake models). */
	static synchronized void baked(BlockState state, BlockStateModel model) {
		int id = Block.STATE_IDS.getRawId(state);
		if (id < 0) return;
		if (id >= models.length) {
			int size = Math.max(id + 1, Block.STATE_IDS.size());
			models = Arrays.copyOf(models, size);
			shapes = Arrays.copyOf(shapes, size);
		}
		models[id] = model;
		shapes[id] = null;
	}

	/** The shape of a state; any thread. */
	static SnowShape of(BlockState state) {
		int id = Block.STATE_IDS.getRawId(state);
		SnowShape[] known = shapes;
		if (id < 0 || id >= known.length) return AIR;
		SnowShape shape = known[id];
		if (shape == null) {
			shape = make(state, models[id]);
			known[id] = shape;
		}
		return shape;
	}

	static boolean buries(BlockState state) {
		return BURIED.contains(Registries.BLOCK.getId(state.getBlock()).getPath())
			|| state.getBlock() instanceof SnowBlock && state.get(SnowBlock.LAYERS) == 1;
	}

	private static SnowShape make(BlockState state, @Nullable BlockStateModel model) {
		if (state.isAir()) return AIR;
		if (!state.getFluidState().isEmpty()) return FLUID;
		if (buries(state)) return PLANT;
		Block block = state.getBlock();
		if (block instanceof AbstractRailBlock || block instanceof AbstractPressurePlateBlock || block instanceof AbstractTorchBlock
			|| block instanceof TripwireBlock) {
			return THIN;
		}
		if (block instanceof RedstoneWireBlock || block instanceof AbstractRedstoneGateBlock || block instanceof AbstractFireBlock
			|| block instanceof CampfireBlock) {
			return BARE;
		}
		// Carpets are under the snow of the block they lie on.
		if (block instanceof CarpetBlock || block instanceof PaleMossCarpetBlock) return AIR;
		if (block instanceof LeavesBlock) {
			return new SnowShape(FLAT, 1f, false, true, true, false, false, false, false, false, null, null, null);
		}

		VoxelShape outline;
		VoxelShape collision;
		try {
			outline = state.getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
			collision = state.getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
		} catch (RuntimeException e) {
			// A block whose shape needs a world: left alone.
			return none(1f, true, true);
		}
		// Flowers, signs and the like: the snow falls past them (sunflowers have the outline of a whole block) and a bank of it
		// runs on between them.
		if (outline.isEmpty() || collision.isEmpty()) return AIR;
		float height = (float) Math.min(1.0, outline.getMax(Direction.Axis.Y));
		boolean foot = Block.isFaceFullSquare(outline, Direction.DOWN);
		boolean closed = foot || Block.isFaceFullSquare(outline, Direction.UP);
		float[] tops = model == null ? null : tops(model, outline);
		if (tops == null || !holds(state)) return none(height, closed, foot);

		float low = 2f;
		float high = -1f;
		for (float top : tops) {
			low = Math.min(low, top);
			high = Math.max(high, top);
		}
		boolean ground = state.isIn(BlockTags.DIRT) || state.isIn(BlockTags.SAND) || state.isIn(BlockTags.BASE_STONE_OVERWORLD)
			|| state.isIn(BlockTags.TERRACOTTA) || state.isIn(BlockTags.SNOW) || state.isIn(BlockTags.ICE) || state.isOf(Blocks.GRAVEL)
			|| state.isOf(Blocks.CLAY) || state.isOf(Blocks.DIRT_PATH) || state.isOf(Blocks.FARMLAND) || state.isOf(Blocks.SANDSTONE)
			|| state.isOf(Blocks.RED_SANDSTONE) || state.isOf(Blocks.CALCITE);
		if (low >= 0f && high - low < 0.01f) {
			// Paths and farmland are filled up to their neighbours.
			float level = high > 0.93f ? 1f : high;
			return new SnowShape(FLAT, level, true, foot, false, false, false, false, ground, high < 0.999f, null, null, snowySides(state));
		}
		int[] caps = caps(tops);
		if (caps == null) return none(height, closed || low >= 0f, foot);
		return new SnowShape(CAPS, high, closed || low >= 0f, foot, false, false, false, false, false, false, tops, caps, null);
	}

	/** Whether snow stays on a block that has a top: not on hot, open, moving or tiny ones. */
	private static boolean holds(BlockState state) {
		Block block = state.getBlock();
		if (block instanceof TrapdoorBlock) return !state.get(TrapdoorBlock.OPEN);
		return !(block instanceof MagmaBlock || block instanceof HopperBlock || block instanceof ComposterBlock || block instanceof AbstractCauldronBlock
			|| block instanceof LecternBlock || block instanceof GrindstoneBlock || block instanceof BrewingStandBlock || block instanceof LanternBlock
			|| block instanceof RodBlock || block instanceof FlowerPotBlock || block instanceof AbstractCandleBlock || block instanceof SeaPickleBlock
			|| block instanceof TurtleEggBlock || block instanceof DoorBlock || block instanceof BigDripleafBlock || block instanceof LilyPadBlock
			|| block instanceof PointedDripstoneBlock || block instanceof AmethystClusterBlock);
	}

	@Nullable
	private static BlockStateModel snowySides(BlockState state) {
		if (!state.contains(Properties.SNOWY) || state.get(Properties.SNOWY)) return null;
		int id = Block.STATE_IDS.getRawId(state.with(Properties.SNOWY, true));
		return id >= 0 && id < models.length ? models[id] : null;
	}

	/**
	 * The height of a model's top in each sixteenth of the block, from the faces of it that look up, -1 where there is
	 * none; null for a model that draws nothing (chests, beds and signs, drawn as block entities). A model that is not
	 * made of the game's faces is taken as its outline.
	 */
	private static float @Nullable [] tops(BlockStateModel model, VoxelShape outline) {
		float[] tops = new float[256];
		Arrays.fill(tops, -1f);
		List<BlockModelPart> parts;
		try {
			parts = model.getParts(Random.create(42L));
		} catch (RuntimeException e) {
			return null;
		}
		boolean faces = false;
		for (BlockModelPart part : parts) {
			for (int d = 0; d <= 6; d++) {
				for (BakedQuad quad : part.getQuads(d == 6 ? null : Direction.byIndex(d))) {
					faces = true;
					if (quad.face() != Direction.UP) continue;
					float y = quad.getPosition(0).y();
					float x0 = 2f, z0 = 2f, x1 = -1f, z1 = -1f;
					boolean level = true;
					for (int i = 0; i < 4; i++) {
						level &= Math.abs(quad.getPosition(i).y() - y) < 0.001f;
						x0 = Math.min(x0, quad.getPosition(i).x());
						x1 = Math.max(x1, quad.getPosition(i).x());
						z0 = Math.min(z0, quad.getPosition(i).z());
						z1 = Math.max(z1, quad.getPosition(i).z());
					}
					if (level) raise(tops, x0, z0, x1, z1, y);
				}
			}
		}
		if (parts.isEmpty()) {
			for (Box box : outline.getBoundingBoxes()) {
				raise(tops, (float) box.minX, (float) box.minZ, (float) box.maxX, (float) box.maxZ, (float) box.maxY);
			}
			return tops;
		}
		return faces ? tops : null;
	}

	private static void raise(float[] tops, float x0, float z0, float x1, float z1, float y) {
		if (y < 0.05f || y > 1.01f) return;
		int fromX = Math.max(0, Math.round(x0 * 16f));
		int toX = Math.min(16, Math.round(x1 * 16f));
		int fromZ = Math.max(0, Math.round(z0 * 16f));
		int toZ = Math.min(16, Math.round(z1 * 16f));
		for (int z = fromZ; z < toZ; z++) {
			for (int x = fromX; x < toX; x++) {
				tops[x + z * 16] = Math.max(tops[x + z * 16], y);
			}
		}
	}

	/** The top cut into rectangles of one height each; null when there are too many or none wide enough for snow. */
	private static int @Nullable [] caps(float[] tops) {
		boolean[] done = new boolean[256];
		List<int[]> found = new ArrayList<>();
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				float top = tops[x + z * 16];
				if (top < 0f || done[x + z * 16]) continue;
				int toX = x + 1;
				while (toX < 16 && !done[toX + z * 16] && Math.abs(tops[toX + z * 16] - top) < 0.001f) toX++;
				int toZ = z + 1;
				grow:
				while (toZ < 16) {
					for (int i = x; i < toX; i++) {
						if (done[i + toZ * 16] || Math.abs(tops[i + toZ * 16] - top) >= 0.001f) break grow;
					}
					toZ++;
				}
				for (int j = z; j < toZ; j++) Arrays.fill(done, x + j * 16, toX + j * 16, true);
				if (toX - x >= 2 && toZ - z >= 2) found.add(new int[] {x, z, toX, toZ});
			}
		}
		if (found.isEmpty() || found.size() > MOST_CAPS) return null;
		int[] caps = new int[found.size() * 4];
		for (int i = 0; i < found.size(); i++) System.arraycopy(found.get(i), 0, caps, i * 4, 4);
		return caps;
	}
}
