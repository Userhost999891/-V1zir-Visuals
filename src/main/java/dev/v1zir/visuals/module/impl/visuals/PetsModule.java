package dev.v1zir.visuals.module.impl.visuals;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.model.ModelPets;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.AxolotlEntity;
import net.minecraft.entity.passive.BatEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.FoxEntity;
import net.minecraft.entity.passive.FrogEntity;
import net.minecraft.entity.passive.PandaEntity;
import net.minecraft.entity.passive.ParrotEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.RabbitEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * A pet that keeps you company: a cat, dog, fox, parrot, rabbit, frog, axolotl, bee, panda, bat, chicken or turtle,
 * only on your screen (an entity of the client's own, which no server knows about). Walkers keep to your side, turn
 * the way they go and look up at you when they stop; a sitting cat or dog stays where it sat until you are a few
 * blocks off. The parrot circles you at head height with its wings beating; the bee and the bat circle a little lower,
 * bobbing up and down.
 * <p>
 * Adapted from bkclient's Pet (Copyright (c) 2026 bkclient, used under its licence, see THIRD_PARTY_NOTICES.md): the
 * animals and their variants, the following, the orbits and adding the pet to the entities a frame draws; rewritten
 * for this mod, with dog breeds, frog types, rabbit coats, babies, the pet keeping to the ground while you jump and
 * staying put while it sits.
 * <p>
 * The model pets (ModelPets: a big cat, a capybara, a guinea pig, a bamboo panda, a perch and a piggy) float at your
 * shoulder instead, drawn with your player.
 */
public final class PetsModule extends Module {
	/** The game's animals, which walk with you as entities of the client's own. */
	public static final String[] MOBS = {"Cat", "Dog", "Fox", "Parrot", "Rabbit", "Frog", "Axolotl", "Bee", "Panda", "Bat", "Chicken", "Turtle"};
	/** Every pet: the animals, then the model pets. */
	public static final String[] ANIMALS = Stream.concat(Stream.of(MOBS), ModelPets.ALL.stream().map(ModelPets.Entry::name)).toArray(String[]::new);
	private static final String[] CATS = {"Tabby", "Black", "Red", "Siamese", "British Shorthair", "Calico", "Persian", "Ragdoll", "White", "Jellie", "All Black"};
	private static final String[] CAT_IDS = {"tabby", "black", "red", "siamese", "british_shorthair", "calico", "persian", "ragdoll", "white", "jellie", "all_black"};
	private static final String[] DOGS = {"Pale", "Woods", "Ashen", "Black", "Chestnut", "Rusty", "Spotted", "Striped", "Snowy"};
	private static final String[] DOG_IDS = {"pale", "woods", "ashen", "black", "chestnut", "rusty", "spotted", "striped", "snowy"};
	private static final String[] FROGS = {"Temperate", "Warm", "Cold"};
	private static final String[] FROG_IDS = {"temperate", "warm", "cold"};
	// In the order of the game's own lists (ParrotEntity.Variant, AxolotlEntity.Variant, RabbitEntity.Variant without
	// the killer bunny, PandaEntity.Gene).
	private static final String[] PARROTS = {"Red", "Blue", "Green", "Cyan", "Gray"};
	private static final String[] AXOLOTLS = {"Pink", "Brown", "Gold", "Cyan", "Blue"};
	private static final String[] RABBITS = {"Brown", "White", "Black", "Splotched", "Gold", "Salt"};
	private static final String[] PANDAS = {"Normal", "Lazy", "Worried", "Playful", "Brown", "Weak", "Aggressive"};
	/** Further than this from its place the pet is put there at once (a teleport, a respawn, a fast fall). */
	private static final double LOST = 12.0;
	private static final BlockPos.Mutable GROUND = new BlockPos.Mutable();
	/** A sitting pet gets up and follows once you are this far from its place. */
	private static final double STAY = 5.0;
	/** It follows once this far from its place beside you, and stops this close to it (blocks). */
	private static final double FOLLOW_FROM = 1.3;
	private static final double FOLLOW_TO = 0.35;
	/** How far its head turns from its body (degrees), as far as a neck goes. */
	private static final float NECK = 55f;
	/** Ticks of waiting before it looks about, and before a cat or dog sits down (Sit when idle). */
	private static final int LOOK_ABOUT = 60;
	private static final int SIT_AFTER = 140;

	public final ModeSetting animal = add(new ModeSetting("Animal", "Cat", ANIMALS));
	public final ModeSetting cat = add(new ModeSetting("Cat breed", "Tabby", CATS).visibleIf(() -> animal.is("Cat")));
	public final ModeSetting dog = add(new ModeSetting("Dog breed", "Pale", DOGS).visibleIf(() -> animal.is("Dog")));
	public final ModeSetting fox = add(new ModeSetting("Fox type", "Red", "Red", "Snow").visibleIf(() -> animal.is("Fox")));
	public final ModeSetting parrot = add(new ModeSetting("Parrot color", "Red", PARROTS).visibleIf(() -> animal.is("Parrot")));
	public final ModeSetting rabbit = add(new ModeSetting("Rabbit coat", "Brown", RABBITS).visibleIf(() -> animal.is("Rabbit")));
	public final ModeSetting frog = add(new ModeSetting("Frog type", "Temperate", FROGS).visibleIf(() -> animal.is("Frog")));
	public final ModeSetting axolotl = add(new ModeSetting("Axolotl color", "Pink", AXOLOTLS).visibleIf(() -> animal.is("Axolotl")));
	public final ModeSetting panda = add(new ModeSetting("Panda gene", "Normal", PANDAS).visibleIf(() -> animal.is("Panda")));
	public final BoolSetting baby = add(new BoolSetting("Baby", false)
		.visibleIf(() -> modelPet() == null && !animal.is("Parrot") && !animal.is("Frog") && !animal.is("Bat")));
	public final BoolSetting sitting = add(new BoolSetting("Sitting", false).visibleIf(() -> animal.is("Cat") || animal.is("Dog")));
	public final BoolSetting sitWhenIdle = add(new BoolSetting("Sit when idle", true)
		.visibleIf(() -> (animal.is("Cat") || animal.is("Dog")) && !sitting.on()));
	/** Where the pet walks, from you: to the right (left below zero) and ahead (behind below zero). */
	public final NumberSetting side = add(new NumberSetting("Side", 1.1, -3.0, 3.0, 0.1).suffix(" m"));
	public final NumberSetting ahead = add(new NumberSetting("Ahead", 0.4, -3.0, 3.0, 0.1).suffix(" m").visibleIf(() -> modelPet() == null));

	private LivingEntity pet;
	private ClientWorld world;
	/** The animal (and whether a baby) the pet was made as; another choice makes a new one. */
	private String madeAs = "";
	/** The variant settings last applied, packed. */
	private int variantsApplied = -1;
	private double angle;
	private double phase;
	/** A walker's own horizontal speed (blocks per tick), whether it is following, and since when it waits. */
	private double vx;
	private double vz;
	private boolean following;
	/** How fast it falls off a ledge (blocks per tick). */
	private double fall;
	private int idleTicks;

	public PetsModule() {
		super("Pets", "A pet that follows you around", Category.PETS);
	}

	@Override
	protected void onDisable() {
		pet = null;
		world = null;
	}

	/** The model pet chosen, or null for one of the game's animals. */
	@Nullable
	public ModelPets.Entry modelPet() {
		return ModelPets.byName(animal.get());
	}

	@Override
	public void onTick() {
		ClientPlayerEntity player = mc.player;
		// A model pet is drawn with the player (ModelPets): no entity of its own.
		if (player == null || mc.world == null || modelPet() != null) {
			pet = null;
			madeAs = "";
			return;
		}
		String as = animal.get() + (baby.on() ? " baby" : "");
		if (pet == null || world != mc.world || !as.equals(madeAs)) {
			madeAs = as;
			spawn(player);
			if (pet == null) return;
		}
		// Last tick's place and turn, for drawing in between.
		pet.resetPosition();
		pet.lastBodyYaw = pet.bodyYaw;
		pet.lastHeadYaw = pet.headYaw;
		pet.age++;
		if (animal.is("Parrot")) fly(player, true);
		else if (animal.is("Bee") || animal.is("Bat")) fly(player, false);
		else walk(player);
		applyVariants();
	}

	/** Adds the pet to the entities drawn this frame (WorldRendererMixin), as vanilla adds the world's own. */
	public void addTo(List<EntityRenderState> states, float tickDelta) {
		if (pet == null || world == null || world != mc.world) return;
		states.add(mc.getEntityRenderDispatcher().getAndUpdateRenderState(pet, tickDelta));
	}

	/**
	 * One of the game's animals as the Pets tab shows it: an entity of the client's own in the current world, its breed
	 * or colour as chosen; null without a world or for a model pet.
	 */
	@Nullable
	public LivingEntity preview(String name) {
		if (mc.world == null || ModelPets.byName(name) != null) return null;
		Entity made = type(name).create(mc.world, SpawnReason.COMMAND);
		if (!(made instanceof LivingEntity living)) return null;
		if (living instanceof TameableEntity tame) tame.setTamed(true, false);
		if (living instanceof BatEntity bat) bat.setRoosting(false);
		dress(living);
		return living;
	}

	private void spawn(ClientPlayerEntity player) {
		Entity made = type(animal.get()).create(mc.world, SpawnReason.COMMAND);
		if (!(made instanceof LivingEntity living)) {
			pet = null;
			return;
		}
		pet = living;
		world = mc.world;
		variantsApplied = -1;
		angle = Math.toRadians(player.getYaw() + 90.0);
		vx = 0.0;
		vz = 0.0;
		fall = 0.0;
		following = false;
		idleTicks = 0;
		// Its steps make no sound of their own: only you see it.
		pet.setSilent(true);
		if (pet instanceof TameableEntity tame) tame.setTamed(true, false);
		if (pet instanceof PassiveEntity young && baby.on() && !animal.is("Frog")) young.setBaby(true);
		if (pet instanceof BatEntity bat) bat.setRoosting(false);
		double[] spot = spot(player);
		place(spot[0], player.getY(), spot[1]);
		float yaw = player.getYaw() + 180f;
		pet.setBodyYaw(yaw);
		pet.setYaw(yaw);
		pet.setHeadYaw(yaw);
		applyVariants();
	}

	private static EntityType<?> type(String name) {
		return switch (name) {
			case "Dog" -> EntityType.WOLF;
			case "Fox" -> EntityType.FOX;
			case "Parrot" -> EntityType.PARROT;
			case "Rabbit" -> EntityType.RABBIT;
			case "Frog" -> EntityType.FROG;
			case "Axolotl" -> EntityType.AXOLOTL;
			case "Bee" -> EntityType.BEE;
			case "Panda" -> EntityType.PANDA;
			case "Bat" -> EntityType.BAT;
			case "Chicken" -> EntityType.CHICKEN;
			case "Turtle" -> EntityType.TURTLE;
			default -> EntityType.CAT;
		};
	}

	/** The pet's place beside the player (x, z), turned with the player. */
	private double[] spot(ClientPlayerEntity player) {
		double yaw = Math.toRadians(player.getYaw());
		double side = this.side.f();
		double ahead = this.ahead.f();
		// Facing yaw, ahead is (-sin, cos) and the right hand side (-cos, -sin).
		double x = player.getX() - Math.cos(yaw) * side - Math.sin(yaw) * ahead;
		double z = player.getZ() - Math.sin(yaw) * side + Math.cos(yaw) * ahead;
		return new double[]{x, z};
	}

	/** Puts the pet somewhere at once, with nothing to draw in between. */
	private void place(double x, double y, double z) {
		pet.setPos(x, y, z);
		pet.resetPosition();
	}

	/**
	 * Walkers, as an animal walks: it sets off once it has fallen a little behind its place beside you and slows to a
	 * stop near it, speeding up and slowing down rather than gliding; it walks on the ground under it (the game's own
	 * collisions: it steps up slabs, hops up a block, falls off a ledge). Its body turns the way it goes; its head turns
	 * no further than a neck would from the body, looks ahead while it walks and up at your face while it waits, and
	 * after a while of waiting it looks about and a cat or dog sits down, getting up again when you walk off.
	 */
	private void walk(ClientPlayerEntity player) {
		double[] spot = spot(player);
		double x = pet.getX();
		double z = pet.getZ();
		double dx = spot[0] - x;
		double dz = spot[1] - z;
		double away = Math.hypot(dx, dz);
		// Far off, or left on another level (you climbed or dropped and stand there now): it is put beside you at once.
		// While you fly it waits on the ground below.
		boolean otherLevel = (player.isOnGround() || player.isTouchingWater()) && Math.abs(player.getY() - pet.getY()) > 4.0;
		if (away > LOST || otherLevel) {
			place(spot[0], player.getY(), spot[1]);
			vx = 0.0;
			vz = 0.0;
			following = false;
			return;
		}
		boolean tame = pet instanceof TameableEntity;
		double fromPlayer = Math.hypot(player.getX() - x, player.getZ() - z);
		// Fallen behind: it follows; close to its place again: it stops.
		if (away > FOLLOW_FROM) following = true;
		else if (away < FOLLOW_TO) following = false;
		if (following || fromPlayer > STAY) idleTicks = 0;
		else idleTicks++;
		boolean sit = tame && fromPlayer < STAY && (sitting.on() || sitWhenIdle.on() && idleTicks > SIT_AFTER);
		if (sit) following = false;
		// Walking pace, a trot when it is far behind; easing to a stop as it arrives.
		double pace = !following ? 0.0 : Math.min(away > 4.0 ? 0.3 : 0.2, away * 0.22);
		double tvx = away > 1.0e-4 ? dx / away * pace : 0.0;
		double tvz = away > 1.0e-4 ? dz / away * pace : 0.0;
		vx += (tvx - vx) * 0.3;
		vz += (tvz - vz) * 0.3;
		// On the ground under it: up a step or a block (a hop), not through a wall; down off a ledge, falling.
		double y = pet.getY();
		double nx = x + vx;
		double nz = z + vz;
		double ground = groundAt(nx, nz, Math.max(y, player.getY()));
		if (ground - y > 1.25) {
			// A wall: it stays and waits for you to come round (or is put beside you once it is far behind).
			nx = x;
			nz = z;
			vx = 0.0;
			vz = 0.0;
			ground = groundAt(x, z, y);
		}
		double ny;
		if (ground >= y) {
			ny = ground - y > 0.6 ? y + Math.min(ground - y, 0.35) : ground;
			fall = 0.0;
		} else {
			fall = Math.min(fall + 0.08, 1.0);
			ny = Math.max(ground, y - fall);
		}
		pet.setPos(nx, ny, nz);
		pet.setOnGround(ny <= ground + 1.0e-3);
		double mx = nx - x;
		double mz = nz - z;
		double moved = Math.hypot(mx, mz);
		pet.limbAnimator.updateLimbs((float) Math.min(1.0, moved * 4.0), 0.4f, 1f);
		boolean moving = moved > 0.02;
		// The body turns the way it goes; standing, it keeps its heading unless the head would have to turn too far.
		float bodyYaw = pet.bodyYaw;
		if (moving) bodyYaw = MathHelper.lerpAngleDegrees(0.3f, bodyYaw, yawTowards(mx, mz));
		float toPlayer = yawTowards(player.getX() - pet.getX(), player.getZ() - pet.getZ());
		float look;
		if (moving) {
			look = bodyYaw;
		} else if (idleTicks > LOOK_ABOUT && (idleTicks / 50) % 3 == 2) {
			// Now and then, waiting, it looks about.
			look = bodyYaw + (float) Math.sin(idleTicks * 0.04 + pet.getId()) * 50f;
		} else {
			look = toPlayer;
		}
		float turn = MathHelper.wrapDegrees(look - bodyYaw);
		if (Math.abs(turn) > NECK) bodyYaw = MathHelper.lerpAngleDegrees(0.12f, bodyYaw, look - Math.signum(turn) * NECK);
		float head = bodyYaw + MathHelper.clamp(MathHelper.wrapDegrees(look - bodyYaw), -NECK, NECK);
		pet.setBodyYaw(bodyYaw);
		pet.setYaw(bodyYaw);
		pet.setHeadYaw(MathHelper.lerpAngleDegrees(0.3f, pet.headYaw, head));
		// Up at your face while it looks at you, level while it walks.
		float pitch = 0f;
		if (!moving && look == toPlayer) {
			double rise = player.getEyeY() - pet.getEyeY();
			pitch = MathHelper.clamp((float) -Math.toDegrees(Math.atan2(rise, Math.max(0.5, fromPlayer))), -40f, 25f);
		}
		pet.setPitch(MathHelper.lerp(0.25f, pet.getPitch(), pitch));
		if (pet instanceof TameableEntity pal) {
			pal.setSitting(sit);
			pal.setInSittingPose(sit);
			pet.setPose(sit ? EntityPose.SITTING : EntityPose.STANDING);
		}
	}

	/** Flyers: round the player, the parrot at head height and wider, the bee and the bat lower, bobbing. */
	private void fly(ClientPlayerEntity player, boolean bird) {
		angle += bird ? 0.05 : 0.035;
		phase += bird ? 0.08 : 0.07;
		double radius = bird ? 1.6 + Math.sin(angle * 0.3) * 0.3 : 1.5;
		double height = bird ? player.getStandingEyeHeight() + 0.4 + Math.sin(phase) * 0.25 : 1.3 + Math.sin(phase) * 0.2;
		double tx = player.getX() + Math.cos(angle) * radius;
		double ty = player.getY() + height;
		double tz = player.getZ() + Math.sin(angle) * radius;
		double x = pet.getX();
		double y = pet.getY();
		double z = pet.getZ();
		if (Math.abs(tx - x) + Math.abs(ty - y) + Math.abs(tz - z) > LOST) {
			place(tx, ty, tz);
			return;
		}
		double k = bird ? 0.3 : 0.25;
		pet.setPos(MathHelper.lerp(k, x, tx), MathHelper.lerp(k, y, ty), MathHelper.lerp(k, z, tz));
		pet.setOnGround(false);
		pet.setPitch(0f);
		// Going round, it faces along its circle.
		float yaw = MathHelper.lerpAngleDegrees(0.25f, pet.bodyYaw, (float) Math.toDegrees(angle));
		pet.setBodyYaw(yaw);
		pet.setYaw(yaw);
		pet.setHeadYaw(yaw);
		pet.limbAnimator.updateLimbs(1f, 0.5f, 1f);
		if (pet instanceof ParrotEntity flapping) {
			flapping.lastFlapProgress = flapping.flapProgress;
			flapping.lastMaxWingDeviation = flapping.maxWingDeviation;
			flapping.flapProgress += 1f;
			flapping.maxWingDeviation = 1f;
		}
		if (pet instanceof BatEntity bat) {
			bat.setRoosting(false);
			bat.roostingAnimationState.stop();
			bat.flyingAnimationState.startIfNotRunning(bat.age);
		}
	}

	/**
	 * The top of what a walker stands on at (x, z): the highest block with a collision from a block above fromY down
	 * to a few below (the world's bottom of that column if there is none that near).
	 */
	private double groundAt(double x, double z, double fromY) {
		int bx = MathHelper.floor(x);
		int bz = MathHelper.floor(z);
		int top = MathHelper.floor(fromY + 1.3);
		for (int by = top; by >= top - 8; by--) {
			GROUND.set(bx, by, bz);
			VoxelShape shape = mc.world.getBlockState(GROUND).getCollisionShape(mc.world, GROUND);
			if (!shape.isEmpty()) return by + shape.getMax(Direction.Axis.Y);
		}
		return fromY - 8.0;
	}

	/** The yaw (degrees) of something facing along (dx, dz). */
	private static float yawTowards(double dx, double dz) {
		return (float) Math.toDegrees(Math.atan2(-dx, dz));
	}

	/** The breed, colour or gene chosen, set again only when a choice changes. */
	private void applyVariants() {
		int chosen = variants();
		if (chosen == variantsApplied || pet == null || mc.world == null) return;
		variantsApplied = chosen;
		dress(pet);
	}

	/** The variant settings, packed: they change when this does. */
	public int variants() {
		return cat.index() | dog.index() << 4 | fox.index() << 8 | parrot.index() << 10 | rabbit.index() << 13
			| frog.index() << 16 | axolotl.index() << 18 | panda.index() << 21;
	}

	/** Gives an animal the breed, colour or gene chosen for its kind. */
	public void dress(LivingEntity pet) {
		if (mc.world == null) return;
		if (pet instanceof CatEntity) {
			entry(RegistryKeys.CAT_VARIANT, CAT_IDS[Math.min(cat.index(), CAT_IDS.length - 1)])
				.ifPresent(v -> pet.setComponent(DataComponentTypes.CAT_VARIANT, v));
		} else if (pet instanceof WolfEntity) {
			entry(RegistryKeys.WOLF_VARIANT, DOG_IDS[Math.min(dog.index(), DOG_IDS.length - 1)])
				.ifPresent(v -> pet.setComponent(DataComponentTypes.WOLF_VARIANT, v));
		} else if (pet instanceof FrogEntity) {
			entry(RegistryKeys.FROG_VARIANT, FROG_IDS[Math.min(frog.index(), FROG_IDS.length - 1)])
				.ifPresent(v -> pet.setComponent(DataComponentTypes.FROG_VARIANT, v));
		} else if (pet instanceof FoxEntity) {
			pet.setComponent(DataComponentTypes.FOX_VARIANT, pick(FoxEntity.Variant.values(), fox.index()));
		} else if (pet instanceof ParrotEntity) {
			pet.setComponent(DataComponentTypes.PARROT_VARIANT, pick(ParrotEntity.Variant.values(), parrot.index()));
		} else if (pet instanceof AxolotlEntity) {
			pet.setComponent(DataComponentTypes.AXOLOTL_VARIANT, pick(AxolotlEntity.Variant.values(), axolotl.index()));
		} else if (pet instanceof RabbitEntity) {
			pet.setComponent(DataComponentTypes.RABBIT_VARIANT, pick(RabbitEntity.Variant.values(), rabbit.index()));
		} else if (pet instanceof PandaEntity bear) {
			PandaEntity.Gene gene = pick(PandaEntity.Gene.values(), panda.index());
			bear.setMainGene(gene);
			bear.setHiddenGene(gene);
		}
	}

	private static <T> T pick(T[] values, int index) {
		return values[Math.max(0, Math.min(index, values.length - 1))];
	}

	/** A vanilla variant from the world's registries (cat breeds, dog breeds and frog types are data-driven). */
	private <T> Optional<RegistryEntry.Reference<T>> entry(RegistryKey<? extends Registry<T>> key, String id) {
		return mc.world.getRegistryManager().getOrThrow(key).getOptional(RegistryKey.of(key, Identifier.ofVanilla(id)));
	}
}
