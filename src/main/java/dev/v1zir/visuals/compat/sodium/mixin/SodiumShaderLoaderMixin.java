package dev.v1zir.visuals.compat.sodium.mixin;

import dev.v1zir.visuals.render.world.ChunkAnimation;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chunk Animator on Sodium: its chunk vertex shader gets the lines that move a section while it comes in. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader", remap = false)
public abstract class SodiumShaderLoaderMixin {
	@Inject(method = "getShaderSource", at = @At("RETURN"), cancellable = true)
	private static void v1zir$chunkAnimation(Identifier name, CallbackInfoReturnable<String> cir) {
		if ("sodium".equals(name.getNamespace()) && "blocks/block_layer_opaque.vsh".equals(name.getPath())) {
			cir.setReturnValue(ChunkAnimation.patchSodium(cir.getReturnValue()));
		}
	}
}
