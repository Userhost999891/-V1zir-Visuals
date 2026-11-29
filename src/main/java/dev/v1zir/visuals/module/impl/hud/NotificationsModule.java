package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;

/**
 * Shows module toggles and other events, as a Dynamic Island at the top centre (gui/hud/DynamicIsland) or as
 * toasts in the corner (gui/hud/Notifications).
 */
public final class NotificationsModule extends Module {
	public final ModeSetting style = add(new ModeSetting("Style", "Island", "Island", "Toasts"));
	public final ModeSetting idle = add(new ModeSetting("Idle", "Pill", "Pill", "Hidden").visibleIf(this::island));
	/** Song changes; only while a Spotify widget runs the media backend. */
	public final BoolSetting songs = add(new BoolSetting("Songs", true).visibleIf(this::island));
	public final BoolSetting menu = add(new BoolSetting("Menu", true).visibleIf(this::island));
	/** bkclient's island (with the HUD in its style): the clock left of the pill. */
	public final BoolSetting clock = add(new BoolSetting("Clock", true).visibleIf(() -> island() && BkHud.on()));
	/** The connection's bars right of the pill. */
	public final BoolSetting connection = add(new BoolSetting("Connection", true).visibleIf(() -> island() && BkHud.on()));
	/** The bubble with the logo that flows out of the pill while it shows something. */
	public final BoolSetting bubble = add(new BoolSetting("Liquid bubble", true).visibleIf(() -> island() && BkHud.on()));

	public NotificationsModule() {
		super("Notifications", "Dynamic Island or toasts for toggles and songs", Category.HUD);
		setSubCategory("Widgets");
	}

	@Override
	public boolean showInList() {
		return false;
	}

	public boolean island() {
		return style.is("Island");
	}
}
