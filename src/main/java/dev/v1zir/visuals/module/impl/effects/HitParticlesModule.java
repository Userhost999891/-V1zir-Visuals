package dev.v1zir.visuals.module.impl.effects;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.world.Draw3D;
import dev.v1zir.visuals.render.world.WorldEffect;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Particles where you hit something. Smooth: soft glowing motes in the theme's colours burst from the very spot hit,
 * away from you, slow down smoothly as they drift and float a little, swelling and fading out, with a flash where the
 * hit landed; a critical hit gives twice as many, larger and brighter, a white hot flash and a ring of sparkles. Sparks:
 * hot streaks that fly out, fall and bounce off the ground (more on a critical hit too).
 */
public final class HitParticlesModule extends Module implements WorldEffect {
	private static final int MAX_PARTICLES = 900;
	/** Seconds of motion a streak spans; fast sparks draw long, slow ones shrink to a dot. */
	private static final double STREAK = 0.035;
	private static final int SMOOTH = 0;
	private static final int SPARK = 1;
	private static final int FLASH = 2;
	private static final int TWINKLE = 3;

	public final ModeSetting style = add(new ModeSetting("Style", "Smooth", "Smooth", "Sparks"));
	public final NumberSetting count = add(new NumberSetting("Count", 14, 2, 60, 1));
	public final NumberSetting particleSize = add(new NumberSetting("Size", 1.0, 0.3, 3.0, 0.05).suffix("x"));
	public final NumberSetting lifetime = add(new NumberSetting("Lifetime", 1.1, 0.3, 4.0, 0.05).suffix("s"));
	/** A critical hit: more of them, larger and brighter. */
	public final BoolSetting crits = add(new BoolSetting("Stronger crits", true));

	private final List<Particle> particles = new ArrayList<>();
	private long lastFrame = System.nanoTime();

	public HitParticlesModule() {
		super("Hit Particles", "Smooth particles on every hit, more and brighter on critical hits", Category.COMBAT);
		setSubCategory("Hits");
	}

	@Override
	protected void onDisable() {
		particles.clear();
	}

	/** A hit on entity (Effects.onAttack, before the attack takes the cooldown). */
	public void spawn(Entity entity) {
		PlayerEntity player = MinecraftClient.getInstance().player;
		spawn(entity, player != null && critical(player, entity));
	}

	/** A hit on entity, critical or not (the tests show both). */
	public void spawn(Entity entity, boolean criticalHit) {
		MinecraftClient mc = MinecraftClient.getInstance();
		PlayerEntity player = mc.player;
		boolean critical = crits.on() && criticalHit;
		Vec3d at = hitPoint(mc, entity);
		// Away from you: the particles burst out of the side you hit, towards and past it.
		Vec3d away = player != null ? at.subtract(player.getEyePos()) : new Vec3d(0.0, 0.0, 1.0);
		away = away.lengthSquared() < 1e-6 ? new Vec3d(0.0, 0.0, 1.0) : away.normalize();
		double floor = entity.getY() + 0.05;
		ThreadLocalRandom random = ThreadLocalRandom.current();
		long now = System.nanoTime();
		int n = Math.round(count.i() * (critical ? 2.2f : 1f));
		boolean sparks = style.is("Sparks");
		for (int i = 0; i < n; i++) {
			// A direction in a wide cone round "away", most of them up and to the sides.
			double theta = random.nextDouble() * Math.PI * 2;
			double phi = Math.acos(1.0 - random.nextDouble() * 1.4);
			Vec3d dir = cone(away, theta, phi);
			if (sparks) {
				double speed = (1.5 + random.nextDouble() * 2.5) * (critical ? 1.3 : 1.0);
				particles.add(new Particle(SPARK, at.x, at.y, at.z, dir.x * speed, Math.abs(dir.y) * speed * 0.9 + 1.0, dir.z * speed, floor,
					random.nextFloat(), now, lifetime.f() * (0.7f + random.nextFloat() * 0.6f), critical ? 1.35f : 1f));
			} else {
				double speed = (0.9 + random.nextDouble() * 1.9) * (critical ? 1.35 : 1.0);
				particles.add(new Particle(SMOOTH, at.x, at.y, at.z, dir.x * speed, dir.y * speed + 0.35, dir.z * speed, floor,
					random.nextFloat(), now, lifetime.f() * (0.65f + random.nextFloat() * 0.7f),
					(0.75f + random.nextFloat() * 0.6f) * (critical ? 1.45f : 1f)));
			}
		}
		if (!sparks) {
			// The flash where the hit landed, white hot on a critical hit.
			particles.add(new Particle(FLASH, at.x, at.y, at.z, 0, 0, 0, floor, critical ? 1f : 0f, now, critical ? 0.32f : 0.22f, critical ? 1.7f : 1f));
			if (critical) {
				// A ring of sparkles round the spot.
				for (int i = 0; i < 10; i++) {
					double theta = Math.PI * 2 * i / 10 + random.nextDouble() * 0.3;
					Vec3d dir = cone(away, theta, Math.PI / 2 * (0.75 + random.nextDouble() * 0.25));
					double speed = 2.2 + random.nextDouble() * 1.2;
					particles.add(new Particle(TWINKLE, at.x, at.y, at.z, dir.x * speed, dir.y * speed + 0.2, dir.z * speed, floor,
						random.nextFloat(), now, 0.45f + random.nextFloat() * 0.25f, 1f));
				}
			}
		}
		if (particles.size() > MAX_PARTICLES) particles.subList(0, particles.size() - MAX_PARTICLES).clear();
	}

