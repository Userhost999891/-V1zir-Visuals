package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.custom.SmoothText;
import net.minecraft.client.font.TextDrawable;
import net.minecraft.client.gui.render.state.GlyphGuiElementRenderState;
import net.minecraft.client.texture.TextureSetup;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Smooth text's letters are distance fields: sampled smoothly, where the game samples its letters' pixels as they are. */
@Mixin(GlyphGuiElementRenderState.class)
public abstract class GlyphGuiElementRenderStateMixin {
	@Shadow
	@Final
	private TextDrawable renderable;

	@Inject(method = "textureSetup", at = @At("HEAD"), cancellable = true)
	private void v1zir$smooth(CallbackInfoReturnable<TextureSetup> cir) {
		if (renderable instanceof SmoothText.Drawn letter) cir.setReturnValue(letter.setup());
	}
}
