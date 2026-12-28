package dev.v1zir.visuals.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.v1zir.visuals.optimize.HitchMonitor;
import dev.v1zir.visuals.render.FrameUniforms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderSystem.class)
public abstract class RenderSystemMixin {
	/** When the game began showing this frame (HitchMonitor.SHOW). */
	@Unique
	private static long v1zir$flipBegun;

	@Inject(method = "flipFrame", at = @At("HEAD"))
	private static void v1zir$flipBegin(CallbackInfo ci) {
		v1zir$flipBegun = HitchMonitor.begin();
	}

	@Inject(method = "flipFrame", at = @At("TAIL"))
	private static void v1zir$flipFrame(CallbackInfo ci) {
		HitchMonitor.end(HitchMonitor.SHOW, v1zir$flipBegun);
		FrameUniforms.flip();
	}
}
