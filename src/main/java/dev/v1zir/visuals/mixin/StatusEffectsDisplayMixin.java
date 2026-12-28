package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.gui.custom.GameEffects;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.StatusEffectsDisplay;
import net.minecraft.entity.effect.StatusEffectInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;

/** The status effects beside the inventory in the Theme style (gui/custom/GameEffects), with Custom UI's Inventory on. */
@Mixin(StatusEffectsDisplay.class)
public abstract class StatusEffectsDisplayMixin {
	@Shadow
	@Final
	private HandledScreen<?> parent;

	@Inject(method = "drawStatusEffects", at = @At("HEAD"), cancellable = true)
	private void v1zir$draw(DrawContext ctx, Collection<StatusEffectInstance> effects, int x, int step, int mouseX, int mouseY, int maxWidth,
							CallbackInfo ci) {
		if (!CustomUi.inventory()) return;
		int top = ((HandledScreenAccessor) parent).v1zir$y();
		GameEffects.draw(ctx, parent.getTextRenderer(), effects, x, top, step, mouseX, mouseY, maxWidth);
		ci.cancel();
	}
}
