package dev.v1zir.visuals.render.emote;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * An emote as it stands at one moment: the angles and shifts of the player's parts and of the whole figure, and how
 * much of them to show (fading in and out over vanilla's pose).
 * <p>
 * Applying them is adapted from bkclient's EmotePoseApplier (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): the parts blended towards the emote's angles, the figure turned about the hips.
 */
public final class EmotePose {
	private static final float DEG = (float) (Math.PI / 180.0);
	/** Where the figure leans and turns about: the hips, in blocks above the feet (before the player's scale). */
	private static final float HIPS = 0.7f;

	final float[] rotation = new float[Emote.BONES * 3];
	final float[] shift = new float[Emote.BONES * 3];
	final boolean[] rotated = new boolean[Emote.BONES];
	final boolean[] shifted = new boolean[Emote.BONES];
	/** 0 shows vanilla's pose, 1 the emote's. */
	float weight;

	/** Shows the emote fully as it stands at time t (already wrap()ped): the emote wheel's previews. */
	public void show(Emote emote, float t) {
		emote.sample(t, this);
		weight = 1f;
	}

	/** The emote's angles on the model's parts (armour models included), blended with vanilla's by the weight. */
	public void applyModel(BipedEntityModel<?> model) {
		part(model.head, Emote.HEAD);
		part(model.body, Emote.BODY);
		part(model.rightArm, Emote.RIGHT_ARM);
		part(model.leftArm, Emote.LEFT_ARM);
		part(model.rightLeg, Emote.RIGHT_LEG);
		part(model.leftLeg, Emote.LEFT_LEG);
	}

	private void part(ModelPart part, int bone) {
		float w = weight;
		int o = bone * 3;
		if (rotated[bone]) {
			part.pitch = MathHelper.lerp(w, part.pitch, rotation[o] * DEG);
			part.yaw = MathHelper.lerp(w, part.yaw, rotation[o + 1] * DEG);
			part.roll = MathHelper.lerp(w, part.roll, rotation[o + 2] * DEG);
		}
		if (shifted[bone]) {
			// In pixels; the model's y runs down.
			part.originX += shift[o] * w;
			part.originY -= shift[o + 1] * w;
			part.originZ += shift[o + 2] * w;
		}
	}

	/**
	 * The whole figure, in the renderer's own space once it has turned to the body's facing (forward is -z): lifted
	 * and shifted (in blocks), then turned, tilted and leant forward about the hips.
	 */
	public void applyRoot(MatrixStack matrices) {
		int o = Emote.ROOT * 3;
		boolean turn = rotated[Emote.ROOT];
		boolean move = shifted[Emote.ROOT];
		if (!turn && !move) return;
		float w = weight;
		float x = move ? shift[o] * w : 0f;
		float y = move ? shift[o + 1] * w : 0f;
		float z = move ? shift[o + 2] * w : 0f;
		matrices.translate(x, HIPS + y, z);
		if (turn) {
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rotation[o + 1] * w));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotation[o + 2] * w));
			// Leaning forward takes the head towards -z.
			matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(rotation[o] * w));
		}
		matrices.translate(0f, -HIPS, 0f);
	}
}
