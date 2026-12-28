package dev.v1zir.visuals.render.model;

import java.util.Locale;

/**
 * The beat of wings that come without an animation of their own, by model: the dragon's (blended with a faster beat
 * while flying and a glide on an elytra), the angel's slow feathered sweep and the demon's bony flap; their root bone
 * is also scaled to sit on a player's back.
 * <p>
 * Ported from bkclient's ProceduralWingPose (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md).
 */
public final class WingPose {
	private WingPose() {
	}

	/** True for a model this class moves. */
	public static boolean moves(String modelKey) {
		return kind(key(modelKey)) != 0;
	}

	/** The pose of one bone of the wings modelKey (a model path or name) at seconds; flight and elytra weigh 0..1. */
	public static BedrockAnimation.Pose sample(String modelKey, String bone, float seconds, boolean root, float flight, float elytra) {
		String key = key(modelKey);
		int kind = kind(key);
		float time = seconds % 360f;
		BedrockAnimation.Pose pose = switch (kind) {
			case 1 -> dragon(bone, time, flight, elytra);
			case 2 -> angel(bone, time * 200f);
			case 3 -> demon(bone, time * 200f);
			default -> BedrockAnimation.Pose.IDENTITY;
		};
		if (!root) return pose;
		float scale = switch (kind) {
			case 1 -> 0.9f + 0.1f * (flight + elytra);
			case 2, 3 -> 0.6f;
			default -> 1f;
		};
		return new BedrockAnimation.Pose(pose.position(), pose.rotation(),
			new float[]{pose.scale()[0] * scale, pose.scale()[1] * scale, pose.scale()[2] * scale});
	}

	private static String key(String modelKey) {
		String key = modelKey == null ? "" : modelKey.toLowerCase(Locale.ROOT);
		int slash = key.lastIndexOf('/');
		if (slash >= 0) key = key.substring(slash + 1);
		if (key.endsWith(".geo.json")) key = key.substring(0, key.length() - ".geo.json".length());
		return key;
	}

	/** 1 dragon, 2 angel, 3 demon, 0 none. */
	private static int kind(String key) {
		return switch (key) {
			case "dragon", "dragon_wings", "baby_dragon_white" -> 1;
			case "angel", "angel_wings", "angel_white" -> 2;
			case "demon", "demon_wings", "demon_red", "demon_black" -> 3;
			default -> 0;
		};
	}

	private static BedrockAnimation.Pose dragon(String bone, float t, float flight, float elytra) {
		float[] main;
		float[] airborne;
		float[] gliding;
		float[] scale = {1f, 1f, 1f};
		switch (bone) {
			case "left_wing" -> {
				main = v(cos(-60f + t * 300f) * 10f, -30f + cos(t * 300f) * 20f, 0f);
				airborne = v(7.8279f + cos(-60f + t * 600f) * 10f, -27.5839f + cos(t * 600f) * 20f, -12.46225f);
				gliding = v(cos(t * 2200f) * -2f, cos(t * 120f) * -5f, cos(30f + t * 120f) * -5f);
			}
			case "right_wing" -> {
				main = v(cos(-60f + t * 300f) * 10f, 30f - cos(t * 300f) * 20f, 0f);
				airborne = v(7.8279f + cos(-60f + t * 600f) * 10f, 27.5839f - cos(t * 600f) * 20f, 12.46225f);
				gliding = v(cos(30f + t * 2500f) * -2f, cos(t * 120f) * 5f, cos(30f + t * 120f) * 5f);
			}
			case "left_tip" -> {
				main = v(0f, cos(90f + t * 300f) * -20f, 0f);
				airborne = v(0f, cos(90f + t * 600f) * -20f, 0f);
				gliding = v(0f, cos(-90f + t * 120f) * -10f, 0f);
			}
			case "right_tip" -> {
				main = v(0f, cos(90f + t * 300f) * 20f, 0f);
				airborne = v(0f, cos(90f + t * 600f) * 20f, 0f);
				gliding = v(0f, cos(t * 120f) * 10f, 0f);
			}
			default -> {
				return BedrockAnimation.Pose.IDENTITY;
			}
		}
		if (bone.equals("left_wing") || bone.equals("right_wing")) {
			scale = blend(v(1.2f + cos(90f + t * 300f) * 0.2f, 1f, 1.1f), v(1.2f + cos(90f + t * 600f) * 0.2f, 1f, 1.1f),
				v(1.4f, 1f, 1.1f), flight, elytra);
		}
		return new BedrockAnimation.Pose(v(0f, 0f, 0f), blend(main, airborne, gliding, flight, elytra), scale);
	}

