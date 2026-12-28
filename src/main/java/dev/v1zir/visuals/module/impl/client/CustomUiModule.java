package dev.v1zir.visuals.module.impl.client;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;

/** Restyles vanilla buttons, sliders, text fields, lists, text, tooltips, the inventory and the toasts in the Theme style. */
public final class CustomUiModule extends Module {
	public final BoolSetting buttons = add(new BoolSetting("Buttons", true));
	public final BoolSetting sliders = add(new BoolSetting("Sliders", true));
	public final BoolSetting textFields = add(new BoolSetting("Text fields", true));
	public final BoolSetting inventory = add(new BoolSetting("Inventory", true));
	public final BoolSetting hotbar = add(new BoolSetting("Hotbar", true));
	public final BoolSetting tooltips = add(new BoolSetting("Tooltips", true));
	/** What the game itself writes on the screen, in the interface's font (SmoothText). */
	public final BoolSetting smoothText = add(new BoolSetting("Smooth text", true));
	/** The game's lists (worlds, servers, options, packs) and their scroll bars. */
	public final BoolSetting lists = add(new BoolSetting("Lists", true));
	/** The game's own toasts (advancements, recipes, hints, messages, the music playing) in the Theme style. */
	public final BoolSetting toasts = add(new BoolSetting("Toasts", true));

	public CustomUiModule() {
		super("Custom UI", "Premium buttons, sliders, lists, text, inventory, hotbar and tooltips", Category.SETTINGS);
		setEnabled(true, false);
	}

	@Override
	public boolean showInList() {
		return false;
	}
}
