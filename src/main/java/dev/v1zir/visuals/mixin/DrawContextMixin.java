package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.gui.custom.ListLook;
import dev.v1zir.visuals.gui.custom.SmoothText;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * What the game's inventories draw as buttons without being widgets (the creative tabs, the enchantments on offer,
 * the stonecutter's recipes, the loom's patterns) is a place for the D-pad, where it is drawn.
 */
@Mixin(DrawContext.class)
public abstract class DrawContextMixin {
	@Inject(method = "drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V", at = @At("HEAD"))
	private void v1zir$target(RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, CallbackInfo ci) {
		if (Targets.collecting() && pressable(sprite.getPath())) Targets.addDrawn((DrawContext) (Object) this, x, y, width, height);
	}

	/** The lines and bands across the game's menus are left out where its lists lie on cards (Custom UI's Lists). */
	@Inject(method = "drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V", at = @At("HEAD"), cancellable = true)
	private void v1zir$noLines(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int width, int height, int textureWidth,
							   int textureHeight, CallbackInfo ci) {
		if (ListLook.hides(texture)) ci.cancel();
	}

	/** The counts of the stacks, with Custom UI's smooth text. */
	@WrapOperation(method = "drawStackCount", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawText(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;IIIZ)V"))
	private void v1zir$count(DrawContext context, TextRenderer renderer, String count, int x, int y, int color, boolean shadow, Operation<Void> original,
							 @Local(argsOnly = true, ordinal = 0) int itemX, @Local(argsOnly = true, ordinal = 1) int itemY) {
		if (!SmoothText.count(context, count, itemX, itemY)) original.call(context, renderer, count, x, y, color, shadow);
	}

	private static boolean pressable(String path) {
		if (!path.startsWith("container/")) return false;
		return path.startsWith("container/creative_inventory/tab_")
			|| path.startsWith("container/enchanting_table/enchantment_slot") && !path.endsWith("disabled")
			|| path.startsWith("container/stonecutter/recipe")
			|| path.startsWith("container/loom/pattern");
	}
}
