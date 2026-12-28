package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.gui.custom.GameWindows;
import net.minecraft.advancement.AdvancementProgress;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.advancement.AdvancementWidget;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom UI: the advancements as tiles, their lines and the box with their words ({@link GameWindows}). */
@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetMixin {
	@Shadow
	private @Nullable AdvancementProgress progress;
	@Shadow
	@Final
	private int width;

	/** The game draws every line twice, first a black border round it: the page needs none. */
	@Inject(method = "renderLines", at = @At("HEAD"), cancellable = true)
	private void v1zir$border(DrawContext context, int x, int y, boolean border, CallbackInfo ci) {
		if (border && GameWindows.on()) ci.cancel();
	}

	@ModifyArg(method = "renderLines", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawHorizontalLine(IIII)V"), index = 3)
	private int v1zir$across(int color) {
		return GameWindows.on() ? GameWindows.line(progress != null && progress.isDone()) : color;
	}

	@ModifyArg(method = "renderLines", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawVerticalLine(IIII)V"), index = 3)
	private int v1zir$down(int color) {
		return GameWindows.on() ? GameWindows.line(progress != null && progress.isDone()) : color;
	}

	@WrapOperation(method = {"renderWidgets", "drawTooltip"}, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
	private void v1zir$shape(DrawContext context, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, Operation<Void> original) {
		String path = sprite.getPath();
		if (!GameWindows.on()) original.call(context, pipeline, sprite, x, y, w, h);
		else if (path.contains("_frame_")) GameWindows.frame(context, path, x, y);
		else if (path.endsWith("title_box")) GameWindows.tooltip(context, x, y, w, h);
		else GameWindows.bar(context, path, x, y, w, h, x, x + w);
	}

	/** The words under or over the name keep away from its bar. */
	@ModifyArg(method = "drawTooltip", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screen/advancement/AdvancementWidget;drawText(Lnet/minecraft/client/gui/DrawContext;Ljava/util/List;III)V", ordinal = 2), index = 3)
	private int v1zir$above(int y) {
		return GameWindows.on() ? y - 3 : y;
	}

	@ModifyArg(method = "drawTooltip", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screen/advancement/AdvancementWidget;drawText(Lnet/minecraft/client/gui/DrawContext;Ljava/util/List;III)V", ordinal = 3), index = 3)
	private int v1zir$below(int y) {
		return GameWindows.on() ? y + 2 : y;
	}

	/** Partly reached: the bar in two pieces, the first reaching as far as the progress. */
	@WrapOperation(method = "drawTooltip", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIIIIII)V"))
	private void v1zir$piece(DrawContext context, RenderPipeline pipeline, Identifier sprite, int textureWidth, int textureHeight, int u, int v,
							 int x, int y, int w, int h, Operation<Void> original) {
		if (GameWindows.on()) GameWindows.bar(context, sprite.getPath(), u == 0 ? x : x + w - width, y, width, h, x, x + w);
		else original.call(context, pipeline, sprite, textureWidth, textureHeight, u, v, x, y, w, h);
	}
}
