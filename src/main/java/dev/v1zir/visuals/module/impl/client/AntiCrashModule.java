package dev.v1zir.visuals.module.impl.client;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.gui.hud.Notifications;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.render.font.Icons;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Anti Crash: keeps the game up when a server sends what would freeze or crash it, or when something drawn fails.
 * <ul>
 *     <li>Particle floods: a particle packet asking for more than a few thousand at once gets that many (the game
 *     would loop over all of them in one go); one with a position or spread that is not a number is dropped.</li>
 *     <li>Explosions: one with a centre, size or push that is not a number, or absurdly large, is dropped (the push
 *     would fling the player to where the game cannot go).</li>
 *     <li>Velocity and teleports: a speed that is not a number or absurd is dropped; a teleport that leaves the
 *     player at a position or angle that is not a number, or past the world's edge, is undone.</li>
 *     <li>Sound floods: at most a few dozen sounds from the server each tick.</li>
 *     <li>Huge text: chat, titles, the action bar and the player list's header and footer with more text or deeper
 *     nesting than any real message has are not shown (a line in chat says so).</li>
 *     <li>Broken entities: an entity that fails to draw is skipped for that frame instead of crashing the game.</li>
 *     <li>Failing modules: a module of this mod that fails while it ticks or draws is turned off, with a
 *     notification, instead of failing again every frame.</li>
 * </ul>
 * Each block is logged once per kind and, with Tell me, shows a notification at most every few seconds.
 */
public final class AntiCrashModule extends Module {
	public final BoolSetting particles = add(new BoolSetting("Particle floods", true));
	public final BoolSetting explosions = add(new BoolSetting("Explosions", true));
	public final BoolSetting motion = add(new BoolSetting("Velocity and teleports", true));
	public final BoolSetting sounds = add(new BoolSetting("Sound floods", true));
	public final BoolSetting text = add(new BoolSetting("Huge text", true));
	public final BoolSetting entities = add(new BoolSetting("Broken entities", true));
	public final BoolSetting modules = add(new BoolSetting("Failing modules", true));
	public final BoolSetting tell = add(new BoolSetting("Tell me", true));

	/** Particles one packet may ask for. */
	private static final int MAX_PARTICLES = 2000;
	/** Sounds the server may play in one tick. */
	private static final int MAX_SOUNDS = 48;
	/** More than this many characters, text parts or levels of nesting is no message anyone sends. */
	private static final int MAX_CHARS = 32_768;
	private static final int MAX_PARTS = 4_096;
	private static final int MAX_DEPTH = 64;
	/** Absurd: no speed or push of the game is anywhere near it (blocks per tick). */
	private static final double MAX_SPEED = 100.0;
	/** The world's edge as the game keeps entities inside it. */
	private static final double MAX_COORDINATE = 3.0E7;
	private static final long NOTIFY_EVERY_MS = 8000L;

	// Written from the network thread too.
	private static final Map<String, Long> NOTIFIED = new ConcurrentHashMap<>();
	private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();
	private static int soundTick = -1;
	private static int soundsThisTick;
	// The player before a teleport, to undo one that breaks it.
	private static double beforeX;
	private static double beforeY;
	private static double beforeZ;
	private static float beforeYaw;
	private static float beforePitch;
	private static boolean before;

	public AntiCrashModule() {
		super("Anti Crash", "Keeps the game up when a server sends what would crash it, or a module fails", Category.SETTINGS);
		setEnabled(true, false);
	}

	@Override
	public boolean showInList() {
		return false;
	}

	/** One of the module's switches. */
	private interface Switch {
		BoolSetting of(AntiCrashModule module);
	}

	/** The module if it is on and so is the switch given, else null. */
	private static AntiCrashModule on(Switch picker) {
		AntiCrashModule module = ModuleManager.get(AntiCrashModule.class);
		return module != null && module.isEnabled() && picker.of(module).on() ? module : null;
	}

