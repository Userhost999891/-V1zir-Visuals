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
 * Player nametags in two looks: Pills (PillNametags), three small dark pills over each player with how far they are,
 * their name and their health; or Plate, bkclient's design (BkNametags), one dark plate with the off hand's item, the
 * team prefix, the name, the health, the armour and, if chosen, the main hand's item. The vanilla label of players is
 * hidden while this is on (PlayerEntityRendererMixin).
 */
public final class NametagsModule extends Module {
	/** Pills: distance, name and health in small pills of their own. Plate: bkclient's plate with the items. */
	public final ModeSetting style = add(new ModeSetting("Style", "Pills", "Pills", "Plate"));
	public final NumberSetting scale = add(new NumberSetting("Scale", 1.3, 0.5, 2.5, 0.05).suffix("x"));
	/** How far the player is, in its own pill at the left (Pills). */
	public final BoolSetting distance = add(new BoolSetting("Distance", true).visibleIf(this::pills));
	/** The name in the colour of the player's team (red without one), or always in one colour (Pills). */
	public final ModeSetting nameColor = add(new ModeSetting("Name color", "Team", "Team", "Red", "White", "Theme").visibleIf(this::pills));
	public final ModeSetting hearts = add(new ModeSetting("HP display", "Health points", "Health points", "Hearts"));
	public final BoolSetting prefix = add(new BoolSetting("Prefix", true).visibleIf(this::plate));
	public final BoolSetting armorItems = add(new BoolSetting("Armor", true).visibleIf(this::plate));
	/** The off hand's item, at the left. */
	public final BoolSetting leftHand = add(new BoolSetting("Left hand", true).visibleIf(this::plate));
	/** The main hand's item, at the right. */
	public final BoolSetting rightHand = add(new BoolSetting("Right hand", false).visibleIf(this::plate));
	public final BoolSetting coloredHp = add(new BoolSetting("Colored HP", true));
	public final BoolSetting hideEmpty = add(new BoolSetting("Hide empty slots", false).visibleIf(this::plate));
	public final BoolSetting durability = add(new BoolSetting("Durability", true).visibleIf(this::plate));
	public final BoolSetting enchantments = add(new BoolSetting("Enchantments", true).visibleIf(this::plate));
	public final BoolSetting itemCount = add(new BoolSetting("Item count", true).visibleIf(this::plate));
	public final BoolSetting pillBackground = add(new BoolSetting("Background plate", true));
	public final NumberSetting pillOpacity = add(new NumberSetting("Plate opacity", 100, 0, 100, 5).suffix("%").visibleIf(pillBackground::on));
	public final BoolSetting simplify = add(new BoolSetting("Simplify at distance", false).visibleIf(this::plate));
	public final NumberSetting simplifyDistance = add(new NumberSetting("Simplify distance", 30, 8, 128, 2).suffix(" m")
		.visibleIf(() -> plate() && simplify.on()));
	public final BoolSetting self = add(new BoolSetting("Self", false));
	public final NumberSetting range = add(new NumberSetting("Range", 256, 16, 512, 8).suffix(" m"));

	private final BkNametags bk = new BkNametags(this);
	/** The players with a tag, found once a tick. */
	private final List<AbstractClientPlayerEntity> players = new ArrayList<>();

	public NametagsModule() {
		super("Nametags", "Premium nametags for players", Category.COMBAT);
		setSubCategory("Info");
	}

	/** The Pills look is chosen. */
	public boolean pills() {
		return style.is("Pills");
	}

	private boolean plate() {
		return !pills();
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
