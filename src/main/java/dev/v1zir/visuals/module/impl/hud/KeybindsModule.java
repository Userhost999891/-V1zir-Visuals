package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;

/** The modules with a key and their state, in bkclient's design (BkKeybinds). */
public final class KeybindsModule extends HudModule {
	/** Which modules it lists. */
	public final ModeSetting show = add(new ModeSetting("Show", "Active binds", "Active binds", "All binds", "Active modules"));
	public final ModeSetting sort = add(new ModeSetting("Sort", "Name", "Name", "Key", "Active"));
	public final NumberSetting limit = add(new NumberSetting("Row limit", 12, 1, 30, 1));
	public final BoolSetting icons = add(new BoolSetting("Icons", true));
	public final BoolSetting badges = add(new BoolSetting("Badges", true));
	/** Shown (with "No active binds") even while nothing is listed. */
	public final BoolSetting always = add(new BoolSetting("Always display", false));
	private final BkKeybinds bk = new BkKeybinds(this);

	public KeybindsModule() {
		super("Keybinds", "Shows bound modules", 0.008f, 0.25f);
		setSubCategory("Widgets");
	}

	@Override
	public boolean showInList() {
		return false;
	}

	@Override
	public boolean hasContent() {
		return bk.hasContent(editing());
	}

	@Override
	protected void render(DrawContext ctx, float tickDelta, float x, float y) {
		float[] size = bk.render(ctx, x, y, editing());
		width = size[0];
		height = size[1];
	}
}
