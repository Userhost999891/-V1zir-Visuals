package dev.v1zir.visuals.module.impl.effects;

import dev.v1zir.visuals.mixin.LivingEntityRendererInvoker;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ColorSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.FragScan;
import dev.v1zir.visuals.render.world.DeathMotes;
import dev.v1zir.visuals.render.world.DeathPieces;
import dev.v1zir.visuals.render.world.Draw3D;
import dev.v1zir.visuals.render.world.Effects;
import dev.v1zir.visuals.render.world.ModelCapture;
import dev.v1zir.visuals.render.world.PixelBody;
import dev.v1zir.visuals.render.world.Splatter;
import dev.v1zir.visuals.render.world.WorldEffect;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntUnaryOperator;

/**
 * A finishing effect where an entity dies: its ghost, still in the pose it died in and wearing its skin, lifted up and
 * burning away pixel by pixel; a pillar of light from the sky that takes the body up with it, a branching lightning
 * strike that leaves a scorch mark, the body shattering into chunks of its own skin, a soul rising with a trailing
 * wisp, a burst of blood or a firework. All but Blood Burst land with a blow: a flash with rays of light bursting out
 * of it, two shockwaves over the ground and sparks that streak away. Every layer lays its colour down alpha blended
 * under the light it adds, so the effects keep their colour in daylight, where added light alone washes out to white.
 * Where the game takes the body away with its puff of smoke, motes of light rise instead (or nothing, where the body
 * is gone already). It plays for your kills, or for every death nearby. Everything is client side and purely visual.
 * Paths are closed formulas of the age where they can be; only shards and blood, which land and bounce, are stepped
 * each frame. A soft screen edge flash and a sound are optional.
 */
public final class KillEffectsModule extends Module implements WorldEffect {
	private static final int PILLAR = 0;
	private static final int LIGHTNING = 1;
	private static final int SHATTER = 2;
	private static final int SOUL = 3;
	private static final int BLOOD = 4;
	private static final int FIREWORK = 5;
	private static final int GHOST = 6;
	private static final int SCATTER = 7;
	private static final int GRAVITY = 8;
	private static final int DISMEMBER = 9;
	/** bkclient's own Lightning: a jagged column of light up to the sky. */
	private static final int BK_LIGHTNING = 10;
	/** bkclient's Frag: a scan wave over the world, a burst of sparks and a vignette. */
	private static final int FRAG = 11;
	private static final int FRAG_SPARKS = 22;
	/** Floats per Frag spark: position, motion (a tick's), lifetime (s), brightness, size. */
	private static final int FRAG_SPARK = 9;
	private static final int COLUMN = 200;
	/** Lifetime of each mode in seconds at Duration 1. */
	private static final float[] LIFE = {2.8f, 1.9f, 3.2f, 3.0f, 0.6f, 2.8f, 4.2f, 3.1f, 3.2f, 4.0f, 1.0f, 5.2f};
	/** The most cells a ghost is cut into: a whole player skin, every pixel of both layers. */
	private static final int GHOST_CELLS = 3600;
	/** Cells of the body the light pillar takes up: fewer, as they only rise and go out. */
	private static final int PILLAR_CELLS = 1500;
	/** Cells of the skin the chunks of a shattered body take their colours from. */
	private static final int SKIN_CELLS = 2400;
	private static final int MAX_EFFECTS = 8;
	private static final int FULL_BRIGHT = 0xF000F0;
	private static final float TAU = (float) (Math.PI * 2);
	/** Deaths of others count up to this far from the camera. */
	private static final double RANGE = 64;
	/** Height of the light pillar above the ground, in blocks. */
	private static final float BEAM = 64f;
	private static final float[] BEAM_STOPS = {0f, 2.5f, 10f, 28f, BEAM};
	private static final float[] BEAM_ALPHA = {1f, 0.85f, 0.5f, 0.2f, 0f};
	/** Seconds the light pillar takes to come down. */
	private static final float STRIKE = 0.12f;
	private static final int HELIX_STEPS = 36;
	private static final int MOTES = 24;
	/** Lightning segment: two ends (x, y, z), width, order (0 main channel, 1 fork, 2 fork of a fork). */
	private static final int SEG = 8;
	private static final int MAX_SEGMENTS = 220;
	/** Shard: position and velocity relative to the death spot, spin axis, angle, spin speed, half edge, tint. */
	private static final int SHARD = 13;
	private static final int MAX_SHARDS = 110;
	/** Edge length of the pieces the body breaks into, in blocks. */
	private static final float CELL = 0.27f;
	/** Direction of the light that shades the chunks of a shattered body: high up and to one side. */
	private static final float LIGHT_X = 0.37f;
	private static final float LIGHT_Y = 0.86f;
	private static final float LIGHT_Z = 0.35f;
	private static final int SOUL_TAIL = 18;
	private static final int FIREWORK_SPARKS = 84;
	private static final int RING_SPARKS = 24;
	/** The blow: rays of its flash, and per spark a unit direction (x, y, z), speed and size. */
	private static final int RAYS = 10;
	private static final int IMPACT_SPARKS = 24;
	private static final int SPARK = 5;
	private static final float SPARK_DRAG = 2.8f;
	private static final float SPARK_GRAVITY = 11f;
	/** Motes where the game takes a body away, how long they last, and how many such places are kept. */
	private static final int PUFF_MOTES = 18;
	private static final float PUFF_LIFE = 1.2f;
	private static final int MAX_PUFFS = 12;
	/** How long after a death the game may still take its body away (its puff of smoke), in nanoseconds. */
	private static final long CLAIM = 8_000_000_000L;

	public final ModeSetting mode = add(new ModeSetting("Mode", "Frag", "Light Pillar", "Forked Lightning", "Shatter", "Soul", "Blood Burst", "Firework",
		"Ghost", "Scatter", "Gravity", "Dismember", "Lightning", "Frag"));
	public final ModeSetting trigger = add(new ModeSetting("Trigger", "Your kills", "Your kills", "All deaths"));
	public final ModeSetting victims = add(new ModeSetting("Victims", "Everything", "Everything", "Players only"));
	/** Ghost: how high the body is lifted, and how much of its skin's own colours it keeps (the rest is the effect's colour). */
	public final NumberSetting ghostRise = add(new NumberSetting("Rise", 2.2, 0.5, 5.0, 0.1).suffix(" m").visibleIf(() -> mode.is("Ghost")));
	public final NumberSetting ghostSkin = add(new NumberSetting("Skin colors", 0.75, 0.0, 1.0, 0.05).visibleIf(() -> mode.is("Ghost")));
	public final NumberSetting size = add(new NumberSetting("Size", 1.0, 0.5, 2.0, 0.05).suffix("x"));
	public final NumberSetting duration = add(new NumberSetting("Duration", 1.0, 0.4, 3.0, 0.05).suffix("x"));
	public final BoolSetting themeColor = add(new BoolSetting("Theme color", true).visibleIf(() -> !mode.is("Blood Burst")));
	public final ColorSetting color = add(new ColorSetting("Color", 0xFF7FD4FF, false).visibleIf(() -> !themeColor.on() && !mode.is("Blood Burst")));
	public final ColorSetting bloodColor = add(new ColorSetting("Blood color", 0xFFA30A16, false).visibleIf(() -> mode.is("Blood Burst")));
	public final BoolSetting flash = add(new BoolSetting("Screen flash", true));
	public final BoolSetting sound = add(new BoolSetting("Sound", false));

	private final List<Kill> kills = new ArrayList<>();
	/** Frag's sounds waiting for their moment. */
	private final List<Queued> queued = new ArrayList<>();
	private final List<Puff> puffs = new ArrayList<>();
	/** Bodies whose death played an effect, and when (System.nanoTime): the game's puff of smoke for them is replaced. */
	private final Map<Entity, Long> claimed = new WeakHashMap<>();
	private final ModelCapture capture = new ModelCapture();
	private final Splatter blood = new Splatter();
	private final float[] basis = new float[9];
	private final double[] point = new double[3];
	private final double[] tail = new double[3];
	/** Shatter: the chunks from far to near, and their squared distances to the camera. */
	private int[] order = new int[MAX_SHARDS];
	private float[] depth = new float[MAX_SHARDS];
	private final Anim flashAmount = new Anim(0f, 5f);
	private int flashColor;
	private boolean flashSky;
	private long lastFrame = System.nanoTime();
	private int ringColor;
	private final IntUnaryOperator ringColorAt = i -> ringColor;

	public KillEffectsModule() {
		super("Kill Effects", "A ghost, light pillar, lightning, shatter, soul, blood, fireworks, motes or a body in pieces on kills", Category.COMBAT);
		setSubCategory("Hits");
	}

	@Override
	public String suffix() {
		return mode.get();
	}

	@Override
	protected void onDisable() {
		kills.clear();
		queued.clear();
		FragScan.clear();
		puffs.clear();
		claimed.clear();
		blood.clear();
		flashAmount.snap(0f);
	}

	public boolean allDeaths() {
		return trigger.is("All deaths");
	}

	/**
	 * Whether the entity's body is not drawn this frame: it shattered, left as a ghost or was taken up by the light
	 * pillar (EntityRenderManagerMixin).
	 */
	public static boolean hides(Entity entity) {
		KillEffectsModule module = ModuleManager.get(KillEffectsModule.class);
		if (module == null || !module.isEnabled()) return false;
		List<Kill> list = module.kills;
		for (int i = 0; i < list.size(); i++) {
			Kill kill = list.get(i);
			if (kill.entity != entity) continue;
			if (kill.type == SHATTER || kill.type == GHOST && kill.body != null) return true;
			// Gone to motes or to pieces.
			if ((kill.type == SCATTER || kill.type == GRAVITY || kill.type == DISMEMBER) && kill.captured) return true;
			// The light takes the body the moment it strikes.
			if (kill.type == PILLAR && kill.body != null && System.nanoTime() - kill.born >= (long) (STRIKE * 1.0e9f)) return true;
		}
		return false;
	}

	/**
	 * The game takes a dead body away (entity status 60) with a puff of smoke: true when an effect played for this
	 * death, which then shows the body go its own way instead (ClientPlayNetworkHandlerMixin).
	 */
	public static boolean replacesDeathPuff(Entity entity) {
		KillEffectsModule module = ModuleManager.get(KillEffectsModule.class);
		if (module == null || !module.isEnabled()) return false;
		Long died = module.claimed.remove(entity);
		if (died == null || System.nanoTime() - died > CLAIM) return false;
		// Shattered, lifted as a ghost or taken by the light: there is no body left to go.
		if (!hides(entity) && entity instanceof LivingEntity living) module.puff(living);
		return true;
	}