	private static BedrockAnimation.Pose angel(String bone, float t) {
		return switch (bone) {
			case "Left_Wing" -> pose(-18.2468f + cos(10f + t) * 10f, -36.3088f + sin(10f + t) * 15f, 18.01613f, -0.0288f, 0.20524f, 1.18197f);
			case "Right_Wing" -> pose(-18.2468f + cos(10f + t) * 10f, 36.3088f - sin(10f + t) * 15f, -18.01609f, -0.0288f, 0.2052f, 1.18197f);
			case "bone6" -> pose(1.1552f - cos(10f + t) * 10f, -0.543f - cos(t) * 25f, 3.16854f, -0.90088f, 0.04987f, -0.43119f);
			case "bone4" -> pose(1.1552f - cos(10f + t) * 10f, 0.543f + cos(t) * 25f, -3.1685f, 0.9009f, 0.04987f, -0.43119f);
			case "bone7" -> pose(cos(10f + t) * 5f, -sin(10f + t) * 15f, -sin(10f + t) * 15f);
			case "bone5" -> pose(cos(10f + t) * 5f, sin(10f + t) * 15f, sin(10f + t) * 15f);
			case "bone3" -> pose(-0.0082f + cos(t) * 10f, 12.49978f, -7.57475f, -0.87628f, 1.75491f, 0.39042f);
			case "bone8" -> pose(-0.0082f + cos(t) * 10f, -12.4998f, 7.5748f, 0.8763f, 1.75491f, 0.39042f);
			case "bone2" -> pose(6.4724f - cos(60f + t) * 5f, 5.1344f + sin(60f + t) * 5f, -12.5338f);
			case "bone9" -> pose(6.4724f - cos(60f + t) * 5f, -5.1344f - sin(60f + t) * 5f, 12.5338f);
			case "bone10" -> pose(6.4876f + cos(200f + t) * 5f, -0.97f + sin(300f + t) * 5f, -6.9044f - sin(220f + t) * 7f, -0.89933f, -0.02767f, -0.01524f);
			case "bone11" -> pose(6.4876f + cos(200f + t) * 5f, 0.97f - sin(300f + t) * 5f, 6.9044f + sin(220f + t) * 7f, 0.8993f, -0.0277f, -0.0152f);
			default -> BedrockAnimation.Pose.IDENTITY;
		};
	}

	private static BedrockAnimation.Pose demon(String bone, float t) {
		return switch (bone) {
			case "Wing3" -> pose(cos(t) * 15f + 10f, 45f - cos(t) * 15f, 0f);
			case "Wing2" -> pose(cos(t) * 15f + 10f, -45f + cos(t) * 15f, 0f);
			case "bone8" -> pose(0f, -cos(50f - t) * 20f, 0f);
			case "bone2" -> pose(0f, cos(50f - t) * 20f, 0f);
			case "bone9" -> pose(0f, -cos(80f - t) * 25f, 0f);
			case "bone3" -> pose(0f, cos(80f - t) * 25f, 0f);
			default -> BedrockAnimation.Pose.IDENTITY;
		};
	}

	private static BedrockAnimation.Pose pose(float x, float y, float z) {
		return pose(x, y, z, 0f, 0f, 0f);
	}

	private static BedrockAnimation.Pose pose(float x, float y, float z, float px, float py, float pz) {
		return new BedrockAnimation.Pose(v(px, py, pz), v(x, y, z), v(1f, 1f, 1f));
	}

	private static float[] blend(float[] main, float[] flight, float[] elytra, float fw, float ew) {
		float ground = 1f - fw - ew;
		return v(main[0] * ground + flight[0] * fw + elytra[0] * ew, main[1] * ground + flight[1] * fw + elytra[1] * ew,
			main[2] * ground + flight[2] * fw + elytra[2] * ew);
	}

	private static float[] v(float x, float y, float z) {
		return new float[]{x, y, z};
	}

	private static float cos(float degrees) {
		return (float) Math.cos(Math.toRadians(degrees));
	}

	private static float sin(float degrees) {
		return (float) Math.sin(Math.toRadians(degrees));
	}
}
