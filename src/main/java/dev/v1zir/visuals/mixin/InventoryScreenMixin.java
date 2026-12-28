package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.v1zir.visuals.gui.custom.CustomInventory;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The survival inventory draws its own "Crafting" label in vanilla's dark grey: light, in the client's font. */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
	@WrapOperation(method = "drawForeground", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/DrawContext;drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;IIIZ)V"))
	private void v1zir$label(DrawContext context, TextRenderer renderer, Text text, int x, int y, int color, boolean shadow,
							 Operation<Void> original) {
		if (color != CustomInventory.VANILLA_LABEL || !CustomInventory.handles((InventoryScreen) (Object) this)) {
			original.call(context, renderer, text, x, y, color, shadow);
		} else if (!CustomInventory.label(context, text, x, y)) {
			original.call(context, renderer, text, x, y, CustomInventory.labelColor(), shadow);
		}
	}
}