	/** The entity died: your kill (Effects), or any death nearby in All deaths mode. */
	public void spawn(LivingEntity entity) {
		// Your own death would play around the camera; armour stands do not die, they break.
		if (entity == mc.player || entity instanceof ArmorStandEntity) return;
		if (victims.index() == 1 && !(entity instanceof PlayerEntity)) return;
		for (int i = 0; i < kills.size(); i++) {
			if (kills.get(i).entity == entity) return;
		}
		if (allDeaths() && mc.gameRenderer != null && entity.squaredDistanceTo(mc.gameRenderer.getCamera().getCameraPos()) > RANGE * RANGE) return;
		ThreadLocalRandom random = ThreadLocalRandom.current();
		int type = mode.index();
		float s = size.f();
		float h = entity.getHeight();
		double ground = Effects.groundBelow(entity.getX(), entity.getY() + 0.1, entity.getZ());
		if (Double.isNaN(ground)) ground = entity.getY();
		Kill kill = new Kill(type, entity, entity.getX(), entity.getY(), entity.getZ(), ground, entity.getWidth(), h, s,
			LIFE[type] * duration.f(), random.nextFloat() * 100f, System.nanoTime());
		if (type != BLOOD && type != FRAG && type != BK_LIGHTNING) kill.sparks = impactSparks(random, s);
		switch (type) {
			case PILLAR, GHOST -> kill.data = motes(random, s);
			case LIGHTNING -> kill.data = bolt(random, s);
			case BK_LIGHTNING -> kill.data = column(random, entity.getX(), entity.getY(), entity.getZ());
			case FRAG -> {
				FragScan.ping(entity.getEyePos(), 1f / Math.max(0.25f, duration.f()), themeColor.on() ? Theme.accent() : color.argb());
				kill.data = fragSparks(random, entity.getEyePos());
				if (sound.on()) fragSounds(entity.getX(), entity.getY(), entity.getZ());
			}
			case FIREWORK -> {
				kill.data = fireworkSparks(random);
				int base = themeColor.on() ? Theme.accent() : color.argb();
				float[] hsv = ColorUtil.toHsv(base);
				kill.third = ColorUtil.fromHsv(hsv[0] + 0.42f, Math.max(0.55f, hsv[1]), 1f, 255);
			}
			case BLOOD -> {
				double cy = entity.getY() + h * 0.55;
				blood.spawn(entity.getX(), cy, entity.getZ(), ground, Math.round(60 * s), 4.2f * s, s, 0f, 0f);
				blood.pool(entity.getX(), ground, entity.getZ(), (0.35f + entity.getWidth() * 0.45f) * s);
			}
			default -> {
			}
		}
		if (kills.size() == MAX_EFFECTS) kills.remove(0);
		kills.add(kill);
		claim(entity, kill.born);
		effectFlash(kill, type);
		if (sound.on() && mc.world != null && type != FRAG) {
			mc.world.playSoundClient(entity.getX(), entity.getY(), entity.getZ(), sound(type),
				type == LIGHTNING || type == BK_LIGHTNING ? SoundCategory.WEATHER : SoundCategory.PLAYERS,
				0.85f, 0.9f + random.nextFloat() * 0.2f, false);
		}
	}

	/** Remembers the death for when the game takes the body away, forgetting those long past. */
	private void claim(Entity entity, long now) {
		for (Iterator<Map.Entry<Entity, Long>> it = claimed.entrySet().iterator(); it.hasNext(); ) {
			if (now - it.next().getValue() > CLAIM) it.remove();
		}
		claimed.put(entity, now);
	}

	private static SoundEvent sound(int type) {
		return switch (type) {
			case PILLAR -> SoundEvents.BLOCK_BEACON_ACTIVATE;
			case LIGHTNING, BK_LIGHTNING -> SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT;
			case SHATTER -> SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK;
			case SOUL, GHOST -> SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE;
			case SCATTER, GRAVITY -> SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK;
			case DISMEMBER -> SoundEvents.ENTITY_PLAYER_ATTACK_CRIT;
			case BLOOD -> SoundEvents.ENTITY_SLIME_SQUISH;
			default -> SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST;
		};
	}

	/** A soft flash at the screen edges in the effect's colour, weaker the farther away the death was. */
	private void effectFlash(Kill kill, int type) {
		// Frag has its own vignette (renderFlash).
		if (!flash.on() || mc.gameRenderer == null || type == FRAG) return;
		Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
		double dx = kill.x - cam.x, dy = kill.y - cam.y, dz = kill.z - cam.z;
		float near = 1f - Anim.clamp01((float) Math.sqrt(dx * dx + dy * dy + dz * dz) / 32f);
		if (near <= 0f) return;
		float strength = type == PILLAR || type == LIGHTNING ? 0.55f : 0.38f;
		flashAmount.snap(Math.max(flashAmount.get(), strength * near));
		flashAmount.target(0f);
		flashColor = type == BLOOD ? bloodColor.argb() : themeColor.on() ? Theme.accent() : color.argb();
		flashSky = type == LIGHTNING;
	}

	/** Drawn with the screen overlays, below the rest of the HUD (HudRenderer). */
	public void renderFlash(DrawContext ctx) {
		fragVignette(ctx);
		float amount = flashAmount.get();
		if (amount < 0.004f) return;
		float w = ctx.getScaledWindowWidth();
		float h = ctx.getScaledWindowHeight();
		// Lightning lights the whole view for an instant.
		if (flashSky) Render2D.rect(ctx, 0f, 0f, w, h, ColorUtil.withAlpha(0xFFF4F7FF, Math.round(70 * amount)));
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
		long now = System.nanoTime();
		float dt = Math.min((now - lastFrame) / 1.0e9f, 0.05f);
		lastFrame = now;
		blood.render(dt, bloodColor.argb(), 6f * duration.f());
		playQueued();
		renderPuffs(now);
		if (kills.isEmpty()) return;
		int a1 = themeColor.on() ? Theme.accent() : color.argb();
		int a2 = themeColor.on() ? Theme.accent2() : ColorUtil.brighten(a1, 0.45f);
		for (int i = kills.size() - 1; i >= 0; i--) {
			Kill kill = kills.get(i);
			float age = (now - kill.born) / 1.0e9f;
			if (age >= kill.life) {
				kills.remove(i);
				continue;
			}
			double middle = kill.y + kill.height * 0.5;
			switch (kill.type) {
				case PILLAR -> pillar(kill, age, tickDelta, a1, a2);
				case LIGHTNING -> lightning(kill, age, a1, a2);
				case BK_LIGHTNING -> bkLightning(kill, age, a1);
				case FRAG -> fragSparks(kill, age, dt, a1);
				case SHATTER -> {
					shatter(kill, age, dt, tickDelta, a1, a2);
					impact(kill, age, middle, 1f, a1, a2);
				}
				case SOUL -> {
					soul(kill, age, a1, a2);
					impact(kill, age, middle, 0.7f, a1, a2);
				}
				case BLOOD -> mist(kill, age);
				case GHOST -> {
					ghost(kill, age, tickDelta, a1, a2);
					impact(kill, age, middle, 0.8f, a1, a2);
				}
				case SCATTER, GRAVITY -> {
					motes(kill, age, dt, tickDelta, a1, a2);
					impact(kill, age, middle, 0.6f, a1, a2);
				}
				case DISMEMBER -> {
					dismember(kill, age, dt, tickDelta, a1, a2);
					impact(kill, age, middle, 0.5f, a1, a2);
				}
				default -> firework(kill, age, a1, a2);
			}
		}
	}

	private static float smooth(float t) {
		t = Anim.clamp01(t);
		return t * t * (3f - 2f * t);
	}

	/** 1 until the effect is past {@code from} of its life, then smoothly down to 0 at its end. */
	private static float fadeOut(float p, float from) {
		return 1f - smooth((p - from) / (1f - from));
	}

	// ------------------------------------------------------------------ the blow

	/** Per spark of the blow: unit direction (x, y, z) outwards and up, speed and size. */
	private static float[] impactSparks(ThreadLocalRandom random, float s) {
		float[] d = new float[IMPACT_SPARKS * SPARK];
		for (int i = 0; i < IMPACT_SPARKS; i++) {
			double angle = TAU * (i + random.nextFloat() * 0.8f) / IMPACT_SPARKS;
			float up = 0.15f + random.nextFloat() * 0.85f;
			float side = (float) Math.sqrt(1f - up * up);
			int o = i * SPARK;
			d[o] = (float) Math.cos(angle) * side;
			d[o + 1] = up;
			d[o + 2] = (float) Math.sin(angle) * side;
			d[o + 3] = (3.5f + random.nextFloat() * 4.5f) * s;
			d[o + 4] = 0.6f + random.nextFloat() * 0.6f;
		}
		return d;
	}

	/** The blow an effect lands with, t seconds after it, centred at height cy; power scales it. */
	private void impact(Kill k, float t, double cy, float power, int a1, int a2) {
		if (t < 0f) return;
		flash(k, t, k.x, cy, k.z, power, a1, a2);
		shockwave(k, t, power, a1, a2);
		sparks(k, t, cy, power, a1, a2);
	}

	/**
	 * A flash of light at (x, y, z) for the first third of a second, and rays of light bursting out of it across the
	 * view, long and short in turn.
	 */
	private void flash(Kill k, float t, double x, double y, double z, float power, int a1, int a2) {
		float u = t / 0.34f;
		if (u >= 1f) return;
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		float s = k.size * power;
		float out = 1f - u;
		float grow = Anim.easeOutCubic(u);
		// Right in front of the eyes it would fill the view.
		float near = Draw3D.cameraFade(x, y, z, 1.2f, 3f);
		if (near <= 0.01f) return;
		int hot = ColorUtil.lerp(a2, 0xFFFFFFFF, 0.7f);
		fill.orb(x, y, z, (0.9f + 1.5f * grow) * s + k.width * 0.5f, ColorUtil.fade(a1, 0.55f * out * out * near));
		glow.orb(x, y, z, (0.7f + 1.1f * grow) * s, ColorUtil.fade(hot, out * out * out * near));
		float reach = Anim.easeOutQuart(u);
		float rx = WorldEffectRenderer.RIGHT.x, ry = WorldEffectRenderer.RIGHT.y, rz = WorldEffectRenderer.RIGHT.z;
		float ux = WorldEffectRenderer.UP.x, uy = WorldEffectRenderer.UP.y, uz = WorldEffectRenderer.UP.z;
		for (int i = 0; i < RAYS; i++) {
			float jitter = hash(k.seed + i * 3.7f);
			double angle = k.seed * 5f + (i + (jitter - 0.5f) * 0.5f) * TAU / RAYS;
			float c = (float) Math.cos(angle), sn = (float) Math.sin(angle);
			double dx = rx * c + ux * sn, dy = ry * c + uy * sn, dz = rz * c + uz * sn;
			float length = ((i % 2 == 0 ? 2.4f : 1.5f) + 0.7f * jitter) * s * reach;
			float start = 0.2f * s * reach;
			float width = (i % 2 == 0 ? 0.13f : 0.09f) * s * (1f - 0.5f * u);
			double x0 = x + dx * start, y0 = y + dy * start, z0 = z + dz * start;
			double x1 = x + dx * length, y1 = y + dy * length, z1 = z + dz * length;
			Draw3D.line(fill, x0, y0, z0, x1, y1, z1, width * 1.8f, ColorUtil.fade(a1, 0.6f * out * near), ColorUtil.fade(a1, 0f));
			Draw3D.line(glow, x0, y0, z0, x1, y1, z1, width, ColorUtil.fade(hot, 0.95f * out * near), ColorUtil.fade(a2, 0f));
		}
	}

