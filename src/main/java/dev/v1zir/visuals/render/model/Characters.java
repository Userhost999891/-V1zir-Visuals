package dev.v1zir.visuals.render.model;

import dev.v1zir.visuals.look.Looks;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.visuals.CharactersModule;
import dev.v1zir.visuals.render.world.MarkedRenderState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The characters you can turn into, and drawing one in place of your player: the character's model stands where you
 * do, as tall as you, playing its idle, walk and attack animations as you stand, move and swing, its head following
 * your look; your armour, held items, cape and cosmetics are not drawn while you are it. Your own player, and others
 * who turned into one with their Aesthetic Visuals (Looks), not while invisible or spectating; screens that show your
 * player (the inventory) show the character too.
 * <p>
 * Adapted from bkclient's CharacterCosmeticRenderer (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md), with its characters' models, textures and animations; this mod's names and module.
 */
public final class Characters {
	/** A character: its file name and the name shown. */
	public record Entry(String id, String name) {
		@Nullable
		public ModelAsset asset() {
			return ModelAsset.get("characters", id);
		}
	}

	public static final List<Entry> ALL = List.of(
		new Entry("tralalerotralala", "Tralalero Tralala"),
		new Entry("tungtungtungsahur", "Tung Tung Tung Sahur"),
		new Entry("bombardinococodrilo", "Bombardino Coccodrillo"),
		new Entry("ballerinacapuchina", "Ballerina Cappuccina"),
		new Entry("brrbrrpatapin", "Brr Brr Patapim"),
		new Entry("lirililarila", "Lirili Larila"),
		new Entry("chimpanzinibananini", "Chimpanzini Bananini"),
		new Entry("capuccinoassassino", "Cappuccino Assassino"),
		new Entry("bonecaambalabu", "Boneca Ambalabu"),
		new Entry("tripitropitropatripa", "Tripi Tropi Tropa Tripa"),
		new Entry("frigocammello", "Frigo Cammello"),
		new Entry("glorbofruttodillo", "Glorbo Fruttodrillo"),
		new Entry("bobritobandito", "Bobrito Bandito"),
		new Entry("bombombiniguzini", "Bombombini Gusini"),
		new Entry("burbaloniluliloli", "Burbaloni Luliloli"),
		new Entry("garammararam", "Garamararam"),
		new Entry("herioscuinotanquini", "Herios Cuino Tanquini"),
		new Entry("tanquini", "Tanquini"),
		new Entry("ballerinolololo", "Ballerino Lololo"),
		new Entry("frulifrula", "Fruli Frula"),
		new Entry("mateooo", "Mateooo"),
		new Entry("nuclearodinossauro", "Nuclearo Dinossauro"),
		new Entry("orcaleroorcala", "Orcalero Orcala"),
		new Entry("pothotspot", "Pot Hotspot"),
		new Entry("svininobombondino", "Svinino Bombondino"),
		new Entry("tatatatasahur", "Ta Ta Ta Ta Sahur"),
		new Entry("trictracbarabum", "Tric Trac Baraboom"),
		new Entry("trulimerotrulichina", "Trulimero Trulicina"),
		new Entry("udindindindunmadindindindun", "U Din Din Din Dun"),
		new Entry("vacasaturnosaturnita", "La Vaca Saturno Saturnita"),
		new Entry("bribribicusdicusdebicusdedicus", "Bri Bri Bicus Dicus"),
		new Entry("skibiditoilet", "Skibidi Toilet"));

	private static final Map<ModelAsset, CharacterPose.Fit> FITS = new ConcurrentHashMap<>();

	private Characters() {
	}

	/** The character with this name, or the first. */
	public static Entry byName(String name) {
		for (Entry entry : ALL) {
			if (entry.name().equals(name)) return entry;
		}
		return ALL.getFirst();
	}

	public static CharacterPose.Fit fit(ModelAsset asset) {
		return FITS.computeIfAbsent(asset, a -> CharacterPose.fit(a.model, idle(a)));
	}

	/** Its idle clip; a model pet's only clip stands in for one. */
	@Nullable
	static BedrockAnimation.Clip idle(ModelAsset asset) {
		BedrockAnimation.Clip idle = asset.clip("idle");
		return idle != null ? idle : asset.idle();
	}

	/**
	 * The model to draw instead of this player, or null to draw the player: the one a preview in the click GUI asks
	 * for, else your character, or another player's they turned into (Looks, shared by their Aesthetic Visuals).
	 */
	@Nullable
	public static ModelAsset shown(PlayerEntityRenderState state) {
		MarkedRenderState marked = (MarkedRenderState) state;
		if (marked.v1zir$model() != null) return marked.v1zir$model();
		if (marked.v1zir$plain()) return null;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || state.invisible || state.spectator) return null;
		if (state.id != mc.player.getId()) {
			Entry theirs = Looks.character(state.id);
			return theirs != null ? theirs.asset() : null;
		}
		CharactersModule module = ModuleManager.get(CharactersModule.class);
		if (module == null || !module.isEnabled()) return null;
		return module.entry().asset();
	}

	/**
	 * Submits the character in place of the player model, with the matrices as the model's (LivingEntityRenderer's
	 * flipped model space, 1.501 above the feet).
	 */
	public static void submit(ModelAsset asset, PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
							  int overlay, int tint) {
		CharacterPose.Fit fit = fit(asset);
		float seconds = state.age / 20f;
		Matrix4f[] pose = CharacterPose.sample(asset.model, idle(asset), asset.clip("walk"), asset.clip("attack"), seconds,
			state.limbSwingAmplitude, state.handSwingProgress, state.relativeHeadYaw, state.pitch);
		// Back to the feet, upright, scaled to a player's height and stood on the floor.
		Matrix4f place = new Matrix4f()
			.translate(0f, 1.501f - (state.isInSneakingPose ? 0.15f : 0f), 0f)
			.rotateZ((float) Math.PI)
			.scale(fit.scale())
			.translate(0f, -fit.floor(), 0f);
		queue.submitCustom(matrices, layer(asset), new Draw(asset.model, pose, place, light, overlay, tint));
	}

	public static RenderLayer layer(ModelAsset asset) {
		return RenderLayers.entityTranslucent(asset.texture);
	}

	/** One model's faces, written when the queue draws (the pose and placing are this frame's). */
	public record Draw(BedrockModel model, Matrix4f[] pose, Matrix4f place, int light, int overlay, int color)
		implements OrderedRenderCommandQueue.Custom {
		@Override
		public void render(MatrixStack.Entry entry, VertexConsumer consumer) {
			Matrix4f transform = new Matrix4f(entry.getPositionMatrix()).mul(place);
			ModelDraw.emit(model, pose, transform, consumer, light, overlay, color);
		}
	}
}
