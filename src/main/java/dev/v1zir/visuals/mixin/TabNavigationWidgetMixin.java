package dev.v1zir.visuals.mixin;

import com.google.common.collect.ImmutableList;
import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.gui.custom.TabsLook;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TabButtonWidget;
import net.minecraft.client.gui.widget.TabNavigationWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom UI: the tabs of the game's screens in one capsule, a drop of glass gliding to the open one ({@link TabsLook}). */
@Mixin(TabNavigationWidget.class)
public abstract class TabNavigationWidgetMixin {
	@Shadow
	@Final
	private ImmutableList<TabButtonWidget> tabButtons;
	@Unique
	private final TabsLook v1zir$look = new TabsLook();

	@Inject(method = "render", at = @At("HEAD"))
	private void v1zir$capsule(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		if (CustomUi.lists()) v1zir$look.capsule(context, tabButtons);
	}
}
