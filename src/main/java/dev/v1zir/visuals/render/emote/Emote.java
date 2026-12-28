package dev.v1zir.visuals.render.emote;

import dev.v1zir.visuals.render.font.Icons;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * One emote: keyframes for the player's head, body, arms and legs (their angles in degrees, as the model's own, and
 * small shifts in pixels) and for the whole figure (leaning forward, turning, tilting, lifting), sampled at any time
 * with easing between the keys. Looping emotes run until they are stopped, the others end at their length.
 * <p>
 * The keyframe sampling, its easings and the looping are adapted from bkclient's EmoteAnimation (Copyright (c) 2026
 * bkclient, used under its licence, see THIRD_PARTY_NOTICES.md); the emotes themselves and their keyframes are this
 * mod's own, written in code instead of loaded from files.
 */
public final class Emote {
	static final int HEAD = 0;
	static final int BODY = 1;
	static final int RIGHT_ARM = 2;
	static final int LEFT_ARM = 3;
	static final int RIGHT_LEG = 4;
	static final int LEFT_LEG = 5;
	/** The whole figure: lean forward, turn and tilt in degrees; shift in blocks. */
	static final int ROOT = 6;
	static final int BONES = 7;

	public static final List<Emote> ALL = new ArrayList<>();

	public final String id;
	public final String title;
	public final int icon;
	public final float length;
	public final boolean loop;
	/** The moment that says most about it, and how far to its left it is turned then (degrees): its symbol on the wheel. */
	public float still;
	public float side;
	/** Per bone: rotation and shift tracks (null where the emote leaves vanilla's pose). */
	private final Track[] rotations = new Track[BONES];
	private final Track[] shifts = new Track[BONES];

	private Emote(String id, String title, int icon, float length, boolean loop) {
		this.id = id;
		this.title = title;
		this.icon = icon;
		this.length = length;
		this.loop = loop;
	}

	/** The emote's time for t seconds after it started: wrapped round when it loops, held at the end when not. */
	public float wrap(float t) {
		if (!loop) return Math.min(t, length);
		return length <= 1e-4f ? t : t % length;
	}

	/** The pose at time t (wrap()ped), written into out. */
	void sample(float t, EmotePose out) {
		out.whole();
		for (int b = 0; b < BONES; b++) {
			out.rotated[b] = rotations[b] != null && rotations[b].sample(t, out.rotation, b * 3);
			out.shifted[b] = shifts[b] != null && shifts[b].sample(t, out.shift, b * 3);
		}
	}

	// ------------------------------------------------------------------ building

	private Emote rot(int bone, float... keys) {
		rotations[bone] = Track.of(keys);
		return this;
	}

	private Emote shift(int bone, float... keys) {
		shifts[bone] = Track.of(keys);
		return this;
	}

	private Emote picture(float still, float side) {
		this.still = still;
		this.side = side;
		return this;
	}

	private static Emote add(Emote emote) {
		ALL.add(emote);
		return emote;
	}

	public static Emote byId(String id) {
		for (Emote emote : ALL) if (emote.id.equals(id)) return emote;
		return null;
	}

	/** Keys as (time, x, y, z, easing) groups; easing: 0 linear, 1 ease in and out (sine), 2 ease out, 3 ease in. */
	private static final class Track {
		final float[] time;
		final float[] value;
		final int[] easing;

		private Track(float[] time, float[] value, int[] easing) {
			this.time = time;
			this.value = value;
			this.easing = easing;
		}

		static Track of(float... keys) {
			int n = keys.length / 5;
			Integer[] order = new Integer[n];
			for (int i = 0; i < n; i++) order[i] = i;
			java.util.Arrays.sort(order, Comparator.comparingDouble(i -> keys[i * 5]));
			float[] time = new float[n];
			float[] value = new float[n * 3];
			int[] easing = new int[n];
			for (int k = 0; k < n; k++) {
				int i = order[k];
				time[k] = keys[i * 5];
				value[k * 3] = keys[i * 5 + 1];
				value[k * 3 + 1] = keys[i * 5 + 2];
				value[k * 3 + 2] = keys[i * 5 + 3];
				easing[k] = (int) keys[i * 5 + 4];
			}
			return new Track(time, value, easing);
		}

		/** The track's value at t into out[at..at+2]; before the first key it holds the first, after the last the last. */
		boolean sample(float t, float[] out, int at) {
			int n = time.length;
			if (n == 0) return false;
			if (t <= time[0]) return copy(0, out, at);
			if (t >= time[n - 1]) return copy(n - 1, out, at);
			for (int k = 0; k < n - 1; k++) {
				if (t >= time[k + 1]) continue;
				float f = ease(easing[k + 1], (t - time[k]) / Math.max(1e-5f, time[k + 1] - time[k]));
				for (int c = 0; c < 3; c++) out[at + c] = value[k * 3 + c] + (value[(k + 1) * 3 + c] - value[k * 3 + c]) * f;
				return true;
			}
			return copy(n - 1, out, at);
		}

