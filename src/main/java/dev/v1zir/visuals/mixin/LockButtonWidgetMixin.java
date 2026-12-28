package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.render.font.Icons;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.LockButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom UI: the lock beside the difficulty is a button with the interface's lock on it. */
@Mixin(LockButtonWidget.class)
public abstract class LockButtonWidgetMixin {
	@Inject(method = "drawIcon", at = @At("HEAD"), cancellable = true)
	private void v1zir$lock(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		if (!CustomUi.buttons()) return;
		LockButtonWidget self = (LockButtonWidget) (Object) this;
		CustomUi.iconButton(context, self.getX(), self.getY(), self.getWidth(), self.getHeight(), self.isLocked() ? Icons.LOCK : Icons.UNLOCK,
			self.isSelected(), self.active);
		ci.cancel();
	}
}
