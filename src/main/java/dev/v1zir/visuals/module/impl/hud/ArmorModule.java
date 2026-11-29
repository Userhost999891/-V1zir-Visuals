package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;

/** The armour worn with its durability, in bkclient's design (BkArmor). */
public final class ArmorModule extends HudModule {
	/** A ring, the percentage, or both. */
	public final ModeSetting wear = add(new ModeSetting("Durability", "Rings", "Rings", "Percent", "Rings and percent"));
	public final BoolSetting horizontal = add(new BoolSetting("Horizontal", false));
	public final BoolSetting accentRings = add(new BoolSetting("Accent rings", false));
	public final NumberSetting spacing = add(new NumberSetting("Spacing", 4, 0, 10, 1));
	private final BkArmor bk = new BkArmor(this);

	public ArmorModule() {
		super("Armor", "Armour with its durability", 0.5f, 0.82f);
		setSubCategory("Widgets");
	}

	@Override
	public boolean showInList() {
		return false;
	}

	/** Sits centred over the hotbar by default. */
	@Override
	protected boolean centered() {
		return true;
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
