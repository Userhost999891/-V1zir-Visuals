package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.custom.GameToasts;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.RecipeToast;
import net.minecraft.client.toast.Toast;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * The new recipes toast in the Theme style, with Custom UI's Toasts on. Its items come in a record the game keeps to
 * its own package, read through RecipeToastItemsAccessor.
 */
@Mixin(RecipeToast.class)
public abstract class RecipeToastMixin {
	@Shadow
	@Final
	private static Text TITLE;
	@Shadow
	@Final
	private static Text DESCRIPTION;
	@Shadow
	@Final
	private List<?> displayItems;
	@Shadow
	private int currentItemsDisplayed;

	@Inject(method = "draw", at = @At("HEAD"), cancellable = true)
	private void v1zir$draw(DrawContext ctx, TextRenderer tr, long time, CallbackInfo ci) {
		if (!GameToasts.on() || displayItems.isEmpty()) return;
		Object shown = displayItems.get(Math.floorMod(currentItemsDisplayed, displayItems.size()));
		if (!(shown instanceof RecipeToastItemsAccessor items)) return;
		Toast self = (Toast) (Object) this;
		GameToasts.recipe(ctx, tr, TITLE, DESCRIPTION, items.v1zir$category(), items.v1zir$unlocked(), self.getWidth(), self.getHeight());
		ci.cancel();
	}
}
