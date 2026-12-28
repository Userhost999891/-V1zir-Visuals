package dev.v1zir.visuals.module.impl.effects;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ColorSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.FragScan;
import dev.v1zir.visuals.render.finisher.BlackHole;
import dev.v1zir.visuals.render.finisher.Bobrito;
import dev.v1zir.visuals.render.finisher.Bombardino;
import dev.v1zir.visuals.render.finisher.Cappuccino;
import dev.v1zir.visuals.render.finisher.Dismember;
import dev.v1zir.visuals.render.finisher.Dust;
import dev.v1zir.visuals.render.finisher.Finisher;
import dev.v1zir.visuals.render.finisher.Finishers;
import dev.v1zir.visuals.render.finisher.FiringSquad;
import dev.v1zir.visuals.render.finisher.Frag;
import dev.v1zir.visuals.render.finisher.Freeze;
import dev.v1zir.visuals.render.finisher.Thunder;
import dev.v1zir.visuals.render.finisher.Tralalero;
import dev.v1zir.visuals.render.finisher.TungSahur;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.world.WorldEffect;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiFunction;

/**
 * What becomes of somebody who dies: a little scene (render/finisher) in which the body, with its own skin and
 * armour, is finished off by one of the mod's characters or by a force of nature, in words, sparks and sounds of its
 * own. It plays for your kills, or for every death nearby. Everything is client side and purely visual.
 * <p>
 * Dismember and Frag are adapted from bkclient (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md).
 */
public final class KillEffectsModule extends Module implements WorldEffect, Finisher.Stage {
	/** The scenes, by the names in the menu. */
	private enum Scene {
		TUNG("Tung Tung Tung Sahur", TungSahur::new),
		SQUAD("Firing Squad", FiringSquad::new),
		BOBRITO("Bobrito Bandito", Bobrito::new),
		BOMBARDINO("Bombardino Coccodrillo", Bombardino::new),
		TRALALERO("Tralalero Tralala", Tralalero::new),
		CAPPUCCINO("Cappuccino Assassino", Cappuccino::new),
		HOLE("Black Hole", BlackHole::new),
		THUNDER("Lightning", Thunder::new),
		FREEZE("Freeze", Freeze::new),
		DUST("Dust", Dust::new),
		FRAG("Frag", Frag::new),
		DISMEMBER("Dismember", Dismember::new);

		final String title;
		final BiFunction<LivingEntity, Finisher.Stage, Finisher> of;

		Scene(String title, BiFunction<LivingEntity, Finisher.Stage, Finisher> of) {
			this.title = title;
			this.of = of;
		}
	}

	private static final String RANDOM = "Random";
	/** Deaths of others count up to this far from the camera. */
	private static final double RANGE = 64;
	/** How long after a death the game may still take its body away (its puff of smoke), in nanoseconds. */
	private static final long CLAIM = 8_000_000_000L;

	/** (Its old name, "Mode", had other choices.) */
	public final ModeSetting mode = add(new ModeSetting("Finisher", Scene.TUNG.title, titles()));
	public final ModeSetting trigger = add(new ModeSetting("Trigger", "Your kills", "Your kills", "All deaths"));
	public final ModeSetting victims = add(new ModeSetting("Victims", "Everything", "Everything", "Players only"));
	public final NumberSetting size = add(new NumberSetting("Size", 1.0, 0.5, 2.0, 0.05).suffix("x"));
	public final NumberSetting duration = add(new NumberSetting("Duration", 1.0, 0.4, 3.0, 0.05).suffix("x"));
	public final BoolSetting themeColor = add(new BoolSetting("Theme color", true));
	public final ColorSetting color = add(new ColorSetting("Color", 0xFF7FD4FF, false).visibleIf(() -> !themeColor.on()));
	public final NumberSetting volume = add(new NumberSetting("Sounds", 0.8, 0.0, 1.0, 0.05));
	public final BoolSetting words = add(new BoolSetting("Words", true));
	public final BoolSetting shake = add(new BoolSetting("Camera shake", true));
	public final BoolSetting flash = add(new BoolSetting("Screen flash", true));

	/** Bodies whose death played a scene, and when (System.nanoTime): the game's puff of smoke for them is left out. */
	private final Map<Entity, Long> claimed = new WeakHashMap<>();
	private final Anim flashAmount = new Anim(0f, 5f);
	private int flashColor;
	/** The scene Random played last: never the same twice in a row. */
	private int before = -1;

	public KillEffectsModule() {
		super("Kill Effects", "Finishers on your kills: a character with a bat, a firing squad of lights, a black hole and more", Category.COMBAT);
		setSubCategory("Hits");
	}

	private static String[] titles() {
		Scene[] scenes = Scene.values();
		String[] out = new String[scenes.length + 1];
		for (int i = 0; i < scenes.length; i++) out[i] = scenes[i].title;
		out[scenes.length] = RANDOM;
		return out;
	}

