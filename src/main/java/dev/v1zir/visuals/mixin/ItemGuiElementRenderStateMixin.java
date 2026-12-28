package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.FadedPicture;
import dev.v1zir.visuals.render.ui.Render2D;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An item drawn while Render2D fades what it draws takes that opacity along (FadedPicture). */
@Mixin(ItemGuiElementRenderState.class)
public abstract class ItemGuiElementRenderStateMixin implements FadedPicture {
	@Unique
	private float v1zir$faded;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void v1zir$fade(CallbackInfo ci) {
		v1zir$faded = 1f - Render2D.opacity();
	}

	@Override
	public float v1zir$faded() {
		return v1zir$faded;
	}

	@Override
	public void v1zir$setFaded(float faded) {
		v1zir$faded = faded;
	}
}
