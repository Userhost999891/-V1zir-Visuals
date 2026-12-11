package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.render.emote.EmotePose;
import dev.v1zir.visuals.render.world.MarkedRenderState;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emotes: a player doing an emote takes its pose, on the body model and on the armour models posed with it. */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
	@Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V", at = @At("TAIL"))
	private void v1zir$emote(BipedEntityRenderState state, CallbackInfo ci) {
		EmotePose pose = ((MarkedRenderState) state).v1zir$emote();
		if (pose != null) pose.applyModel((BipedEntityModel<?>) (Object) this);
	}
}
