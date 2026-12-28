package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.gui.custom.GameWindows;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.advancement.AdvancementTab;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom UI: the advancements' tree lies on the pane's page instead of on rows of a block's picture ({@link GameWindows}). */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabMixin {
	@WrapOperation(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V"))
	private void v1zir$ground(DrawContext context, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int width, int height,
							  int textureWidth, int textureHeight, Operation<Void> original) {
		if (!GameWindows.on()) original.call(context, pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
	}

	@WrapOperation(method = "drawWidgetTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"))
	private void v1zir$dim(DrawContext context, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
		if (GameWindows.on()) GameWindows.dim(context, color);
		else original.call(context, x0, y0, x1, y1, color);
	}
}
