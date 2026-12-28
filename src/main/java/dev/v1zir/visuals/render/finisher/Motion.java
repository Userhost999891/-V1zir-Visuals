package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.model.BedrockAnimation;

import java.util.HashMap;
import java.util.Map;

/**
 * The moves of a character, written key by key: {@link #at} sets the moment and how the bones named after it arrive
 * there, then each bone's turn (degrees), shift (pixels) or size at that moment. A bone keeps its own keys: one that
 * is left out of a key goes on to its next. Added to whatever clip plays underneath.
 */
final class Motion {
	/** How a bone goes from the key before to this one. */
	enum Ease {
		LINEAR, IN, OUT, BOTH, SNAP, BACK;

		float of(float t) {
			return switch (this) {
				case LINEAR -> t;
				case IN -> t * t * t;
				case OUT -> 1f - (1f - t) * (1f - t) * (1f - t);
				case BOTH -> t * t * (3f - 2f * t);
				case SNAP -> 1f - (float) Math.pow(1f - t, 5);
				case BACK -> {
					float u = t - 1f;
					yield 1f + 2.6f * u * u * u + 1.6f * u * u;
				}
			};
		}
	}

	private static final class Track {
		float[] times = new float[4];
		float[] values = new float[12];
		Ease[] eases = new Ease[4];
		int n;

		void add(float time, Ease ease, float x, float y, float z) {
			if (n == times.length) {
				times = java.util.Arrays.copyOf(times, n * 2);
				values = java.util.Arrays.copyOf(values, n * 6);
				eases = java.util.Arrays.copyOf(eases, n * 2);
			}
			times[n] = time;
			eases[n] = ease;
			values[n * 3] = x;
			values[n * 3 + 1] = y;
			values[n * 3 + 2] = z;
			n++;
		}

		float[] sample(float t) {
			if (t <= times[0]) return new float[]{values[0], values[1], values[2]};
			for (int i = 1; i < n; i++) {
				if (t >= times[i]) continue;
				float u = eases[i].of((t - times[i - 1]) / (times[i] - times[i - 1]));
				float[] out = new float[3];
				for (int k = 0; k < 3; k++) out[k] = values[i * 3 - 3 + k] + (values[i * 3 + k] - values[i * 3 - 3 + k]) * u;
				return out;
			}
			return new float[]{values[n * 3 - 3], values[n * 3 - 2], values[n * 3 - 1]};
		}
	}

	private static final float[] NONE = new float[3];
	private static final float[] WHOLE = {1f, 1f, 1f};
	private final Map<String, Track> turns = new HashMap<>();
	private final Map<String, Track> shifts = new HashMap<>();
	private final Map<String, Track> sizes = new HashMap<>();
	private float time;
	private Ease ease = Ease.LINEAR;

	Motion at(float time, Ease ease) {
		this.time = time;
		this.ease = ease;
		return this;
	}

	Motion turn(String bone, float x, float y, float z) {
		turns.computeIfAbsent(bone, b -> new Track()).add(time, ease, x, y, z);
		return this;
	}

	Motion shift(String bone, float x, float y, float z) {
		shifts.computeIfAbsent(bone, b -> new Track()).add(time, ease, x, y, z);
		return this;
	}

	Motion size(String bone, float x, float y, float z) {
		sizes.computeIfAbsent(bone, b -> new Track()).add(time, ease, x, y, z);
		return this;
	}

	float[] turn(String bone, float t) {
		Track track = turns.get(bone);
		return track == null ? NONE : track.sample(t);
	}

	float[] shift(String bone, float t) {
		Track track = shifts.get(bone);
		return track == null ? NONE : track.sample(t);
	}

	/** The bone at t seconds, on top of base; weight (0 to 1) says how much of base is left under it. */
	BedrockAnimation.Pose over(BedrockAnimation.Pose base, String bone, float t, float weight) {
		float[] r = turn(bone, t), p = shift(bone, t);
		Track track = sizes.get(bone);
		float[] s = track == null ? WHOLE : track.sample(t);
		float[] br = base.rotation(), bp = base.position(), bs = base.scale();
		return new BedrockAnimation.Pose(
			new float[]{bp[0] * weight + p[0], bp[1] * weight + p[1], bp[2] * weight + p[2]},
			new float[]{br[0] * weight + r[0], br[1] * weight + r[1], br[2] * weight + r[2]},
			new float[]{bs[0] * s[0], bs[1] * s[1], bs[2] * s[2]});
	}
}
