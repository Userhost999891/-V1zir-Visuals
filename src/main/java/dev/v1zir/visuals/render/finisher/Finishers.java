package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * The finishers that play in the world. Their bodies are taken as the frame collects its entities, their models go
 * into the queue with the world's entities (so they are lit, shaded and hidden as those are), and their lights are
 * drawn with the other effects of the world.
 */
public final class Finishers {
	private static final int MOST = 6;
	private static final List<Finisher> PLAYING = new ArrayList<>();
	private static int frame = -1;
	private static long before;

	private Finishers() {
	}

	public static void play(Finisher finisher) {
		while (PLAYING.size() >= MOST) PLAYING.removeFirst();
		PLAYING.add(finisher);
	}

	public static void clear() {
		PLAYING.clear();
	}

	/** How many are playing. */
	public static int count() {
		return PLAYING.size();
	}

	/** How far the one that began last has come, in seconds (0 when none is playing). */
	public static float seconds() {
		return PLAYING.isEmpty() ? 0f : PLAYING.getLast().time;
	}

	public static boolean playing(Entity victim) {
		for (Finisher finisher : PLAYING) if (finisher.victim == victim) return true;
		return false;
	}

	/** Whether the game's own body of this entity is off the stage. */
	public static boolean hides(Entity entity) {
		for (int i = 0; i < PLAYING.size(); i++) if (PLAYING.get(i).victim == entity && PLAYING.get(i).hides()) return true;
		return false;
	}

	/** Before the frame collects its entities (WorldRendererMixin): the scenes move on, new ones take their body. */
	public static void prepare(float tickDelta) {
		long now = System.nanoTime();
		float dt = Math.min((now - before) / 1.0e9f, 0.1f);
		before = now;
		if (PLAYING.isEmpty()) return;
		MinecraftClient mc = V1zir.mc();
		if (mc.world == null) {
			PLAYING.clear();
			return;
		}
		if (mc.isPaused()) dt = 0f;
		if (frame == WorldEffectRenderer.frame()) return;
		frame = WorldEffectRenderer.frame();
		for (int i = PLAYING.size() - 1; i >= 0; i--) {
			Finisher finisher = PLAYING.get(i);
			finisher.prepare(tickDelta);
			finisher.run(dt);
			if (finisher.over()) PLAYING.remove(i);
		}
	}

	/** With the frame's entities (WorldRendererMixin). */
	public static void models(MatrixStack matrices, OrderedRenderCommandQueue queue, Vec3d camera) {
		for (int i = 0; i < PLAYING.size(); i++) PLAYING.get(i).models(matrices, queue, camera.x, camera.y, camera.z);
	}

	/** With the effects of the world (KillEffectsModule). */
	public static void lights() {
		for (int i = 0; i < PLAYING.size(); i++) {
			Finisher finisher = PLAYING.get(i);
			finisher.lights();
			finisher.fx.draw(finisher.time);
		}
	}
}
