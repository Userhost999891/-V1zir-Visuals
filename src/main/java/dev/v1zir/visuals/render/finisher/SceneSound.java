package dev.v1zir.visuals.render.finisher;

import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;

/** One of the game's sounds as a finisher plays it: heard from farther off than most, and no louder for that. */
class SceneSound extends AbstractSoundInstance {
	/** How far it is heard, in blocks (the game's own mostly 16). */
	private static final int REACH = 48;

	SceneSound(SoundEvent event, double x, double y, double z, float volume, float pitch) {
		super(event, SoundCategory.PLAYERS, SoundInstance.createRandom());
		this.x = x;
		this.y = y;
		this.z = z;
		this.volume = volume;
		this.pitch = pitch;
	}

	@Override
	public WeightedSoundSet getSoundSet(SoundManager manager) {
		WeightedSoundSet set = super.getSoundSet(manager);
		if (set != null && sound != null && sound != SoundManager.MISSING_SOUND && sound != SoundManager.INTENTIONALLY_EMPTY_SOUND && sound.getAttenuation() < REACH) {
			sound = new Sound(sound.getIdentifier(), sound.getVolume(), sound.getPitch(), sound.getWeight(), sound.getRegistrationType(), sound.isStreamed(), sound.isPreloaded(), REACH);
		}
		return set;
	}

	/** One that goes on, and moves and changes with what makes it, until nothing moves it any more: its scene is over. */
	static final class Held extends SceneSound implements TickableSoundInstance {
		/** Game ticks after which one that is no longer moved falls silent. */
		private static final int FORGOTTEN = 10;

		private final Cue.Layer layer;
		private int still;

		Held(Cue.Layer layer, double x, double y, double z) {
			super(layer.sound(), x, y, z, 0f, layer.pitch());
			this.layer = layer;
			repeat = true;
		}

		void move(double x, double y, double z, float volume, float pitch) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.volume = volume * layer.volume();
			this.pitch = pitch * layer.pitch();
			still = 0;
		}

		@Override
		public boolean shouldAlwaysPlay() {
			return true;
		}

		@Override
		public boolean isDone() {
			return still > FORGOTTEN;
		}

		@Override
		public void tick() {
			still++;
		}
	}
}
