package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;

/** The game's chat as message bubbles in bkclient's design (gui/hud/bk/BkChat), with its input as a glass pill. On by default. */
public final class ChatModule extends Module {
	public final NumberSetting width = add(new NumberSetting("Width", 100, 50, 200, 5).suffix("%"));
	public final NumberSetting height = add(new NumberSetting("Height", 100, 50, 200, 5).suffix("%"));
	public final NumberSetting textSize = add(new NumberSetting("Text size", 110, 50, 200, 5).suffix("%"));
	/** With the chat closed, messages go after ten seconds, as the game's chat does. */
	public final BoolSetting hideOld = add(new BoolSetting("Hide old messages", true));
	/** Your own messages at the right, in the accent colour. */
	public final BoolSetting ownRight = add(new BoolSetting("Yours on the right", true));
	/** New messages slide in from their side with a small bounce. */
	public final BoolSetting animate = add(new BoolSetting("Animations", true));

	public ChatModule() {
		super("Chat", "The chat as message bubbles", Category.HUD);
		setSubCategory("Widgets");
		setEnabled(true, false);
	}

	@Override
	public boolean showInList() {
		return false;
	}
}