		private boolean copy(int k, float[] out, int at) {
			out[at] = value[k * 3];
			out[at + 1] = value[k * 3 + 1];
			out[at + 2] = value[k * 3 + 2];
			return true;
		}

		private static float ease(int easing, float t) {
			return switch (easing) {
				case 1 -> -((float) Math.cos(Math.PI * t) - 1f) / 2f;
				case 2 -> (float) Math.sin(t * Math.PI / 2.0);
				case 3 -> 1f - (float) Math.cos(t * Math.PI / 2.0);
				default -> t;
			};
		}
	}

	// ------------------------------------------------------------------ the emotes
	// Angles are the model's: an arm's pitch -90 points it forward and -180 straight up; its roll turns it outwards
	// while it hangs below the shoulder (positive for the right arm, negative for the left) and the other way once it is
	// raised above it; a leg's pitch below zero swings it forward; the head's pitch above zero looks down. The root leans
	// forward with its first value, turns with its second, tilts with its third. Every emote is posed so that no arm or
	// leg goes into the torso, the head or the other arm, for wide and slim arms alike (checked frame by frame).

	private static final int S = 1;
	private static final int OUT = 2;
	private static final int IN = 3;

	static {
		add(new Emote("wave", "Wave", Icons.HAND, 1.2f, true)
			.rot(RIGHT_ARM, 0f, -160f, 0f, -30f, S, 0.3f, -160f, 0f, -8f, S, 0.6f, -160f, 0f, -30f, S, 0.9f, -160f, 0f, -8f, S, 1.2f, -160f, 0f, -30f, S)
			.rot(LEFT_ARM, 0f, 0f, 0f, -5f, S)
			.rot(HEAD, 0f, -6f, -8f, 5f, S, 0.6f, -6f, -8f, 8f, S, 1.2f, -6f, -8f, 5f, S))
			.picture(0f, 0f);
		add(new Emote("clap", "Clap", Icons.SPARKLES, 0.5f, true)
			.rot(RIGHT_ARM, 0f, -80f, -8f, 0f, S, 0.25f, -84f, -26f, 0f, IN, 0.5f, -80f, -8f, 0f, OUT)
			.shift(RIGHT_ARM, 0f, 0f, 0f, -0.8f, S)
			.rot(LEFT_ARM, 0f, -80f, 8f, 0f, S, 0.25f, -84f, 26f, 0f, IN, 0.5f, -80f, 8f, 0f, OUT)
			.shift(LEFT_ARM, 0f, 0f, 0f, -0.8f, S)
			.rot(HEAD, 0f, 4f, 0f, 0f, S, 0.25f, -2f, 0f, 0f, S, 0.5f, 4f, 0f, 0f, S))
			.picture(0.12f, 24f);
		add(new Emote("cheer", "Cheer", Icons.PARTY_POPPER, 0.8f, true)
			.rot(RIGHT_ARM, 0f, -168f, 0f, -20f, S, 0.4f, -174f, 0f, -30f, S, 0.8f, -168f, 0f, -20f, S)
			.rot(LEFT_ARM, 0f, -168f, 0f, 20f, S, 0.4f, -174f, 0f, 30f, S, 0.8f, -168f, 0f, 20f, S)
			.rot(HEAD, 0f, -16f, 0f, 0f, S)
			.rot(RIGHT_LEG, 0f, 6f, 0f, 3f, S, 0.4f, -4f, 0f, 3f, S, 0.8f, 6f, 0f, 3f, S)
			.rot(LEFT_LEG, 0f, -4f, 0f, -3f, S, 0.4f, 6f, 0f, -3f, S, 0.8f, -4f, 0f, -3f, S)
			.shift(ROOT, 0f, 0f, 0f, 0f, S, 0.4f, 0f, 0.28f, 0f, OUT, 0.8f, 0f, 0f, 0f, IN))
			.picture(0.4f, 0f);
		add(new Emote("bow", "Bow", Icons.CROWN, 2.4f, false)
			.rot(ROOT, 0f, 0f, 0f, 0f, S, 0.6f, 42f, 0f, 0f, S, 1.6f, 42f, 0f, 0f, S, 2.4f, 0f, 0f, 0f, S)
			.rot(RIGHT_LEG, 0f, 0f, 0f, 0f, S, 0.6f, -42f, 0f, 0f, S, 1.6f, -42f, 0f, 0f, S, 2.4f, 0f, 0f, 0f, S)
			.rot(LEFT_LEG, 0f, 0f, 0f, 0f, S, 0.6f, -42f, 0f, 0f, S, 1.6f, -42f, 0f, 0f, S, 2.4f, 0f, 0f, 0f, S)
			.rot(RIGHT_ARM, 0f, 0f, 0f, 0f, S, 0.6f, -55f, 40f, 0f, S, 1.6f, -55f, 40f, 0f, S, 2.4f, 0f, 0f, 0f, S)
			.rot(LEFT_ARM, 0f, 0f, 0f, 0f, S, 0.6f, 25f, 25f, 0f, S, 1.6f, 25f, 25f, 0f, S, 2.4f, 0f, 0f, 0f, S)
			.rot(HEAD, 0f, 0f, 0f, 0f, S, 0.6f, 18f, 0f, 0f, S, 1.6f, 18f, 0f, 0f, S, 2.4f, 0f, 0f, 0f, S))
			.picture(1.0f, -52f);
		add(new Emote("salute", "Salute", Icons.SHIELD, 2.0f, false)
			.rot(RIGHT_ARM, 0f, 0f, 0f, 0f, S, 0.16f, -120f, 0f, -26f, S, 0.3f, -150f, -24f, -12f, OUT, 1.6f, -150f, -24f, -12f, S, 1.72f, -135f, 0f, -26f,
				S, 2.0f, 0f, 0f, 0f, S)
			.rot(HEAD, 0f, 0f, 0f, 0f, S, 0.3f, -4f, 0f, 0f, S, 1.6f, -4f, 0f, 0f, S, 2.0f, 0f, 0f, 0f, S)
			.rot(LEFT_ARM, 0f, 0f, 0f, -3f, S))
			.picture(0.8f, -26f);
		add(new Emote("shrug", "Shrug", Icons.SMILE, 1.4f, false)
			.rot(RIGHT_ARM, 0f, 0f, 0f, 0f, S, 0.3f, -38f, 0f, 38f, OUT, 1.0f, -38f, 0f, 38f, S, 1.4f, 0f, 0f, 0f, S)
			.rot(LEFT_ARM, 0f, 0f, 0f, 0f, S, 0.3f, -38f, 0f, -38f, OUT, 1.0f, -38f, 0f, -38f, S, 1.4f, 0f, 0f, 0f, S)
			.shift(RIGHT_ARM, 0f, 0f, 0f, 0f, S, 0.3f, 0f, 1.2f, 0f, OUT, 1.0f, 0f, 1.2f, 0f, S, 1.4f, 0f, 0f, 0f, S)
			.shift(LEFT_ARM, 0f, 0f, 0f, 0f, S, 0.3f, 0f, 1.2f, 0f, OUT, 1.0f, 0f, 1.2f, 0f, S, 1.4f, 0f, 0f, 0f, S)
			.rot(HEAD, 0f, 0f, 0f, 0f, S, 0.3f, 4f, 12f, 12f, OUT, 1.0f, 4f, 12f, 12f, S, 1.4f, 0f, 0f, 0f, S))
			.picture(0.6f, 0f);
		add(new Emote("dance", "Dance", Icons.MUSIC, 1.0f, true)
			.rot(ROOT, 0f, 0f, -12f, 0f, S, 0.5f, 0f, 12f, 0f, S, 1.0f, 0f, -12f, 0f, S)
			.shift(ROOT, 0f, 0f, 0f, 0f, S, 0.25f, 0f, 0.07f, 0f, OUT, 0.5f, 0f, 0f, 0f, IN, 0.75f, 0f, 0.07f, 0f, OUT, 1.0f, 0f, 0f, 0f, IN)
			.rot(RIGHT_ARM, 0f, -120f, 0f, -12f, S, 0.25f, -60f, 0f, 10f, S, 0.5f, -120f, 0f, -12f, S, 0.75f, -60f, 0f, 10f, S, 1.0f, -120f, 0f, -12f, S)
			.rot(LEFT_ARM, 0f, -60f, 0f, -10f, S, 0.25f, -120f, 0f, 12f, S, 0.5f, -60f, 0f, -10f, S, 0.75f, -120f, 0f, 12f, S, 1.0f, -60f, 0f, -10f, S)
			.rot(RIGHT_LEG, 0f, -18f, 0f, 4f, S, 0.5f, 14f, 0f, 4f, S, 1.0f, -18f, 0f, 4f, S)
			.rot(LEFT_LEG, 0f, 14f, 0f, -4f, S, 0.5f, -18f, 0f, -4f, S, 1.0f, 14f, 0f, -4f, S)
			.rot(HEAD, 0f, 6f, 0f, -6f, S, 0.25f, -4f, 0f, 0f, S, 0.5f, 6f, 0f, 6f, S, 0.75f, -4f, 0f, 0f, S, 1.0f, 6f, 0f, -6f, S))
			.picture(0f, 0f);
		add(new Emote("spin", "Spin", Icons.ROTATE_CCW, 1.0f, true)
			.rot(ROOT, 0f, 0f, 0f, 0f, 0, 1.0f, 0f, 360f, 0f, 0)
			.shift(ROOT, 0f, 0f, 0.05f, 0f, S, 0.5f, 0f, 0.1f, 0f, S, 1.0f, 0f, 0.05f, 0f, S)
			.rot(RIGHT_ARM, 0f, -8f, 0f, 88f, S, 0.5f, 8f, 0f, 80f, S, 1.0f, -8f, 0f, 88f, S)
			.rot(LEFT_ARM, 0f, 8f, 0f, -88f, S, 0.5f, -8f, 0f, -80f, S, 1.0f, 8f, 0f, -88f, S)
			.rot(HEAD, 0f, -12f, 0f, 0f, S))
			.picture(0.08f, 0f);
	}
}
