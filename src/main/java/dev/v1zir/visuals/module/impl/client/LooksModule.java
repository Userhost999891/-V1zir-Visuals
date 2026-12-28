package dev.v1zir.visuals.module.impl.client;

import dev.v1zir.visuals.look.Looks;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;

/**
 * Shared looks ({@link Looks}): the players of Aesthetic Visuals near you see your emotes, the character you turned
 * into, your cosmetics and your model pet, and you see theirs. On by default; off, nothing is sent or looked up. It goes
 * through the relay chosen for Messages (Settings → Messages → Server).
 */
public final class LooksModule extends Module {
	/** Others see your cosmetics, character, model pet and emotes. */
	public final BoolSetting share = add(new BoolSetting("Show my look", true));
	/** You see theirs. */
	public final BoolSetting see = add(new BoolSetting("See others' looks", true));

	public LooksModule() {
		super("Shared Looks", "Players with Aesthetic Visuals near you see your emotes, character and cosmetics, and you see theirs",
			Category.SETTINGS);
		setEnabled(true, false);
	}

	@Override
	public boolean showInList() {
		return false;
	}
}
