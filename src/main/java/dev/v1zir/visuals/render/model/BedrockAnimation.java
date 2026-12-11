package dev.v1zir.visuals.render.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The clips of a Bedrock animation file: per bone, keyframed position, rotation and scale, linear or Catmull-Rom
 * between keys, looping or held at the end. Characters hide a part by moving it far off stage ("parked"); between a
 * parked key and a shown one the part jumps instead of flying across the world.
 * <p>
 * Ported from bkclient's BedrockAnimation (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md). Changes: no sound cues.
 */
public final class BedrockAnimation {
	/** A position this far off (pixels) on any axis parks the part: it is hidden there. */
	static final float OFF_STAGE = 16384f;

	private BedrockAnimation() {
	}

	static boolean parked(float x, float y, float z) {
		return Math.abs(x) >= OFF_STAGE || Math.abs(y) >= OFF_STAGE || Math.abs(z) >= OFF_STAGE;
	}

	static boolean parked(float[] position) {
		return parked(position[0], position[1], position[2]);
	}

	static boolean parked(AnimationVector key, float time) {
		return parked(key.sample(0, time), key.sample(1, time), key.sample(2, time));
	}

	/** Every clip of the file, by its name (as "animation.x.idle"). */
	public static Map<String, Clip> parse(JsonObject root) {
		JsonObject animations = root.has("animations") ? root.getAsJsonObject("animations") : root;
		Map<String, Clip> result = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> entry : animations.entrySet()) {
			if (!entry.getValue().isJsonObject()) continue;
			JsonObject json = entry.getValue().getAsJsonObject();
			if (!json.has("bones") && !json.has("animation_length") && !json.has("loop")) continue;
			Map<String, Tracks> bones = new HashMap<>();
			float duration = 0f;
			if (json.has("bones")) {
				for (Map.Entry<String, JsonElement> bone : json.getAsJsonObject("bones").entrySet()) {
					if (!bone.getValue().isJsonObject()) continue;
					JsonObject tracks = bone.getValue().getAsJsonObject();
					Channel p = new Channel(tracks.get("position"), 0f);
					Channel r = new Channel(tracks.get("rotation"), 0f);
					Channel s = new Channel(tracks.get("scale"), 1f);
					duration = Math.max(duration, Math.max(p.end(), Math.max(r.end(), s.end())));
					bones.put(bone.getKey(), new Tracks(p, r, s));
				}
			}
			duration = BedrockModel.number(json, "animation_length", duration);
			result.put(entry.getKey(), new Clip(entry.getKey(), Math.max(0.001f, duration), loops(json), bones));
		}
		return Collections.unmodifiableMap(result);
	}

	/** "loop": true, or "loop": "hold_on_last_frame" (held, not looped). */
	private static boolean loops(JsonObject json) {
		JsonElement loop = json.get("loop");
		return loop != null && loop.isJsonPrimitive() && loop.getAsJsonPrimitive().isBoolean() && loop.getAsBoolean();
	}

	private static Key key(float time, JsonElement value, float fallback) {
		if (value.isJsonObject()) {
			JsonObject object = value.getAsJsonObject();
			JsonElement pre = object.has("pre") ? object.get("pre") : object.has("post") ? object.get("post") : object.get("vector");
			JsonElement post = object.has("post") ? object.get("post") : pre;
			return new Key(time, new AnimationVector(pre, fallback), new AnimationVector(post, fallback),
				"catmullrom".equals(BedrockModel.string(object, "lerp_mode", "linear")));
		}
		AnimationVector vector = new AnimationVector(value, fallback);
		return new Key(time, vector, vector, false);
	}

	private record Key(float time, AnimationVector pre, AnimationVector post, boolean catmull) {
	}

	/** One property of one bone over time. */
	public static final class Channel {
		private final List<Key> keys;
		private final float fallback;

		Channel(JsonElement json, float fallback) {
			this.fallback = fallback;
			List<Key> values = new ArrayList<>();
			if (json != null && json.isJsonObject() && !json.getAsJsonObject().has("vector")) {
				for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
					try {
						values.add(key(Float.parseFloat(entry.getKey()), entry.getValue(), fallback));
					} catch (NumberFormatException ignored) {
						// Not a time.
					}
				}
			} else if (json != null) {
				values.add(key(0f, json, fallback));
			}
			values.sort(Comparator.comparingDouble(Key::time));
			keys = List.copyOf(values);
		}

		float[] sample(float time, boolean characterPosition) {
			if (keys.isEmpty()) return new float[]{fallback, fallback, fallback};
			if (time < keys.getFirst().time()) return keys.getFirst().pre().sample(time);
			for (int i = 1; i < keys.size(); i++) {
				if (!(time < keys.get(i).time())) continue;
				Key a = keys.get(i - 1);
				Key b = keys.get(i);
				// A part parked off stage on either side jumps there rather than flying across the world.
				if (characterPosition && (parked(a.post(), time) || parked(b.pre(), time))) return a.post().sample(time);
				boolean smooth = a.catmull() || b.catmull();
				AnimationVector before = keys.get(Math.max(0, i - 2)).post();
				AnimationVector after = keys.get(Math.min(keys.size() - 1, i + 1)).pre();
				if (smooth && characterPosition) {
					if (parked(before, time)) before = a.post();
					if (parked(after, time)) after = b.pre();
				}
				float t = (time - a.time()) / (b.time() - a.time());
				float[] result = new float[3];
				for (int axis = 0; axis < 3; axis++) {
					float p1 = a.post().sample(axis, time);
					float p2 = b.pre().sample(axis, time);
					if (smooth) {
						float p0 = before.sample(axis, time);
						float p3 = after.sample(axis, time);
						result[axis] = 0.5f * (2f * p1 + (-p0 + p2) * t + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t * t
							+ (-p0 + 3f * p1 - 3f * p2 + p3) * t * t * t);
					} else {
						result[axis] = p1 + (p2 - p1) * t;
					}
				}
				return result;
			}
			return keys.getLast().post().sample(time);
		}

		float end() {
			return keys.isEmpty() ? 0f : keys.getLast().time();
		}

		/** Whether the clip keys this property at all. */
		public boolean defined() {
			return !keys.isEmpty();
		}
	}

	public record Tracks(Channel position, Channel rotation, Channel scale) {
	}

	/** One animation: its length (seconds), whether it loops, and its bones' tracks. */
	public record Clip(String name, float duration, boolean loop, Map<String, Tracks> bones) {
		public Clip {
			bones = Map.copyOf(bones);
		}

		public Pose sample(String bone, float seconds) {
			return sample(bone, seconds, false);
		}

		Pose sample(String bone, float seconds, boolean character) {
			Tracks tracks = bones.get(bone);
			if (tracks == null) return Pose.IDENTITY;
			float time = loop && duration > 0f ? Math.max(0f, seconds) % duration : Math.min(Math.max(0f, seconds), duration);
			return new Pose(tracks.position.sample(time, character), tracks.rotation.sample(time, false), tracks.scale.sample(time, false));
		}
	}

	/** A bone's animated offset (pixels), extra rotation (degrees) and scale. */
	public record Pose(float[] position, float[] rotation, float[] scale) {
		public static final Pose IDENTITY = new Pose(new float[3], new float[3], new float[]{1f, 1f, 1f});
	}
}
