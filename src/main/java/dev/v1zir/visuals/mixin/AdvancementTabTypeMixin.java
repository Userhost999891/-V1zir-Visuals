package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.gui.custom.GameWindows;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom UI: the advancements' tabs are tiles beside the window ({@link GameWindows}). */
@Mixin(targets = "net.minecraft.client.gui.screen.advancement.AdvancementTabType")
public abstract class AdvancementTabTypeMixin {
	@WrapOperation(method = "drawBackground", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
	private void v1zir$tile(DrawContext context, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, Operation<Void> original,
							@Local(argsOnly = true) boolean selected) {
		if (GameWindows.on()) GameWindows.tab(context, ((Enum<?>) (Object) this).name(), x, y, width, height, selected);
		else original.call(context, pipeline, sprite, x, y, width, height);
	}

	@WrapOperation(method = "drawIcon", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawItemWithoutEntity(Lnet/minecraft/item/ItemStack;II)V"))
	private void v1zir$item(DrawContext context, ItemStack stack, int x, int y, Operation<Void> original) {
		if (!GameWindows.on()) {
			original.call(context, stack, x, y);
			return;
		}
		String side = ((Enum<?>) (Object) this).name();
		context.getMatrices().pushMatrix();
		context.getMatrices().translate(GameWindows.itemShift(side, true), GameWindows.itemShift(side, false));
		original.call(context, stack, x, y);
		context.getMatrices().popMatrix();
	}
}