	/** The game's own rule for a critical hit, seen from here: falling, the attack charged, not sprinting and so on. */
	private static boolean critical(PlayerEntity player, Entity target) {
		return target instanceof LivingEntity && player.getAttackCooldownProgress(0.5f) > 0.9f && player.fallDistance > 0 && !player.isOnGround()
			&& !player.isClimbing() && !player.isTouchingWater() && !player.hasStatusEffect(StatusEffects.BLINDNESS) && !player.hasVehicle()
			&& !player.isSprinting();
	}

	/** Where the crosshair met the entity, else the middle of its box at two thirds of its height. */
	private static Vec3d hitPoint(MinecraftClient mc, Entity entity) {
		if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() == entity) return hit.getPos();
		Box box = entity.getBoundingBox();
		return new Vec3d((box.minX + box.maxX) / 2, box.minY + (box.maxY - box.minY) * 0.62, (box.minZ + box.maxZ) / 2);
	}

	/** A direction at angle phi from axis, turned theta round it. */
	private static Vec3d cone(Vec3d axis, double theta, double phi) {
		Vec3d helper = Math.abs(axis.y) < 0.9 ? new Vec3d(0.0, 1.0, 0.0) : new Vec3d(1.0, 0.0, 0.0);
		Vec3d u = axis.crossProduct(helper).normalize();
		Vec3d v = axis.crossProduct(u);
		double s = Math.sin(phi);
		return axis.multiply(Math.cos(phi)).add(u.multiply(s * Math.cos(theta))).add(v.multiply(s * Math.sin(theta)));
	}

	@Override
	public void render3D(float tickDelta) {
		long now = System.nanoTime();
		float dt = Math.min((now - lastFrame) / 1.0e9f, 0.05f);
		lastFrame = now;
		if (particles.isEmpty()) return;
		int a1 = Theme.accent();
		int a2 = Theme.accent2();
		float scale = particleSize.f();
		WorldEffectRenderer.Mesh mesh = WorldEffectRenderer.glow();
		for (int i = particles.size() - 1; i >= 0; i--) {
			Particle p = particles.get(i);
			float age = (now - p.born) / 1.0e9f;
			if (age > p.life) {
				// Order does not matter for additive light: swap the last one in.
				int last = particles.size() - 1;
				particles.set(i, particles.get(last));
				particles.remove(last);
				continue;
			}
			move(p, dt);
			float near = Draw3D.cameraFade(p.x, p.y, p.z, 0.5f, 1.4f);
			if (near <= 0.01f) continue;
			float life = age / p.life;
			int color = ColorUtil.lerp(a1, a2, p.tint);
			switch (p.kind) {
				case SPARK -> {
					float fade = 1f - life;
					float a = fade * near;
					int hot = ColorUtil.lerp(color, 0xFFFFFFFF, 0.55f * fade);
					float width = (0.03f + 0.04f * fade) * scale * p.size;
					Draw3D.line(mesh, p.x, p.y, p.z, p.x - p.vx * STREAK, p.y - p.vy * STREAK, p.z - p.vz * STREAK, width,
						ColorUtil.withAlpha(hot, Math.round(255 * a)), ColorUtil.withAlpha(color, 0));
					mesh.orb(p.x, p.y, p.z, width * 2.6f, ColorUtil.withAlpha(color, Math.round(150 * a)));
				}
				case SMOOTH -> {
					// In quickly, out slowly; swelling a little at first, then shrinking as it goes.
					float a = smooth(age / 0.07f) * (1f - smooth(life)) * near;
					float size = 0.055f * scale * p.size * (0.7f + 0.5f * smooth(age / 0.22f)) * (1f - 0.45f * life);
					int hot = ColorUtil.lerp(color, 0xFFFFFFFF, 0.6f * (1f - smooth(life * 2.5f)));
					mesh.orb(p.x, p.y, p.z, size * 3.2f, ColorUtil.withAlpha(color, Math.round(70 * a)));
					mesh.orb(p.x, p.y, p.z, size, ColorUtil.withAlpha(hot, Math.round(235 * a)));
				}
				case FLASH -> {
					float a = (1f - smooth(life)) * near;
					float size = 0.18f * scale * p.size * (0.6f + 0.8f * smooth(life * 1.6f));
					int hot = p.tint > 0.5f ? 0xFFFFFFFF : ColorUtil.lerp(color, 0xFFFFFFFF, 0.5f);
					mesh.orb(p.x, p.y, p.z, size * 2.2f, ColorUtil.withAlpha(color, Math.round(90 * a)));
					mesh.orb(p.x, p.y, p.z, size, ColorUtil.withAlpha(hot, Math.round(200 * a)));
				}
				default -> {
					// A sparkle: a tiny cross of light twinkling as it flies out.
					float a = (1f - smooth(life)) * near * (0.6f + 0.4f * (float) Math.sin(age * 40f + p.tint * 6f));
					float arm = 0.07f * scale * (1f - 0.5f * life);
					int hot = ColorUtil.lerp(color, 0xFFFFFFFF, 0.7f);
					int on = ColorUtil.withAlpha(hot, Math.round(240 * a));
					int off = ColorUtil.withAlpha(hot, 0);
					float thin = 0.012f * scale;
					Draw3D.line(mesh, p.x, p.y + arm, p.z, p.x, p.y - arm, p.z, thin, on, off);
					Draw3D.line(mesh, p.x - arm, p.y, p.z, p.x + arm, p.y, p.z, thin, on, off);
					mesh.orb(p.x, p.y, p.z, arm * 0.9f, ColorUtil.withAlpha(color, Math.round(120 * a)));
				}
			}
		}
	}

	private static void move(Particle p, float dt) {
		switch (p.kind) {
			case SPARK -> {
				p.vy -= 9.0 * dt;
				p.vx *= 1.0 - 1.6 * dt;
				p.vz *= 1.0 - 1.6 * dt;
				p.x += p.vx * dt;
				p.y += p.vy * dt;
				p.z += p.vz * dt;
				if (p.y < p.floor) {
					p.y = p.floor;
					p.vy = -p.vy * 0.45;
				}
			}
			case FLASH -> {
			}
			default -> {
				// Slowing down smoothly, drifting up a touch, then settling as it fades.
				double drag = Math.exp(-3.2 * dt);
				p.vx *= drag;
				p.vy = p.vy * drag - 0.6 * dt;
				p.vz *= drag;
				p.x += p.vx * dt;
				p.y += p.vy * dt;
				p.z += p.vz * dt;
				if (p.y < p.floor) {
					p.y = p.floor;
					p.vy = Math.abs(p.vy) * 0.3;
				}
			}
		}
	}

	private static float smooth(float x) {
		x = Math.max(0f, Math.min(1f, x));
		return x * x * (3f - 2f * x);
	}

	private static final class Particle {
		final int kind;
		double x, y, z, vx, vy, vz;
		final double floor;
		final float tint;
		final long born;
		final float life;
		final float size;

		Particle(int kind, double x, double y, double z, double vx, double vy, double vz, double floor, float tint, long born, float life, float size) {
			this.kind = kind;
			this.x = x;
			this.y = y;
			this.z = z;
			this.vx = vx;
			this.vy = vy;
			this.vz = vz;
			this.floor = floor;
			this.tint = tint;
			this.born = born;
			this.life = life;
			this.size = size;
		}
	}
}
