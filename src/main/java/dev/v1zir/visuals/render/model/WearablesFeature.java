package dev.v1zir.visuals.render.model;

import dev.v1zir.visuals.look.Look;
import dev.v1zir.visuals.look.Looks;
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
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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
 * other players wear their own when their Aesthetic Visuals shares it (Looks), else yours when the Cosmetics module says
 * so; hats, heads and ears can give way to a helmet.
 */
public final class WearablesFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	private static final Wearable.Slot[] ORDER = {Wearable.Slot.BACKPACK, Wearable.Slot.WINGS, Wearable.Slot.TAIL, Wearable.Slot.STOCKINGS,
		Wearable.Slot.PAWS, Wearable.Slot.HEAD, Wearable.Slot.EARS, Wearable.Slot.HAT};
	private static final float PI = (float) Math.PI;
	/** Per player: flight and elytra weights, and when they were last eased. */
	private static final Map<Integer, float[]> FLIGHT = new HashMap<>();
	/** Per cosmetic: where it sits on a standing player and how big it is (focus). */
	private static final Map<Wearable, float[]> FOCUS = new ConcurrentHashMap<>();
	/** The player model's scale, and the height of its neck above the feet in its own space (blocks). */
	private static final float MODEL_SCALE = 0.9375f;
	private static final float NECK = 1.501f;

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
		// Another player's own look (Looks), else, with Other players on, yours on them.
		Look theirs = only == null && !self ? Looks.look(state.id) : null;
		if (only == null) {
			if (state.invisible || state.spectator) return;
			if (theirs == null && (module == null || !module.isEnabled() || !self && !module.others.on())) return;
			// Another player far off: their cosmetics would be a few pixels, not worth their models.
			if (!self && state.squaredDistanceToCamera > 48.0 * 48.0) return;
		}
		float seconds = state.age / 20f;
		float[] flight = only != null ? new float[2] : flight(state, self, mc);
		PlayerEntityModel model = getContextModel();
		// Pose the shared model for this player now: it is posed again when the queue draws it.
		model.setAngles(state);
		ModelPart root = model.getRootPart();
		boolean helmet = !state.equippedHeadStack.isEmpty() && (theirs != null || module != null && module.hideUnderHelmet.on());
		boolean wings = only == null && (theirs != null ? theirs.wearable(Wearable.Slot.WINGS) != null
			: module != null && module.wearable(Wearable.Slot.WINGS) != null);
		for (Wearable.Slot slot : ORDER) {
			Wearable wearable = only != null ? (only.slot() == slot ? only : null) : theirs != null ? theirs.wearable(slot) : module.wearable(slot);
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

	/**
	 * Where the cosmetic sits on a player standing at rest and how big it is, in blocks of the entity (y up from the
	 * feet): {centre height, largest extent}; for a picture of it framed round it. Worked out from its model at rest
	 * placed as it is worn, once.
	 */
	public static float[] focus(Wearable wearable) {
		return FOCUS.computeIfAbsent(wearable, w -> {
			Wearables.Asset asset = Wearables.asset(w);
			if (asset == null) return new float[]{1f, 1.9f};
			BedrockAnimation.Clip idle = asset.idle();
			Matrix4f[] pose = asset.model().pose(name -> idle == null ? BedrockAnimation.Pose.IDENTITY : idle.sample(name, 0f), 0f,
				w.procedural(), 0f, 0f);
			float[] b = asset.model().bounds(pose);
			float[] box = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
				Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
			if (w.mount() == Wearable.Mount.DEFAULT) {
				Matrix4f place = new Matrix4f().rotateZ(PI).translate(0f, w.offsetY() - 0.3f, w.offsetZ()).scale(w.scale());
				if (w.id().equals("mage_staff")) place.rotateY(PI);
				grow(box, b, place, 0f, 0f);
			} else if (w.mount() == Wearable.Mount.PAWS) {
				grow(box, b, mount(w, 0.625f, false), -5f / 16f, 2f / 16f);
				grow(box, b, mount(w, 0.625f, false), 5f / 16f, 2f / 16f);
				grow(box, b, mount(w, 0.75f, true), -1.9f / 16f, 12f / 16f);
				grow(box, b, mount(w, 0.75f, true), 1.9f / 16f, 12f / 16f);
			} else if (w.mount() == Wearable.Mount.STOCKINGS) {
				grow(box, b, mount(w, 0f, false), -1.9f / 16f, 12f / 16f);
				grow(box, b, mount(w, 0f, false), 1.9f / 16f, 12f / 16f);
			} else {
				grow(box, b, mount(w, 0f, false), 0f, 0f);
			}
			float extent = Math.max(box[3] - box[0], Math.max(box[4] - box[1], box[5] - box[2]));
			return new float[]{(box[1] + box[4]) / 2f, Math.clamp(extent * 1.15f + 0.1f, 0.45f, 2.8f)};
		});
	}

	/** Grows box (entity blocks) by the model's bounds b placed by place on a part pivoted at (px, py) of the model. */
	private static void grow(float[] box, float[] b, Matrix4f place, float px, float py) {
		Vector3f p = new Vector3f();
		for (int corner = 0; corner < 8; corner++) {
			place.transformPosition((corner & 1) == 0 ? b[0] : b[3], (corner & 2) == 0 ? b[1] : b[4], (corner & 4) == 0 ? b[2] : b[5], p);
			// The model's space is upside down and mirrored, scaled to the player's size, its neck NECK above the feet.
			float x = -MODEL_SCALE * (px + p.x);
			float y = MODEL_SCALE * (NECK - (py + p.y));
			float z = MODEL_SCALE * p.z;
			box[0] = Math.min(box[0], x);
			box[1] = Math.min(box[1], y);
			box[2] = Math.min(box[2], z);
			box[3] = Math.max(box[3], x);
			box[4] = Math.max(box[4], y);
			box[5] = Math.max(box[5], z);
		}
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
