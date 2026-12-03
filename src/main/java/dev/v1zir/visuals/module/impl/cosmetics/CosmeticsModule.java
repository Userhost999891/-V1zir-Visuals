package dev.v1zir.visuals.module.impl.cosmetics;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.cosmetic.CapeChain;
import dev.v1zir.visuals.render.cosmetic.Cosmetic;
import dev.v1zir.visuals.render.cosmetic.CosmeticsFeature;
import dev.v1zir.visuals.render.cosmetic.CustomCapes;
import dev.v1zir.visuals.render.cosmetic.TextureCape;
import dev.v1zir.visuals.render.model.Wearable;
import dev.v1zir.visuals.render.model.Wearables;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Cosmetics: what your player wears, drawn client side (others see nothing; you can also show your choice on other
 * players): bkclient's hats, wings, backpacks, ears, tails, paws, stockings and animal heads (Wearables), capes that
 * are a picture (bkclient's, and your own pictures and GIFs: TextureCape, CustomCapes), and this mod's own hats and wings. One item per
 * slot; a hat, wings or cape setting holds either kind. The Cosmetics tab of the click GUI is this module's page.
 */
public final class CosmeticsModule extends Module {
	public final ModeSetting hat = add(new ModeSetting("Hat", Cosmetic.NONE, titles(Cosmetic.Slot.HAT, Wearable.Slot.HAT)));
	public final ModeSetting wings = add(new ModeSetting("Wings", Cosmetic.NONE, titles(Cosmetic.Slot.WINGS, Wearable.Slot.WINGS)));
	/** A picture cape: bkclient's, or one of your own (config/v1zir/capes), which stays chosen while it loads. */
	public final ModeSetting cape = add(new ModeSetting("Cape", Cosmetic.NONE, capes()) {
		@Override
		public void set(String value) {
			if (value != null && !value.isBlank() && !modes().contains(value)) {
				List<String> more = new ArrayList<>(modes());
				more.add(value);
				setModes(more);
			}
			super.set(value);
		}
	});
	/** How heavy a picture cape hangs (bkclient's Gravity): heavier settles sooner and waves less. */
	public final NumberSetting capeGravity = add(new NumberSetting("Cape gravity", CapeChain.WEIGHT, 2.0, 10.0, 0.5));
	public final ModeSetting back = add(new ModeSetting("Back", Cosmetic.NONE, titles(null, Wearable.Slot.BACKPACK)));
	public final ModeSetting ears = add(new ModeSetting("Ears", Cosmetic.NONE, titles(null, Wearable.Slot.EARS)));
	public final ModeSetting tail = add(new ModeSetting("Tail", Cosmetic.NONE, titles(null, Wearable.Slot.TAIL)));
	public final ModeSetting paws = add(new ModeSetting("Paws", Cosmetic.NONE, titles(null, Wearable.Slot.PAWS)));
	public final ModeSetting stockings = add(new ModeSetting("Stockings", Cosmetic.NONE, titles(null, Wearable.Slot.STOCKINGS)));
	public final ModeSetting head = add(new ModeSetting("Head", Cosmetic.NONE, titles(null, Wearable.Slot.HEAD)));
	public final BoolSetting others = add(new BoolSetting("Other players", false));
	/** Hats, animal heads and ears give way to a helmet. */
	public final BoolSetting hideUnderHelmet = add(new BoolSetting("Hide hat under helmet", true));

	// The selection as items, resolved again only when a setting's text changes.
	private final String[] resolvedFor = new String[Cosmetic.Slot.values().length];
	private final Cosmetic[] resolved = new Cosmetic[Cosmetic.Slot.values().length];
	private final String[] wornFor = new String[Wearable.Slot.values().length];
	private final Wearable[] worn = new Wearable[Wearable.Slot.values().length];
	private String capeFor;
	private TextureCape textureCape;
	private int capeVersion = -1;

	public CosmeticsModule() {
		super("Cosmetics", "Hats, wings, capes and more on your player", Category.COSMETICS);
		// The capes wave with the game's ticks (CapeChain), as bkclient's do.
		ClientTickEvents.END_CLIENT_TICK.register(CosmeticsFeature::tick);
	}

	/** "None", bkclient's capes, then your own. */
	private static String[] capes() {
		List<String> out = new ArrayList<>();
		out.add(Cosmetic.NONE);
		out.addAll(TextureCape.titles());
		return out.toArray(new String[0]);
	}

	/** "None", then bkclient's cosmetics of the slot, then this mod's own. */
	private static String[] titles(@Nullable Cosmetic.Slot ours, Wearable.Slot theirs) {
		List<String> out = new ArrayList<>();
		out.add(Cosmetic.NONE);
		out.addAll(Wearables.titles(theirs));
		if (ours != null) {
			String[] own = Cosmetic.titles(ours);
			for (int i = 1; i < own.length; i++) out.add(own[i]);
		}
		return out.toArray(new String[0]);
	}

	public ModeSetting setting(Cosmetic.Slot slot) {
		return switch (slot) {
			case HAT -> hat;
			case WINGS -> wings;
			case CAPE -> cape;
		};
	}

	public ModeSetting setting(Wearable.Slot slot) {
		return switch (slot) {
			case HAT -> hat;
			case WINGS -> wings;
			case BACKPACK -> back;
			case EARS -> ears;
			case TAIL -> tail;
			case PAWS -> paws;
			case STOCKINGS -> stockings;
			case HEAD -> head;
		};
	}

	/** This mod's own item worn in a slot, or null (nothing, or one of bkclient's). */
	@Nullable
	public Cosmetic item(Cosmetic.Slot slot) {
		// Capes are pictures only: bkclient's and your own.
		if (slot == Cosmetic.Slot.CAPE) return null;
		String title = setting(slot).get();
		int i = slot.ordinal();
		if (!title.equals(resolvedFor[i])) {
			resolvedFor[i] = title;
			resolved[i] = Cosmetic.byTitle(slot, title);
		}
		return resolved[i];
	}

	/** bkclient's cosmetic worn in a slot, or null (nothing, or one of this mod's own). */
	@Nullable
	public Wearable wearable(Wearable.Slot slot) {
		String title = setting(slot).get();
		int i = slot.ordinal();
		if (!title.equals(wornFor[i])) {
			wornFor[i] = title;
			worn[i] = Wearables.byTitle(slot, title);
		}
		return worn[i];
	}

	/** The picture cape worn, or null (none, or one of this mod's own). */
	@Nullable
	public TextureCape textureCape() {
		String title = cape.get();
		int version = CustomCapes.version();
		if (!title.equals(capeFor) || version != capeVersion) {
			if (version != capeVersion) {
				// Your own capes changed: they become the choices (with the one worn, even if it is gone for now).
				capeVersion = version;
				List<String> choices = new ArrayList<>(List.of(capes()));
				if (!choices.contains(title)) choices.add(title);
				cape.setModes(choices);
			}
			capeFor = title;
			textureCape = TextureCape.byTitle(title);
		}
		return textureCape;
	}

	/** Puts a picture cape on, or takes it off if it is already worn. */
	public void toggle(TextureCape item) {
		cape.set(cape.is(item.title()) ? Cosmetic.NONE : item.title());
	}

	/** Puts an item on, or takes it off if it is already worn. */
	public void toggle(Cosmetic item) {
		ModeSetting setting = setting(item.slot);
		setting.set(setting.is(item.title()) ? Cosmetic.NONE : item.title());
	}

	/** Puts one of bkclient's cosmetics on, or takes it off if it is already worn. */
	public void toggle(Wearable item) {
		ModeSetting setting = setting(item.slot());
		setting.set(setting.is(item.title()) ? Cosmetic.NONE : item.title());
	}

	/** True if this item is worn. */
	public boolean wears(Wearable item) {
		return setting(item.slot()).is(item.title());
	}

	@Override
	public String suffix() {
		int count = 0;
		for (Cosmetic.Slot slot : Cosmetic.Slot.values()) if (item(slot) != null) count++;
		for (Wearable.Slot slot : Wearable.Slot.values()) if (wearable(slot) != null) count++;
		if (textureCape() != null) count++;
		return count == 0 ? null : count + " on";
	}
}