	/** Two shockwaves running out over the ground, the second later and slower, and the ground lit around them. */
	private void shockwave(Kill k, float t, float power, int a1, int a2) {
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		float s = k.size * power;
		int hot = ColorUtil.lerp(a2, 0xFFFFFFFF, 0.5f);
		for (int r = 0; r < 2; r++) {
			float u = (t - r * 0.12f) / (0.62f + r * 0.32f);
			if (u <= 0f || u >= 1f) continue;
			float out = 1f - u;
			double radius = (0.35f + (3.8f - 1.2f * r) * Anim.easeOutCubic(u)) * s;
			double width = (0.26f - 0.08f * r) * (1f - 0.55f * u) * s;
			ringColor = ColorUtil.fade(r == 0 ? a1 : a2, 0.7f * out);
			Draw3D.flatRing(fill, k.x, k.ground + 0.03, k.z, radius, width * 1.5, 64, ringColorAt);
			ringColor = ColorUtil.fade(r == 0 ? hot : a2, 0.95f * out * out);
			Draw3D.flatRing(glow, k.x, k.ground + 0.04, k.z, radius, width * 0.7, 64, ringColorAt);
		}
		float lit = 1f - t / 0.8f;
		if (lit > 0f) {
			float pool = (1.6f + 1.4f * Anim.easeOutCubic(t / 0.8f)) * s;
			Draw3D.flatOrb(fill, k.x, k.ground + 0.02, k.z, pool, 0f, 0f, pool, ColorUtil.fade(a1, 0.35f * lit * lit));
			Draw3D.flatOrb(glow, k.x, k.ground + 0.025, k.z, pool * 0.8f, 0f, 0f, pool * 0.8f, ColorUtil.fade(a2, 0.5f * lit * lit));
		}
	}

	/** The sparks of the blow: thrown out from the body's middle, slowed by the air, falling and skidding along the ground. */
	private void sparks(Kill k, float t, double cy, float power, int a1, int a2) {
		float[] d = k.sparks;
		if (d == null || t > 1.2f) return;
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		float s = k.size * power;
		int hot = ColorUtil.lerp(a2, 0xFFFFFFFF, 0.75f);
		for (int o = 0; o < d.length; o += SPARK) {
			float life = 0.45f + 0.4f * d[o + 4];
			if (t >= life) continue;
			float u = t / life;
			float fade = (1f - u) * Math.min(1f, t * 30f);
			sparkAt(k, d, o, t, cy, power, point);
			sparkAt(k, d, o, Math.max(0f, t - 0.055f), cy, power, tail);
			float w = d[o + 4] * s;
			int head = ColorUtil.lerp(hot, a2, u);
			Draw3D.line(fill, point[0], point[1], point[2], tail[0], tail[1], tail[2], 0.075f * w, ColorUtil.fade(a1, 0.75f * fade), ColorUtil.fade(a1, 0f));
			Draw3D.line(glow, point[0], point[1], point[2], tail[0], tail[1], tail[2], 0.032f * w, ColorUtil.fade(head, fade), ColorUtil.fade(a2, 0f));
			glow.orb(point[0], point[1], point[2], 0.075f * w, ColorUtil.fade(head, 0.8f * fade));
		}
	}

	/** Where spark o of the blow is t seconds after it. */
	private static void sparkAt(Kill k, float[] d, int o, float t, double cy, float power, double[] out) {
		float travel = (1f - (float) Math.exp(-SPARK_DRAG * t)) / SPARK_DRAG;
		float v = d[o + 3] * power;
		out[0] = k.x + d[o] * v * travel;
		out[1] = Math.max(k.ground + 0.04, cy + d[o + 1] * v * travel - SPARK_GRAVITY / SPARK_DRAG * (t - travel));
		out[2] = k.z + d[o + 2] * v * travel;
	}

	// ------------------------------------------------------------------ where the game takes the body away

	private void puff(LivingEntity entity) {
		int type = mode.index();
		for (int i = 0; i < kills.size(); i++) {
			if (kills.get(i).entity == entity) type = kills.get(i).type;
		}
		int tint = type == BLOOD ? bloodColor.argb() : themeColor.on() ? Theme.accent() : color.argb();
		if (puffs.size() == MAX_PUFFS) puffs.remove(0);
		puffs.add(new Puff(entity.getX(), entity.getY(), entity.getZ(), entity.getWidth(), entity.getHeight(), size.f(), tint, type != BLOOD,
			ThreadLocalRandom.current().nextFloat() * 100f, System.nanoTime()));
	}

	/** Motes of light rising from where a body lay and going out; a red haze after Blood Burst. */
	private void renderPuffs(long now) {
		if (puffs.isEmpty()) return;
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		for (int i = puffs.size() - 1; i >= 0; i--) {
			Puff puff = puffs.get(i);
			float t = (now - puff.born) / 1.0e9f;
			if (t >= PUFF_LIFE) {
				puffs.remove(i);
				continue;
			}
			float s = puff.size;
			if (!puff.glowing) {
				float u = t / PUFF_LIFE;
				fill.orb(puff.x, puff.y + Math.min(puff.height, 1.2f) * 0.3, puff.z, (0.6f + puff.width * 0.6f + 0.8f * u) * s,
					ColorUtil.fade(puff.color, 0.45f * (1f - u) * (1f - u)));
				continue;
			}
			int light = ColorUtil.lerp(puff.color, 0xFFFFFFFF, 0.45f);
			float lying = Math.min(puff.height, 1.2f);
			for (int m = 0; m < PUFF_MOTES; m++) {
				float h1 = hash(puff.seed + m * 1.7f), h2 = hash(puff.seed + m * 2.9f + 5f), h3 = hash(puff.seed + m * 4.3f + 11f);
				float delay = h3 * 0.3f;
				float u = (t - delay) / (PUFF_LIFE - 0.3f);
				if (u <= 0f || u >= 1f) continue;
				// In quickly, out slowly.
				float alpha = (float) Math.sin(Math.PI * 0.5 * Math.min(1f, u * 3f)) * (1f - u);
				double angle = h1 * TAU + u * 1.4f;
				double r = (0.15f + 0.5f * h2) * puff.width * 1.2f + 0.25f * u * s;
				double x = puff.x + Math.cos(angle) * r, z = puff.z + Math.sin(angle) * r;
				double y = puff.y + 0.1 + h2 * lying * 0.45 + (0.7f + 0.9f * h3) * s * Anim.easeOutCubic(u);
				float mote = (0.05f + 0.05f * h1) * s;
				fill.orb(x, y, z, mote * 2.6f, ColorUtil.fade(puff.color, 0.4f * alpha));
				glow.orb(x, y, z, mote * 1.4f, ColorUtil.fade(light, 0.85f * alpha));
			}
		}
	}

	// ------------------------------------------------------------------ light pillar

	/** Per mote: phase, radius, rise speed, start delay, size. */
	private static float[] motes(ThreadLocalRandom random, float s) {
		float[] d = new float[MOTES * 5];
		for (int i = 0; i < MOTES; i++) {
			d[i * 5] = random.nextFloat() * TAU;
			d[i * 5 + 1] = (0.15f + random.nextFloat() * 0.75f) * s;
			d[i * 5 + 2] = (1.1f + random.nextFloat() * 1.6f) * s;
			d[i * 5 + 3] = random.nextFloat() * 0.9f;
			d[i * 5 + 4] = (0.05f + random.nextFloat() * 0.06f) * s;
		}
		return d;
	}

	/**
	 * A beam strikes down from high in the sky in a tenth of a second and lands with a blow. It takes the body: a body
	 * of light now, which from the feet up comes apart pixel by pixel into the beam. The beam holds, thinning out,
	 * two ribbons of light winding up around it and motes spiralling up around its foot.
	 */
	private void pillar(Kill k, float age, float tickDelta, int a1, int a2) {
		if (!k.captured) {
			k.captured = true;
			k.body = PixelBody.capture(k.entity, tickDelta, PILLAR_CELLS);
		}
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		float s = k.size;
		float p = age / k.life;
		float strike = Anim.easeOutCubic(age / STRIKE);
		float hit = age < STRIKE ? 0f : (float) Math.exp(-(age - STRIKE) * 4f);
		float fade = fadeOut(p, 0.45f);
		double ground = k.ground;
		double bottom = ground + BEAM * (1f - strike);
		int core = ColorUtil.lerp(0xFFFFFFFF, a2, 0.15f);
		float breathe = 1f + 0.07f * (float) Math.sin(age * 10f);
		float outer = 1.15f * s * (0.6f + 0.4f * fade) * (1f + 0.5f * hit) * breathe;
		float glowWidth = 0.6f * s * (0.55f + 0.45f * fade) * (1f + 0.6f * hit) * breathe;
		float coreWidth = 0.12f * s * (0.6f + 0.4f * fade) * (1f + hit);
		for (int i = 0; i < BEAM_STOPS.length - 1; i++) {
			double y0 = Math.max(bottom, ground + BEAM_STOPS[i]);
			double y1 = ground + BEAM_STOPS[i + 1];
			if (y1 <= y0) continue;
			float f0 = BEAM_ALPHA[i] * fade, f1 = BEAM_ALPHA[i + 1] * fade;
			Draw3D.line(fill, k.x, y0, k.z, k.x, y1, k.z, outer, ColorUtil.fade(a1, 0.5f * f0 + 0.2f * hit), ColorUtil.fade(a1, 0.5f * f1));
			Draw3D.line(glow, k.x, y0, k.z, k.x, y1, k.z, glowWidth, ColorUtil.fade(a1, 0.75f * f0 + 0.25f * hit), ColorUtil.fade(a1, 0.75f * f1));
			Draw3D.line(glow, k.x, y0, k.z, k.x, y1, k.z, coreWidth, ColorUtil.fade(core, f0), ColorUtil.fade(core, f1));
		}
		if (strike < 1f) {
			fill.orb(k.x, bottom, k.z, 1.2f * s, ColorUtil.fade(a1, 0.55f));
			glow.orb(k.x, bottom, k.z, 0.85f * s, ColorUtil.fade(core, 0.95f));
		}
		if (age < STRIKE) return;
		float t = age - STRIKE;
		impact(k, t, k.y + k.height * 0.5, 1.15f, a1, a2);
		ascend(k, t, a1, a2);

		// A column of light around the foot of the beam, bright at the ground and gone at its top.
		double radius = (0.4f + k.width * 0.4f) * s;
		double top = ground + 2.6f * s;
		int foot = ColorUtil.fade(a1, 0.32f * fade + 0.25f * hit);
		int footFill = ColorUtil.fade(a1, 0.2f * fade + 0.15f * hit);
		int clear = ColorUtil.withAlpha(a1, 0);
		for (int i = 0; i < 20; i++) {
			double a0 = TAU * i / 20, b0 = TAU * (i + 1) / 20;
			double x0 = k.x + Math.cos(a0) * radius, z0 = k.z + Math.sin(a0) * radius;
			double x1 = k.x + Math.cos(b0) * radius, z1 = k.z + Math.sin(b0) * radius;
			fill.vertex(x0, ground, z0, 3f, 0f, footFill);
			fill.vertex(x0, top, z0, 3f, 0f, clear);
			fill.vertex(x1, top, z1, 3f, 0f, clear);
			fill.vertex(x1, ground, z1, 3f, 0f, footFill);
			glow.vertex(x0, ground, z0, 3f, 0f, foot);
			glow.vertex(x0, top, z0, 3f, 0f, clear);
			glow.vertex(x1, top, z1, 3f, 0f, clear);
			glow.vertex(x1, ground, z1, 3f, 0f, foot);
		}
		float pool = (1.2f + 0.6f * hit) * s;
		Draw3D.flatOrb(fill, k.x, ground + 0.02, k.z, pool, 0f, 0f, pool, ColorUtil.fade(a1, 0.3f * fade));
		Draw3D.flatOrb(glow, k.x, ground + 0.025, k.z, pool, 0f, 0f, pool, ColorUtil.fade(a1, 0.45f * fade + 0.3f * hit));
		helices(k, age, t, fade, hit, a1, a2);

		// Motes spiral up around the beam, looping until the pillar fades.
		float[] d = k.data;
		float span = 5.5f * s;
		int light = ColorUtil.lerp(a1, 0xFFFFFFFF, 0.3f);
		for (int i = 0; i < MOTES; i++) {
			int o = i * 5;
			float mt = t - d[o + 3];
			if (mt <= 0f) continue;
			float rise = (mt * d[o + 2]) % span;
			float along = rise / span;
			float alpha = fade * (float) Math.sin(Math.PI * along);
			if (alpha <= 0.01f) continue;
			double angle = d[o] + mt * (i % 2 == 0 ? 1.7 : -1.7);
			double r = d[o + 1] * (1f - 0.4f * along);
			double x = k.x + Math.cos(angle) * r, y = ground + 0.1 + rise, z = k.z + Math.sin(angle) * r;
			fill.orb(x, y, z, d[o + 4] * 2.6f, ColorUtil.fade(a1, 0.4f * alpha));
			glow.orb(x, y, z, d[o + 4] * 2.4f, ColorUtil.fade(i % 3 == 0 ? a2 : a1, 0.55f * alpha));
			glow.orb(x, y, z, d[o + 4] * 0.7f, ColorUtil.fade(light, 0.9f * alpha));
		}
	}

