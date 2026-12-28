package dev.v1zir.visuals.render.winter;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.module.impl.visuals.WinterModule;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * Winter's lying snow. It is part of the world's own mesh: every block under the open sky (or under leaves) is built with
 * the snow on it (SnowyModel, SnowMesher), so it reaches exactly as far as the world is drawn, looks the same near and far
 * and costs nothing a frame. This class holds what the chunks are built with and, when that changes (Winter turned on or
 * off, another depth), has the surface of the world built again, from the player outwards.
 */
public final class SnowCover {
	/** Chunks handed to the game for building in one tick while the snow spreads or melts. */
	private static final int CHUNKS_PER_TICK = 40;
	/** The depth slider has to rest this many ticks before the world is built with it. */
	private static final int REST = 8;

	// What chunks are built with; read by the threads that build them.
	/** Whether snow lies. */
	static volatile boolean lies;
	/** How deep, in blocks. */
	static volatile float depth;
	/** Whether the plants under it are left out. */
	static volatile boolean buries;
	/** Whether leaves are frosted white. */
	static volatile boolean frosts;
	/** The world it lies in. */
	@Nullable
	static volatile ClientWorld world;
	/** Goes up whenever the columns or any of the above change. */
	static volatile int epoch;

	/** The chunks still to be built again, nearest first, and how far that got. */
	private static long[] spreading = new long[0];
	private static int spread;
	/** What the depth slider was at last seen, and for how many ticks. */
	private static float slider;
	private static int resting;

	private SnowCover() {
	}

