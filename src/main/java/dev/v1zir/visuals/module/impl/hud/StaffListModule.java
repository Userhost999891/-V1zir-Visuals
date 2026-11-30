package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.module.setting.BoolSetting;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

/** The server's staff from the player list (ranks from the teams' prefixes and the list), in bkclient's design (BkStaff). */
public final class StaffListModule extends HudModule {
	/** How many are online, after the title. */
	public final BoolSetting count = add(new BoolSetting("Count", false));
	/** Online or spectating, in a badge at the right. */
	public final BoolSetting status = add(new BoolSetting("Status", true));
	/** Shown (with "No staff online") even while there is no staff. */
	public final BoolSetting always = add(new BoolSetting("Always display", false));
	private final BkStaff bk = new BkStaff(this);

	public StaffListModule() {
		super("Staff List", "Shows the server's staff from the player list", 0.008f, 0.6f);
		setSubCategory("Info");
	}

	/** The staff it lists now, as "RANK name" (the tests print them). */
	public List<String> listed() {
		return bk.listed();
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
