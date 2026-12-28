package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.custom.GameToasts;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.Toast;
import net.minecraft.client.toast.TutorialToast;
import net.minecraft.text.OrderedText;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** A tutorial hint's toast in the Theme style, with Custom UI's Toasts on. */
@Mixin(TutorialToast.class)
public abstract class TutorialToastMixin {
	@Shadow
	@Final
	private TutorialToast.Type type;
	@Shadow
	@Final
	private List<OrderedText> text;
	@Shadow
	@Final
	private boolean hasProgressBar;
	@Shadow
	private float lastProgress;

	@Inject(method = "draw", at = @At("HEAD"), cancellable = true)
	private void v1zir$draw(DrawContext ctx, TextRenderer tr, long time, CallbackInfo ci) {
		if (!GameToasts.on()) return;
		Toast self = (Toast) (Object) this;
		GameToasts.tutorial(ctx, tr, type, text, hasProgressBar, lastProgress, self.getWidth(), self.getHeight());
		ci.cancel();
	}
}
