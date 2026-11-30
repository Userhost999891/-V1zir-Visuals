package dev.v1zir.visuals.render.model;

import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.cosmetics.CosmeticsModule;
import dev.v1zir.visuals.render.world.MarkedRenderState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Items;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * bkclient's cosmetics on players (Wearables): wings and backpacks at their place on the back, the rest on the part of
 * the body they are made for (the head, the body, the hands and feet, the legs), each following that part as the model
 * moves, playing its idle animation; wings with none of their own beat by WingPose, faster while flying and as a glide
 * on an elytra. A backpack makes room for wings and armour, and gives way to an elytra.
 * <p>
 * A preview in the Cosmetics tab (MarkedRenderState.v1zir$wearable) draws only its one cosmetic.
 * <p>
 * Ported from bkclient's CosmeticFeatureRenderer (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md). Changes: drawn through the game's render command queue; the flight blend eases by time;
 * other players too when the Cosmetics module says so; hats, heads and ears can give way to a helmet.
 */
public final class WearablesFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	private static final Wearable.Slot[] ORDER = {Wearable.Slot.BACKPACK, Wearable.Slot.WINGS, Wearable.Slot.TAIL, Wearable.Slot.STOCKINGS,
		Wearable.Slot.PAWS, Wearable.Slot.HEAD, Wearable.Slot.EARS, Wearable.Slot.HAT};
	private static final float PI = (float) Math.PI;
	/** Per player: flight and elytra weights, and when they were last eased. */
	private static final Map<Integer, float[]> FLIGHT = new HashMap<>();

	public WearablesFeature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle,
					   float limbDistance) {
		Wearable only = ((MarkedRenderState) state).v1zir$wearable();
		CosmeticsModule module = ModuleManager.get(CosmeticsModule.class);
		MinecraftClient mc = MinecraftClient.getInstance();
		boolean self = mc.player != null && state.id == mc.player.getId();
		if (only == null) {
			if (module == null || !module.isEnabled() || state.invisible || state.spectator) return;
			if (!self && !module.others.on()) return;
		}
		float seconds = state.age / 20f;
		float[] flight = only != null ? new float[2] : flight(state, self, mc);
		PlayerEntityModel model = getContextModel();
		// Pose the shared model for this player now: it is posed again when the queue draws it.
		model.setAngles(state);
		ModelPart root = model.getRootPart();
		boolean helmet = !state.equippedHeadStack.isEmpty() && module != null && module.hideUnderHelmet.on();
		boolean wings = only == null && module != null && module.wearable(Wearable.Slot.WINGS) != null;
		for (Wearable.Slot slot : ORDER) {
			Wearable wearable = only != null ? (only.slot() == slot ? only : null) : module.wearable(slot);
			if (wearable == null) continue;
			if (only == null && helmet && (slot == Wearable.Slot.HAT || slot == Wearable.Slot.HEAD || slot == Wearable.Slot.EARS)) continue;
			Wearables.Asset asset = Wearables.asset(wearable);
			if (asset == null) continue;
			matrices.push();
			root.applyTransform(matrices);
			if (wearable.mount() == Wearable.Mount.DEFAULT) {
				if (slot == Wearable.Slot.BACKPACK && state.equippedChestStack.isOf(Items.ELYTRA)) {
					matrices.pop();
					continue;
				}
				model.body.applyTransform(matrices);
				// Off the back: further out over wings, and over a chestplate.
				float back = slot == Wearable.Slot.BACKPACK && wings ? 0.1375f : 0f;
				if (slot == Wearable.Slot.BACKPACK && !state.equippedChestStack.isEmpty()) back = Math.max(back, 0.078125f);
				Matrix4f place = new Matrix4f().rotateZ(PI).translate(0f, wearable.offsetY() - 0.3f, wearable.offsetZ() + back).scale(wearable.scale());
				if (wearable.id().equals("mage_staff")) place.rotateY(PI);
				BedrockAnimation.Clip idle = asset.idle();
				Matrix4f[] pose = asset.model().pose(name -> idle == null ? BedrockAnimation.Pose.IDENTITY : idle.sample(name, seconds), seconds,
					wearable.procedural(), flight[0], flight[1]);
				submit(queue, matrices, wearable, asset, pose, place, light, seconds);
			} else {
				Matrix4f[] pose = asset.model().pose(asset.idle(), seconds, null);
				switch (wearable.mount()) {
					case LEGACY_HAT, HEAD -> on(model.head, matrices, queue, wearable, asset, pose, light, seconds, 0f, false);
					case BODY -> on(model.body, matrices, queue, wearable, asset, pose, light, seconds, 0f, false);
					case PAWS -> {
						on(model.rightArm, matrices, queue, wearable, asset, pose, light, seconds, 0.625f, false);
						on(model.leftArm, matrices, queue, wearable, asset, pose, light, seconds, 0.625f, false);
						on(model.rightLeg, matrices, queue, wearable, asset, pose, light, seconds, 0.75f, true);
						on(model.leftLeg, matrices, queue, wearable, asset, pose, light, seconds, 0.75f, true);
					}
					case STOCKINGS -> {
						on(model.rightLeg, matrices, queue, wearable, asset, pose, light, seconds, 0f, false);
						on(model.leftLeg, matrices, queue, wearable, asset, pose, light, seconds, 0f, false);
					}
					default -> {
					}
				}
			}
			matrices.pop();
		}
	}

	/** Worn on a part of the body: in that part's space, limbOffset down it, a foot's turned to face forward. */
	private static void on(ModelPart part, MatrixStack matrices, OrderedRenderCommandQueue queue, Wearable wearable, Wearables.Asset asset,
						   Matrix4f[] pose, int light, float seconds, float limbOffset, boolean foot) {
		matrices.push();
		part.applyTransform(matrices);
		submit(queue, matrices, wearable, asset, pose, mount(wearable, limbOffset, foot), light, seconds);
		matrices.pop();
	}

	/** bkclient's placing of a cosmetic on a part of the body. */
	static Matrix4f mount(Wearable wearable, float limbOffset, boolean foot) {
		Matrix4f matrix = new Matrix4f();
		if (wearable.mount() == Wearable.Mount.LEGACY_HAT) {
			return matrix.translate(0f, -0.25f, 0f).scale(wearable.scale()).translate(0f, -0.25f, 0f).rotateZ(PI);
		}
		if (wearable.mount() == Wearable.Mount.PAWS || wearable.mount() == Wearable.Mount.STOCKINGS) {
			matrix.translate(0f, limbOffset, 0f);
			if (foot) matrix.rotateX(-PI / 2f);
			return matrix.scale(wearable.scale()).translate(wearable.offsetX(), wearable.offsetY(), wearable.offsetZ());
		}
		return matrix.rotateZ(PI).scale(wearable.scale()).translate(wearable.offsetX() + 0.5f, wearable.offsetY() + 0.51f, wearable.offsetZ() + 0.5f);
	}

	private static void submit(OrderedRenderCommandQueue queue, MatrixStack matrices, Wearable wearable, Wearables.Asset asset, Matrix4f[] pose,
							   Matrix4f place, int light, float seconds) {
		int frame = wearable.frames() > 1 ? (int) (seconds / 0.15f) : 0;
		queue.submitCustom(matrices, RenderLayers.entityTranslucent(wearable.texture()),
			new Draw(asset.model(), pose, place, light, OverlayTexture.DEFAULT_UV, 0xFFFFFFFF, frame, wearable.frames()));
	}

	/** How much the player is flying (creative flight, yours only) and gliding on an elytra, eased over a moment. */
	private static float[] flight(PlayerEntityRenderState state, boolean self, MinecraftClient mc) {
		if (FLIGHT.size() > 64) FLIGHT.clear();
		float[] w = FLIGHT.computeIfAbsent(state.id, id -> new float[3]);
		float now = (float) (System.nanoTime() % 3_600_000_000_000L / 1.0e9);
		float dt = w[2] == 0f ? 1f : Math.clamp(now - w[2], 0f, 1f);
		w[2] = now;
		boolean gliding = state.isGliding;
		boolean flying = !gliding && self && mc.player != null && mc.player.getAbilities().flying;
		float k = 1f - (float) Math.exp(-6f * dt);
		w[0] += ((flying ? 1f : 0f) - w[0]) * k;
		w[1] += ((gliding ? 1f : 0f) - w[1]) * k;
		return new float[]{w[0], w[1]};
	}

	/** One cosmetic's faces, written when the queue draws (the pose and placing are this frame's). */
	private record Draw(BedrockModel model, Matrix4f[] pose, Matrix4f place, int light, int overlay, int color, int frame, int frames)
		implements OrderedRenderCommandQueue.Custom {
		@Override
		public void render(MatrixStack.Entry entry, VertexConsumer consumer) {
			Matrix4f transform = new Matrix4f(entry.getPositionMatrix()).mul(place);
			ModelDraw.emit(model, pose, transform, consumer, light, overlay, color, null, frame, frames);
		}
	}
}
