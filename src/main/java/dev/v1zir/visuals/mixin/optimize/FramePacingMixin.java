package dev.v1zir.visuals.mixin.optimize;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.v1zir.visuals.optimize.FramePacer;
import dev.v1zir.visuals.optimize.HitchMonitor;
import dev.v1zir.visuals.optimize.Optimizations;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Frame pacing: the wait for the next frame at a capped frame rate keeps an even beat (FramePacer). The wait, the
 * pacer's or the game's own, is timed for the hitch monitor (HitchMonitor.CAP).
 */
@Mixin(RenderSystem.class)
public abstract class FramePacingMixin {
	@Unique
	private static long v1zir$waitBegun;

	@Inject(method = "limitDisplayFPS", at = @At("HEAD"), cancellable = true, require = 0)
	private static void v1zir$pace(int fps, CallbackInfo ci) {
		v1zir$waitBegun = HitchMonitor.begin();
		if (Optimizations.pacing() && FramePacer.limit(fps)) {
			HitchMonitor.end(HitchMonitor.CAP, v1zir$waitBegun);
			ci.cancel();
		}
	}

	@Inject(method = "limitDisplayFPS", at = @At("TAIL"), require = 0)
	private static void v1zir$waited(int fps, CallbackInfo ci) {
		HitchMonitor.end(HitchMonitor.CAP, v1zir$waitBegun);
	}
}