	/** Something was kept out: logged once per kind, and told now and then. */
	private static void blocked(AntiCrashModule module, String kind, String what) {
		if (LOGGED.add(kind)) V1zir.LOGGER.warn("Anti Crash: {}", what);
		if (!module.tell.on()) return;
		long now = System.currentTimeMillis();
		Long last = NOTIFIED.get(kind);
		if (last != null && now - last < NOTIFY_EVERY_MS) return;
		NOTIFIED.put(kind, now);
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.isOnThread()) Notifications.push(Icons.SHIELD, "Anti Crash", what, true);
		else client.execute(() -> Notifications.push(Icons.SHIELD, "Anti Crash", what, true));
	}

	private static boolean finite(double value) {
		return !Double.isNaN(value) && !Double.isInfinite(value);
	}

	private static boolean sane(Vec3d v, double limit) {
		return v != null && finite(v.x) && finite(v.y) && finite(v.z) && Math.abs(v.x) <= limit && Math.abs(v.y) <= limit && Math.abs(v.z) <= limit;
	}

	// ------------------------------------------------------------------ particles

	/** A particle packet whose position or spread is not a number. */
	public static boolean badParticle(ParticleS2CPacket packet) {
		AntiCrashModule module = on(m -> m.particles);
		if (module == null) return false;
		boolean bad = !finite(packet.getX()) || !finite(packet.getY()) || !finite(packet.getZ()) || !Float.isFinite(packet.getOffsetX())
			|| !Float.isFinite(packet.getOffsetY()) || !Float.isFinite(packet.getOffsetZ()) || !Float.isFinite(packet.getSpeed());
		if (bad) blocked(module, "particle-nan", "Dropped particles sent at a position that is not a number");
		return bad;
	}

	/** How many particles of a packet the game spawns: at most a few thousand. */
	public static int particleCount(int count) {
		if (count <= MAX_PARTICLES) return count;
		AntiCrashModule module = on(m -> m.particles);
		if (module == null) return count;
		blocked(module, "particle-flood", "Held back a flood of " + count + " particles to " + MAX_PARTICLES);
		return MAX_PARTICLES;
	}

	// ------------------------------------------------------------------ explosions, velocity, teleports

	public static boolean badExplosion(ExplosionS2CPacket packet) {
		AntiCrashModule module = on(m -> m.explosions);
		if (module == null) return false;
		boolean bad = !sane(packet.center(), MAX_COORDINATE) || !Float.isFinite(packet.radius()) || packet.radius() > 1000f || packet.blockCount() < 0
			|| packet.blockCount() > 1_000_000 || packet.playerKnockback().map(push -> !sane(push, MAX_SPEED)).orElse(false);
		if (bad) blocked(module, "explosion", "Dropped an explosion that would have flung you out of the world");
		return bad;
	}

	public static boolean badVelocity(Vec3d velocity) {
		AntiCrashModule module = on(m -> m.motion);
		if (module == null) return false;
		boolean bad = !sane(velocity, MAX_SPEED);
		if (bad) blocked(module, "velocity", "Dropped a speed that is not a number or absurd");
		return bad;
	}

	/** Before a teleport is applied (main thread): where the player is. */
	public static void beforeTeleport() {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		before = false;
		if (!client.isOnThread() || player == null || on(m -> m.motion) == null) return;
		beforeX = player.getX();
		beforeY = player.getY();
		beforeZ = player.getZ();
		beforeYaw = player.getYaw();
		beforePitch = player.getPitch();
		before = true;
	}

	/** After it: a teleport that left the player where the game cannot be is undone. */
	public static void afterTeleport() {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (!before || !client.isOnThread() || player == null) return;
		before = false;
		AntiCrashModule module = on(m -> m.motion);
		if (module == null) return;
		boolean bad = !finite(player.getX()) || !finite(player.getY()) || !finite(player.getZ()) || Math.abs(player.getX()) > MAX_COORDINATE
			|| Math.abs(player.getZ()) > MAX_COORDINATE || Math.abs(player.getY()) > 2.0E7 || !Float.isFinite(player.getYaw())
			|| !Float.isFinite(player.getPitch());
		if (!bad) return;
		player.refreshPositionAndAngles(beforeX, beforeY, beforeZ, beforeYaw, beforePitch);
		player.setVelocity(Vec3d.ZERO);
		blocked(module, "teleport", "Undid a teleport to a place the game cannot be");
	}

	// ------------------------------------------------------------------ sounds

	/** A sound from the server past this tick's share. */
	public static boolean soundFlood() {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!client.isOnThread() || client.world == null) return false;
		AntiCrashModule module = on(m -> m.sounds);
		if (module == null) return false;
		int tick = (int) client.world.getTime();
		if (tick != soundTick) {
			soundTick = tick;
			soundsThisTick = 0;
		}
		if (++soundsThisTick <= MAX_SOUNDS) return false;
		blocked(module, "sounds", "Held back a flood of sounds");
		return true;
	}

	// ------------------------------------------------------------------ text

	/** Text with more characters, parts or nesting than any real message: not shown. */
	public static boolean hugeText(Text... texts) {
		AntiCrashModule module = on(m -> m.text);
		if (module == null) return false;
		for (Text text : texts) {
			if (text != null && huge(text)) {
				blocked(module, "text", "Hid a message too large to show");
				MinecraftClient client = MinecraftClient.getInstance();
				if (client.isOnThread() && client.inGameHud != null) {
					client.inGameHud.getChatHud().addMessage(Text.literal("[Anti Crash] A message too large to show was hidden.").withColor(0xFF9A9AA6));
				}
				return true;
			}
		}
		return false;
	}

	private static boolean huge(Text root) {
		// Parts and depth first, without recursion, so a message nested too deep cannot overflow the stack here.
		ArrayDeque<Text> stack = new ArrayDeque<>();
		ArrayDeque<Integer> depths = new ArrayDeque<>();
		stack.push(root);
		depths.push(0);
		int parts = 0;
		while (!stack.isEmpty()) {
			Text text = stack.pop();
			int depth = depths.pop();
			if (++parts > MAX_PARTS || depth > MAX_DEPTH) return true;
			for (Text sibling : text.getSiblings()) {
				stack.push(sibling);
				depths.push(depth + 1);
			}
			if (text.getContent() instanceof TranslatableTextContent translatable) {
				for (Object arg : translatable.getArgs()) {
					if (arg instanceof Text nested) {
						stack.push(nested);
						depths.push(depth + 1);
					}
				}
			}
		}
		int[] chars = {0};
		return root.visit(part -> {
			chars[0] += part.length();
			return chars[0] > MAX_CHARS ? Optional.of(Boolean.TRUE) : Optional.empty();
		}).isPresent();
	}

	// ------------------------------------------------------------------ drawing

	/** Whether an entity that fails to draw is skipped (EntityRenderGuardMixin). */
	public static boolean guardsEntities() {
		return on(m -> m.entities) != null;
	}

	public static void entityFailed(EntityRenderState state, RuntimeException e) {
		AntiCrashModule module = on(m -> m.entities);
		String type = state == null ? "an entity" : state.getClass().getSimpleName();
		if (LOGGED.add("entity:" + type)) V1zir.LOGGER.error("Anti Crash: {} failed to draw and was skipped", type, e);
		if (module != null) blocked(module, "entity", "Skipped an entity that failed to draw");
	}

	/**
	 * A module failed while it ticked or drew: with Failing modules on it is turned off (and you are told), else it
	 * is only logged. Returns whether it was turned off.
	 */
	public static boolean moduleFailed(Module failed, String where, Throwable e) {
		AntiCrashModule module = on(m -> m.modules);
		if (LOGGED.add("module:" + failed.name() + ":" + where)) V1zir.LOGGER.error("{} failed while {}", failed.name(), where, e);
		if (module == null || failed == module) return false;
		failed.setEnabled(false, false);
		Notifications.push(Icons.SHIELD, "Anti Crash", failed.name() + " was turned off after an error", false);
		return true;
	}
}
