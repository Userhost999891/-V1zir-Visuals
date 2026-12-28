package dev.v1zir.visuals.render.emote;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

import java.util.Arrays;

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
	/** Per part how much of its angles and of its shift counts: less than all while one emote goes over into another. */
	private final float[] turns = new float[Emote.BONES];
	private final float[] moves = new float[Emote.BONES];
	/** 0 shows vanilla's pose, 1 the emote's. */
	float weight;

	public EmotePose() {
		whole();
	}

	/** All of every angle and shift counts (a pose sampled from one emote). */
	void whole() {
		Arrays.fill(turns, 1f);
		Arrays.fill(moves, 1f);
	}

	/** The plain pose: nothing of the parts is the emote's. */
	public void clear() {
		Arrays.fill(rotated, false);
		Arrays.fill(shifted, false);
		whole();
		weight = 1f;
	}

	/** Takes over the other pose as it stands. */
	public void set(EmotePose other) {
		blend(other, other, 0f);
	}

	/**
	 * The way from pose a (k = 0) to pose b (k = 1): a part both move goes from the one's angles to the other's, one
	 * that only one of them moves comes in from vanilla's pose or goes back to it.
	 */
	public void blend(EmotePose a, EmotePose b, float k) {
		weight = 1f;
		for (int bone = 0; bone < Emote.BONES; bone++) {
			rotated[bone] = mix(bone, a.rotated, b.rotated, a.rotation, b.rotation, a.turns, b.turns, k, rotation, turns);
			shifted[bone] = mix(bone, a.shifted, b.shifted, a.shift, b.shift, a.moves, b.moves, k, shift, moves);
		}
	}

	private static boolean mix(int bone, boolean[] hasA, boolean[] hasB, float[] a, float[] b, float[] shareA, float[] shareB, float k, float[] out,
							   float[] share) {
		float wa = hasA[bone] ? shareA[bone] * (1f - k) : 0f;
		float wb = hasB[bone] ? shareB[bone] * k : 0f;
		float sum = wa + wb;
		share[bone] = sum;
		if (sum <= 1e-4f) return false;
		for (int c = bone * 3; c < bone * 3 + 3; c++) out[c] = ((wa > 0f ? a[c] * wa : 0f) + (wb > 0f ? b[c] * wb : 0f)) / sum;
		return true;
	}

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
		int o = bone * 3;
		if (rotated[bone]) {
			float w = weight * turns[bone];
			part.pitch = MathHelper.lerp(w, part.pitch, rotation[o] * DEG);
			part.yaw = MathHelper.lerp(w, part.yaw, rotation[o + 1] * DEG);
			part.roll = MathHelper.lerp(w, part.roll, rotation[o + 2] * DEG);
		}
		if (shifted[bone]) {
			// In pixels; the model's y runs down.
			float w = weight * moves[bone];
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
		float m = weight * moves[Emote.ROOT];
		float x = move ? shift[o] * m : 0f;
		float y = move ? shift[o + 1] * m : 0f;
		float z = move ? shift[o + 2] * m : 0f;
		matrices.translate(x, HIPS + y, z);
		if (turn) {
			float w = weight * turns[Emote.ROOT];
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rotation[o + 1] * w));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotation[o + 2] * w));
			// Leaning forward takes the head towards -z.
			matrices.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(rotation[o] * w));
		}
		matrices.translate(0f, -HIPS, 0f);
	}
}
