package dev.v1zir.visuals.mixin.optimize;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.v1zir.visuals.optimize.HudLayer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.toast.ToastManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HUD at screen rate ({@link HudLayer}): what comes after the HUD goes with it, and the frame's GUI ends with its picture. */
@Mixin(GameRenderer.class)
public abstract class HudLayerFrameMixin {
	@Shadow
	@Final
	private FogRenderer fogRenderer;

	@WrapWithCondition(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/hud/InGameHud;renderAutosaveIndicator(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"))
	private boolean v1zir$autosave(InGameHud hud, DrawContext context, RenderTickCounter tickCounter) {
		return !HudLayer.kept();
	}

	@WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/toast/ToastManager;draw(Lnet/minecraft/client/gui/DrawContext;)V"))
	private boolean v1zir$toasts(ToastManager toasts, DrawContext context) {
		return !HudLayer.kept();
	}

	@WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;renderDebugHud(Lnet/minecraft/client/gui/DrawContext;)V"))
	private boolean v1zir$debug(InGameHud hud, DrawContext context) {
		return !HudLayer.kept();
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"))
	private void v1zir$picture(CallbackInfo ci, @Local DrawContext context) {
		HudLayer.finish(context, fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
	}
}
