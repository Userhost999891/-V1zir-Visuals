package dev.v1zir.visuals.render.model;

import com.google.gson.JsonElement;

import java.util.function.DoubleUnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One keyframe value of a Bedrock animation, per axis: a number, or one of the few Molang expressions the models use
 * (the animation's time times a speed, or a sine or cosine wave of it with an offset), anything else its fallback.
 * <p>
 * Ported from bkclient's AnimationVector (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md).
 */
final class AnimationVector {
	private static final String NUMBER = "[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)";
	private static final Pattern TIME = Pattern.compile("(?:query|q)\\.anim_time\\*(" + NUMBER + ")");
	private static final Pattern WAVE = Pattern.compile("(?:(" + NUMBER + ")\\+)?math\\.(sin|cos)\\((?:query|q)\\.anim_time\\*(" + NUMBER + ")\\)\\*(" + NUMBER + ")");

	private final DoubleUnaryOperator[] axes = new DoubleUnaryOperator[3];

	AnimationVector(JsonElement value, float fallback) {
		if (value != null && value.isJsonObject()) value = value.getAsJsonObject().get("vector");
		for (int axis = 0; axis < 3; axis++) {
			JsonElement scalar = value != null && value.isJsonArray()
				? (axis < value.getAsJsonArray().size() ? value.getAsJsonArray().get(axis) : null)
				: value;
			axes[axis] = compile(scalar, fallback);
		}
	}

	float sample(int axis, float time) {
		double result = axes[axis].applyAsDouble(time);
		return Double.isFinite(result) && Math.abs(result) <= Float.MAX_VALUE ? (float) result : 0f;
	}

	float[] sample(float time) {
		return new float[]{sample(0, time), sample(1, time), sample(2, time)};
	}

	private static DoubleUnaryOperator compile(JsonElement value, float fallback) {
		if (value == null || !value.isJsonPrimitive()) return t -> fallback;
		String expression = value.getAsString().replaceAll("\\s+", "");
		try {
			float number = Float.parseFloat(expression);
			if (Float.isFinite(number)) return t -> number;
		} catch (NumberFormatException ignored) {
			// An expression, below.
		}
		Matcher time = TIME.matcher(expression);
		if (time.matches()) {
			double speed = Double.parseDouble(time.group(1));
			return t -> t * speed;
		}
		Matcher wave = WAVE.matcher(expression);
		if (wave.matches()) {
			double offset = wave.group(1) == null ? 0.0 : Double.parseDouble(wave.group(1));
			boolean sine = wave.group(2).equals("sin");
			double speed = Double.parseDouble(wave.group(3));
			double amplitude = Double.parseDouble(wave.group(4));
			return t -> offset + (sine ? Math.sin(Math.toRadians(t * speed)) : Math.cos(Math.toRadians(t * speed))) * amplitude;
		}
		return t -> fallback;
	}
}