	public static void register() {
		ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
			enter(world);
			SnowColumns.forget(chunk.getPos());
			if (!lies || !snowy(world)) return;
			// On its first frame already the chunk has its snow.
			SnowColumns.make(chunk);
			epoch++;
		});
		ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> SnowColumns.forget(chunk.getPos()));
		// The outermost wrapper, so that the block is drawn as other mods and packs want it and only its top gets the snow.
		ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake().register(ModelModifier.WRAP_LAST_PHASE, (model, context) -> {
			SnowShape.baked(context.state(), model);
			return context.state().isAir() ? model : new SnowyModel(model);
		}));
	}

	/** Whether it can snow in a world: under the overworld's sky. */
	public static boolean snowy(@Nullable ClientWorld world) {
		return world != null && world.getRegistryKey() == World.OVERWORLD;
	}

	/** Whether snow lies on the open ground of a world: nothing there is wet or mirrors anything then. */
	public static boolean covers(@Nullable ClientWorld world) {
		return lies && snowy(world);
	}

	/** Whether the leaves are frosted white (BlockColorsMixin; read while chunks are built). */
	public static boolean frostsLeaves() {
		return frosts;
	}

	/** Another world: nothing is known about its columns yet. */
	private static void enter(@Nullable ClientWorld next) {
		if (next == world) return;
		world = next;
		SnowColumns.clear();
		epoch++;
		spreading = new long[0];
		spread = 0;
	}

	/** Every tick: takes over what Winter is set to and hands the next chunks to the game. */
	public static void tick(MinecraftClient client) {
		enter(client.world);
		boolean wantLies = WinterModule.covers() && (client.world == null || snowy(client.world));
		boolean wantBuries = wantLies && WinterModule.buriesGrass();
		boolean wantFrosts = wantLies && WinterModule.frostsLeaves();
		float wantDepth = wantLies ? WinterModule.depth() : depth;
		resting = wantDepth == slider ? resting + 1 : 0;
		slider = wantDepth;
		if (wantLies != lies || wantBuries != buries || wantFrosts != frosts || wantDepth != depth && resting >= REST) {
			lies = wantLies;
			buries = wantBuries;
			frosts = wantFrosts;
			depth = wantDepth;
			epoch++;
			if (client.world != null) spread(center(client));
		}
		if (spread < spreading.length && client.world != null && client.worldRenderer != null) build(client.world, client.worldRenderer);
		SnowTexture.wet(lies ? WinterModule.slush() : 0f);
	}

	/**
	 * Whether the block under the crosshair is a plant under the snow: it is not drawn, so neither is its outline (it would
	 * stand over the snow on its own). It is still there to be broken, as under the snow.
	 */
	public static boolean targetBuried() {
		if (!buries) return false;
		MinecraftClient mc = V1zir.mc();
		return mc.world != null && mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
			&& SnowShape.of(mc.world.getBlockState(hit.getBlockPos())).buried;
	}

	/** Whether snow lies on the ground a position is right above (the block there or the one under a plant). */
	public static boolean under(BlockPos ground) {
		ClientWorld world = SnowCover.world;
		return lies && snowy(world) && ground.getY() + 1 >= SnowColumns.groundTop(world, ground.getX(), ground.getZ());
	}

	/** The first free Y above the ground of a column (under any leaves); the bottom of the world while it is not loaded. */
	public static int groundTop(ClientWorld world, int x, int z) {
		return SnowColumns.groundTop(world, x, z);
	}

	private static Vec3d center(MinecraftClient client) {
		return client.gameRenderer.getCamera().getCameraPos();
	}

	/** Every loaded chunk has to be built again, the nearest first. */
	private static void spread(Vec3d from) {
		int distance = V1zir.mc().options.getClampedViewDistance() + 1;
		int centerX = (int) Math.floor(from.x) >> 4;
		int centerZ = (int) Math.floor(from.z) >> 4;
		int side = distance * 2 + 1;
		// Sorted by distance through the key: squared distance, then the offsets.
		long[] order = new long[side * side];
		for (int i = 0; i < order.length; i++) {
			int dx = i % side - distance;
			int dz = i / side - distance;
			order[i] = (long) (dx * dx + dz * dz) << 32 | (long) (centerX + dx & 0xFFFF) << 16 | centerZ + dz & 0xFFFF;
		}
		Arrays.sort(order);
		spreading = order;
		spread = 0;
	}

	private static void build(ClientWorld world, WorldRenderer renderer) {
		int bottom = world.getBottomSectionCoord();
		int centerX = (int) Math.floor(center(V1zir.mc()).x) >> 4;
		int centerZ = (int) Math.floor(center(V1zir.mc()).z) >> 4;
		int left = CHUNKS_PER_TICK;
		while (left > 0 && spread < spreading.length) {
			long next = spreading[spread++];
			// The low bits of the chunk's position, near the camera.
			int x = centerX + (short) ((int) (next >> 16 & 0xFFFF) - centerX);
			int z = centerZ + (short) ((int) (next & 0xFFFF) - centerZ);
			SnowColumns columns = SnowColumns.get(world, x, z);
			if (columns == null) continue;
			// The snow at a chunk's edge depends on what is over it.
			for (int dz = -1; dz <= 1; dz++) {
				for (int dx = -1; dx <= 1; dx++) SnowColumns.get(world, x + dx, z + dz);
			}
			columns.sections.stream().forEach(section -> renderer.scheduleChunkRender(x, bottom + section, z));
			left--;
		}
		epoch++;
	}

	/** A block changed (WorldRendererMixin): the snow over its column moves, and what it left and came to is built again. */
	public static void blockChanged(BlockPos pos) {
		ClientWorld world = SnowCover.world;
		if (world == null || SnowColumns.of(pos.getX() >> 4, pos.getZ() >> 4) == null) return;
		int[] heights = SnowColumns.changed(world.getChunk(pos.getX() >> 4, pos.getZ() >> 4), pos);
		if (heights == null) return;
		epoch++;
		if (!lies) return;
		WorldRenderer renderer = V1zir.mc().worldRenderer;
		for (int i = 0; i < 4; i++) {
			int y = heights[i];
			// The game builds the blocks next to the change itself.
			if (Math.abs(y - pos.getY()) > 1 && (i % 2 == 0 || y != heights[i - 1])) {
				renderer.scheduleBlockRenders(pos.getX(), y, pos.getZ(), pos.getX(), y, pos.getZ());
			}
		}
	}
}
