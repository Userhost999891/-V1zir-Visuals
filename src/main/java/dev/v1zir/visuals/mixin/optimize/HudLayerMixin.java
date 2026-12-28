package dev.v1zir.visuals.mixin.optimize;

import dev.v1zir.visuals.optimize.HudLayer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HUD at screen rate ({@link HudLayer}): what the game draws once the overlays and the crosshair are done is not drawn in every frame. */
@Mixin(InGameHud.class)
public abstract class HudLayerMixin {
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;createNewRootLayer()V"), cancellable = true)
	private void v1zir$kept(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
		if (HudLayer.begin(context)) ci.cancel();
	}
}
