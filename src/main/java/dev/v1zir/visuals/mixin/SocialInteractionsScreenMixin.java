package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.gui.custom.GameWindows;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.ui.Render2D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.multiplayer.SocialInteractionsScreen;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom UI: the list of a server's players lies on a pane ({@link GameWindows}). */
@Mixin(SocialInteractionsScreen.class)
public abstract class SocialInteractionsScreenMixin {
	@WrapOperation(method = "renderBackground", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
	private void v1zir$pane(DrawContext context, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, Operation<Void> original) {
		if (!GameWindows.on()) original.call(context, pipeline, sprite, x, y, width, height);
		else if (sprite.getPath().endsWith("search")) Render2D.icon(context, Icons.SEARCH, x + width / 2f, y + height / 2f, 9f, 0xC8FFFFFF);
		else GameWindows.players(context, x, y, width, height);
	}
}
