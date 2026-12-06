package dev.v1zir.visuals.render.model;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.cosmetic.Cosmetic;
import dev.v1zir.visuals.render.cosmetic.TextureCape;
import dev.v1zir.visuals.render.knife.KnifePreview;
import dev.v1zir.visuals.render.knife.KnifeType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Reads every model the click GUI's library tabs and the cosmetics show (the characters, the model pets, bkclient's
 * cosmetics, this mod's own cosmetics' meshes and the knives, with the knives' vertices as their previews upload them)
 * on a quiet thread of its own soon after the game starts, so the tabs open and the cards come in without the game
 * stopping to read them. Their textures (and the capes') are then loaded a few at a time on the client's ticks (tick),
 * once the game has finished loading, so they are all there when the tabs open. Started once.
 */
public final class ModelWarmup {
	private static boolean started;
	/** Textures to load on the client's ticks, a few a tick. */
	private static final Queue<Identifier> TEXTURES = new ConcurrentLinkedQueue<>();
	private static final int TEXTURES_PER_TICK = 4;

	private ModelWarmup() {
	}

	public static synchronized void start() {
		if (started) return;
		started = true;
		Thread thread = new Thread(ModelWarmup::run, "V1zir model warm-up");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		thread.start();
	}

	/**
	 * On the client's tick: loads a few of the textures waiting (render thread), once the game has finished loading
	 * its resources (not while it reloads them).
	 */
	public static void tick(MinecraftClient client) {
		if (TEXTURES.isEmpty() || client.getOverlay() != null) return;
		for (int i = 0; i < TEXTURES_PER_TICK; i++) {
			Identifier id = TEXTURES.poll();
			if (id == null) return;
			try {
				client.getTextureManager().getTexture(id);
			} catch (RuntimeException e) {
				V1zir.LOGGER.warn("Could not load the texture {}", id, e);
			}
		}
	}

	private static void run() {
		long start = System.nanoTime();
		int loaded = 0;
		try {
			for (Characters.Entry entry : Characters.ALL) {
				ModelAsset asset = entry.asset();
				if (asset == null) continue;
				Characters.fit(asset);
				TEXTURES.add(asset.texture);
				loaded++;
			}
			for (ModelPets.Entry entry : ModelPets.ALL) {
				ModelAsset asset = entry.asset();
				if (asset == null) continue;
				ModelPets.fit(asset);
				TEXTURES.add(asset.texture);
				loaded++;
			}
			for (Wearable.Slot slot : Wearable.Slot.values()) {
				for (Wearable wearable : Wearables.of(slot)) {
					if (Wearables.asset(wearable) == null) continue;
					WearablesFeature.focus(wearable);
					TEXTURES.add(wearable.texture());
					loaded++;
				}
			}
			for (TextureCape cape : TextureCape.BUILT_IN) TEXTURES.add(cape.texture());
			for (Cosmetic cosmetic : Cosmetic.values()) {
				cosmetic.mesh();
				loaded++;
			}
			long knivesStart = System.nanoTime();
			// Each knife's mesh, and its vertices as the Knives tab's previews upload them.
			for (KnifeType type : KnifeType.values()) KnifePreview.prepare(type);
			V1zir.LOGGER.info("Read {} models in {} ms, the knives' {} in {} ms", loaded, (knivesStart - start) / 1_000_000L,
				KnifeType.values().length, (System.nanoTime() - knivesStart) / 1_000_000L);
		} catch (RuntimeException e) {
			// They load when first drawn instead.
			V1zir.LOGGER.warn("Model warm-up stopped", e);
		}
	}
}
