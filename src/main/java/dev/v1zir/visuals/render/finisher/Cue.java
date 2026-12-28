package dev.v1zir.visuals.render.finisher;

import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

/**
 * What the finishers are heard with: Minecraft's own sounds and nothing else, so a scene sounds like the game it plays
 * in, and like the player's resource pack. A cue is one of them or a few at once: a bat on a body is a blow on a wooden
 * door, a drum and a hit. Their volumes are balanced against each other: at 1 a cue is as loud as it should be.
 */
public enum Cue {
	/** Something swung, or somebody dropping in. */
	WHOOSH(of(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7f, 0.9f)),
	/** A bat on a body. */
	BAT(of(SoundEvents.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, 0.5f, 1.05f), of(SoundEvents.ITEM_SPEAR_WOOD_HIT, 0.7f, 0.9f), of(SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM, 0.6f, 0.8f)),
	/** The blow that sends it flying. */
	HOME_RUN(of(SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY, 1f, 1f), of(SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1f, 0.9f)),
	/** A character landing on its feet; the ground gives a moment after the sound begins. */
	STOMP(0.12f, of(SoundEvents.ITEM_MACE_SMASH_GROUND, 0.55f, 1.1f)),
	/** A character leaping out of sight. */
	LEAP(of(SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST, 0.7f, 0.9f)),
	/** Strength gathered for a blow; loudest at the end. */
	WINDUP(0.37f, of(SoundEvents.ENTITY_BREEZE_CHARGE, 1f, 1f)),

	/** Parts of a body coming down. */
	THUD(of(SoundEvents.ENTITY_PLAYER_SMALL_FALL, 1f, 0.9f)),
	/** A limb torn off. */
	SNAP(of(SoundEvents.BLOCK_BONE_BLOCK_BREAK, 1f, 0.95f)),
	/** A body bursting. */
	BURST(of(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1f, 1f), of(SoundEvents.ENTITY_ITEM_BREAK, 0.45f, 0.8f)),
	BOOM(of(SoundEvents.ENTITY_GENERIC_EXPLODE, 1f, 0.85f), of(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.7f, 0.7f)),
	/** A smaller explosion. */
	BLAST(of(SoundEvents.ENTITY_GENERIC_EXPLODE, 0.7f, 1.25f), of(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.5f, 0.9f)),
	/** Somebody appearing or going in a puff of smoke. */
	POOF(of(SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, 0.8f, 1f)),

	/** A body lifted off the ground. */
	LIFT(of(SoundEvents.BLOCK_BEACON_POWER_SELECT, 1f, 1f)),
	/** A gate of light opening. */
	GATE(of(SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, 1f, 1f)),
	SHOT(of(SoundEvents.ITEM_CROSSBOW_SHOOT, 1f, 1.1f), of(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.8f, 1.2f)),
	/** All the gates gathering light; loudest at the end. */
	CHARGE(1.45f, of(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, 0.65f, 1f)),

	GUN(of(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 1f, 1.45f), of(SoundEvents.BLOCK_NOTE_BLOCK_SNARE, 0.8f, 0.7f), of(SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM, 0.4f, 1.2f)),
	/** The smoke blown off a barrel. */
	BLOW(of(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.5f, 1.5f)),

	/** Held: a propeller plane, that is a very large and very cross bee. */
	PLANE(of(SoundEvents.ENTITY_BEE_LOOP_AGGRESSIVE, 1f, 0.6f)),
	/** A bomb falling. */
	WHISTLE(of(SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1f)),

	/** The shark, glad to be off. */
	SHARK(of(SoundEvents.ENTITY_DOLPHIN_PLAY, 1f, 0.9f)),
	/** A body kicked over the horizon, and the star it leaves there. */
	FLY(of(SoundEvents.ITEM_TRIDENT_RIPTIDE_3, 0.6f, 1.1f), of(SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 0.8f)),
	TWINKLE(of(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.45f, 1.7f), of(SoundEvents.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.6f), of(SoundEvents.BLOCK_NOTE_BLOCK_BELL, 1f, 2f)),

