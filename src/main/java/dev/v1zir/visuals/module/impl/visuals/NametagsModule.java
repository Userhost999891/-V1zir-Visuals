package dev.v1zir.visuals.module.impl.visuals;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/**
 * Player nametags in bkclient's design (BkNametags): one dark pill over each player with the off hand's item, the
 * team prefix, the name, the health, the armour and, if chosen, the main hand's item. The vanilla label of players is
 * hidden while this is on (PlayerEntityRendererMixin).
 */
public final class NametagsModule extends Module {
	public final NumberSetting scale = add(new NumberSetting("Scale", 1.3, 0.5, 2.5, 0.05).suffix("x"));
	public final ModeSetting hearts = add(new ModeSetting("HP display", "Health points", "Health points", "Hearts"));
	public final BoolSetting prefix = add(new BoolSetting("Prefix", true));
	public final BoolSetting armorItems = add(new BoolSetting("Armor", true));
	/** The off hand's item, at the left. */
	public final BoolSetting leftHand = add(new BoolSetting("Left hand", true));
	/** The main hand's item, at the right. */
	public final BoolSetting rightHand = add(new BoolSetting("Right hand", false));
	public final BoolSetting coloredHp = add(new BoolSetting("Colored HP", true));
	public final BoolSetting hideEmpty = add(new BoolSetting("Hide empty slots", false));
	public final BoolSetting durability = add(new BoolSetting("Durability", true));
	public final BoolSetting enchantments = add(new BoolSetting("Enchantments", true));
	public final BoolSetting itemCount = add(new BoolSetting("Item count", true));
	public final BoolSetting pillBackground = add(new BoolSetting("Background plate", true));
	public final NumberSetting pillOpacity = add(new NumberSetting("Plate opacity", 100, 0, 100, 5).suffix("%").visibleIf(pillBackground::on));
	public final BoolSetting simplify = add(new BoolSetting("Simplify at distance", false));
	public final NumberSetting simplifyDistance = add(new NumberSetting("Simplify distance", 30, 8, 128, 2).suffix(" m").visibleIf(simplify::on));
	public final BoolSetting self = add(new BoolSetting("Self", false));
	public final NumberSetting range = add(new NumberSetting("Range", 256, 16, 512, 8).suffix(" m"));

	private final BkNametags bk = new BkNametags(this);
	/** The players with a tag, found once a tick. */
	private final List<AbstractClientPlayerEntity> players = new ArrayList<>();

	public NametagsModule() {
		super("Nametags", "Premium nametags for players", Category.COMBAT);
		setSubCategory("Info");
	}

	@Override
	protected void onDisable() {
		players.clear();
		bk.clear();
	}

	@Override
	public void onTick() {
		players.clear();
		if (mc.world == null || mc.player == null) return;
		double max = range.get() * range.get();
		boolean firstPerson = mc.options.getPerspective().isFirstPerson();
		for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
			if (player == mc.player ? !self.on() || firstPerson : player.isInvisibleTo(mc.player)) continue;
			if (player.isSpectator() || !player.isAlive() || player.squaredDistanceTo(mc.player) > max) continue;
			players.add(player);
		}
	}

	/** Drawn with the screen overlays under the HUD (HudRenderer). */
	public void render2D(DrawContext ctx, float tickDelta) {
		if (mc.options.hudHidden) return;
		bk.render(ctx, tickDelta, players);
	}

	/** How far above the entity's top its tag reaches, in blocks at that distance (0 without one): Health Indicator sits over it. */
	public float tagTop(Entity entity, float dist) {
		if (!isEnabled() || !(entity instanceof AbstractClientPlayerEntity player) || !players.contains(player)) return 0f;
		return bk.top(dist);
	}
}
