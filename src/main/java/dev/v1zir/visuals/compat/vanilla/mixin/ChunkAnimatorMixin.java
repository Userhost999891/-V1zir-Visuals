package dev.v1zir.visuals.compat.vanilla.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.v1zir.visuals.render.world.ChunkAnimation;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Chunk Animator on the game's renderer: each section's draws get a model-view matrix of their own (the chunk section
 * uniforms), which is moved while the section comes in (ChunkAnimation).
 */
@Mixin(WorldRenderer.class)
public abstract class ChunkAnimatorMixin {
	private static final String SECTION = "Lnet/minecraft/client/gl/DynamicUniforms$ChunkSectionsValue;<init>(Lorg/joml/Matrix4fc;IIIFII)V";

	@Inject(method = "renderBlockLayers", at = @At("HEAD"))
	private void v1zir$beginChunkAnimation(CallbackInfoReturnable<?> cir) {
		ChunkAnimation.beginVanilla();
	}

	@ModifyArg(method = "renderBlockLayers", at = @At(value = "INVOKE", target = SECTION), index = 0)
	private Matrix4fc v1zir$chunkAnimation(Matrix4fc modelView, @Local ChunkBuilder.BuiltChunk chunk) {
		return ChunkAnimation.vanilla(modelView, chunk);
	}
}
