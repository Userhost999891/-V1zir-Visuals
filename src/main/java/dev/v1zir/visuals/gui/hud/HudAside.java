package dev.v1zir.visuals.gui.hud;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

/**
 * The game's own HUD makes way for the click GUI in the world: while the crosshair is on the GUI, a group of elements that
 * would cover it slides off the edge of the screen it is at, as the hands go down, and comes back after. The mod's own
 * elements fade instead (HudModule.shown).
 */
enum HudAside {
	/** The hotbar, the bars over it and the words over those. */
	BOTTOM(0f, 76f, VanillaHudElements.HOTBAR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.HEALTH_BAR, VanillaHudElements.FOOD_BAR,
		VanillaHudElements.AIR_BAR, VanillaHudElements.MOUNT_HEALTH, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL,
		VanillaHudElements.HELD_ITEM_TOOLTIP, VanillaHudElements.OVERLAY_MESSAGE, VanillaHudElements.SPECTATOR_MENU, VanillaHudElements.SPECTATOR_TOOLTIP),
	CHAT(-360f, 0f, VanillaHudElements.CHAT),
	SIDE(180f, 0f, VanillaHudElements.SCOREBOARD, VanillaHudElements.SUBTITLES),
	TOP(0f, -72f, VanillaHudElements.BOSS_BAR),
	CORNER(0f, -60f, VanillaHudElements.STATUS_EFFECTS);

	/** Which way and how far its elements go, in GUI pixels. */
	private final float x;
	private final float y;
	private final Identifier[] elements;
	private final Anim gone = new Anim(0f, 13f);

	HudAside(float x, float y, Identifier... elements) {
		this.x = x;
		this.y = y;
		this.elements = elements;
	}

	/** After everything else has replaced what it replaces. */
	static void register() {
		for (HudAside group : values()) {
			for (Identifier id : group.elements) HudElementRegistry.replaceElement(id, group::around);
		}
	}

	private HudElement around(HudElement element) {
		return (ctx, tickCounter) -> {
			float away = gone.target(covers(ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight()) ? 1f : 0f).get();
			if (away < 0.004f) {
				element.render(ctx, tickCounter);
				return;
			}
			if (away > 0.996f) return;
			Matrix3x2fStack m = ctx.getMatrices();
			m.pushMatrix();
			m.translate(x * away, y * away);
			Render2D.setOuterAlpha(1f - away);
			try {
				element.render(ctx, tickCounter);
			} finally {
				Render2D.setOuterAlpha(1f);
				m.popMatrix();
			}
		};
	}

	/** Whether the group's place on the screen lies over the GUI the crosshair is on. */
	private boolean covers(float w, float h) {
		if (!WorldGui.aimed()) return false;
		switch (this) {
			case BOTTOM: {
				MinecraftClient mc = V1zir.mc();
				ClientPlayerInteractionManager game = mc.interactionManager;
				float high = game != null && game.hasStatusBars() ? 60f : 24f;
				return WorldGui.behind(w / 2f - 95f, h - high, 190f, high);
			}
			case CHAT:
				return WorldGui.behind(0f, h * 0.45f, Math.min(330f, w * 0.5f), h * 0.55f - 40f);
			case SIDE:
				return ScoreboardHud.overGui(w, h);
			case TOP:
				return WorldGui.behind(w / 2f - 95f, 0f, 190f, 34f);
			default:
				return WorldGui.behind(w - 104f, 0f, 104f, 52f);
		}
	}
}
