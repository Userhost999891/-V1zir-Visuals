package dev.v1zir.visuals.module.impl.effects;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ColorSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.world.BkTargetEsp;
import dev.v1zir.visuals.render.world.Effects;
import dev.v1zir.visuals.render.world.WorldEffect;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Marker on the entity you are fighting (or, if asked, the one you aim at), in one of bkclient's Target ESP modes:
 * Souls (glowing worms winding round it), Circles (a dashed ring rising and falling), Ring 2 (points bouncing up and
 * down it with tails), Ghost Orbits (three tilted orbits of fading sparks), Glass Ghosts (softer and larger), Ring Band
 * (a band of light gliding up and down), Crystal Ring (crystals pointing at it), Cubes (tumbling cubes rising off it)
 * and Gravity (motes on springs that a hit scatters). It grows in when the fight starts, fades out after it or when
 * the target gets further than Range, and on every hit it swells and flashes towards red.
 * <p>
 * The modes are bkclient's, ported from its TargetESP (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md; render/world/BkTargetEsp).
 */
public final class TargetEspModule extends Module implements WorldEffect {
	private static final int HURT = 0xFFFF3B4F;

	public final ModeSetting mode = add(new ModeSetting("Mode", "Souls", "Souls", "Circles", "Ring 2", "Ghost Orbits", "Glass Ghosts",
		"Ring Band", "Crystal Ring", "Cubes", "Gravity"));
	public final ModeSetting targets = add(new ModeSetting("Target", "Attacked", "Attacked", "Attacked or aimed at"));
	/** Beyond this the marker fades out (over the last quarter of it). */
	public final NumberSetting range = add(new NumberSetting("Range", 32, 8, 128, 1).suffix(" m"));
	public final NumberSetting speed = add(new NumberSetting("Speed", 1.0, 0.2, 3.0, 0.05).suffix("x"));
	public final NumberSetting size = add(new NumberSetting("Size", 1.0, 0.5, 2.0, 0.05).suffix("x"));
	/** How thick Ring 2's points and Gravity's glow are drawn. */
	public final NumberSetting thickness = add(new NumberSetting("Thickness", 1.0, 0.1, 2.0, 0.05).suffix("x")
		.visibleIf(() -> mode.is("Ring 2") || mode.is("Gravity")));
	public final NumberSetting brightness = add(new NumberSetting("Brightness", 1.0, 0.2, 2.0, 0.05));
	public final BoolSetting throughWalls = add(new BoolSetting("Through walls", false));
	public final BoolSetting hitFlash = add(new BoolSetting("Hit flash", true));
	public final BoolSetting themeColor = add(new BoolSetting("Theme color", true));
	public final ColorSetting color = add(new ColorSetting("Color", 0xFF8A5CFF, false).visibleIf(() -> !themeColor.on()));
	public final ColorSetting color2 = add(new ColorSetting("Second color", 0xFF5CE1FF, false).visibleIf(() -> !themeColor.on()));

	private final Anim appear = new Anim(0f, 8f);
	/** Follows the hits: jumps up with each and eases back, smoother than the 20 Hz hurt timer. */
	private final Anim punch = new Anim(0f, 7f);
	private final BkTargetEsp bk = new BkTargetEsp();
	/** The entity being drawn; kept while the marker fades out after the fight. */
	private LivingEntity shown;
	private int lastHurtTime;

	public TargetEspModule() {
		super("Target ESP", "Highlights your current opponent", Category.COMBAT);
		setSubCategory("Target");
	}

	@Override
	public String suffix() {
		return mode.get();
	}

	@Override
	protected void onDisable() {
		bk.clear();
		shown = null;
		appear.snap(0f);
		punch.snap(0f);
	}

	/** The entity to mark: the one attacked last, or with "aimed at" also the one under the crosshair. */
	private LivingEntity target() {
		LivingEntity attacked = Effects.combatTarget();
		if (attacked != null || targets.index() == 0) return attacked;
		LivingEntity aimed = Effects.target();
		return aimed == null || aimed == mc.player || aimed instanceof ArmorStandEntity || aimed.isInvisible() ? null : aimed;
	}

	@Override
	public void render3D(float tickDelta) {
		LivingEntity target = target();
		if (target != null && target != shown) {
			shown = target;
			lastHurtTime = target.hurtTime;
			punch.snap(0f);
		}
		float fade = appear.target(target != null ? 1f : 0f).get();
		if (shown == null) return;
		if (target == null && (fade <= 0.005f || shown.isRemoved())) {
			shown = null;
			return;
		}
		// A new hit starts the hurt timer again: the marker swells with it.
		if (shown.hurtTime > lastHurtTime) punch.snap(1f);
		lastHurtTime = shown.hurtTime;
		float hit = punch.target(0f).get();

		Vec3d pos = shown.getLerpedPos(tickDelta);
		float t = V1zir.time() * speed.f();
		float h = shown.getHeight();
		float w = shown.getWidth();
		double ex = pos.x - WorldEffectRenderer.camX;
		double ey = pos.y + h * 0.5 - WorldEffectRenderer.camY;
		double ez = pos.z - WorldEffectRenderer.camZ;
		double dist = Math.sqrt(ex * ex + ey * ey + ez * ez);
		float far = range.f();
		float out = Math.max(0f, Math.min(1f, (float) (dist - far * 0.75) / (far * 0.25f)));
		float reach = 1f - out * out * (3f - 2f * out);
		if (reach <= 0.005f) return;
		float flash = hitFlash.on() ? hit * 0.7f : 0f;
		int c1 = ColorUtil.lerp(themeColor.on() ? Theme.accent() : color.argb(), HURT, flash);
		int c2 = ColorUtil.lerp(themeColor.on() ? Theme.accent2() : color2.argb(), HURT, flash);
		// Grows into place while fading in, and swells a little with every hit.
		float s = size.f() * (0.8f + 0.2f * Anim.easeOutCubic(fade)) * (1f + 0.1f * hit);
		boolean through = throughWalls.on();
		WorldEffectRenderer.Mesh glow = through ? WorldEffectRenderer.glowThrough() : WorldEffectRenderer.glow();
		WorldEffectRenderer.Mesh solid = through ? WorldEffectRenderer.translucentThrough() : WorldEffectRenderer.translucent();
		bk.begin(glow, solid, fade * reach * brightness.f(), c1, c2);
		switch (mode.get()) {
			case "Circles" -> bk.circles(pos, w, h, t, s);
			case "Ring 2" -> bk.ring2(pos, w, h, t, s, thickness.f());
			case "Ghost Orbits" -> bk.ghostOrbits(pos, w, h, t, s, speed.f());
			case "Glass Ghosts" -> bk.glassGhosts(pos, w, h, t, s, speed.f());
			case "Ring Band" -> bk.ringBand(pos, w, h, t, s, fade);
			case "Crystal Ring" -> bk.crystalRing(shown, pos, w, h, t, s);
			case "Cubes" -> bk.cubes(target, tickDelta);
			case "Gravity" -> bk.gravity(target, tickDelta, speed.f(), s, thickness.f());
			default -> bk.souls(pos, w, h, t, s);
		}
	}
}
