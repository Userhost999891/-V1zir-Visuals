package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.custom.GameToasts;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.NowPlayingToast;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The music now playing in the Theme style, with Custom UI's Toasts on: the toast and wherever else the game shows it
 * draw through the same static method, the size the game works out for it kept.
 */
@Mixin(NowPlayingToast.class)
public abstract class NowPlayingToastMixin {
	@Shadow
	@Final
	private static Identifier MUSIC_NOTES_ICON;
	@Shadow
	private static int musicNotesIconColor;

	@Shadow
	private static String getCurrentMusicTranslationKey() {
		throw new AssertionError();
	}

	@Shadow
	private static Text getMusicText(String key) {
		throw new AssertionError();
	}

	@Shadow
	private static int getMusicTextWidth(String key, TextRenderer tr) {
		throw new AssertionError();
	}

	@Inject(method = "draw(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;)V", at = @At("HEAD"), cancellable = true)
	private static void v1zir$draw(DrawContext ctx, TextRenderer tr, CallbackInfo ci) {
		if (!GameToasts.on()) return;
		String key = getCurrentMusicTranslationKey();
		if (key != null) {
			// 30: the height the game draws it at.
			GameToasts.nowPlaying(ctx, tr, getMusicText(key), MUSIC_NOTES_ICON, musicNotesIconColor, getMusicTextWidth(key, tr), 30);
		}
		ci.cancel();
	}
}
