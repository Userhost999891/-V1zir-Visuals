package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.custom.GameToasts;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.client.toast.Toast;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** A system message's toast (a world backup, a pack that failed...) in the Theme style, with Custom UI's Toasts on. */
@Mixin(SystemToast.class)
public abstract class SystemToastMixin {
	@Shadow
	private Text title;
	@Shadow
	private List<OrderedText> lines;

	@Inject(method = "draw", at = @At("HEAD"), cancellable = true)
	private void v1zir$draw(DrawContext ctx, TextRenderer tr, long time, CallbackInfo ci) {
		if (!GameToasts.on()) return;
		Toast self = (Toast) (Object) this;
		GameToasts.system(ctx, tr, title, lines, self.getWidth(), self.getHeight());
		ci.cancel();
	}
}
