package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.gui.custom.GameWindows;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom UI: the advancements' window is a pane with the tree on a page of its own ({@link GameWindows}). */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenMixin {
	/** The game's window is a picture with a hole, drawn over the tree; the pane goes under it. */
	@Inject(method = "drawAdvancementTree", at = @At("HEAD"))
	private void v1zir$window(DrawContext context, int x, int y, CallbackInfo ci) {
		if (GameWindows.on()) GameWindows.advancements(context, x, y);
	}

	@WrapOperation(method = "drawAdvancementTree", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"))
	private void v1zir$empty(DrawContext context, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
		if (!GameWindows.on()) original.call(context, x0, y0, x1, y1, color);
	}

	@WrapOperation(method = "drawWindow", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V"))
	private void v1zir$picture(DrawContext context, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int width, int height,
							   int textureWidth, int textureHeight, Operation<Void> original) {
		if (!GameWindows.on()) original.call(context, pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
	}

	@WrapOperation(method = "drawWindow", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;IIIZ)V"))
	private void v1zir$title(DrawContext context, TextRenderer renderer, Text title, int x, int y, int color, boolean shadow, Operation<Void> original) {
		if (GameWindows.on()) GameWindows.title(context, title, x, y);
		else original.call(context, renderer, title, x, y, color, shadow);
	}
}
