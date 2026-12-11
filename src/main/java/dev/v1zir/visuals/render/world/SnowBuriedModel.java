package dev.v1zir.visuals.render.world;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.module.impl.visuals.WinterModule;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.function.Predicate;

/**
 * The model of grass, ferns, bushes and what lies on the ground in spring (leaf litter, wildflowers, pink petals): while
 * Winter's snow lies they are under it and draw nothing; otherwise the
 * model is vanilla's. It goes through Fabric's renderer API, so vanilla's renderer and Sodium both leave them out.
 * Called on chunk building threads.
 */
public final class SnowBuriedModel extends WrapperBlockStateModel {
	/** The blocks the snow buries, by their registry path. */
	public static final Set<String> BURIED = Set.of("short_grass", "tall_grass", "fern", "large_fern", "bush", "short_dry_grass",
		"tall_dry_grass", "dead_bush", "leaf_litter", "wildflowers", "pink_petals");

	public SnowBuriedModel(BlockStateModel wrapped) {
		super(wrapped);
	}

	/** Whether the snow buries this block (its model is wrapped by this one). */
	public static boolean buries(BlockState state) {
		return BURIED.contains(Registries.BLOCK.getId(state.getBlock()).getPath());
	}

	/**
	 * Whether the block under the crosshair is under the snow now: it is not drawn, so neither is its outline (it would
	 * stand over the snow on its own). It is still there to be broken, as under the snow.
	 */
	public static boolean targetBuried() {
		if (!WinterModule.buriesGrass()) return false;
		MinecraftClient mc = V1zir.mc();
		if (mc.world == null || !(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
		return buries(mc.world.getBlockState(hit.getBlockPos()));
	}

	@Override
	public void emitQuads(QuadEmitter emitter, BlockRenderView blockView, BlockPos pos, BlockState state, Random random,
						  Predicate<Direction> cullTest) {
		if (WinterModule.buriesGrass()) return;
		super.emitQuads(emitter, blockView, pos, state, random, cullTest);
	}

	/** No geometry key while buried: a cache keyed by vanilla's would hand back the grass. */
	@Override
	@Nullable
	public Object createGeometryKey(BlockRenderView blockView, BlockPos pos, BlockState state, Random random) {
		return WinterModule.buriesGrass() ? null : super.createGeometryKey(blockView, pos, state, random);
	}
}
