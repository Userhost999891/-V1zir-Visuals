package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.custom.GameToasts;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.AdvancementToast;
import net.minecraft.client.toast.Toast;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An advancement's toast in the Theme style (gui/custom/GameToasts), with Custom UI's Toasts on. */
@Mixin(AdvancementToast.class)
public abstract class AdvancementToastMixin {
	@Shadow
	@Final
	private AdvancementEntry advancement;

	@Inject(method = "draw", at = @At("HEAD"), cancellable = true)
	private void v1zir$draw(DrawContext ctx, TextRenderer tr, long time, CallbackInfo ci) {
		if (!GameToasts.on()) return;
		Toast self = (Toast) (Object) this;
		GameToasts.advancement(ctx, tr, advancement.value().display().orElse(null), time, self.getWidth(), self.getHeight());
		ci.cancel();
	}
}
