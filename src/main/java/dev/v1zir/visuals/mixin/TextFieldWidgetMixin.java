package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Custom UI: text fields sit in a rounded inset box that lights up in the accent colour when focused (in the Glass style
 * a field of LiquidGlassMC's liquid glass).
 */
@Mixin(TextFieldWidget.class)
public abstract class TextFieldWidgetMixin {
	// The only sprite renderWidget draws is the background, and only when drawsBackground() is set;
	// the text, selection and cursor that follow stay vanilla.
	@WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
	private void v1zir$background(DrawContext context, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height,
								  Operation<Void> original) {
		if (!CustomUi.textFields()) {
			original.call(context, pipeline, sprite, x, y, width, height);
			return;
		}
		ClickableWidget widget = (ClickableWidget) (Object) this;
		CustomUi.textField(context, x, y, width, height, widget.isFocused(), widget.isHovered(), widget.isInteractable());
	}

	/** The cursor behind the text is the slim bar it is within it, not an underscore. */
	@WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawText(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;IIIZ)V"))
	private void v1zir$cursor(DrawContext context, TextRenderer renderer, String text, int x, int y, int color, boolean shadow, Operation<Void> original) {
		if ("_".equals(text) && CustomUi.smoothText()) context.fill(x, y - 1, x + 1, y + 1 + renderer.fontHeight, color);
		else original.call(context, renderer, text, x, y, color, shadow);
	}

	/** The box is round at its ends: the text begins and ends a little further in. */
	@ModifyConstant(method = "updateTextPosition", constant = @Constant(intValue = 4))
	private int v1zir$inset(int inset) {
		return CustomUi.textFields() && !Theme.ps5() ? 7 : inset;
	}

	@ModifyConstant(method = "getInnerWidth", constant = @Constant(intValue = 8))
	private int v1zir$insets(int insets) {
		return CustomUi.textFields() && !Theme.ps5() ? 14 : insets;
	}
}
