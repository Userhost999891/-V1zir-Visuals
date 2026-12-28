package dev.v1zir.visuals.gui.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;

/**
 * Where the game draws its status effect icons this frame, at the top right of the screen, so the HUD elements there
 * can make room for them (HudModule#keepClearOfEffects) instead of being drawn over them. Laid out as
 * InGameHud.renderStatusEffectOverlay lays them out: a 24 pixel box every 25 pixels leftwards from the right edge, the
 * beneficial effects in the top row and the harmful ones in the row under it. With a screen open the elements stay at
 * their own places, where they can be moved, so none are counted then.
 */
public final class EffectIcons {
	private static final float STEP = 25f;
	private static final float BOX = 24f;
	private static final float ROW = 26f;

	private static float screenWidth;
	/** The left edge of each row, the screen's right edge while a row is empty. */
	private static float goodLeft;
	private static float badLeft;
	private static float top;

	private EffectIcons() {
	}

	/** Works the rows out, once a frame before the HUD elements are drawn. */
	public static void update(MinecraftClient mc, int width) {
		screenWidth = width;
		goodLeft = width;
		badLeft = width;
		top = mc.isDemo() ? 16f : 1f;
		if (mc.player == null || mc.currentScreen != null) return;
		int good = 0;
		int bad = 0;
		for (StatusEffectInstance effect : mc.player.getStatusEffects()) {
			if (!effect.shouldShowIcon()) continue;
			if (effect.getEffectType().value().isBeneficial()) good++;
			else bad++;
		}
		goodLeft = width - STEP * good;
		badLeft = width - STEP * bad;
	}

	/** The bottom of the icons over the span from left to right, or 0 where there are none over it. */
	public static float bottom(float left, float right) {
		if (left >= screenWidth) return 0f;
		if (right > badLeft) return top + ROW + BOX;
		if (right > goodLeft) return top + BOX;
		return 0f;
	}
}