	/**
	 * The body the light takes, t seconds after the strike: a body of light in its own shape, white hot at first, and
	 * from the feet up it comes apart pixel by pixel, the pixels spiralling in towards the beam and up it, going out.
	 */
	private void ascend(Kill k, float t, int a1, int a2) {
		PixelBody body = k.body;
		if (body == null) return;
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		float s = k.size;
		float heat = (float) Math.exp(-t * 6f);
		float camX = (float) (WorldEffectRenderer.camX - k.x), camY = (float) (WorldEffectRenderer.camY - k.y), camZ = (float) (WorldEffectRenderer.camZ - k.z);
		float[] c = body.cells;
		int[] colors = body.colors;
		for (int i = 0; i < body.count; i++) {
			int o = i * PixelBody.STRIDE;
			float u = Anim.clamp01((t - 0.08f - c[o + 12] * 0.5f) / 0.85f);
			if (u >= 1f) continue;
			int tint = ColorUtil.lerp(a1, a2, c[o + 13]);
			float x = c[o], y = c[o + 1], z = c[o + 2];
			float ax = c[o + 3], ay = c[o + 4], az = c[o + 5], bx = c[o + 6], by = c[o + 7], bz = c[o + 8];
			if (u <= 0f) {
				// Still the body: the faces turned to the camera, lit from within.
				if ((camX - x) * c[o + 9] + (camY - y) * c[o + 10] + (camZ - z) * c[o + 11] <= 0f) continue;
				quad(fill, k.x + x, k.y + y, k.z + z, ax, ay, az, bx, by, bz, ColorUtil.fade(ColorUtil.lerp(colors[i], tint, 0.55f), 0.75f));
				quad(glow, k.x + x, k.y + y, k.z + z, ax, ay, az, bx, by, bz,
					ColorUtil.fade(ColorUtil.lerp(tint, 0xFFFFFFFF, 0.3f + 0.7f * heat), 0.35f + 0.6f * heat));
				continue;
			}
			float pull = 1f - 0.85f * Anim.easeOutCubic(u);
			double angle = u * (2.2f + c[o + 12] * 1.5f) * (i % 2 == 0 ? 1f : -1f);
			float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
			float px = (x * cos - z * sin) * pull, pz = (x * sin + z * cos) * pull;
			float py = y + u * u * 6.5f * s + u * 0.4f;
			float small = 1f - 0.7f * u;
			float out = 1f - u;
			int ember = ColorUtil.lerp(tint, 0xFFFFFFFF, 0.45f * out);
			quad(fill, k.x + px, k.y + py, k.z + pz, ax * small, ay * small, az * small, bx * small, by * small, bz * small, ColorUtil.fade(tint, 0.7f * out));
			quad(glow, k.x + px, k.y + py, k.z + pz, ax * small, ay * small, az * small, bx * small, by * small, bz * small, ColorUtil.fade(ember, 0.75f * out));
		}
	}

	/** Two ribbons of light winding up around the beam from its foot, climbing fast after the strike and turning. */
	private void helices(Kill k, float age, float t, float fade, float hit, int a1, int a2) {
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		float s = k.size;
		float height = (1f + 7f * Anim.easeOutCubic(t / 0.7f)) * s;
		for (int h = 0; h < 2; h++) {
			int c = h == 0 ? a2 : a1;
			double px = 0, py = 0, pz = 0;
			float pa = 0f;
			for (int j = 0; j <= HELIX_STEPS; j++) {
				float f = j / (float) HELIX_STEPS;
				double angle = k.seed + h * Math.PI + f * 10.0 - age * 5.0;
				double r = (0.8f - 0.4f * f) * s;
				double x = k.x + Math.cos(angle) * r, y = k.ground + 0.05 + height * f, z = k.z + Math.sin(angle) * r;
				float alpha = fade * (1f - f) * (1f - f) * (0.65f + 0.35f * hit) * Math.min(1f, f * 8f);
				if (j > 0 && (pa > 0.01f || alpha > 0.01f)) {
					Draw3D.line(fill, px, py, pz, x, y, z, 0.13f * s, ColorUtil.fade(c, 0.4f * pa), ColorUtil.fade(c, 0.4f * alpha));
					Draw3D.line(glow, px, py, pz, x, y, z, 0.06f * s, ColorUtil.fade(c, 0.9f * pa), ColorUtil.fade(c, 0.9f * alpha));
				}
				px = x;
				py = y;
				pz = z;
				pa = alpha;
			}
		}
	}

	// ------------------------------------------------------------------ lightning

	/** A bolt from high above to the feet, by midpoint displacement, forking on the way down. */
	private static float[] bolt(ThreadLocalRandom random, float s) {
		float[] out = new float[MAX_SEGMENTS * SEG];
		float height = 20f + 6f * s;
		float sx = (random.nextFloat() - 0.5f) * 6f * s;
		float sz = (random.nextFloat() - 0.5f) * 6f * s;
		int end = channel(out, 0, random, sx, height, sz, 0f, 0f, 0f, 1f, 0, 6);
		return Arrays.copyOf(out, end);
	}

	private static int channel(float[] out, int o, ThreadLocalRandom random, float x0, float y0, float z0, float x1, float y1, float z1,
							   float width, int order, int depth) {
		if (o + SEG > out.length) return o;
		if (depth == 0) {
			out[o] = x0;
			out[o + 1] = y0;
			out[o + 2] = z0;
			out[o + 3] = x1;
			out[o + 4] = y1;
			out[o + 5] = z1;
			out[o + 6] = width;
			out[o + 7] = order;
			return o + SEG;
		}
		float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
		float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
		float jitter = length * 0.3f;
		float mx = (x0 + x1) * 0.5f + (random.nextFloat() - 0.5f) * jitter;
		float my = (y0 + y1) * 0.5f + (random.nextFloat() - 0.5f) * jitter * 0.3f;
		float mz = (z0 + z1) * 0.5f + (random.nextFloat() - 0.5f) * jitter;
		o = channel(out, o, random, x0, y0, z0, mx, my, mz, width, order, depth - 1);
		if (order < 2 && depth >= 2 && my > 1.5f && random.nextFloat() < (order == 0 ? 0.5f : 0.3f)) {
			// A fork: off to the side and down, shorter and thinner than the channel it leaves.
			float reach = length * (0.45f + random.nextFloat() * 0.45f);
			double angle = random.nextDouble() * Math.PI * 2;
			float bx = mx + (float) Math.cos(angle) * reach * 0.6f;
			float by = Math.max(0.3f, my - reach * (0.5f + random.nextFloat() * 0.4f));
			float bz = mz + (float) Math.sin(angle) * reach * 0.6f;
			o = channel(out, o, random, mx, my, mz, bx, by, bz, width * 0.55f, order + 1, depth - 1);
		}
		return channel(out, o, random, mx, my, mz, x1, y1, z1, width, order, depth - 1);
	}

	/**
	 * The leader runs down in a few frames, then the bolt strobes three times like real lightning and leaves a fading
	 * afterglow of its channel; the sky flashes, the strike lands with a blow and leaves a scorch mark glowing with
	 * embers at first.
	 */
	private void lightning(Kill k, float age, int a1, int a2) {
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh mesh = WorldEffectRenderer.glow();
		float s = k.size;
		float leader = Anim.clamp01(age / 0.07f);
		float strobe = 0f;
		for (int i = 0; i < 3; i++) {
			float t0 = 0.07f + i * (0.1f + 0.02f * hash(k.seed + i));
			if (age >= t0) strobe = Math.max(strobe, (float) Math.exp(-(age - t0) * 14f) * (1f - i * 0.18f));
		}
		if (age < 0.07f) strobe = 0.35f;
		float after = 1f - Anim.clamp01((age - 0.3f) / (k.life - 0.3f));
		float[] seg = k.data;
		float top = seg.length > 1 ? seg[1] : 1f;
		int core = ColorUtil.lerp(0xFFFFFFFF, a2, 0.15f);
		int ember = ColorUtil.lerp(a1, a2, 0.5f);
		for (int o = 0; o < seg.length; o += SEG) {
			// Revealed from the top while the leader runs down.
			if (Math.max(seg[o + 1], seg[o + 4]) < top * (1f - leader)) continue;
			int order = (int) seg[o + 7];
			float w = seg[o + 6];
			float bright = order == 0 ? Math.max(strobe, 0.4f * after) : strobe * (order == 1 ? 0.75f : 0.5f) + (order == 1 ? 0.12f * after : 0f);
			if (bright <= 0.01f) continue;
			double x0 = k.x + seg[o], y0 = k.ground + seg[o + 1], z0 = k.z + seg[o + 2];
			double x1 = k.x + seg[o + 3], y1 = k.ground + seg[o + 4], z1 = k.z + seg[o + 5];
			// Its colour around the channel, which added light alone loses against a bright sky.
			int tinted = ColorUtil.fade(a1, 0.4f * Math.min(1f, bright));
			Draw3D.line(fill, x0, y0, z0, x1, y1, z1, 0.75f * s * w, tinted, tinted);
			int glow = ColorUtil.fade(strobe > 0.2f ? a1 : ember, 0.8f * bright);
			Draw3D.line(mesh, x0, y0, z0, x1, y1, z1, 0.4f * s * w * (0.7f + 0.3f * strobe), glow, glow);
			int white = ColorUtil.fade(core, Math.min(1f, bright * 1.2f));
			Draw3D.line(mesh, x0, y0, z0, x1, y1, z1, 0.06f * s * w, white, white);
		}
		if (leader < 1f) return;
		mesh.orb(k.x + seg[0] * 0.6, k.ground + top * 0.8, k.z + seg[2] * 0.6, 8f * s, ColorUtil.fade(a2, 0.22f * strobe));
		float pool = (1.6f + 1.2f * strobe) * s;
		Draw3D.flatOrb(mesh, k.x, k.ground + 0.02, k.z, pool, 0f, 0f, pool, ColorUtil.fade(a1, 0.6f * strobe + 0.25f * after));
		mesh.orb(k.x, k.ground + 0.2, k.z, 1.1f * s, ColorUtil.fade(core, 0.8f * strobe));
		// The scorch mark, and the embers glowing in it at first.
		float burnt = Anim.clamp01((age - 0.07f) / 0.1f) * fadeOut(age / k.life, 0.5f);
		float scorch = 1.25f * s;
		Draw3D.flatOrb(fill, k.x, k.ground + 0.02, k.z, scorch, 0f, 0f, scorch, ColorUtil.fade(0xFF120E0B, 0.62f * burnt));
		float embers = (float) Math.exp(-(age - 0.07f) * 2.2f) * burnt;
		Draw3D.flatOrb(mesh, k.x, k.ground + 0.025, k.z, scorch * 0.75f, 0f, 0f, scorch * 0.75f, ColorUtil.fade(ColorUtil.lerp(a1, 0xFFFFFFFF, 0.2f), 0.6f * embers));
		impact(k, age - 0.07f, k.y + Math.min(k.height * 0.5, 1.0), 1.1f, a1, a2);
	}

