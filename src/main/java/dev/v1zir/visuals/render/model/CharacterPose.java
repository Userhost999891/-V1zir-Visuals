package dev.v1zir.visuals.render.model;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * How a character moves as you do: its idle clip standing, blended into its walk clip as you move, its attack clip
 * over both while you swing, and its head turned and tilted as you look about. Parts parked off stage are hidden. Its
 * fit is the scale that makes it as tall as a player (no wider than two and a half blocks), standing on the floor.
 * <p>
 * Ported from bkclient's CharacterPose (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md).
 */
public final class CharacterPose {
	private static final BedrockAnimation.Pose HIDDEN = new BedrockAnimation.Pose(new float[3], new float[3], new float[3]);

	private CharacterPose() {
	}

	/** The scale (blocks per model block) and the floor (the model's lowest point) at rest. */
	public record Fit(float scale, float floor) {
	}

	public static Fit fit(BedrockModel model, @Nullable BedrockAnimation.Clip idle) {
		float[] b = model.bounds(sample(model, idle, null, null, 0f, 0f, 0f, 0f, 0f));
		float scale = Math.min(1.8f / Math.max(0.1f, b[4] - b[1]), 2.4f / Math.max(0.1f, Math.max(b[3] - b[0], b[5] - b[2])));
		return new Fit(scale, b[1]);
	}

	/**
	 * The pose at seconds: movement (the limb swing's amplitude, 0 standing) blends idle into walk, swing (0..1 while
	 * swinging) plays the attack, yaw and pitch (degrees) turn the head. Any clip may be missing.
	 */
	public static Matrix4f[] sample(BedrockModel model, @Nullable BedrockAnimation.Clip idle, @Nullable BedrockAnimation.Clip walk,
									@Nullable BedrockAnimation.Clip attack, float seconds, float movement, float swing, float yaw, float pitch) {
		float weight = Math.clamp(movement * 4f, 0f, 1f);
		return model.pose(bone -> {
			BedrockAnimation.Pose a = idle == null ? BedrockAnimation.Pose.IDENTITY : idle.sample(bone, seconds, true);
			BedrockAnimation.Pose b = weight == 0f || walk == null ? a : walk.sample(bone, seconds, true);
			float[] p = BedrockAnimation.parked(a.position()) || BedrockAnimation.parked(b.position())
				? (weight < 0.5f ? a.position() : b.position())
				: blend(a.position(), b.position(), weight);
			float[] r = blend(a.rotation(), b.rotation(), weight);
			float[] s = blend(a.scale(), b.scale(), weight);
			if (swing > 0f && attack != null && attack.bones().containsKey(bone)) {
				BedrockAnimation.Pose hit = attack.sample(bone, Math.min(0.9999f, swing) * attack.duration(), true);
				BedrockAnimation.Tracks tracks = attack.bones().get(bone);
				if (tracks.position().defined()) p = hit.position();
				if (tracks.rotation().defined()) r = hit.rotation();
				if (tracks.scale().defined()) s = hit.scale();
			}
			if (BedrockAnimation.parked(p)) return HIDDEN;
			if (bone.equals("head")) {
				r[0] += Math.clamp(pitch, -60f, 60f);
				r[1] += Math.clamp(yaw, -75f, 75f);
			}
			return new BedrockAnimation.Pose(p, r, s);
		});
	}

	/** One bone in one clip at seconds into it: hidden where the clip parks it off stage, at rest without a clip. */
	public static BedrockAnimation.Pose bone(@Nullable BedrockAnimation.Clip clip, String bone, float seconds) {
		if (clip == null) return BedrockAnimation.Pose.IDENTITY;
		BedrockAnimation.Pose pose = clip.sample(bone, seconds, true);
		return BedrockAnimation.parked(pose.position()) ? HIDDEN : pose;
	}

	private static float[] blend(float[] a, float[] b, float weight) {
		return new float[]{a[0] + (b[0] - a[0]) * weight, a[1] + (b[1] - a[1]) * weight, a[2] + (b[2] - a[2]) * weight};
	}
}
