package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.gui.custom.TabsLook;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.client.gui.widget.TabButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom UI: a tab is only its name; the capsule and the drop of glass under it are drawn once for all of them. */
@Mixin(TabButtonWidget.class)
public abstract class TabButtonWidgetMixin {
	@Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
	private void v1zir$name(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		if (!CustomUi.lists()) return;
		TabButtonWidget self = (TabButtonWidget) (Object) this;
		TabsLook.name(context, self);
		if (self.isHovered()) context.setCursor(self.active ? StandardCursors.POINTING_HAND : StandardCursors.NOT_ALLOWED);
		ci.cancel();
	}
}
