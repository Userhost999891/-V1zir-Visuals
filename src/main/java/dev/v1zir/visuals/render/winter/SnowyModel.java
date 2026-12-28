package dev.v1zir.visuals.render.winter;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * A block's model with Winter's snow on it: the block as it is, and while snow lies, on the blocks it lies on, the snow
 * built into the same chunk mesh (SnowMesher). Goes through Fabric's renderer API, so vanilla's renderer and Sodium both
 * draw it. Called on the threads that build chunks.
 */
public final class SnowyModel extends WrapperBlockStateModel {
	SnowyModel(BlockStateModel wrapped) {
		super(wrapped);
	}

	@Override
	public void emitQuads(QuadEmitter emitter, BlockRenderView blockView, BlockPos pos, BlockState state, Random random,
						  Predicate<Direction> cullTest) {
		SnowMesher mesher = SnowCover.lies ? SnowMesher.at(blockView, pos) : null;
		if (mesher == null) {
			wrapped.emitQuads(emitter, blockView, pos, state, random, cullTest);
		} else {
			mesher.build(wrapped, emitter, blockView, pos, state, random, cullTest);
		}
	}

	/** No geometry key while snow lies: a cache keyed by vanilla's would hand back the bare block. */
	@Override
	@Nullable
	public Object createGeometryKey(BlockRenderView blockView, BlockPos pos, BlockState state, Random random) {
		return SnowCover.lies ? null : wrapped.createGeometryKey(blockView, pos, state, random);
	}
}
