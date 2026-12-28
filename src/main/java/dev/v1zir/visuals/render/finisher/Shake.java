package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.V1zir;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/** A short tremble of the view when a finisher lands a blow nearby. */
public final class Shake {
	private static final float FADE = 0.42f;
	private static float strength;
	private static long since;

	private Shake() {
	}

	/** A blow at the point; power 1 is a heavy one next to you. Farther off it shakes less, past 24 blocks not at all. */
	static void blow(double x, double y, double z, float power) {
		if (V1zir.mc().gameRenderer == null || power <= 0f) return;
		Vec3d camera = V1zir.mc().gameRenderer.getCamera().getCameraPos();
		float near = 1f - Math.min(1f, (float) Math.sqrt(camera.squaredDistanceTo(x, y, z)) / 24f);
		float now = left();
		strength = Math.min(1.4f, Math.max(now, power * near));
		since = System.nanoTime();
	}

	private static float left() {
		if (strength <= 0f) return 0f;
		float t = (System.nanoTime() - since) / 1.0e9f / FADE;
		if (t >= 1f) {
			strength = 0f;
			return 0f;
		}
		return strength * (1f - t) * (1f - t);
	}

	/** Turns the view by what is left of the shake (GameRendererMixin). */
	public static void apply(MatrixStack matrices) {
		float s = left();
		if (s <= 0.002f) return;
		double t = (System.nanoTime() - since) / 1.0e9;
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) (Math.sin(t * 71.0 + 0.6) * 0.9 + Math.sin(t * 43.0) * 0.6) * s));
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) (Math.sin(t * 59.0 + 2.1) * 0.8 + Math.sin(t * 37.0 + 1.0) * 0.5) * s));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) Math.sin(t * 47.0 + 1.7) * 1.1f * s));
	}
}
