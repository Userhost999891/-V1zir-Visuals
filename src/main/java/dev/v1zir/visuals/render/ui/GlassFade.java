package dev.v1zir.visuals.render.ui;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;

/**
 * Hover and focus of the Glass style's liquid glass widgets (Render2D.reglass), eased as LiquidGlassMC eases them: each
 * towards where it is going over 0.12 (hover) and 0.18 (focus) seconds. A widget is known by its box, so the game's
 * widgets need no state of their own; boxes not drawn for a second are forgotten (a menu opened again starts unlit).
 */
public final class GlassFade {
	private static final float HOVER_TAU = 0.12f;
	private static final float FOCUS_TAU = 0.18f;
	private static final long FORGET_NANOS = 1_000_000_000L;
	private static final Long2ObjectOpenHashMap<State> STATES = new Long2ObjectOpenHashMap<>();
	private static long pruned;

	private GlassFade() {
	}

	/** The key of a box (GUI coordinates, to the pixel). */
	public static long key(float x, float y, float w, float h) {
		return ((long) (Math.round(x) & 0xFFFF) << 48) | ((long) (Math.round(y) & 0xFFFF) << 32) | ((long) (Math.round(w) & 0xFFFF) << 16)
			| (Math.round(h) & 0xFFFFL);
	}

	/** Eases the widget with this key towards hovered and focused; its state, read right away (it is reused). */
	public static State ease(long key, boolean hovered, boolean focused) {
		long now = System.nanoTime();
		if (now - pruned > FORGET_NANOS) prune(now);
		State state = STATES.get(key);
		if (state == null) {
			state = new State();
			state.seen = now;
			STATES.put(key, state);
		}
		float dt = Math.min(0.25f, Math.max(0f, (now - state.seen) / 1e9f));
		state.seen = now;
		state.hover += ((hovered ? 1f : 0f) - state.hover) * (1f - (float) Math.exp(-dt / HOVER_TAU));
		state.focus += ((focused ? 1f : 0f) - state.focus) * (1f - (float) Math.exp(-dt / FOCUS_TAU));
		return state;
	}

	private static void prune(long now) {
		pruned = now;
		for (ObjectIterator<Long2ObjectMap.Entry<State>> it = STATES.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
			if (now - it.next().getValue().seen > FORGET_NANOS) it.remove();
		}
	}

	/** One widget's eased hover and focus (0 to 1). */
	public static final class State {
		public float hover;
		public float focus;
		private long seen;
	}
}
