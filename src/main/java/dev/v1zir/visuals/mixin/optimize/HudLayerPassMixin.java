package dev.v1zir.visuals.mixin.optimize;

import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.v1zir.visuals.optimize.HudLayer;
import net.minecraft.client.gl.GlCommandEncoder;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;

/** HUD at screen rate ({@link HudLayer}): a HUD that draws straight into the frame has to do so in every frame. */
@Mixin(GlCommandEncoder.class)
public abstract class HudLayerPassMixin {
	@Inject(method = "createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalInt;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/blaze3d/systems/RenderPass;",
		at = @At("HEAD"))
	private void v1zir$pass(Supplier<String> name, GpuTextureView color, OptionalInt clearColor, @Nullable GpuTextureView depth, OptionalDouble clearDepth,
							CallbackInfoReturnable<RenderPass> cir) {
		HudLayer.pass(color);
	}
}
