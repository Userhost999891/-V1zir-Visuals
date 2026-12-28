package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.V1zirClient;
import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.module.impl.hud.WindowHudModule;
import net.minecraft.client.Keyboard;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public abstract class KeyboardMixin {
	@Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
	private void v1zir$onKey(long window, int action, KeyInput input, CallbackInfo ci) {
		// An app on the Window HUD taking the keys (clicked into, with the chat open) gets them before the chat.
		if (WindowHudModule.key(input.key(), input.scancode(), input.modifiers(), action)) {
			ci.cancel();
			return;
		}
		if (WorldGui.key(input, action) || V1zirClient.onKey(input.key(), action)) ci.cancel();
	}

	/** Characters typed go to an app on the Window HUD taking the keys, instead of the chat's line, or into the GUI in the world. */
	@Inject(method = "onChar", at = @At("HEAD"), cancellable = true)
	private void v1zir$onChar(long window, CharInput input, CallbackInfo ci) {
		if (input.isValidChar() && WindowHudModule.chars(input.asString()) || WorldGui.chars(input)) ci.cancel();
	}
}
