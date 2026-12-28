package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.v1zir.visuals.gui.custom.SmoothText;
import net.minecraft.client.font.GlyphProvider;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.StyleSpriteSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom UI: the letters of the game's own interface text, for its widths as for its drawing ({@link SmoothText}). */
@Mixin(TextRenderer.class)
public abstract class TextRendererMixin {
	@ModifyReturnValue(method = "getGlyphs", at = @At("RETURN"))
	private GlyphProvider v1zir$smooth(GlyphProvider glyphs, @Local(argsOnly = true) StyleSpriteSource source) {
		return SmoothText.over(source, glyphs);
	}
}
