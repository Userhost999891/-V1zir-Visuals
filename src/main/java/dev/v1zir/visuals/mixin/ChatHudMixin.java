package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.hud.bk.BkChat;
import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * With the Chat module on, the game's own chat is neither drawn nor pointed at: its lines are laid out nowhere, so a
 * click or a hover over the bubbles (gui/hud/bk/BkChat) never finds a line of its hidden layout.
 */
@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
	@Inject(method = "render(Lnet/minecraft/client/gui/hud/ChatHud$Backend;IIZ)V", at = @At("HEAD"), cancellable = true)
	private void v1zir$bubbles(CallbackInfo ci) {
		if (BkChat.on()) ci.cancel();
	}
}
