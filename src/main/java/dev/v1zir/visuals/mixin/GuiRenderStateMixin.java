package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.render.ui.GuiBatcher;
import net.minecraft.client.gui.render.state.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Render2D's elements wait in GuiBatcher and reach the game's GUI state in batches: before anything else is added to
 * the state (the game's elements, items, text, pictures) or its layers change (a new root layer, the blur), the waiting
 * ones go in first, so everything keeps the order it was drawn in.
 */
@Mixin(GuiRenderState.class)
public abstract class GuiRenderStateMixin {
	@Inject(method = "addSimpleElement", at = @At("HEAD"), require = 1)
	private void v1zir$beforeSimple(CallbackInfo ci) {
		GuiBatcher.before((GuiRenderState) (Object) this);
	}

	@Inject(method = "addItem", at = @At("HEAD"), require = 1)
	private void v1zir$beforeItem(CallbackInfo ci) {
		GuiBatcher.before((GuiRenderState) (Object) this);
	}

	@Inject(method = "addText", at = @At("HEAD"), require = 1)
	private void v1zir$beforeText(CallbackInfo ci) {
		GuiBatcher.before((GuiRenderState) (Object) this);
	}

	@Inject(method = "addSpecialElement", at = @At("HEAD"), require = 1)
	private void v1zir$beforeSpecial(CallbackInfo ci) {
		GuiBatcher.before((GuiRenderState) (Object) this);
	}

	@Inject(method = "createNewRootLayer", at = @At("HEAD"), require = 1)
	private void v1zir$beforeRootLayer(CallbackInfo ci) {
		GuiBatcher.before((GuiRenderState) (Object) this);
	}

	@Inject(method = "applyBlur", at = @At("HEAD"), require = 1)
	private void v1zir$beforeBlur(CallbackInfo ci) {
		GuiBatcher.before((GuiRenderState) (Object) this);
	}

	@Inject(method = "clear", at = @At("HEAD"), require = 1)
	private void v1zir$cleared(CallbackInfo ci) {
		GuiBatcher.cleared((GuiRenderState) (Object) this);
	}
}
