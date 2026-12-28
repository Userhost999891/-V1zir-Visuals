package dev.v1zir.visuals.mixin.browser;

import dev.v1zir.visuals.browser.Browser;
import net.dimaskama.mcef.impl.MCEFModern;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Quitting the game while Chromium runs: MCEF waits on the game's thread for Chromium to finish starting, however long
 * that takes (unpacking it the first time, or a start that never ends), and the window stops answering. Browser.shutdown
 * closes the pages and Chromium instead, waiting a few seconds at most.
 */
@Mixin(value = MCEFModern.class, remap = false)
public abstract class MCEFModernMixin {
	@Inject(method = "onClientStopping", at = @At("HEAD"), cancellable = true, require = 0)
	private static void v1zir$quitWithoutHanging(MinecraftClient client, CallbackInfo ci) {
		ci.cancel();
		Browser.shutdown();
	}
}
