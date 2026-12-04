package dev.v1zir.visuals.render.emote;

import dev.v1zir.visuals.look.Looks;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.visuals.EmotesModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.PlayerInput;
import org.jetbrains.annotations.Nullable;

/**
 * The emote your player is doing: started from the emote wheel, faded in over vanilla's pose and out again when it
 * ends, when you move (if Cancel on move is on) or when you choose it again. With Nearby players on, the players
 * around you do it with you (only on your screen). The camera goes to third person for it and comes back after.
 * Players of this mod near you see it as you play it (Looks), and you see theirs.
 * <p>
 * Adapted from bkclient's EmoteManager (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): playing, stopping, the fades, cancelling on movement and the camera.
 */
public final class EmotePlayer {
	private static final float FADE = 0.18f;
	private static final MinecraftClient mc = MinecraftClient.getInstance();
	private static final EmotePose POSE = new EmotePose();

	@Nullable
	private static Emote emote;
	private static long started;
	private static long stopped;
	private static int startAge;
	@Nullable
	private static Perspective before;
	/** The frame POSE was sampled for (System.nanoTime() rounded to the frame by the first caller). */
	private static long sampledAt = -1L;

	private EmotePlayer() {
	}

	@Nullable
	public static Emote current() {
		return emote != null && stopped == 0L ? emote : null;
	}

	/** When the emote playing started (System.nanoTime()): each start of one is a new one. */
	public static long startedAt() {
		return started;
	}

	/** How long the emote playing has been going (seconds), 0 with none. */
	public static float seconds() {
		return current() != null ? (System.nanoTime() - started) / 1.0e9f : 0f;
	}

	/** Starts the emote, or stops it when it is the one already playing. */
	public static void toggle(Emote chosen) {
		if (emote == chosen && stopped == 0L) stop();
		else play(chosen);
	}

	public static void play(Emote chosen) {
		EmotesModule module = ModuleManager.get(EmotesModule.class);
		if (module == null || !module.isEnabled() || mc.player == null) return;
		emote = chosen;
		started = System.nanoTime();
		stopped = 0L;
		startAge = mc.player.age;
		if (module.autoThirdPerson.on() && mc.options.getPerspective().isFirstPerson()) {
			before = mc.options.getPerspective();
			mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
		}
	}

	/** Fades the emote out. */
	public static void stop() {
		if (emote != null && stopped == 0L) stopped = System.nanoTime();
	}

	/** Ends it at once, the camera back as it was. */
	public static void reset() {
		emote = null;
		stopped = 0L;
		if (before != null) {
			mc.options.setPerspective(before);
			before = null;
		}
	}

	public static void tick(EmotesModule module) {
		if (emote == null) return;
		ClientPlayerEntity player = mc.player;
		if (player == null || mc.world == null) {
			reset();
			return;
		}
		long now = System.nanoTime();
		if (stopped != 0L) {
			if ((now - stopped) / 1.0e9f >= FADE) reset();
			return;
		}
		if (module.cancelOnMove.on() && player.age - startAge > 3 && moving(player)) {
			stop();
			return;
		}
		if (!emote.loop && (now - started) / 1.0e9f * module.speed.f() >= emote.length) stop();
	}

	private static boolean moving(ClientPlayerEntity player) {
		PlayerInput input = player.input.playerInput;
		return input.forward() || input.backward() || input.left() || input.right() || input.jump() || input.sneak()
			|| player.isSwimming() || player.isGliding() || player.hasVehicle();
	}

	/**
	 * The emote's pose for the entity this frame: yours; another player's own when they play one (Looks, shared by their
	 * Aesthetic Visuals), else yours on them with Nearby players on; else null.
	 */
	@Nullable
	public static EmotePose poseFor(Entity entity) {
		Emote playing = emote;
		ClientPlayerEntity self = mc.player;
		if (self == null || !(entity instanceof PlayerLikeEntity)) return null;
		if (entity != self) {
			EmotePose theirs = Looks.emote(entity.getId());
			if (theirs != null) return theirs;
		}
		if (playing == null) return null;
		EmotesModule module = ModuleManager.get(EmotesModule.class);
		if (module == null || !module.isEnabled()) return null;
		if (entity != self) {
			if (!module.nearby.on()) return null;
			double range = module.range.f();
			if (entity.squaredDistanceTo(self) > range * range) return null;
		}
		long now = System.nanoTime();
		// Sampled once a frame (frames are at least a millisecond apart), for all who dance.
		if (Math.abs(now - sampledAt) > 1_000_000L) {
			sampledAt = now;
			float seconds = (now - started) / 1.0e9f;
			float fadeIn = smooth(Math.min(1f, seconds / FADE));
			float fadeOut = stopped == 0L ? 1f : smooth(Math.max(0f, 1f - (now - stopped) / 1.0e9f / FADE));
			playing.sample(playing.wrap(seconds * module.speed.f()), POSE);
			POSE.weight = Math.min(fadeIn, fadeOut);
		}
		return POSE;
	}

	/**
	 * Another player's emote (Looks) into out: started seconds ago, played at speed, faded in, and out again once it
	 * stopped stoppedFor seconds ago (negative while it plays). False once it has faded out.
	 */
	public static boolean sample(Emote playing, float seconds, float speed, float stoppedFor, EmotePose out) {
		float fadeOut = stoppedFor < 0f ? 1f : smooth(Math.max(0f, 1f - stoppedFor / FADE));
		if (fadeOut <= 0f) return false;
		playing.sample(playing.wrap(seconds * speed), out);
		out.weight = Math.min(smooth(Math.min(1f, Math.max(0f, seconds) / FADE)), fadeOut);
		return true;
	}

	private static float smooth(float t) {
		return t * t * (3f - 2f * t);
	}
}
