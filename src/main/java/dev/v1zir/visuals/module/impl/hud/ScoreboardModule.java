package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;

/**
 * The server's scoreboard in the HUD's look (gui/hud/ScoreboardHud): the same lines where the game puts them, on a
 * panel of the chosen style (Normal or Glass) instead of the game's grey boxes, and moved just clear of the HUD
 * elements it would cover. Not an element of its own to move about. On by default.
 */
public final class ScoreboardModule extends Module {
	/** The scores at the right of the lines, as the server sends them (some servers hide them themselves). */
	public final BoolSetting numbers = add(new BoolSetting("Score numbers", true));
	public final NumberSetting scale = add(new NumberSetting("Scale", 1.0, 0.5, 1.5, 0.05).suffix("x"));

	public ScoreboardModule() {
		super("Scoreboard", "The server's scoreboard in the HUD's style", Category.HUD);
		setSubCategory("Widgets");
		setEnabled(true, false);
	}

	@Override
	public boolean showInList() {
		return false;
	}
}
