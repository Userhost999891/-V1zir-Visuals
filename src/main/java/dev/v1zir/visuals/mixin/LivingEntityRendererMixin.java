package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.v1zir.visuals.module.impl.effects.ChamsModule;
import dev.v1zir.visuals.render.emote.EmotePose;
import dev.v1zir.visuals.render.model.Characters;
import dev.v1zir.visuals.render.model.ModelAsset;
import dev.v1zir.visuals.render.model.WearablesFeature;
import dev.v1zir.visuals.render.world.MarkedRenderState;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Kill Effects: a body a finisher has taken is not drawn at all (no model, armour or held items). Chams: the
 * body model is captured as it is submitted, and the styles that replace the body skip vanilla's draw. Characters:
 * your player turned into one is drawn as the character's model instead, without its features (armour, held items,
 * cape, cosmetics). Cosmetics tab cards: a picture of one of bkclient's cosmetics draws only that, not the player.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	private static final String RENDER = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V";
	private static final String SUBMIT_MODEL = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/texture/Sprite;ILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V";
	private static final String FEATURE_RENDER = "Lnet/minecraft/client/render/entity/feature/FeatureRenderer;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/EntityRenderState;FF)V";

	@Inject(method = RENDER, at = @At("HEAD"), cancellable = true)
	private void v1zir$hideShattered(LivingEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera,
									 CallbackInfo ci) {
		if (((MarkedRenderState) state).v1zir$hidden()) ci.cancel();
	}

	/** Emotes: the whole figure leans, turns and lifts with the emote, after vanilla has turned it to its facing. */
	@Inject(method = "setupTransforms", at = @At("TAIL"))
	private void v1zir$emoteRoot(LivingEntityRenderState state, MatrixStack matrices, float bodyYaw, float baseHeight, CallbackInfo ci) {
		EmotePose pose = ((MarkedRenderState) state).v1zir$emote();
		if (pose != null) pose.applyRoot(matrices);
	}

	@WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = SUBMIT_MODEL))
	private <S> void v1zir$chams(OrderedRenderCommandQueue queue, Model<? super S> model, S state, MatrixStack matrices, RenderLayer layer, int light,
								 int overlay, int tint, Sprite sprite, int outlineColor, ModelCommandRenderer.CrumblingOverlayCommand crumbling,
								 Operation<Void> original) {
		if (state instanceof PlayerEntityRenderState player) {
			if (((MarkedRenderState) player).v1zir$wearable() != null) return;
			ModelAsset character = Characters.shown(player);
			if (character != null) {
				Characters.submit(character, player, matrices, queue, light, overlay, tint);
				return;
			}
		}
		int chams = state instanceof MarkedRenderState marked ? marked.v1zir$chams() : 0;
		if (chams == 0 || ChamsModule.capture(model, state, matrices, light, overlay, chams)) {
			original.call(queue, model, state, matrices, layer, light, overlay, tint, sprite, outlineColor, crumbling);
		}
	}

	/** A player drawn as a character has none of the player model's features (armour, held items, cape, cosmetics). */
	@WrapWithCondition(method = RENDER, at = @At(value = "INVOKE", target = FEATURE_RENDER))
	private boolean v1zir$characterFeatures(FeatureRenderer<?, ?> feature, MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
											EntityRenderState state, float limbAngle, float limbDistance) {
		if (!(state instanceof PlayerEntityRenderState player)) return true;
		// A cosmetic's picture: that cosmetic alone.
		if (((MarkedRenderState) player).v1zir$wearable() != null) return feature instanceof WearablesFeature;
		return Characters.shown(player) == null;
	}
}
