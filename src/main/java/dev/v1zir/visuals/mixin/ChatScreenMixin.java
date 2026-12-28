package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import dev.v1zir.visuals.gui.hud.bk.BkChat;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** With the Chat module on, the chat screen's dark input bar gives way to the module's own input (gui/hud/bk/BkChat). */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
	@WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"), require = 0)
	private boolean v1zir$inputBar(DrawContext context, int x1, int y1, int x2, int y2, int color) {
		return !BkChat.on();
	}
}
