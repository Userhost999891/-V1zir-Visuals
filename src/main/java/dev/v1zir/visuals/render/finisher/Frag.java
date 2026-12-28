package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.FragScan;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

/**
 * The victim is switched off: a flash, its body drawn together to a line and the line to a point, and from there
 * bkclient's scan wave (render/FragScan) runs out over the whole world.
 */
public final class Frag extends Finisher {
	private static final float NARROWS = 0.09f;
	private static final float LINE = 0.27f;
	private static final float GONE = 0.4f;

	public Frag(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return 1.6f;
	}

	@Override
	protected void begin() {
		sound("scan", x, y + victim.getHeight() * 0.5, z, 1f, 1f);
	}

	@Override
	protected void act(float dt) {
		double tall = body == null ? victim.getHeight() : body.height, high = y + tall * 0.5;
		if (at(0.001f)) {
			fx.glow(x, high, z, 1.5f * unit, 0.35f, 0.9f, second());
			fx.ring(x, high, z, 1.9f * unit, 0.1f, 0.05f * unit, 0.36f, main(), second());
			stage.flash(x, high, z, 0.3f, second());
		}
		if (body != null) {
			float narrow = Motion.Ease.IN.of(since(NARROWS, LINE - NARROWS)), shut = Motion.Ease.IN.of(since(LINE, GONE - LINE)), half = (float) tall * 0.5f;
			body.white = Math.min(1f, time / 0.05f);
			body.glow = 15;
			float thin = Math.max(0.02f, 1f - 0.98f * narrow);
			body.pose.identity().translate(0f, half, 0f).scale(thin, (1f + 0.4f * narrow) * (1f - 0.98f * shut), thin).translate(0f, -half, 0f);
			if (at(GONE)) for (Puppet.Part part : body.parts) part.gone = true;
		}
		if (at(GONE)) {
			FragScan.ping(new Vec3d(x, high, z), stage.pace(), main());
			fx.star(x, high, z, 1.15f * unit, 0.4f, 14, main(), second());
			fx.ring(x, high, z, 0.1f, 2.6f * unit, 0.09f * unit, 0.5f, main(), second());
			fx.wave(x, high, z, 4.2f * unit, 0.6f, 0.9f);
			fx.shockwave(x, ground, z, 3f * unit, 0.12f * unit, 0.6f, main(), second());
			fx.sparks(x, high, z, 0, 0.1, 0, 1f, 34, 8f * unit, 0.022f * unit, 0.8f, ground, main(), second());
			fx.motes(x, high, z, 0.8f * unit, 22, 0.6f * unit, 0.028f * unit, 1.1f, main(), second());
			stage.flash(x, high, z, 0.5f, main());
			shake(x, high, z, 0.55f);
		}
	}

	@Override
	protected void lights() {
		// The line it is drawn together to, brightest just before it goes.
		float in = since(NARROWS + 0.06f, 0.1f), out = since(LINE + 0.05f, GONE - LINE - 0.05f);
		if (in <= 0f || time > GONE) return;
		double tall = body == null ? victim.getHeight() : body.height, high = y + tall * 0.5, reach = tall * 0.75 * (1.0 - 0.97 * out);
		int white = ColorUtil.lerp(second(), 0xFFFFFFFF, 0.8f);
		Fx.beam(x, high, z, x, high + reach, z, 0.075f * unit * in, in, 0f, main(), white);
		Fx.beam(x, high, z, x, high - reach, z, 0.075f * unit * in, in, 0f, main(), white);
		fx.twinkle(x, high, z, 0.32f * unit * in, 0.4f, main(), second());
	}
}
