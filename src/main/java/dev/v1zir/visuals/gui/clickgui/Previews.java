package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.render.emote.EmotePose;
import dev.v1zir.visuals.render.model.ModelAsset;
import dev.v1zir.visuals.render.model.Wearable;
import dev.v1zir.visuals.render.world.MarkedRenderState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Live 3D pictures for the library tabs through the GUI's own entity renderer (as the inventory draws your player):
 * your player as a character or a model pet, or doing an emote, one of bkclient's cosmetics alone as your player wears
 * it, and the game's animals. Each picture gets its own rotations, as the GUI draws them later in the frame. Render
 * thread only.
 */
final class Previews {
	private static final float DEG = (float) (Math.PI / 180.0);
	private static final Vector2f CORNER_A = new Vector2f();
	private static final Vector2f CORNER_B = new Vector2f();

	private Previews() {
	}

	/**
	 * Your player in (x, y, w, h), its height filling fill of it, turned yaw degrees from facing you and seen pitch
	 * degrees from above: drawn as model if one is given (a character or a model pet), doing the emote pose if one is
	 * given, ticks into its animations, walking (0..1) or swinging (0..1). False when there is no player (no world).
	 */
	static boolean player(DrawContext ctx, float x, float y, float w, float h, float yaw, float pitch, float fill, @Nullable ModelAsset model,
						  @Nullable EmotePose emote, float ticks, float walk, float swing) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null) return false;
		EntityRenderState state = mc.getEntityRenderDispatcher().getAndUpdateRenderState(mc.player, 1f);
		prepare(state, yaw);
		state.age = ticks;
		if (state instanceof LivingEntityRenderState living) {
			living.limbSwingAnimationProgress = ticks * 0.6f * walk;
			living.limbSwingAmplitude = walk;
		}
		if (state instanceof ArmedEntityRenderState armed) armed.handSwingProgress = swing;
		MarkedRenderState marked = (MarkedRenderState) state;
		marked.v1zir$setModel(model);
		marked.v1zir$setEmote(emote);
		// An emote is the player's: shown on the player even while you are a character.
		marked.v1zir$setPlain(emote != null);
		place(ctx, state, x, y, w, h, pitch, fill / 1.8f);
		return true;
	}

	/**
	 * One of bkclient's cosmetics in (x, y, w, h) as your player wears it, the player itself not drawn: the part of
	 * the body it is worn on in the middle, that part's span filling fill of the height, turned yaw degrees from facing
	 * you and seen pitch degrees from above, ticks into its animation. False when there is no player (no world).
	 */
	static boolean wearable(DrawContext ctx, float x, float y, float w, float h, float yaw, float pitch, float fill, Wearable wearable,
							float ticks) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null) return false;
		EntityRenderState state = mc.getEntityRenderDispatcher().getAndUpdateRenderState(mc.player, 1f);
		prepare(state, yaw);
		state.age = ticks;
		if (state instanceof PlayerEntityRenderState player) {
			// Standing, with nothing on: the cosmetic as it sits on a plain body.
			player.isInSneakingPose = false;
			player.isGliding = false;
			player.isSwimming = false;
			player.equippedHeadStack = ItemStack.EMPTY;
			player.equippedChestStack = ItemStack.EMPTY;
		}
		MarkedRenderState marked = (MarkedRenderState) state;
		marked.v1zir$setWearable(wearable);
		marked.v1zir$setPlain(true);
		// Where on the body it goes (height in blocks) and how much of the body to show round it.
		float[] focus = switch (wearable.slot()) {
			case HAT -> new float[]{1.95f, 1.15f};
			case HEAD -> new float[]{1.78f, 0.95f};
			case EARS -> new float[]{1.92f, 0.85f};
			case WINGS -> new float[]{1.3f, 2.3f};
			case BACKPACK -> new float[]{1.1f, 1.45f};
			case TAIL -> new float[]{0.75f, 1.25f};
			case PAWS -> new float[]{0.95f, 1.95f};
			case STOCKINGS -> new float[]{0.42f, 0.95f};
		};
		place(ctx, state, x, y, w, h, pitch, fill / focus[1], focus[0]);
		return true;
	}

	/** An entity of the client's own (a pet) in (x, y, w, h), its larger extent filling fill of it. */
	static void entity(DrawContext ctx, Entity entity, float x, float y, float w, float h, float yaw, float pitch, float fill) {
		EntityRenderState state = MinecraftClient.getInstance().getEntityRenderDispatcher().getAndUpdateRenderState(entity, 1f);
		prepare(state, yaw);
		float extent = Math.max(0.3f, Math.max(state.height, state.width * 0.9f));
		place(ctx, state, x, y, w, h, pitch, fill / extent);
	}

	/** As the inventory does: fully lit, no outline or shadow, standing still, facing yaw from the viewer. */
	private static void prepare(EntityRenderState state, float yaw) {
		state.light = 0xF000F0;
		state.outlineColor = 0;
		state.shadowPieces.clear();
		if (state instanceof LivingEntityRenderState living) {
			living.bodyYaw = 180f + yaw;
			living.relativeHeadYaw = 0f;
			living.pitch = 0f;
			living.width = living.width / living.baseScale;
			living.height = living.height / living.baseScale;
			living.baseScale = 1f;
			living.limbSwingAnimationProgress = 0f;
			living.limbSwingAmplitude = 0f;
		}
		if (state instanceof ArmedEntityRenderState armed) armed.handSwingProgress = 0f;
	}

	/** Entity pictures are placed in screen space: the rectangle through the GUI's own transform. */
	private static void place(DrawContext ctx, EntityRenderState state, float x, float y, float w, float h, float pitch, float perBlock) {
		place(ctx, state, x, y, w, h, pitch, perBlock, state.height / 2f + 0.05f);
	}

	/** The same, the point centreY blocks above the entity's feet in the middle of the rectangle. */
	private static void place(DrawContext ctx, EntityRenderState state, float x, float y, float w, float h, float pitch, float perBlock,
							  float centreY) {
		Matrix3x2f m = ctx.getMatrices();
		m.transformPosition(x, y, CORNER_A);
		m.transformPosition(x + w, y + h, CORNER_B);
		float scale = (float) Math.sqrt(m.m00 * m.m00 + m.m01 * m.m01);
		float size = h * perBlock * scale;
		Quaternionf rotation = new Quaternionf().rotationZ((float) Math.PI);
		Quaternionf camera = new Quaternionf().rotationX(pitch * DEG);
		rotation.mul(camera);
		Vector3f translation = new Vector3f(0f, centreY, 0f);
		ctx.addEntity(state, size, translation, rotation, camera, (int) CORNER_A.x, (int) CORNER_A.y, (int) Math.ceil(CORNER_B.x),
			(int) Math.ceil(CORNER_B.y));
	}
}