	@Override
	public String suffix() {
		return mode.get();
	}

	@Override
	protected void onDisable() {
		Finishers.clear();
		FragScan.clear();
		claimed.clear();
		flashAmount.snap(0f);
	}

	public boolean allDeaths() {
		return trigger.is("All deaths");
	}

	/** Whether the entity's own body is not drawn this frame, because a scene has taken it (EntityRenderManagerMixin). */
	public static boolean hides(Entity entity) {
		KillEffectsModule module = ModuleManager.get(KillEffectsModule.class);
		return module != null && module.isEnabled() && Finishers.hides(entity);
	}

	/**
	 * The game takes a dead body away (entity status 60) with a puff of smoke: true when a scene played for this
	 * death, in which the body goes its own way instead (ClientPlayNetworkHandlerMixin).
	 */
	public static boolean replacesDeathPuff(Entity entity) {
		KillEffectsModule module = ModuleManager.get(KillEffectsModule.class);
		if (module == null || !module.isEnabled()) return false;
		Long died = module.claimed.remove(entity);
		return died != null && System.nanoTime() - died <= CLAIM;
	}

	/** The entity died: your kill (Effects), or any death nearby in All deaths mode. */
	public void spawn(LivingEntity entity) {
		// Your own death would play around the camera; armour stands do not die, they break.
		if (entity == mc.player || entity instanceof ArmorStandEntity) return;
		if (victims.index() == 1 && !(entity instanceof PlayerEntity)) return;
		if (Finishers.playing(entity)) return;
		if (allDeaths() && mc.gameRenderer != null && entity.squaredDistanceTo(mc.gameRenderer.getCamera().getCameraPos()) > RANGE * RANGE) return;
		Scene[] scenes = Scene.values();
		int chosen = mode.index();
		if (mode.is(RANDOM)) {
			chosen = ThreadLocalRandom.current().nextInt(scenes.length);
			if (chosen == before) chosen = (chosen + 1) % scenes.length;
			before = chosen;
		}
		claim(entity, System.nanoTime());
		Finishers.play(scenes[Math.min(chosen, scenes.length - 1)].of.apply(entity, this));
	}

	/** Remembers the death for when the game takes the body away, forgetting those long past. */
	private void claim(Entity entity, long now) {
		for (Iterator<Map.Entry<Entity, Long>> it = claimed.entrySet().iterator(); it.hasNext(); ) {
			if (now - it.next().getValue() > CLAIM) it.remove();
		}
		claimed.put(entity, now);
	}

	// ------------------------------------------------------------------ the stage of the finishers

	@Override
	public int main() {
		return themeColor.on() ? Theme.accent() : color.argb();
	}

	@Override
	public int second() {
		return themeColor.on() ? Theme.accent2() : ColorUtil.brighten(color.argb(), 0.45f);
	}

	@Override
	public float size() {
		return size.f();
	}

	@Override
	public float pace() {
		return 1f / Math.max(0.2f, duration.f());
	}

	@Override
	public boolean words() {
		return words.on();
	}

	@Override
	public float volume() {
		return volume.f();
	}

	@Override
	public boolean shakes() {
		return shake.on();
	}

	/** A soft flash at the screen edges, weaker the farther away the blow was. */
	@Override
	public void flash(double x, double y, double z, float strength, int argb) {
		if (!flash.on() || mc.gameRenderer == null) return;
		Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
		float near = 1f - Anim.clamp01((float) Math.sqrt(cam.squaredDistanceTo(x, y, z)) / 32f);
		if (near <= 0f) return;
		flashAmount.snap(Math.max(flashAmount.get(), strength * near));
		flashAmount.target(0f);
		flashColor = argb;
	}

	/** Drawn with the screen overlays, below the rest of the HUD (HudRenderer). */
	public void renderFlash(DrawContext ctx) {
		float amount = flashAmount.get();
		if (amount < 0.004f) return;
		float w = ctx.getScaledWindowWidth();
		float h = ctx.getScaledWindowHeight();
		int c = ColorUtil.withAlpha(flashColor, Math.round(230 * amount));
		float reach = Math.min(w, h) * (0.12f + 0.1f * amount);
		// Each glow surrounds a rectangle just outside one edge, so only its falloff reaches into the screen.
		Render2D.shadow(ctx, -reach, -reach, reach, h + reach * 2f, 0f, reach, c);
		Render2D.shadow(ctx, w, -reach, reach, h + reach * 2f, 0f, reach, c);
		Render2D.shadow(ctx, 0f, -reach, w, reach, 0f, reach, c);
		Render2D.shadow(ctx, 0f, h, w, reach, 0f, reach, c);
	}

	@Override
	public void render3D(float tickDelta) {
		Finishers.lights();
	}
}
