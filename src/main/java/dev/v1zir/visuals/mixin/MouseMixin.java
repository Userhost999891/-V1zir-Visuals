package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.gui.hud.HudDrag;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.visuals.CameraTweaksModule;
import dev.v1zir.visuals.module.impl.visuals.ZoomModule;
import net.minecraft.client.MinecraftClient;
import dev.v1zir.visuals.module.impl.hud.WindowHudModule;
import dev.v1zir.visuals.module.impl.hud.WindowScreenModule;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While zooming, or with the camera scroll key held, the wheel adjusts the camera instead of the hotbar; with the crosshair
 * on the click GUI in the world, the wheel and the buttons are its.
 */
@Mixin(Mouse.class)
public abstract class MouseMixin {
	@Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
	private void v1zir$cameraScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (vertical == 0 || mc.currentScreen != null || mc.player == null) return;
		if (WorldGui.scroll(vertical)) {
			ci.cancel();
			return;
		}
		ZoomModule zoom = ModuleManager.get(ZoomModule.class);
		CameraTweaksModule tweaks = ModuleManager.get(CameraTweaksModule.class);
		if (zoom != null && zoom.isEnabled() && zoom.onScroll(vertical)
			|| tweaks != null && tweaks.isEnabled() && tweaks.onScroll(vertical)) {
			ci.cancel();
		}
	}

	/** Window Screen: a click with the crosshair on the app's panel goes to the app, not to the game. */
	@Inject(method = "onMouseButton", at = @At("HEAD"), cancellable = true)
	private void v1zir$windowScreenClick(long window, MouseInput input, int action, CallbackInfo ci) {
		// A HUD element dragged in the chat or the HUD editor is let go with the left button, wherever it is released.
		HudDrag.mouseButton(input.button(), action);
		// Window HUD: a press that went to the app is let go there too, wherever the mouse is.
		WindowHudModule.button(input.button(), action);
		if (WorldGui.click(input, action) || WindowScreenModule.click(input.button(), action)) ci.cancel();
	}
}
