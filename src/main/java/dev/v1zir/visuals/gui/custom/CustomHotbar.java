package dev.v1zir.visuals.gui.custom;

import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;

/**
 * Custom UI hotbar: one pane, liquid glass or solid dark as the Theme's style says, and over the chosen slot a drop of
 * glass (a lighter plate in the dark look) that glides from slot to slot, stretching on its way. It keeps vanilla's
 * footprint, so the health, food and experience bars above it stay where they always are.
 */
public final class CustomHotbar {
	private static final float RADIUS = 8f;
	/** The two ends of what lies over the chosen slot: one runs ahead, the other follows. */
	private static final Anim SELECTION = new Anim(0f, 26f);
	private static final Anim TRAIL = new Anim(0f, 17f);
	private static final Anim COOLDOWN = new Anim(0f, 16f);
	private static boolean placed;

	private CustomHotbar() {
	}

	public static void render(DrawContext ctx, RenderTickCounter tickCounter, PlayerEntity player) {
		ThemeModule theme = ModuleManager.get(ThemeModule.class);
		if (theme != null) theme.apply();
		MinecraftClient client = MinecraftClient.getInstance();
		int cx = ctx.getScaledWindowWidth() / 2;
		int h = ctx.getScaledWindowHeight();
		float alpha = Render2D.alpha();
		Render2D.setAlpha(1f);

		int selected = player.getInventory().getSelectedSlot();
		if (!placed) {
			SELECTION.snap(selected);
			TRAIL.snap(selected);
			placed = true;
		}
		float sel = SELECTION.target(selected).get();
		float end = TRAIL.target(selected).get();

		// Bar and slots.
		float barX = cx - 91f;
		float barY = h - 23f;
		boolean ps5 = Theme.ps5();
		if (ps5) {
			ConsoleUi.bar(ctx, barX, barY, 182f, 22f);
			for (int i = 0; i < 9; i++) CustomUi.well(ctx, cx - 89 + i * 20, h - 21, 18f, 18f, 5f);
			ConsoleUi.selection(ctx, cx - 89 + sel * 20f, h - 21);
		} else {
			pane(ctx, barX, barY, 182f);
			selection(ctx, cx - 90 + Math.min(sel, end) * 20f, barY + 1f, Math.abs(sel - end));
		}

		// Off hand, on the side vanilla puts it.
		ItemStack offHand = player.getOffHandStack();
		Arm offSide = player.getMainArm().getOpposite();
		if (!offHand.isEmpty()) {
			float ox = offSide == Arm.LEFT ? cx - 120f : cx + 98f;
			if (ps5) {
				ConsoleUi.bar(ctx, ox, barY, 22f, 22f);
				CustomUi.well(ctx, ox + 2f, h - 21, 18f, 18f, 5f);
			} else {
				pane(ctx, ox, barY, 22f);
			}
		}

		// Items centred in their frames: vanilla's columns, one pixel higher because the bar floats above the edge.
		for (int i = 0; i < 9; i++) item(ctx, client, tickCounter, player, player.getInventory().getStack(i), cx - 88 + i * 20, h - 20, i + 1);
		if (!offHand.isEmpty()) item(ctx, client, tickCounter, player, offHand, offSide == Arm.LEFT ? cx - 117 : cx + 101, h - 20, 10);

		// Attack cooldown, when vanilla's indicator is set to the hotbar: a slim pill that fills up.
		if (client.options.getAttackIndicator().getValue() == AttackIndicator.HOTBAR) {
			// With the tick's progress, so the pill fills smoothly instead of in twentieths of a second.
			float progress = player.getAttackCooldownProgress(tickCounter.getTickProgress(false));
			float shown = COOLDOWN.target(progress < 1f ? 1f : 0f).get();
			if (shown > 0.01f) {
				// Opposite the off hand slot, as in vanilla.
				float ix = offSide == Arm.RIGHT ? cx - 91f - 12f : cx + 91f + 6f;
				Render2D.setAlpha(shown);
				Render2D.round(ctx, ix, h - 21f, 6f, 18f, 3f, ColorUtil.withAlpha(0x000000, 110));
				float fill = 18f * Math.max(0f, Math.min(1f, progress));
				if (fill > 0.5f) {
					Render2D.gradientV(ctx, ix, h - 21f + 18f - fill, 6f, fill, 3f, Theme.accent2(), Theme.accent());
				}
				Render2D.outline(ctx, ix, h - 21f, 6f, 18f, 3f, 1f, ColorUtil.withAlpha(0xFFFFFF, 30));
				Render2D.setAlpha(1f);
			}
		}
		Render2D.setAlpha(alpha);
	}

	/** The bar, or the off hand's slot: a pane of the Theme's style, 22 high. */
	private static void pane(DrawContext ctx, float x, float y, float w) {
		if (CustomUi.liquidGlass()) {
			Render2D.shadow(ctx, x, y + 2f, w, 22f, RADIUS, 10f, 0x30000000);
			if (Render2D.reglass(ctx, x, y, w, 22f, RADIUS, 0, 0x30080810, 0f, 0f, 0.8f)) return;
		}
		Render2D.shadow(ctx, x, y + 1.5f, w, 22f, RADIUS, 10f, 0x50000000);
		Render2D.panel(ctx, x, y, w, 22f, RADIUS);
	}

	/**
	 * What lies over the chosen slot, 20 pixels high and as wide as its two ends are apart (stretch, in slots, 0 while it
	 * rests): a drop of clear glass, its rim catching the light, or a lighter plate ringed with the accent.
	 */
	private static void selection(DrawContext ctx, float x, float y, float stretch) {
		float w = 20f + stretch * 20f;
		float r = RADIUS - 1f;
		float squeeze = Math.min(1.6f, stretch * 1.6f);
		if (CustomUi.liquidGlass() && Render2D.reglass(ctx, x, y + squeeze / 2f, w, 20f - squeeze, r, 0, 0x30FFFFFF, 0.22f + 0.2f * Math.min(1f, stretch), 0f, 0.45f)) {
			Render2D.outline(ctx, x, y + squeeze / 2f, w, 20f - squeeze, r, 1f, 0xD0FFFFFF, 0xA0FFFFFF, 0x80FFFFFF, 0xA0FFFFFF);
			return;
		}
		Render2D.round(ctx, x, y + squeeze / 2f, w, 20f - squeeze, r, 0x2EFFFFFF);
		Render2D.outline(ctx, x, y + squeeze / 2f, w, 20f - squeeze, r, 1f, Theme.accent());
	}

	/** Vanilla's renderHotbarItem, including the little squash of a freshly picked up stack. */
	private static void item(DrawContext ctx, MinecraftClient client, RenderTickCounter tickCounter, PlayerEntity player, ItemStack stack,
							 int x, int y, int seed) {
		if (stack.isEmpty()) return;
		float bob = stack.getBobbingAnimationTime() - tickCounter.getTickProgress(false);
		if (bob > 0f) {
			float s = 1f + bob / 5f;
			ctx.getMatrices().pushMatrix();
			ctx.getMatrices().translate(x + 8f, y + 12f);
			ctx.getMatrices().scale(1f / s, (s + 1f) / 2f);
			ctx.getMatrices().translate(-(x + 8f), -(y + 12f));
		}
		ctx.drawItem(player, stack, x, y, seed);
		if (bob > 0f) ctx.getMatrices().popMatrix();
		ctx.drawStackOverlay(client.textRenderer, stack, x, y);
	}
}
