package dev.v1zir.visuals.module;

import dev.v1zir.visuals.render.font.Icons;

import java.util.List;

/** Tabs of the click GUI sidebar; every module belongs to exactly one. */
public enum Category {
	VISUALS("Visuals", Icons.EYE, "Camera", "Render", "World"),
	COMBAT("Combat", Icons.SWORDS, "Target", "Hits", "Info"),
	SHADERS("Shaders", Icons.CLOUD_SUN, "Sky", "World"),
	HUD("Hud", Icons.LAYOUT_DASHBOARD, "Info", "Widgets", "Media"),
	KNIVES("Knives", Icons.SWORD),
	COSMETICS("Cosmetics", Icons.SHIRT),
	/** Characters to turn into, a library like Knives. */
	CHARACTERS("Characters", Icons.PERSON_STANDING),
	/** A pet that follows you, a library like Knives. */
	PETS("Pets", Icons.PAW_PRINT),
	/** The emote wheel and its emotes, a library like Knives. */
	EMOTES("Emotes", Icons.SMILE),
	/** The Pack Mixer: which resource pack each texture comes from. */
	PACKS("Packs", Icons.LAYERS),
	/** Pinned to the bottom of the sidebar, above the profile footer. */
	SETTINGS("Settings", Icons.SETTINGS);

	private final String title;
	private final int icon;
	private final List<String> subCategories;

	Category(String title, int icon, String... subCategories) {
		this.title = title;
		this.icon = icon;
		this.subCategories = List.of(subCategories);
	}

	/** Sub-categories in the order the tab shows them (its filter chips). */
	public List<String> subCategories() {
		return subCategories;
	}

	public String title() {
		return title;
	}

	public int icon() {
		return icon;
	}
}
