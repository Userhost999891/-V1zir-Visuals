package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.custom.CustomUi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.AbstractTextWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom UI's smooth text: the name of a screen of the game, at its top, is a heading. */
@Mixin(AbstractTextWidget.class)
public abstract class AbstractTextWidgetMixin {
	@Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
	private void v1zir$heading(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		AbstractTextWidget self = (AbstractTextWidget) (Object) this;
		Screen screen = MinecraftClient.getInstance().currentScreen;
		if (screen == null || self.getMessage() != screen.getTitle() || self.getY() > 40 || !CustomUi.smoothText()) return;
		CustomUi.heading(context, self.getMessage(), self.getX() + self.getWidth() / 2f, self.getY() + self.getHeight() / 2f, screen.width - 24f);
		ci.cancel();
	}
}
