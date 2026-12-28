package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.gui.custom.MenuRows;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerServerListWidget;
import net.minecraft.client.gui.screen.pack.PackListWidget;
import net.minecraft.client.gui.screen.world.WorldListWidget;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom UI: the pictures and signs in the rows of the world, server and pack lists ({@link MenuRows}). */
@Mixin({WorldListWidget.WorldEntry.class, MultiplayerServerListWidget.ServerEntry.class, PackListWidget.ResourcePackEntry.class})
public abstract class ListRowsMixin {
	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"))
	private void v1zir$fill(DrawContext context, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
		if (!CustomUi.lists() || !MenuRows.fill(context, x0, y0, x1, y1, color)) original.call(context, x0, y0, x1, y1, color);
	}

	@WrapOperation(method = {"render", "draw"}, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V"))
	private void v1zir$picture(DrawContext context, RenderPipeline pipeline, Identifier id, int x, int y, float u, float v, int width, int height,
							   int textureWidth, int textureHeight, Operation<Void> original) {
		if (CustomUi.lists()) MenuRows.picture(context, id, x, y, width, height);
		else original.call(context, pipeline, id, x, y, u, v, width, height, textureWidth, textureHeight);
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
	private void v1zir$sign(DrawContext context, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, Operation<Void> original) {
		if (!CustomUi.lists() || !MenuRows.sprite(context, sprite, x, y, width, height)) original.call(context, pipeline, sprite, x, y, width, height);
	}
}
