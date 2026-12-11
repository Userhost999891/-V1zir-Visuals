package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;

/** Active status effects with their icon, level and the time left, in bkclient's design (BkEffects). */
public final class PotionsModule extends HudModule {
	/** The level after the name. */
	public final BoolSetting level = add(new BoolSetting("Level", true));
	public final ModeSetting sort = add(new ModeSetting("Sort", "Name", "Name", "Time"));
	/** Effects about to run out turn red. */
	public final BoolSetting warn = add(new BoolSetting("Warn expiring", false));
	public final NumberSetting warnSeconds = add(new NumberSetting("Warning seconds", 10, 1, 30, 1).suffix("s").visibleIf(warn::on));
	/** Its header stays while no effect runs. */
	public final BoolSetting always = add(new BoolSetting("Always display", false));
	private final BkEffects bk = new BkEffects(this);

	public PotionsModule() {
		super("Potions", "Shows active effects", 0.008f, 0.42f);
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
