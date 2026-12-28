package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.gui.custom.CustomUi;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.CheckboxWidget;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom UI: check boxes fill with the accent, their tick growing in. */
@Mixin(CheckboxWidget.class)
public abstract class CheckboxWidgetMixin {
	@WrapOperation(method = "drawIcon", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIII)V"))
	private void v1zir$box(DrawContext context, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, int color,
						   Operation<Void> original) {
		if (!CustomUi.buttons()) {
			original.call(context, pipeline, sprite, x, y, width, height, color);
			return;
		}
		CheckboxWidget self = (CheckboxWidget) (Object) this;
		CustomUi.checkbox(context, x, y, width, self.isChecked(), self.isSelected(), color >>> 24);
	}
}
