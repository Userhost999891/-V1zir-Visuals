package dev.v1zir.visuals.render.model;

import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * One of bkclient's cosmetics worn on the player (Wearables): where it goes, its model, texture and animation, and
 * how it sits there.
 *
 * @param title      its name in the Cosmetics tab and settings (unique within its slot)
 * @param model      the path of its geometry under assets/v1zir
 * @param animation  the path of its animations, or null (wings without one beat by WingPose)
 * @param frames     frames stacked in its texture, top to bottom (1 for most)
 */
public record Wearable(String id, String title, Slot slot, Mount mount, String model, Identifier texture, @Nullable String animation,
					   float scale, float offsetX, float offsetY, float offsetZ, int frames) {

	/** The model's name for WingPose: wings with no animation of their own beat by it. */
	@Nullable
	public String procedural() {
		return slot == Slot.WINGS && animation == null ? model : null;
	}

	/** Where a cosmetic is worn; one of each at a time. */
	public enum Slot {
		HAT("Hats"),
		WINGS("Wings"),
		BACKPACK("Back"),
		EARS("Ears"),
		TAIL("Tails"),
		PAWS("Paws"),
		STOCKINGS("Stockings"),
		HEAD("Heads");

		public final String title;

		Slot(String title) {
			this.title = title;
		}
	}

	/**
	 * How it is placed: DEFAULT at its own place on the back (wings and backpacks), the others on a part of the body
	 * (HEAD on the head, LEGACY_HAT the old hats on the head, BODY on the body, PAWS on the hands and feet,
	 * STOCKINGS on the legs).
	 */
	public enum Mount {
		DEFAULT,
		LEGACY_HAT,
		HEAD,
		BODY,
		PAWS,
		STOCKINGS
	}
}
