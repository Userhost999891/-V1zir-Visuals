package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.gui.custom.Glider;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every widget of the game a screen draws, wherever it sits (a recipe book's buttons too), is a place for the D-pad; the scrolling ones glide. */
@Mixin(ClickableWidget.class)
public abstract class ClickableWidgetMixin {
	/** The game's scrolling parts move on before they lay out what they draw. */
	@Inject(method = "render", at = @At("HEAD"))
	private void v1zir$glide(CallbackInfo ci) {
		if (this instanceof Glider glider) glider.v1zir$glide();
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void v1zir$target(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		if (!Targets.collecting()) return;
		ClickableWidget self = (ClickableWidget) (Object) this;
		if (self.visible && self.active) Targets.addDrawn(context, self.getX(), self.getY(), self.getWidth(), self.getHeight());
	}
}
