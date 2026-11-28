package dev.v1zir.visuals.module.impl.visuals;

import dev.v1zir.visuals.gui.emote.EmoteWheelScreen;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.KeySetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.emote.EmotePlayer;
import org.lwjgl.glfw.GLFW;

/**
 * Emotes for your player: an emote wheel on a key (B) with a wave, a clap, a cheer, a bow, a salute, a shrug, a dance
 * and a spin, played on your player's model in third person. Only you see them (and, with Nearby players, the players
 * around you dance along on your screen).
 * <p>
 * The wheel, its settings and the playback are adapted from bkclient's Emotes (Copyright (c) 2026 bkclient, used under
 * its licence, see THIRD_PARTY_NOTICES.md); the emotes are this mod's own.
 */
public final class EmotesModule extends Module {
	public final KeySetting wheelKey = add(new KeySetting("Wheel key", GLFW.GLFW_KEY_B));
	public final BoolSetting autoThirdPerson = add(new BoolSetting("Auto third person", true));
	public final BoolSetting cancelOnMove = add(new BoolSetting("Cancel on move", true));
	public final NumberSetting speed = add(new NumberSetting("Speed", 1.0, 0.5, 2.5, 0.1).suffix("x"));
	public final BoolSetting nearby = add(new BoolSetting("Nearby players", false));
	public final NumberSetting range = add(new NumberSetting("Range", 12, 3, 40, 1).suffix(" m").visibleIf(nearby::on));

	public EmotesModule() {
		super("Emotes", "An emote wheel with dances and gestures for your player", Category.VISUALS);
		setSubCategory("Render");
	}

	@Override
	protected void onDisable() {
		EmotePlayer.reset();
	}

	@Override
	public void onTick() {
		EmotePlayer.tick(this);
	}

	@Override
	public void onKeyPressed(int key) {
		if (wheelKey.isSet() && key == wheelKey.key() && mc.player != null && mc.currentScreen == null) {
			mc.setScreen(new EmoteWheelScreen(wheelKey.key()));
		}
	}
}
