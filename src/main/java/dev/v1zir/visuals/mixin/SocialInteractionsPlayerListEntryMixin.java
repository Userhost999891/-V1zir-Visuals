package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.v1zir.visuals.gui.custom.GameWindows;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.multiplayer.SocialInteractionsPlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom UI: the rows of a server's players are soft plates ({@link GameWindows}). */
@Mixin(SocialInteractionsPlayerListEntry.class)
public abstract class SocialInteractionsPlayerListEntryMixin {
	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"))
	private void v1zir$row(DrawContext context, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
		if (!GameWindows.on() || !GameWindows.playerFill(context, x0, y0, x1, y1, color)) original.call(context, x0, y0, x1, y1, color);
	}
}
