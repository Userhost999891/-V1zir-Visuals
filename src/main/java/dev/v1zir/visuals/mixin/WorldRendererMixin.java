package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.visuals.PetsModule;
import dev.v1zir.visuals.module.impl.world.BlockHighlightModule;
import dev.v1zir.visuals.module.impl.world.BreakEffectsModule;
import dev.v1zir.visuals.optimize.GpuTimer;
import dev.v1zir.visuals.render.FragScan;
import dev.v1zir.visuals.render.Reflections;
import dev.v1zir.visuals.render.SurfaceMap;
import dev.v1zir.visuals.render.cosmetic.CosmeticsFeature;
import dev.v1zir.visuals.render.finisher.Finishers;
import dev.v1zir.visuals.render.sky.SkyRenderer;
import dev.v1zir.visuals.render.winter.SnowCover;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
	/**
	 * Captures the view and projection matrices of the frame (shader sky and 3D effects). The
	 * second Matrix4f argument is the projection the world is drawn with, which includes view
	 * bobbing, the hurt tilt and nausea; the third is a plain one vanilla only uses for frustum
	 * culling, so a sky drawn with it would swim against the terrain while walking.
	 */
	/** Players drawn from here to the end of render() are in the world (their capes' cloth is the world's). */
	@Inject(method = "render", at = @At("HEAD"))
	private void v1zir$worldPassStarts(CallbackInfo ci) {
		CosmeticsFeature.worldPass = true;
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void v1zir$worldPassEnds(CallbackInfo ci) {
		CosmeticsFeature.worldPass = false;
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void v1zir$captureMatrices(CallbackInfo ci,
									   @Local(argsOnly = true, ordinal = 0) Matrix4f positionMatrix,
									   @Local(argsOnly = true, ordinal = 1) Matrix4f projectionMatrix) {
		WorldEffectRenderer.captureMatrices(positionMatrix, projectionMatrix);
	}

	/**
	 * Reflections reconstruct positions with the same matrices and fall back to the fog colour (the Vector4f argument); the
	 * shader sky goes over into it at the horizon.
	 */
	@Inject(method = "render", at = @At("HEAD"))
	private void v1zir$captureReflections(CallbackInfo ci,
										  @Local(argsOnly = true, ordinal = 0) Matrix4f positionMatrix,
										  @Local(argsOnly = true, ordinal = 1) Matrix4f projectionMatrix,
										  @Local(argsOnly = true) Vector4f fogColor) {
		Reflections.captureFrame(positionMatrix, projectionMatrix, fogColor);
		SkyRenderer.captureFrame(positionMatrix, projectionMatrix, fogColor);
	}

	/** The world is fully rendered: reflections and wetness first, then the 3D effects on top, depth tested. */
	@Inject(method = "render", at = @At("TAIL"))
	private void v1zir$renderEffects(CallbackInfo ci, @Local(argsOnly = true) RenderTickCounter tickCounter) {
		float tickDelta = tickCounter.getTickProgress(false);
		GpuTimer.begin(GpuTimer.REFLECTIONS);
		Reflections.render(tickDelta);
		GpuTimer.end(GpuTimer.REFLECTIONS);
		FragScan.render();
		GpuTimer.begin(GpuTimer.WORLD);
		WorldEffectRenderer.render(tickDelta);
		GpuTimer.end(GpuTimer.WORLD);
	}

	/** Pets: the pet, an entity in no world's list, joins the entities this frame draws. */
	@Inject(method = "fillEntityRenderStates", at = @At("RETURN"))
	private void v1zir$pet(CallbackInfo ci, @Local(argsOnly = true) RenderTickCounter tickCounter,
						   @Local(argsOnly = true) WorldRenderState state) {
		PetsModule pets = ModuleManager.get(PetsModule.class);
		if (pets != null && pets.isEnabled()) pets.addTo(state.entityRenderStates, tickCounter.getTickProgress(false));
	}

	/** Kill Effects' finishers: a body they take is gone from the entities of this very frame. */
	@Inject(method = "fillEntityRenderStates", at = @At("HEAD"))
	private void v1zir$finishersBegin(CallbackInfo ci, @Local(argsOnly = true) RenderTickCounter tickCounter) {
		Finishers.prepare(tickCounter.getTickProgress(false));
	}

	/** And their bodies and characters are drawn with the entities. */
	@Inject(method = "pushEntityRenders", at = @At("TAIL"))
	private void v1zir$finishers(MatrixStack matrices, WorldRenderState state, OrderedRenderCommandQueue queue, CallbackInfo ci) {
		Finishers.models(matrices, queue, state.cameraRenderState.pos);
	}

	@Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
	private void v1zir$renderClouds(CallbackInfo ci) {
		if (SkyRenderer.active() && SkyRenderer.hideVanillaClouds()) ci.cancel();
	}

	/**
	 * Block Highlight draws its own outline; it is only told here that vanilla wanted one this frame. Grass and the
	 * like under Winter's snow are not drawn, so they get no outline from either; nor does what is behind the click GUI.
	 */
	@Inject(method = "drawBlockOutline", at = @At("HEAD"), cancellable = true)
	private void v1zir$blockOutline(CallbackInfo ci) {
		if (SnowCover.targetBuried() || WorldGui.aimed() || BlockHighlightModule.replacesOutline()) ci.cancel();
	}

	/** Winter's snow and the reflections know of a block changing at once (SurfaceMap), not a moment later. */
	@Inject(method = "updateBlock", at = @At("TAIL"))
	private void v1zir$blockChanged(BlockView world, BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo ci) {
		SurfaceMap.blockChanged(pos, newState);
		SnowCover.blockChanged(pos);
	}

	@Inject(method = "renderBlockDamage", at = @At("HEAD"), cancellable = true)
	private void v1zir$blockDamage(CallbackInfo ci) {
		if (BreakEffectsModule.hidesCracks()) ci.cancel();
	}
}
