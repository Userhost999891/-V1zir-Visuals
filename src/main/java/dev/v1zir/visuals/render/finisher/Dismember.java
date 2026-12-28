package dev.v1zir.visuals.render.finisher;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

import java.util.concurrent.ThreadLocalRandom;

/**
 * The body comes apart at its joints and its limbs tumble away, bounce and come to rest.
 * <p>
 * The throw is adapted from bkclient's DismemberedBody (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): how far out and up each piece goes, the head a little higher, and how it spins; here the
 * pieces are the body's own limbs in their skin and armour, and other creatures come apart too.
 */
public final class Dismember extends Finisher {
	public Dismember(LivingEntity victim, Stage stage) {
		super(victim, stage);
	}

	@Override
	protected float length() {
		return 3.6f;
	}

	@Override
	protected void begin() {
		if (body == null) return;
		ThreadLocalRandom random = ThreadLocalRandom.current();
		Vec3d heart = body.heart();
		float force = unit * 20f;
		for (Puppet.Part part : body.parts.toArray(new Puppet.Part[0])) {
			Vec3d p = body.middle(part);
			double ox = p.x - heart.x, oz = p.z - heart.z, flat = Math.sqrt(ox * ox + oz * oz);
			if (flat < 1e-3) {
				double angle = random.nextDouble() * Math.PI * 2.0;
				ox = Math.cos(angle);
				oz = Math.sin(angle);
			} else {
				ox /= flat;
				oz /= flat;
			}
			double out = force * (0.12 + random.nextDouble() * 0.12) * 0.8;
			double up = force * (0.22 + random.nextDouble() * 0.16 + (part.is("head") ? 0.08 : 0.0)) * 0.9;
			fling(part, ox * out + Puppet.spread() * 0.03 * force, up, oz * out + Puppet.spread() * 0.03 * force,
				Puppet.spread() * 9f, Puppet.spread() * 9f, Puppet.spread() * 9f);
		}
		fx.star(heart.x, heart.y, heart.z, 0.9f * unit, 0.3f, 12, main(), second());
		fx.ring(heart.x, heart.y, heart.z, 0.2f, 1.7f * unit, 0.09f * unit, 0.4f, main(), second());
		fx.sparks(heart.x, heart.y, heart.z, 0, 1, 0, 0.85f, 26, 8f * unit, 0.03f * unit, 0.7f, ground, main(), second());
		fx.wave(x, y + unit, z, 2.8f * unit, 0.5f, 0.8f);
		fx.shockwave(x, ground, z, 2.4f * unit, 0.14f * unit, 0.6f, main(), second());
		stage.flash(heart.x, heart.y, heart.z, 0.35f, main());
		sound(Cue.BURST, heart.x, heart.y, heart.z, 1f, 1.05f);
		sound(Cue.SNAP, heart.x, heart.y, heart.z, 0.9f, 0.85f);
		shake(heart.x, heart.y, heart.z, 0.5f);
	}

	@Override
	protected void act(float dt) {
		landings();
		vanish(2.7f, 0.85f);
	}
}
