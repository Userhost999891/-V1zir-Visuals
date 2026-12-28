package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.gui.FadedPicture;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.OversizedItemGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Pictures of entities and of large items fade with the GUI they are on (FadedPicture). */
@Mixin(SpecialGuiElementRenderer.class)
public abstract class SpecialGuiElementRendererMixin {
	@ModifyConstant(method = "renderElement", constant = @Constant(intValue = -1))
	private int v1zir$fade(int white, SpecialGuiElementRenderState element) {
		if (element instanceof EntityGuiElementRenderState entity) return FadedPicture.color(entity.renderState(), white);
		if (element instanceof OversizedItemGuiElementRenderState item) return FadedPicture.color(item.guiItemRenderState(), white);
		return white;
	}
}
