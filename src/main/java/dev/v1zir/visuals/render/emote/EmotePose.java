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
		if (weight > 0.01f) {
			// The arms are not the body's children in this model: a twisted or leaning torso, or an arm turned in, would
			// go through one another. Each arm is turned out until it is clear of the torso, the legs apart until they
			// are clear of each other.
			clearOfTorso(model.rightArm, model.body, -1f);
			clearOfTorso(model.leftArm, model.body, 1f);
			legsApart(model.rightLeg, model.leftLeg);
		}
	}

	/** How far down an arm or a leg its points are looked at (pixels from its pivot). */
	private static final float[] ALONG_ARM = {1.5f, 4f, 6.5f, 9f};
	private static final float[] ALONG_LEG = {3f, 6f, 9f, 11.5f};
	/** Half the thickness of an arm or a leg, a little under the cuboid's 2 so that touching is not going through. */
	private static final float LIMB = 1.7f;
	private static final float STEP = 3f * DEG;
	private static final int STEPS = 15;
	private final float[] point = new float[3];
	private final float[] other = new float[3];

	/** Turns arm out (side -1 the right one, 1 the left) a step at a time until none of its points is inside body's torso. */
	private void clearOfTorso(ModelPart arm, ModelPart body, float side) {
		for (int step = 0; step < STEPS && insideTorso(arm, body, side); step++) {
			// Rolling the right arm up turns it out, the left arm the other way.
			arm.roll -= side * STEP;
		}
	}

	private boolean insideTorso(ModelPart arm, ModelPart body, float side) {
		for (float down : ALONG_ARM) {
			// The arm's middle line (the right arm's cuboid is x -3 to 1 from its pivot, the left -1 to 3).
			toModel(arm, side, down, 0f, point);
			toPart(body, point);
			if (Math.abs(point[0]) < 4f + LIMB && point[1] > -0.5f && point[1] < 12.5f && Math.abs(point[2]) < 2f + LIMB * 0.6f) return true;
		}
		return false;
	}

	/** Turns crossed legs out a step at a time until they are clear of each other. */
	private void legsApart(ModelPart right, ModelPart left) {
		float[] a = other;
		for (int step = 0; step < STEPS; step++) {
			boolean crossed = false;
			for (float down : ALONG_LEG) {
				toModel(right, 0f, down, 0f, a);
				toModel(left, 0f, down, 0f, point);
				float dx = point[0] - a[0], dz = point[2] - a[2];
				// Side by side they stand 3.8 apart (left to the +x side); much less, or the wrong way round, is crossed.
				if (dx < 3.3f && Math.abs(dz) < LIMB * 2f) {
					crossed = true;
					break;
				}
			}
			if (!crossed) return;
			right.roll += STEP * 0.5f;
			left.roll -= STEP * 0.5f;
		}
	}

	/** A point (x, y, z) of part, in its own pixels from its pivot, as the model places it (out). */
	private static void toModel(ModelPart part, float x, float y, float z, float[] out) {
		// As ModelPart.applyTransform: rotated Z, then Y, then X (applied to the point in reverse), then moved to the pivot.
		float cx = MathHelper.cos(part.pitch), sx = MathHelper.sin(part.pitch);
		float y1 = y * cx - z * sx, z1 = y * sx + z * cx;
		float cy = MathHelper.cos(part.yaw), sy = MathHelper.sin(part.yaw);
		float x2 = x * cy + z1 * sy, z2 = -x * sy + z1 * cy;
		float cz = MathHelper.cos(part.roll), sz = MathHelper.sin(part.roll);
		float x3 = x2 * cz - y1 * sz, y3 = x2 * sz + y1 * cz;
		out[0] = part.originX + x3;
		out[1] = part.originY + y3;
		out[2] = part.originZ + z2;
	}

	/** A point of the model as it lies in part's own space (the inverse of toModel), in place. */
	private static void toPart(ModelPart part, float[] p) {
		float x = p[0] - part.originX, y = p[1] - part.originY, z = p[2] - part.originZ;
		float cz = MathHelper.cos(part.roll), sz = MathHelper.sin(part.roll);
		float x1 = x * cz + y * sz, y1 = -x * sz + y * cz;
		float cy = MathHelper.cos(part.yaw), sy = MathHelper.sin(part.yaw);
		float x2 = x1 * cy - z * sy, z2 = x1 * sy + z * cy;
		float cx = MathHelper.cos(part.pitch), sx = MathHelper.sin(part.pitch);
		float y3 = y1 * cx + z2 * sx, z3 = -y1 * sx + z2 * cx;
		p[0] = x2;
		p[1] = y3;
		p[2] = z3;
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
