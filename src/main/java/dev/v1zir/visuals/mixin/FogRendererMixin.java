package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.render.sky.SkyRenderer;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The fog over the land takes the colour of the shader sky's horizon ("Sync fog"); under water and the like it stays the game's. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	@Inject(method = "getFogColor", at = @At("RETURN"), cancellable = true)
	private void v1zir$getFogColor(Camera camera, float tickDelta, ClientWorld world, int viewDistance, float skyDarkness, CallbackInfoReturnable<Vector4f> cir) {
		if (camera.getSubmersionType() != CameraSubmersionType.NONE) return;
		if (camera.getFocusedEntity() instanceof LivingEntity entity
			&& (entity.hasStatusEffect(StatusEffects.BLINDNESS) || entity.hasStatusEffect(StatusEffects.DARKNESS))) return;
		int color = SkyRenderer.fogOverride(world, camera, tickDelta);
		if (color == 0) return;
		Vector4f original = cir.getReturnValue();
		float bright = 1f - 0.35f * skyDarkness;
		cir.setReturnValue(new Vector4f(ColorUtil.red(color) / 255f * bright, ColorUtil.green(color) / 255f * bright, ColorUtil.blue(color) / 255f * bright,
			original != null ? original.w : 1f));
	}
}