	/** A blade drawn, a cut, and the blade put away. */
	DRAW(of(SoundEvents.ITEM_TRIDENT_THROW, 0.8f, 1.3f), of(SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1f, 1.3f)),
	SLASH(of(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.25f), of(SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.6f, 1f)),
	SHEATH(of(SoundEvents.ITEM_LODESTONE_COMPASS_LOCK, 1f, 1.1f), of(SoundEvents.ITEM_TRIDENT_HIT_GROUND, 0.7f, 1.5f)),

	/** The black hole opening; held, its hum; it swallowing something, and shutting. */
	OPEN(of(SoundEvents.BLOCK_TRIAL_SPAWNER_OMINOUS_ACTIVATE, 0.7f, 0.8f)),
	HOLE(of(SoundEvents.BLOCK_PORTAL_AMBIENT, 0.55f, 1f)),
	GULP(of(SoundEvents.ENTITY_ITEM_PICKUP, 0.9f, 0.7f)),
	IMPLODE(of(SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1f, 1.1f)),

	/** A storm cloud gathering, and its lightning. */
	RUMBLE(of(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST_FAR, 1f, 0.5f)),
	STRIKE(of(SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 1f, 0.75f), of(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.5f, 0.9f)),
	THUNDER(of(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.9f)),
	/** Sparks running over a body. */
	CRACKLE(of(SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.5f, 1.2f)),
	/** A burnt body falling to ash, and the ash coming down. */
	CRUMBLE(of(SoundEvents.ENTITY_SKELETON_DEATH, 0.5f, 0.8f), of(SoundEvents.BLOCK_GRAVEL_BREAK, 1f, 0.8f)),
	ASH(of(SoundEvents.BLOCK_GRAVEL_STEP, 1f, 0.9f)),

	/** Ice growing, cracking, breaking, and its pieces coming down. */
	FROST(of(SoundEvents.ENTITY_PLAYER_HURT_FREEZE, 1f, 0.8f)),
	CRACK(of(SoundEvents.ENTITY_TURTLE_EGG_CRACK, 1f, 0.9f), of(SoundEvents.BLOCK_GLASS_BREAK, 0.35f, 0.7f)),
	SHATTER(of(SoundEvents.BLOCK_GLASS_BREAK, 1f, 0.8f), of(SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 1f, 1f), of(SoundEvents.ENTITY_PLAYER_HURT_FREEZE, 0.6f, 1f)),
	CLINK(of(SoundEvents.BLOCK_AMETHYST_CLUSTER_STEP, 1f, 1.1f), of(SoundEvents.BLOCK_AMETHYST_BLOCK_PLACE, 0.6f, 1.3f)),

	/** The end felt coming, and a body running off as dust, handful by handful, on the wind. */
	DOOM(of(SoundEvents.ENTITY_ILLUSIONER_PREPARE_BLINDNESS, 1f, 0.9f)),
	DUST(of(SoundEvents.BLOCK_SUSPICIOUS_SAND_BREAK, 0.8f, 0.9f)),
	WIND(of(SoundEvents.ENTITY_BREEZE_IDLE_AIR, 1f, 0.75f)),

	/** Switched off; the wave that runs out from it is loudest 0.4 seconds in. */
	SWITCH_OFF(0.38f, of(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 0.7f, 1f), of(SoundEvents.BLOCK_BEACON_DEACTIVATE, 1f, 1.1f));

	/** One of the game's sounds in a cue. */
	record Layer(SoundEvent sound, float volume, float pitch) {
	}

	final Layer[] layers;
	/** How long after its start it is at its loudest, in seconds, for the ones that swell (else 0). */
	final float peak;

	Cue(Layer... layers) {
		this(0f, layers);
	}

	Cue(float peak, Layer... layers) {
		this.peak = peak;
		this.layers = layers;
	}

	private static Layer of(SoundEvent sound, float volume, float pitch) {
		return new Layer(sound, volume, pitch);
	}

	private static Layer of(RegistryEntry<SoundEvent> sound, float volume, float pitch) {
		return new Layer(sound.value(), volume, pitch);
	}
}
