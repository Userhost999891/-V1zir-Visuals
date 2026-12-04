package dev.v1zir.visuals.render.model;

import dev.v1zir.visuals.look.Looks;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.visuals.PetsModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The model pets: little animals that float at your shoulder, playing their own animation (a big cat, a capybara in
 * a scarf, a guinea pig, a panda with its bamboo, a perch swimming in the air, a piggy, a little dragon, an owl). Drawn with your player, in the
 * space of its body, so it turns, leans and sneaks with you; on the side Pets' Side setting says. Your own player's,
 * and other players' who have one with their Aesthetic Visuals (Looks), at their right shoulder.
 * <p>
 * Adapted from bkclient's pet cosmetics (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md), with its pets' models, textures and animations: the placing at the body's side.
 */
public final class ModelPets {
	/** A model pet: its file name and the name shown. */
	public record Entry(String id, String name) {
		@Nullable
		public ModelAsset asset() {
			return ModelAsset.get("pets", id);
		}
	}

	public static final List<Entry> ALL = List.of(
		new Entry("bigcat", "Big Cat"),
		new Entry("capybara", "Capybara"),
		new Entry("guinea_pig", "Guinea Pig"),
		new Entry("panda", "Bamboo Panda"),
		new Entry("perch", "Perch"),
		new Entry("pig", "Piggy"),
		new Entry("dragon", "Dragon"),
		new Entry("owl", "Owl"));

	/** How tall a pet floats, blocks: about half a block, a small one no smaller than this, a big one no bigger. */
	private static final float SCALE = 0.5f;
	private static final float MIN_HEIGHT = 0.3f;
	private static final float MAX_HEIGHT = 0.65f;
	private static final Map<ModelAsset, float[]> FITS = new ConcurrentHashMap<>();

	private ModelPets() {
	}

	@Nullable
	public static Entry byName(String name) {
		for (Entry entry : ALL) {
			if (entry.name().equals(name)) return entry;
		}
		return null;
	}

	/** The pet's scale, its half width and its floor at rest, in blocks of the model. */
	public static float[] fit(ModelAsset asset) {
		return FITS.computeIfAbsent(asset, a -> {
			float[] b = a.model.bounds(a.model.pose(a.idle(), 0f));
			float height = Math.max(0.05f, b[4] - b[1]);
			float scale = Math.clamp(SCALE, MIN_HEIGHT / height, MAX_HEIGHT / height);
			float half = Math.max(Math.abs(b[0]), Math.abs(b[3]));
			return new float[]{scale, half, b[1]};
		});
	}

	/** Draws the chosen model pet at your player's side (a feature of the player renderer). */
	public static final class Feature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
		public Feature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
			super(context);
		}

		@Override
		public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle,
						   float limbDistance) {
			MinecraftClient mc = MinecraftClient.getInstance();
			if (mc.player == null || state.invisible || state.spectator) return;
			boolean self = state.id == mc.player.getId();
			// Another player's comes with their look (Looks), at their right shoulder.
			if (!self && state.squaredDistanceToCamera > 48.0 * 48.0) return;
			PetsModule pets = ModuleManager.get(PetsModule.class);
			Entry entry = !self ? Looks.pet(state.id) : pets != null && pets.isEnabled() ? pets.modelPet() : null;
			ModelAsset asset = entry != null ? entry.asset() : null;
			if (asset == null) return;
			float[] fit = fit(asset);
			float seconds = state.age / 20f;
			PlayerEntityModel model = getContextModel();
			model.setAngles(state);
			ModelPart root = model.getRootPart();
			matrices.push();
			root.applyTransform(matrices);
			model.body.applyTransform(matrices);
			// Upright in the body's space; out past the arm on the chosen side, at chest height, floating gently.
			float side = self && pets.side.f() < 0f ? -1f : 1f;
			float out = 0.5f + fit[1] * fit[0] + 0.06f;
			float bob = 0.035f * (float) Math.sin(seconds * 2.2f);
			Matrix4f place = new Matrix4f()
				.rotateZ((float) Math.PI)
				.translate(side * out, -0.3f + bob, 0f)
				.scale(fit[0])
				.translate(0f, -fit[2], 0f);
			Matrix4f[] pose = asset.model.pose(asset.idle(), seconds);
			queue.submitCustom(matrices, Characters.layer(asset), new Characters.Draw(asset.model, pose, place, light, OverlayTexture.DEFAULT_UV, 0xFFFFFFFF));
			matrices.pop();
		}
	}
}
