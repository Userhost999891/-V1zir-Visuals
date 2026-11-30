package dev.v1zir.visuals.render.model;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.cosmetic.Cosmetic;

/**
 * Reads every model the click GUI's library tabs and the cosmetics show (the characters, the model pets, bkclient's
 * cosmetics, and this mod's own cosmetics' meshes) on a quiet thread of its own soon after the game starts, so the
 * tabs open and the cards come in without the game stopping to read them. Only the files are read here; their
 * textures load as they are first drawn. Started once.
 */
public final class ModelWarmup {
	private static boolean started;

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

	private static void run() {
		long start = System.nanoTime();
		int loaded = 0;
		try {
			for (Characters.Entry entry : Characters.ALL) {
				ModelAsset asset = entry.asset();
				if (asset == null) continue;
				Characters.fit(asset);
				loaded++;
			}
			for (ModelPets.Entry entry : ModelPets.ALL) {
				ModelAsset asset = entry.asset();
				if (asset == null) continue;
				ModelPets.fit(asset);
				loaded++;
			}
			for (Wearable.Slot slot : Wearable.Slot.values()) {
				for (Wearable wearable : Wearables.of(slot)) {
					if (Wearables.asset(wearable) == null) continue;
					WearablesFeature.focus(wearable);
					loaded++;
				}
			}
			for (Cosmetic cosmetic : Cosmetic.values()) {
				cosmetic.mesh();
				loaded++;
			}
			V1zir.LOGGER.info("Read {} models in {} ms", loaded, (System.nanoTime() - start) / 1_000_000L);
		} catch (RuntimeException e) {
			// They load when first drawn instead.
			V1zir.LOGGER.warn("Model warm-up stopped", e);
		}
	}
}
