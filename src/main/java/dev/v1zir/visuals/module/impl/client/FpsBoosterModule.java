package dev.v1zir.visuals.module.impl.client;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.Setting;
import dev.v1zir.visuals.optimize.Optimizations;

/**
 * FPS Booster: the switch over everything that makes the game faster without changing what it looks like
 * (Optimizations), each part with a switch of its own to rule it out.
 */
public final class FpsBoosterModule extends Module {
	public FpsBoosterModule() {
		super("FPS Booster", "More FPS, and nothing looks any different", Category.SETTINGS);
		for (Setting<?> setting : Optimizations.settings()) add(setting);
		setEnabled(true, false);
	}

	@Override
	protected void onEnable() {
		Optimizations.enable(true);
	}

	@Override
	protected void onDisable() {
		Optimizations.enable(false);
	}

	@Override
	public boolean showInList() {
		return false;
	}
}
