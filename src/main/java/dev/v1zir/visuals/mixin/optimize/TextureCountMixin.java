package dev.v1zir.visuals.mixin.optimize;

import com.mojang.blaze3d.opengl.GlStateManager;
import dev.v1zir.visuals.optimize.HitchMonitor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Counts the textures made on the graphics card for HitchMonitor: a frame that makes some is in its hitch line. */
@Mixin(GlStateManager.class)
public abstract class TextureCountMixin {
	@Inject(method = "_genTexture", at = @At("HEAD"))
	private static void v1zir$textureMade(CallbackInfoReturnable<Integer> cir) {
		HitchMonitor.textureMade();
	}
}