	// ------------------------------------------------------------------ shatter

	/**
	 * The body bursts into chunks cut from its own model in its pose, each in the colour of its skin where it was cut
	 * and glowing hot along its edges from the blow: they fly outwards, tumble, bounce on the ground and cool before
	 * they shrink away. The body itself is not drawn meanwhile (EntityRenderManagerMixin).
	 */
	private void shatter(Kill k, float age, float dt, float tickDelta, int a1, int a2) {
		if (k.data == null) {
			k.data = shards(k, tickDelta);
			k.colors = shardColors(k, tickDelta, k.data, a1, a2);
		}
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		float p = age / k.life;
		float fade = fadeOut(p, 0.6f);
		float hot = (float) Math.exp(-age * 3f);
		float floor = (float) (k.ground - k.y);
		float[] d = k.data;
		int n = d.length / SHARD;
		if (order.length < n) {
			order = new int[n];
			depth = new float[n];
		}
		for (int i = 0; i < n; i++) {
			int o = i * SHARD;
			float half = d[o + 11] * (0.35f + 0.65f * fade);
			d[o + 4] -= 16f * dt;
			float drag = 1f - 0.6f * dt;
			d[o + 3] *= drag;
			d[o + 5] *= drag;
			d[o] += d[o + 3] * dt;
			d[o + 1] += d[o + 4] * dt;
			d[o + 2] += d[o + 5] * dt;
			if (d[o + 1] < floor + half) {
				d[o + 1] = floor + half;
				if (d[o + 4] < 0f) {
					// Bounce: loses most of its speed and spin on the ground.
					d[o + 4] = d[o + 4] < -1.2f ? -d[o + 4] * 0.35f : 0f;
					d[o + 3] *= 0.6f;
					d[o + 5] *= 0.6f;
					d[o + 10] *= 0.55f;
				}
			}
			d[o + 9] += d[o + 10] * dt;
			double dx = k.x + d[o] - WorldEffectRenderer.camX, dy = k.y + d[o + 1] - WorldEffectRenderer.camY, dz = k.z + d[o + 2] - WorldEffectRenderer.camZ;
			depth[i] = (float) (dx * dx + dy * dy + dz * dz);
			order[i] = i;
		}
		// Far to near: their faces are solid, so the nearer chunks must cover the farther ones.
		for (int i = 1; i < n; i++) {
			int index = order[i];
			float key = depth[index];
			int j = i - 1;
			while (j >= 0 && depth[order[j]] < key) {
				order[j + 1] = order[j];
				j--;
			}
			order[j + 1] = index;
		}
		int glowing = ColorUtil.lerp(a1, 0xFFFFFFFF, 0.35f);
		for (int j = 0; j < n; j++) {
			int i = order[j];
			int o = i * SHARD;
			float half = d[o + 11] * (0.35f + 0.65f * fade);
			double x = k.x + d[o], y = k.y + d[o + 1], z = k.z + d[o + 2];
			float near = Draw3D.cameraFade(x, y, z, 0.5f, 1.3f);
			if (near <= 0.01f) continue;
			Draw3D.rotation(basis, d[o + 6], d[o + 7], d[o + 8], d[o + 9]);
			int face = ColorUtil.lerp(k.colors[i], glowing, 0.4f * hot);
			chunk(fill, x, y, z, half, basis, ColorUtil.fade(face, fade * near));
			int edge = ColorUtil.lerp(ColorUtil.lerp(a1, a2, d[o + 12]), 0xFFFFFFFF, 0.4f * hot);
			Draw3D.cube(glow, x, y, z, half * 1.01f, basis, ColorUtil.fade(edge, (0.25f + 0.5f * hot) * fade * near));
		}
	}

	/**
	 * The faces of a cube turned to the camera, solid, each shaded by how much it faces a light high up to one side:
	 * a chunk of the body. Faces turned away are left out, so none of its faces can cover a nearer one of its own.
	 */
	private static void chunk(WorldEffectRenderer.Mesh mesh, double x, double y, double z, float half, float[] basis, int argb) {
		double vx = WorldEffectRenderer.camX - x, vy = WorldEffectRenderer.camY - y, vz = WorldEffectRenderer.camZ - z;
		for (int axis = 0; axis < 3; axis++) {
			int n = axis * 3, a = (axis + 1) % 3 * 3, b = (axis + 2) % 3 * 3;
			float nx = basis[n], ny = basis[n + 1], nz = basis[n + 2];
			double towards = nx * vx + ny * vy + nz * vz;
			// Seen only from outside the plane of its face.
			if (Math.abs(towards) <= half) continue;
			float side = towards > 0 ? 1f : -1f;
			float light = side * (nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z);
			int c = ColorUtil.darken(argb, 0.42f * (1f - Math.max(0f, light)));
			double fx = x + nx * half * side, fy = y + ny * half * side, fz = z + nz * half * side;
			float ax = basis[a] * half, ay = basis[a + 1] * half, az = basis[a + 2] * half;
			float bx = basis[b] * half, by = basis[b + 1] * half, bz = basis[b + 2] * half;
			mesh.vertex(fx - ax - bx, fy - ay - by, fz - az - bz, 3f, 0f, c);
			mesh.vertex(fx + ax - bx, fy + ay - by, fz + az - bz, 3f, 0f, c);
			mesh.vertex(fx + ax + bx, fy + ay + by, fz + az + bz, 3f, 0f, c);
			mesh.vertex(fx - ax + bx, fy - ay + by, fz - az + bz, 3f, 0f, c);
		}
	}

	/** The colour of the body's skin where each shard was cut (its nearest pixel); the effect's colours where it has none. */
	private static int[] shardColors(Kill k, float tickDelta, float[] d, int a1, int a2) {
		int n = d.length / SHARD;
		int[] out = new int[n];
		PixelBody skin = PixelBody.capture(k.entity, tickDelta, SKIN_CELLS);
		boolean textured = skin != null && skin.textured;
		for (int i = 0; i < n; i++) {
			int o = i * SHARD;
			int color = ColorUtil.lerp(a1, a2, d[o + 12]);
			if (textured) {
				float best = Float.MAX_VALUE;
				float[] c = skin.cells;
				for (int j = 0; j < skin.count; j++) {
					int q = j * PixelBody.STRIDE;
					float dx = c[q] - d[o], dy = c[q + 1] - d[o + 1], dz = c[q + 2] - d[o + 2];
					float distance = dx * dx + dy * dy + dz * dz;
					if (distance < best) {
						best = distance;
						color = skin.colors[j];
					}
				}
			}
			out[i] = color | 0xFF000000;
		}
		return out;
	}

	/** Cuts the body's model, captured in its pose, into cubes; a box of cubes for entities without a model. */
	private float[] shards(Kill k, float tickDelta) {
		ThreadLocalRandom random = ThreadLocalRandom.current();
		float s = k.size;
		capture.clear();
		captureBody(k.entity, tickDelta);
		float[] q = capture.quads();
		int quads = capture.count();
		int cells = 0;
		for (int i = 0; i < quads; i++) cells += cellsU(q, i * ModelCapture.STRIDE) * cellsW(q, i * ModelCapture.STRIDE);
		if (cells == 0) return boxShards(k, random);
		int step = Math.max(1, (cells + MAX_SHARDS - 1) / MAX_SHARDS);
		float[] d = new float[((cells + step - 1) / step) * SHARD];
		int n = 0;
		int index = 0;
		float cy = k.height * 0.5f;
		for (int i = 0; i < quads; i++) {
			int o = i * ModelCapture.STRIDE;
			int su = cellsU(q, o), sw = cellsW(q, o);
			float ux = q[o + 3] - q[o], uy = q[o + 4] - q[o + 1], uz = q[o + 5] - q[o + 2];
			float wx = q[o + 9] - q[o], wy = q[o + 10] - q[o + 1], wz = q[o + 11] - q[o + 2];
			float cell = Math.min(length(ux, uy, uz) / su, length(wx, wy, wz) / sw);
			for (int a = 0; a < su; a++) {
				for (int b = 0; b < sw; b++) {
					if (index++ % step != 0 || n + SHARD > d.length) continue;
					float fu = (a + 0.5f) / su, fw = (b + 0.5f) / sw;
					float half = cell * 0.42f;
					// The cube sits just inside the face it was cut from.
					float x = q[o] + ux * fu + wx * fw - q[o + 12] * half;
					float y = q[o + 1] + uy * fu + wy * fw - q[o + 13] * half;
					float z = q[o + 2] + uz * fu + wz * fw - q[o + 14] * half;
					n = shard(d, n, random, x, y, z, half, cy, k.height, s);
				}
			}
		}
		return n == d.length ? d : Arrays.copyOf(d, n);
	}

	private static int cellsU(float[] q, int o) {
		return Math.max(1, Math.round(length(q[o + 3] - q[o], q[o + 4] - q[o + 1], q[o + 5] - q[o + 2]) / CELL));
	}

	private static int cellsW(float[] q, int o) {
		return Math.max(1, Math.round(length(q[o + 9] - q[o], q[o + 10] - q[o + 1], q[o + 11] - q[o + 2]) / CELL));
	}

	private static float length(float x, float y, float z) {
		return (float) Math.sqrt(x * x + y * y + z * z);
	}

	/** Shards filling the bounding box, for bodies whose model could not be captured. */
	private static float[] boxShards(Kill k, ThreadLocalRandom random) {
		int across = Math.max(2, Math.round(k.width / CELL));
		int up = Math.max(2, Math.round(k.height / CELL));
		int total = Math.min(MAX_SHARDS, across * across * up);
		float[] d = new float[total * SHARD];
		int n = 0;
		for (int i = 0; i < total; i++) {
			float x = (random.nextFloat() - 0.5f) * k.width;
			float y = random.nextFloat() * k.height;
			float z = (random.nextFloat() - 0.5f) * k.width;
			n = shard(d, n, random, x, y, z, CELL * 0.42f, k.height * 0.5f, k.height, k.size);
		}
		return d;
	}

