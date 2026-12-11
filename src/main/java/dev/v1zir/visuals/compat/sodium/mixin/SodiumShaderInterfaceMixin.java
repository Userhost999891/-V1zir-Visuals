package dev.v1zir.visuals.compat.sodium.mixin;

import dev.v1zir.visuals.render.world.ChunkAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chunk Animator on Sodium: each terrain pass, with its chunk program bound, the settings go into the shader. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.shader.DefaultShaderInterface", remap = false)
public abstract class SodiumShaderInterfaceMixin {
	@Inject(method = "setupState", at = @At("TAIL"))
	private void v1zir$chunkAnimation(CallbackInfo ci) {
		ChunkAnimation.sodiumPass();
	}
}
