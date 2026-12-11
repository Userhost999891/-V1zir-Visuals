package dev.v1zir.visuals.optimize;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;

import java.util.AbstractQueue;
import java.util.Iterator;
import java.util.Queue;

/**
 * Stands in for ChunkBuilder's upload queue. Vanilla drains the whole queue every frame, so a burst of
 * finished sections (joining, teleporting, flying fast) uploads in one long frame; here the render thread's
 * poll() stops handing out uploads once a frame has spent its budget, and the rest follow next frame.
 * Everything else (adding from the builder threads, size, clearing) goes straight to the original queue.
 */
public final class UploadPacer extends AbstractQueue<Runnable> {
	private static final long BUDGET_NANOS = 3_000_000L;
	/**
	 * Faster loading: while the world loads (its loading screen up, or the first seconds in it, while the ground is
	 * still filling in) a frame may spend four times as long on uploads, so the land shows sooner; nobody is playing
	 * yet, so a longer frame then costs nothing.
	 */
	private static final long LOADING_BUDGET_NANOS = 12_000_000L;
	private static final long LOADING_NANOS = 8_000_000_000L;
	private static Object world;
	private static long worldSince;

	private final Queue<Runnable> queue;
	private int frame = -1;
	private long deadline;

	public UploadPacer(Queue<Runnable> queue) {
		this.queue = queue;
	}

	@Override
	public Runnable poll() {
		if (Optimizations.uploads() && MinecraftClient.getInstance().isOnThread()) {
			long now = System.nanoTime();
			if (frame != Optimizations.frame()) {
				frame = Optimizations.frame();
				deadline = now + (loading(now) ? LOADING_BUDGET_NANOS : BUDGET_NANOS);
			} else if (now > deadline) {
				return null;
			}
		}
		return queue.poll();
	}

	/** The world is loading: its loading screen is up, or it came in the last few seconds. */
	private static boolean loading(long now) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world != world) {
			world = client.world;
			worldSince = now;
		}
		return client.currentScreen instanceof LevelLoadingScreen || world != null && now - worldSince < LOADING_NANOS;
	}

	@Override
	public boolean offer(Runnable task) {
		return queue.offer(task);
	}

	@Override
	public Runnable peek() {
		return queue.peek();
	}

	@Override
	public int size() {
		return queue.size();
	}

	@Override
	public boolean isEmpty() {
		return queue.isEmpty();
	}

	@Override
	public void clear() {
		queue.clear();
	}

	@Override
	public Iterator<Runnable> iterator() {
		return queue.iterator();
	}
}