	/** One shard at (x, y, z) relative to the feet, flung away from the body centre at height cy. */
	private static int shard(float[] d, int n, ThreadLocalRandom random, float x, float y, float z, float half, float cy, float height, float s) {
		float dx = x + (random.nextFloat() - 0.5f) * 0.3f, dy = y - cy + (random.nextFloat() - 0.5f) * 0.3f, dz = z + (random.nextFloat() - 0.5f) * 0.3f;
		float l = Math.max(1e-3f, length(dx, dy, dz));
		float speed = (1.6f + random.nextFloat() * 2.8f) * s;
		float ax = random.nextFloat() - 0.5f, ay = random.nextFloat() - 0.5f, az = random.nextFloat() - 0.5f;
		float al = Math.max(1e-3f, length(ax, ay, az));
		d[n] = x;
		d[n + 1] = y;
		d[n + 2] = z;
		d[n + 3] = dx / l * speed;
		d[n + 4] = dy / l * speed + (1.6f + random.nextFloat() * 2.2f) * s;
		d[n + 5] = dz / l * speed;
		d[n + 6] = ax / al;
		d[n + 7] = ay / al;
		d[n + 8] = az / al;
		d[n + 9] = random.nextFloat() * TAU;
		d[n + 10] = 4f + random.nextFloat() * 9f;
		d[n + 11] = half;
		d[n + 12] = Anim.clamp01(y / Math.max(0.1f, height));
		return n + SHARD;
	}

	/** Renders the entity's model, upright, in vanilla's transforms into the capture, relative to its feet. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private void captureBody(LivingEntity entity, float tickDelta) {
		EntityRenderer<?, ?> base = mc.getEntityRenderDispatcher().getRenderer(entity);
		if (!(base instanceof LivingEntityRenderer renderer)) return;
		try {
			LivingEntityRenderState state = (LivingEntityRenderState) renderer.createRenderState();
			renderer.updateRenderState(entity, state, tickDelta);
			// As it stood, like the skin the chunks take their colours from (PixelBody).
			state.deathTime = 0f;
			if (state instanceof PlayerEntityRenderState player) {
				// The outer skin layers are slightly larger copies of the body; they would only double the pieces.
				player.hatVisible = false;
				player.jacketVisible = false;
				player.leftSleeveVisible = false;
				player.rightSleeveVisible = false;
				player.leftPantsLegVisible = false;
				player.rightPantsLegVisible = false;
			}
			// What LivingEntityRenderer.render does before it draws the model.
			MatrixStack matrices = new MatrixStack();
			Vec3d offset = renderer.getPositionOffset(state);
			matrices.translate((float) offset.x, (float) offset.y, (float) offset.z);
			float scale = state.baseScale;
			matrices.scale(scale, scale, scale);
			LivingEntityRendererInvoker transforms = (LivingEntityRendererInvoker) renderer;
			transforms.v1zir$setupTransforms(state, matrices, state.bodyYaw, scale);
			matrices.scale(-1f, -1f, 1f);
			transforms.v1zir$scale(state, matrices);
			matrices.translate(0f, -1.501f, 0f);
			EntityModel model = renderer.getModel();
			model.setAngles(state);
			model.render(matrices, capture, FULL_BRIGHT, OverlayTexture.DEFAULT_UV);
		} catch (RuntimeException e) {
			// Some modded renderers need more than a fresh state: fall back to a box of shards.
			capture.clear();
		}
	}

	// ------------------------------------------------------------------ soul

	/** Where the soul is t seconds after the death: rising with a slow start and end, weaving gently from side to side. */
	private void soulPath(Kill k, float t, double[] out) {
		float s = k.size;
		float u = Anim.clamp01(t / (k.life * 0.9f));
		float sway = 0.42f * s * Math.min(1f, t * 1.4f);
		out[0] = k.x + Math.sin(t * 2.1f + k.seed) * sway;
		out[1] = k.y + k.height * 0.6f + 3.6f * s * Anim.easeInOutSine(u) + 0.2f * t;
		out[2] = k.z + Math.cos(t * 1.6f + k.seed * 1.3f) * sway;
	}

	/** A ghost leaves the body and rises: a bright head over a softer body, a tapering wisp trailing below it and sparkles circling it. */
	private void soul(Kill k, float age, int a1, int a2) {
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh mesh = WorldEffectRenderer.glow();
		float s = k.size;
		float p = age / k.life;
		float alpha = Anim.clamp01(age / 0.25f) * fadeOut(p, 0.55f);
		if (alpha <= 0.01f) return;
		double[] at = point;
		// The wisp: the path the soul just took, thinning and fading away from it.
		soulPath(k, age, at);
		double px = at[0], py = at[1] - 0.3f * s, pz = at[2];
		for (int j = 1; j <= SOUL_TAIL; j++) {
			soulPath(k, Math.max(0f, age - j * 0.045f), at);
			double x = at[0], y = at[1] - 0.3f * s, z = at[2];
			float f0 = 1f - (j - 1) / (float) SOUL_TAIL, f1 = 1f - j / (float) SOUL_TAIL;
			int c0 = ColorUtil.lerp(a1, a2, 1f - f0), c1 = ColorUtil.lerp(a1, a2, 1f - f1);
			Draw3D.line(fill, px, py, pz, x, y, z, 0.42f * s * f0, ColorUtil.fade(c0, 0.45f * alpha * f0 * f0), ColorUtil.fade(c1, 0.45f * alpha * f1 * f1));
			Draw3D.line(mesh, px, py, pz, x, y, z, 0.3f * s * f0, ColorUtil.fade(c0, 0.75f * alpha * f0 * f0), ColorUtil.fade(c1, 0.75f * alpha * f1 * f1));
			px = x;
			py = y;
			pz = z;
		}
		soulPath(k, age, at);
		double x = at[0], y = at[1], z = at[2];
		fill.orb(x, y - 0.15f * s, z, 0.75f * s, ColorUtil.fade(a1, 0.5f * alpha));
		mesh.orb(x, y - 0.3f * s, z, 0.55f * s, ColorUtil.fade(a1, 0.5f * alpha));
		mesh.orb(x, y, z, 0.38f * s, ColorUtil.fade(a2, 0.85f * alpha));
		mesh.orb(x, y, z, 0.13f * s, ColorUtil.fade(0xFFFFFFFF, alpha));
		for (int m = 0; m < 5; m++) {
			double angle = k.seed + age * 2.6f + m * TAU / 5;
			double r = (0.45f + 0.12f * (float) Math.sin(age * 3f + m)) * s;
			double sy = y - 0.15f * s + Math.sin(age * 2f + m * 1.7f) * 0.25f * s;
			float twinkle = 0.55f + 0.45f * (float) Math.sin(age * 9f + m * 2.3f);
			double sx = x + Math.cos(angle) * r, sz = z + Math.sin(angle) * r;
			fill.orb(sx, sy, sz, 0.14f * s, ColorUtil.fade(a1, 0.4f * alpha * twinkle));
			mesh.orb(sx, sy, sz, 0.12f * s, ColorUtil.fade(a2, 0.6f * alpha * twinkle));
			mesh.orb(sx, sy, sz, 0.04f * s, ColorUtil.fade(0xFFFFFFFF, 0.9f * alpha * twinkle));
		}
	}

	// ------------------------------------------------------------------ ghost

	/**
	 * The body turns into its own ghost: still in the pose it died in and wearing its skin, see-through and rimmed
	 * with light. It is lifted slowly, turning a little as it goes, motes of light spiralling up around it, and from
	 * the feet up it burns away: a glowing edge climbs the body and behind it the pixels break off as embers in the
	 * effect's colour that drift off and go out. The body itself is not drawn meanwhile (EntityRenderManagerMixin).
	 * Only the faces turned to the camera are drawn while they are whole.
	 */
	private void ghost(Kill k, float age, float tickDelta, int a1, int a2) {
		if (!k.captured) {
			k.captured = true;
			k.body = PixelBody.capture(k.entity, tickDelta, GHOST_CELLS);
		}
		PixelBody body = k.body;
		if (body == null) {
			// Nothing to lift (a renderer without a model): the plain soul rises instead.
			soul(k, age, a1, a2);
			return;
		}
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		float s = k.size;
		float p = age / k.life;
		float appear = Anim.clamp01(age / 0.18f);
		// How much of the body is still whole, for the lights that belong to it.
		float whole = 1f - smooth((p - 0.45f) / 0.4f);
		float rise = ghostRise.f();
		float lift = rise * Anim.easeInOutSine(Anim.clamp01(p / 0.85f)) + 0.035f * (float) Math.sin(age * 2.3f) * appear;
		double ox = k.x + Math.sin(age * 1.1f + k.seed) * 0.05 * appear;
		double oy = k.y + lift;
		double oz = k.z + Math.cos(age * 0.9f + k.seed * 1.3f) * 0.05 * appear;
		float turn = 0.45f * (hash(k.seed) < 0.5f ? -1f : 1f) * Anim.easeInOutSine(p);
		float cos = (float) Math.cos(turn), sin = (float) Math.sin(turn);
		float keep = ghostSkin.f();
		int sparkle = ColorUtil.lerp(a2, 0xFFFFFFFF, 0.5f);
		// The camera as the ghost sees it, to tell which faces are turned to it.
		float camX = (float) (WorldEffectRenderer.camX - ox), camY = (float) (WorldEffectRenderer.camY - oy), camZ = (float) (WorldEffectRenderer.camZ - oz);
		float[] c = body.cells;
		int[] colors = body.colors;
		for (int i = 0; i < body.count; i++) {
			int o = i * PixelBody.STRIDE;
			float breaks = 0.34f + c[o + 12] * 0.44f;
			// 0 while the cell is part of the body, 1 once it has broken off and gone out.
			float d = Anim.clamp01((p - breaks) / 0.15f);
			if (d >= 1f) continue;
			float x = c[o] * cos - c[o + 2] * sin, y = c[o + 1], z = c[o] * sin + c[o + 2] * cos;
			float nx = c[o + 9] * cos - c[o + 11] * sin, ny = c[o + 10], nz = c[o + 9] * sin + c[o + 11] * cos;
			float vx = x - camX, vy = y - camY, vz = z - camZ;
			float facing = -(vx * nx + vy * ny + vz * nz) / Math.max(1e-4f, (float) Math.sqrt(vx * vx + vy * vy + vz * vz));
			if (d <= 0f && facing <= 0f) continue;
			int tint = ColorUtil.lerp(a1, a2, c[o + 13]);
			int base = ColorUtil.lerp(ColorUtil.lerp(tint, colors[i], keep), 0xFFFFFFFF, 0.1f);
			float ax = c[o + 3] * cos - c[o + 5] * sin, ay = c[o + 4], az = c[o + 3] * sin + c[o + 5] * cos;
			float bx = c[o + 6] * cos - c[o + 8] * sin, by = c[o + 7], bz = c[o + 6] * sin + c[o + 8] * cos;
			if (d <= 0f) {
				// Faces seen edge on are the silhouette: they are denser and glow.
				float rim = (1f - facing) * (1f - facing);
				quad(fill, ox + x, oy + y, oz + z, ax, ay, az, bx, by, bz, ColorUtil.fade(base, appear * (0.5f + 0.4f * rim)));
				if (rim > 0.18f) quad(glow, ox + x, oy + y, oz + z, ax, ay, az, bx, by, bz, ColorUtil.fade(tint, appear * 0.55f * rim));
				// The edge burning its way up: the pixels about to break off glow hot.
				float burn = Anim.clamp01(1f + (p - breaks) / 0.06f);
				if (burn > 0.02f) {
					quad(glow, ox + x, oy + y, oz + z, ax, ay, az, bx, by, bz, ColorUtil.fade(ColorUtil.lerp(tint, 0xFFFFFFFF, 0.45f * burn), 0.85f * burn * burn));
				}
				continue;
			}
			// Broken off: it drifts up and away from the body, swirling and shrinking, from its own colour to an ember
			// of the effect's colour that goes out.
			float e = d * d;
			float swirl = c[o + 12] * 40f + age * 3f;
			float px = x + nx * e * 0.4f + (float) Math.sin(swirl) * e * 0.16f;
			float py = y + ny * e * 0.25f + e * 0.9f + d * 0.12f;
			float pz = z + nz * e * 0.4f + (float) Math.cos(swirl * 1.3f) * e * 0.16f;
			float small = 1f - 0.78f * d;
			float out = 1f - d;
			int ember = ColorUtil.lerp(tint, 0xFFFFFFFF, 0.3f * out * out);
			int ash = ColorUtil.lerp(base, tint, Math.min(1f, d * 1.8f));
			quad(fill, ox + px, oy + py, oz + pz, ax * small, ay * small, az * small, bx * small, by * small, bz * small, ColorUtil.fade(ash, 0.8f * out));
			quad(glow, ox + px, oy + py, oz + pz, ax * small, ay * small, az * small, bx * small, by * small, bz * small, ColorUtil.fade(ember, 0.6f * out));
			if (i % 6 == 0) glow.orb(ox + px, oy + py, oz + pz, (0.03f + 0.05f * out) * s, ColorUtil.fade(sparkle, 0.8f * out));
		}

		// A soft halo around the ghost and a faint shaft down to the spot it left.
		float glowing = appear * whole;
		if (glowing > 0.01f) {
			double middle = oy + body.height * 0.55;
			glow.orb(ox, middle, oz, (0.85f + k.width) * s, ColorUtil.fade(a1, 0.2f * glowing));
			Draw3D.line(glow, k.x, k.ground + 0.02, k.z, ox, middle, oz, 0.45f * s, ColorUtil.fade(a1, 0f), ColorUtil.fade(a1, 0.16f * glowing));
			float pool = (0.9f + 0.4f * k.width) * s;
			int ground = ColorUtil.fade(a1, 0.32f * glowing * (1f - 0.6f * Anim.clamp01(lift / Math.max(0.5f, rise))));
			Draw3D.flatOrb(fill, k.x, k.ground + 0.02, k.z, pool, 0f, 0f, pool, ColorUtil.fade(ground, 0.7f));
			Draw3D.flatOrb(glow, k.x, k.ground + 0.025, k.z, pool, 0f, 0f, pool, ground);
		}

		// Motes spiral up around it from the ground, until the last of the body is gone.
		float[] m = k.data;
		float fade = appear * fadeOut(p, 0.7f);
		float span = body.height + rise + 0.6f;
		int light = ColorUtil.lerp(a1, 0xFFFFFFFF, 0.35f);
		for (int i = 0; i < MOTES && fade > 0.01f; i += 2) {
			int o = i * 5;
			float t = age - m[o + 3] * 0.6f;
			if (t <= 0f) continue;
			float climbed = (t * m[o + 2] * 0.75f) % span;
			float along = climbed / span;
			float alpha = fade * (float) Math.sin(Math.PI * along);
			if (alpha <= 0.01f) continue;
			double angle = m[o] + t * (i % 4 == 0 ? 1.5 : -1.5);
			double r = (0.35f + m[o + 1] * 0.55f) * (1f - 0.35f * along);
			double x = ox + Math.cos(angle) * r, y = k.ground + 0.1 + climbed, z = oz + Math.sin(angle) * r;
			fill.orb(x, y, z, m[o + 4] * 2.4f, ColorUtil.fade(a1, 0.4f * alpha));
			glow.orb(x, y, z, m[o + 4] * 2.2f, ColorUtil.fade(i % 3 == 0 ? a2 : a1, 0.5f * alpha));
			glow.orb(x, y, z, m[o + 4] * 0.65f, ColorUtil.fade(light, 0.9f * alpha));
		}
	}

	// ------------------------------------------------------------------ lightning and frag (bkclient's)

	/** bkclient's Lightning: 200 points walking up from the body to 50 blocks over it, jittering sideways. */
	private static float[] column(ThreadLocalRandom random, double x, double y, double z) {
		float[] d = new float[COLUMN * 3];
		double px = x, py = y, pz = z;
		for (int i = 0; i < COLUMN; i++) {
			px += random.nextFloat() * 0.8f - 0.4f;
			py += 0.25;
			pz += random.nextFloat() * 0.8f - 0.4f;
			d[i * 3] = (float) (px - x);
			d[i * 3 + 1] = (float) (py - y);
			d[i * 3 + 2] = (float) (pz - z);
		}
		return d;
	}

	/** Each point a large soft light, larger higher up; the column bounces in over half a second and out again. */
	private void bkLightning(Kill k, float age, int a1) {
		float t = age / Math.max(0.05f, k.life);
		float a = t < 0.5f ? bounceIn(t * 2f) : 1f - bounceIn((t - 0.5f) * 2f);
		if (a <= 0.004f) return;
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		int color = ColorUtil.fade(a1, 0.4f * a);
		float[] d = k.data;
		for (int i = 0; i < COLUMN; i++) {
			float dy = d[i * 3 + 1];
			float size = 2f + 5f * dy / 50f;
			glow.orb(k.x + d[i * 3], k.y + dy, k.z + d[i * 3 + 2], size * 0.5f * k.size, color);
		}
	}

	private static float bounceOut(float x) {
		float n = 7.5625f, d = 2.75f;
		if (x < 1f / d) return n * x * x;
		if (x < 2f / d) return n * (x -= 1.5f / d) * x + 0.75f;
		if (x < 2.5f / d) return n * (x -= 2.25f / d) * x + 0.9375f;
		return n * (x -= 2.625f / d) * x + 0.984375f;
	}

	private static float bounceIn(float x) {
		return 1f - bounceOut(1f - Anim.clamp01(x));
	}

	/** bkclient's Frag sparks: 22 thrown out from the eyes, mostly sideways, falling a little, for half a second to 0.9 s. */
	private static float[] fragSparks(ThreadLocalRandom random, Vec3d at) {
		float[] d = new float[FRAG_SPARKS * FRAG_SPARK];
		// Motion per tick for the shortest life (480 ms, 9.6 ticks) to fly at most 1.9 blocks.
		float xz = 1.9f / 9.6f * 1.12f;
		float up = 1.9f / 9.6f * 0.31f;
		for (int i = 0; i < FRAG_SPARKS; i++) {
			int o = i * FRAG_SPARK;
			d[o] = (float) at.x;
			d[o + 1] = (float) at.y;
			d[o + 2] = (float) at.z;
			d[o + 3] = (random.nextFloat() * 2f - 1f) * xz;
			d[o + 4] = -up / 4f + random.nextFloat() * (up * 1.25f);
			d[o + 5] = (random.nextFloat() * 2f - 1f) * xz;
			d[o + 6] = 0.48f + random.nextFloat() * 0.42f;
			d[o + 7] = expoInOut(random.nextFloat());
			d[o + 8] = 0.035f + random.nextFloat() * 0.045f;
		}
		return d;
	}

	private static float expoInOut(float t) {
		if (t <= 0f) return 0f;
		if (t >= 1f) return 1f;
		return t < 0.5f ? (float) Math.pow(2.0, 20.0 * t - 10.0) / 2f : (2f - (float) Math.pow(2.0, -20.0 * t + 10.0)) / 2f;
	}

	/** The sparks fly on (bkclient's per tick damping and gravity, scaled to the frame), each a small light in a glow. */
	private void fragSparks(Kill k, float age, float dt, int a1) {
		float[] d = k.data;
		float ticks = dt * 20f;
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		for (int i = 0; i < FRAG_SPARKS; i++) {
			int o = i * FRAG_SPARK;
			float life = d[o + 6];
			if (age >= life) continue;
			d[o] += d[o + 3] * ticks;
			d[o + 1] += d[o + 4] * ticks;
			d[o + 2] += d[o + 5] * ticks;
			float keep = (float) Math.pow(0.99, ticks);
			d[o + 3] *= keep;
			d[o + 5] *= keep;
			d[o + 4] = (d[o + 4] - 0.012f * ticks) * (float) Math.pow(0.994, ticks);
			float alpha = 1f - age / life;
			float shade = 0.35f + d[o + 7] * 0.65f;
			int tint = ColorUtil.argb(255, Math.round(ColorUtil.red(a1) * shade), Math.round(ColorUtil.green(a1) * shade), Math.round(ColorUtil.blue(a1) * shade));
			float size = d[o + 8] * k.size;
			glow.orb(d[o], d[o + 1], d[o + 2], size * 1.5f, ColorUtil.fade(tint, alpha * 0.38f));
			glow.orb(d[o], d[o + 1], d[o + 2], size * 0.33f, ColorUtil.fade(tint, alpha * 0.9f));
		}
	}

	/** bkclient's Frag sounds, one after another 150 ms apart: a pulse, a knock, sparks and an echo (the game's own sounds). */
	private void fragSounds(double x, double y, double z) {
		long now = System.nanoTime();
		long step = (long) (150_000_000L * duration.f());
		queued.add(new Queued(now, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1f, 1.4f, x, y, z));
		queued.add(new Queued(now + step, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1f, 0.8f, x, y, z));
		queued.add(new Queued(now + step * 2, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.2f, 1.2f, x, y, z));
		queued.add(new Queued(now + step * 3, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 0.6f, 0.8f, x, y, z));
	}

	private void playQueued() {
		if (queued.isEmpty() || mc.world == null) return;
		long now = System.nanoTime();
		for (int i = queued.size() - 1; i >= 0; i--) {
			Queued q = queued.get(i);
			if (now < q.at) continue;
			queued.remove(i);
			mc.world.playSoundClient(q.x, q.y, q.z, q.sound, SoundCategory.PLAYERS, q.volume, q.pitch, false);
		}
	}

	private record Queued(long at, SoundEvent sound, float volume, float pitch, double x, double y, double z) {
	}

	/**
	 * bkclient's Frag vignette, over the whole screen: it comes in from outside the screen and goes back out, in the
	 * effect's colour paling to white, for the newest Frag kill.
	 */
	private void fragVignette(DrawContext ctx) {
		Kill frag = null;
		for (int i = 0; i < kills.size(); i++) if (kills.get(i).type == FRAG) frag = kills.get(i);
		if (frag == null || !flash.on()) return;
		float seconds = (System.nanoTime() - frag.born) / 1.0e9f;
		float total = frag.life;
		float progress = Anim.clamp01(seconds / total);
		float attack = 0.38f * duration.f();
		float release = 1.1f * duration.f();
		float envelope = seconds < attack ? (float) Math.sin(seconds / attack * Math.PI / 2.0)
			: seconds > total - release ? 1f - smooth((seconds - (total - release)) / release) : 1f;
		if (envelope <= 0.004f) return;
		float t = 1f - progress;
		float anim = 1f - t * t * t * t * t;
		float scale = Math.min((anim > 0.5f ? 1f - anim : anim) * 4.25f, 1f);
		int base = themeColor.on() ? Theme.accent() : color.argb();
		int r = ColorUtil.red(base), g = ColorUtil.green(base), b = ColorUtil.blue(base);
		int light = ColorUtil.argb(255, Math.round(r + (255 - r) * 0.22f), Math.round(g + (255 - g) * 0.22f), Math.round(b + (255 - b) * 0.22f));
		int tint = ColorUtil.withAlpha(ColorUtil.lerp(light, 0xFFFFFFFF, progress), Math.round(80f * envelope * 2.2f));
		float w = ctx.getScaledWindowWidth();
		float h = ctx.getScaledWindowHeight();
		float reach = Math.min(w, h) * (0.08f + 0.3f * scale);
		Render2D.shadow(ctx, -reach, -reach, reach, h + reach * 2f, 0f, reach, tint);
		Render2D.shadow(ctx, w, -reach, reach, h + reach * 2f, 0f, reach, tint);
		Render2D.shadow(ctx, 0f, -reach, w, reach, 0f, reach, tint);
		Render2D.shadow(ctx, 0f, h, w, reach, 0f, reach, tint);
	}

	// ------------------------------------------------------------------ scatter, gravity, dismember (bkclient's)

	/** The body's facing as it is drawn this frame. */
	private static float bodyYaw(LivingEntity entity, float tickDelta) {
		return MathHelper.lerpAngleDegrees(tickDelta, entity.lastBodyYaw, entity.bodyYaw);
	}

	/** Scatter and Gravity: the body turns to glowing motes that drift apart, or are thrown up to fall and bounce. */
	private void motes(Kill k, float age, float dt, float tickDelta, int a1, int a2) {
		if (!k.captured) {
			k.captured = true;
			k.body = PixelBody.capture(k.entity, tickDelta, GHOST_CELLS);
			k.motes = DeathMotes.of(k.body, k.x, k.y, k.z, k.width, k.height, bodyYaw(k.entity, tickDelta), k.type == GRAVITY, a1, a2);
		}
		k.motes.advance(dt);
		k.motes.draw(WorldEffectRenderer.glow(), k.size, fadeOut(age / k.life, 0.85f));
	}

	/**
	 * Dismember: the body comes apart, a player (or a mannequin) into head, chest, arms and legs, anything else into
	 * chunks, and the pieces tumble away.
	 */
	private void dismember(Kill k, float age, float dt, float tickDelta, int a1, int a2) {
		if (!k.captured) {
			k.captured = true;
			k.body = PixelBody.capture(k.entity, tickDelta, GHOST_CELLS);
			float yaw = bodyYaw(k.entity, tickDelta);
			if (k.body != null) k.pieces = DeathPieces.of(k.body, k.x, k.y, k.z, yaw, k.entity instanceof PlayerLikeEntity, k.size);
			// Nothing to break apart (a renderer without a model): it scatters instead.
			else k.motes = DeathMotes.of(null, k.x, k.y, k.z, k.width, k.height, yaw, false, a1, a2);
		}
		float fade = fadeOut(age / k.life, 0.7f);
		if (k.pieces != null) {
			k.pieces.advance(dt);
			k.pieces.draw(WorldEffectRenderer.translucent(), fade);
		} else if (k.motes != null) {
			k.motes.advance(dt);
			k.motes.draw(WorldEffectRenderer.glow(), k.size, fade);
		}
	}

	/** A solid quad around (x, y, z) spanned by the half edges a and b. */
	private static void quad(WorldEffectRenderer.Mesh mesh, double x, double y, double z, float ax, float ay, float az,
							 float bx, float by, float bz, int argb) {
		mesh.vertex(x - ax - bx, y - ay - by, z - az - bz, 3f, 0f, argb);
		mesh.vertex(x + ax - bx, y + ay - by, z + az - bz, 3f, 0f, argb);
		mesh.vertex(x + ax + bx, y + ay + by, z + az + bz, 3f, 0f, argb);
		mesh.vertex(x - ax + bx, y - ay + by, z - az + bz, 3f, 0f, argb);
	}

	// ------------------------------------------------------------------ blood burst

	/** A short red mist where the body burst; the droplets and stains are the Splatter's. */
	private void mist(Kill k, float age) {
		float u = age / k.life;
		int c = bloodColor.argb();
		WorldEffectRenderer.translucent().orb(k.x, k.y + k.height * 0.55, k.z, (0.8f + 0.9f * u) * k.size, ColorUtil.fade(c, 0.5f * (1f - u) * (1f - u)));
	}

	// ------------------------------------------------------------------ firework

	/** Per spark: direction (x, y, z), speed factor, colour group (3: ring). Spherical shell plus a tilted ring. */
	private static float[] fireworkSparks(ThreadLocalRandom random) {
		float[] d = new float[(FIREWORK_SPARKS + RING_SPARKS) * 5];
		float golden = (float) (Math.PI * (3 - Math.sqrt(5)));
		for (int i = 0; i < FIREWORK_SPARKS; i++) {
			// Fibonacci sphere: evenly spread directions, slightly jittered.
			float y = 1f - 2f * (i + 0.5f) / FIREWORK_SPARKS;
			float r = (float) Math.sqrt(1f - y * y);
			float a = i * golden + random.nextFloat() * 0.3f;
			int o = i * 5;
			d[o] = (float) Math.cos(a) * r;
			d[o + 1] = y;
			d[o + 2] = (float) Math.sin(a) * r;
			d[o + 3] = 0.85f + random.nextFloat() * 0.3f;
			d[o + 4] = random.nextInt(3);
		}
		float tilt = (random.nextFloat() - 0.5f) * 1.4f;
		for (int i = 0; i < RING_SPARKS; i++) {
			float a = TAU * i / RING_SPARKS;
			int o = (FIREWORK_SPARKS + i) * 5;
			d[o] = (float) Math.cos(a);
			d[o + 1] = (float) (Math.sin(a) * Math.sin(tilt));
			d[o + 2] = (float) (Math.sin(a) * Math.cos(tilt));
			d[o + 3] = 1.15f;
			d[o + 4] = 3;
		}
		return d;
	}

	/** A rocket climbs from the body and bursts with a flash into a shell of coloured sparks with a ring around it; the sparks streak, sag and crackle out. */
	private void firework(Kill k, float age, int a1, int a2) {
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		WorldEffectRenderer.Mesh mesh = WorldEffectRenderer.glow();
		float s = k.size;
		float climb = 0.42f;
		double baseY = k.y + k.height * 0.5;
		float apex = 3.4f * s;
		if (age < climb) {
			float u = age / climb;
			double y = baseY + apex * Anim.easeOutCubic(u);
			for (int j = 1; j <= 8; j++) {
				float uj = Math.max(0f, u - j * 0.05f);
				double ty = baseY + apex * Anim.easeOutCubic(uj);
				float f = 1f - j / 9f;
				fill.orb(k.x, ty, k.z, 0.16f * s * f, ColorUtil.fade(a1, 0.5f * f));
				mesh.orb(k.x, ty, k.z, 0.1f * s * f, ColorUtil.fade(a1, 0.7f * f));
			}
			fill.orb(k.x, y, k.z, 0.32f * s, ColorUtil.fade(a1, 0.6f));
			mesh.orb(k.x, y, k.z, 0.22f * s, ColorUtil.fade(0xFFFFFFFF, 0.95f));
			return;
		}
		float t = age - climb;
		float life = k.life - climb;
		double cy = baseY + apex;
		flash(k, t, k.x, cy, k.z, 1.3f, a1, a2);
		float fade = fadeOut(t / life, 0.5f);
		float drag = 2.4f;
		float travel = (1f - (float) Math.exp(-drag * t)) / drag;
		float fall = 6f / drag * (t - travel);
		float back = Math.max(0f, t - 0.1f);
		float travelBack = (1f - (float) Math.exp(-drag * back)) / drag;
		float fallBack = 6f / drag * (back - travelBack);
		float[] d = k.data;
		for (int o = 0; o < d.length; o += 5) {
			int group = (int) d[o + 4];
			float v = 6.5f * s * d[o + 3];
			float alpha = fade;
			// Crackles out at the end: each spark flickers on its own.
			if (t > life * 0.45f) alpha *= 0.35f + 0.65f * hash(k.seed + o + (float) Math.floor(t * 18f));
			if (alpha <= 0.01f) continue;
			double x = k.x + d[o] * v * travel, y = cy + d[o + 1] * v * travel - fall, z = k.z + d[o + 2] * v * travel;
			double bx = k.x + d[o] * v * travelBack, by = cy + d[o + 1] * v * travelBack - fallBack, bz = k.z + d[o + 2] * v * travelBack;
			int c = group == 0 ? a1 : group == 1 ? a2 : group == 2 ? k.third : ColorUtil.lerp(a2, 0xFFFFFFFF, 0.5f);
			Draw3D.line(fill, x, y, z, bx, by, bz, 0.08f * s, ColorUtil.fade(c, 0.6f * alpha), ColorUtil.fade(c, 0f));
			fill.orb(x, y, z, 0.15f * s, ColorUtil.fade(c, 0.45f * alpha));
			Draw3D.line(mesh, x, y, z, bx, by, bz, 0.045f * s, ColorUtil.fade(c, 0.9f * alpha), ColorUtil.fade(c, 0f));
			mesh.orb(x, y, z, 0.1f * s, ColorUtil.fade(c, 0.7f * alpha));
			mesh.orb(x, y, z, 0.035f * s, ColorUtil.fade(0xFFFFFFFF, 0.9f * alpha));
		}
	}

	/** Pseudo random 0..1 from a float, for strobes and crackles. */
	private static float hash(float v) {
		float n = (float) (Math.sin(v * 12.9898) * 43758.5453);
		return n - (float) Math.floor(n);
	}

	private static final class Kill {
		final int type;
		final LivingEntity entity;
		/** Feet of the entity when it died, and the ground below them. */
		final double x, y, z, ground;
		final float width, height, size, life, seed;
		final long born;
		/** Per mode layout (motes, bolt segments, shards, sparks); shards are filled on the first frame. */
		float[] data;
		/** The sparks of the blow it lands with (none for Blood Burst). */
		float[] sparks;
		/** Shatter: the colour of every shard. */
		int[] colors;
		/** Firework: the third colour of the shell. */
		int third;
		/** Ghost and light pillar: the body as coloured cells, captured on the first frame (null when it could not be). */
		PixelBody body;
		boolean captured;
		/** Scatter and Gravity: the motes the body became. */
		DeathMotes motes;
		/** Dismember: the pieces it came apart into. */
		DeathPieces pieces;

		Kill(int type, LivingEntity entity, double x, double y, double z, double ground, float width, float height, float size,
			 float life, float seed, long born) {
			this.type = type;
			this.entity = entity;
			this.x = x;
			this.y = y;
			this.z = z;
			this.ground = ground;
			this.width = width;
			this.height = height;
			this.size = size;
			this.life = life;
			this.seed = seed;
			this.born = born;
		}
	}

	/** Where the game took a body away: its feet and size, the motes' colour, and whether they glow (not after Blood Burst). */
	private record Puff(double x, double y, double z, float width, float height, float size, int color, boolean glowing, float seed, long born) {
	}
}
