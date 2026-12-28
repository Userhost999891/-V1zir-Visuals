package dev.v1zir.visuals.gui.custom;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * The status effects beside the inventory in the Theme style, as Custom UI's Inventory option draws them
 * (StatusEffectsDisplayMixin), where and as many as the game lays them out: a row each, its icon on a well tinted in
 * the effect's colour, its name over the time left (in red in its last ten seconds). Where there is little room beside
 * the inventory the rows are icons only, with the name and time in a tooltip, as the game does; many effects at once
 * make the rows slimmer, the time then beside the name.
 */
public final class GameEffects {
	private static final float GAP = 2f;
	private static final float RADIUS = 6f;
	/** The tallest a row is, and the least before it goes to a single line. */
	private static final float TALL = 30f;
	private static final float TWO_LINES = 22f;
	private static final float SHORTEST = 12f;
	/** The last ten seconds of an effect. */
	private static final int EXPIRING_TICKS = 200;

	private GameEffects() {
	}

	/**
	 * Draws the effects from (x, top), a row every step pixels (the game's layout, made roomier where the rows would
	 * get too slim), no row wider than maxWidth: 32 or less means icons only.
	 */
	public static void draw(DrawContext ctx, TextRenderer tr, Collection<StatusEffectInstance> effects, int x, int top, int step,
							int mouseX, int mouseY, int maxWidth) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null || effects.isEmpty()) return;
		List<StatusEffectInstance> sorted = new ArrayList<>(effects);
		Collections.sort(sorted);
		float tickRate = mc.world.getTickManager().getTickRate();
		float h = Math.max(SHORTEST, Math.min(TALL, step - 3f));
		float pitch = Math.max(step, h + 2f);
		float left = x + GAP;
		float room = maxWidth - GAP;
		boolean iconsOnly = maxWidth <= 32;
		boolean twoLines = h >= TWO_LINES;
		float icon = Math.min(18f, h - 6f);
		SdfFont nameFont = Fonts.semibold();
		SdfFont timeFont = Fonts.medium();
		float nameSize = twoLines ? 7f : 6.5f;
		float timeSize = 6.5f;
		float y = top;
		for (StatusEffectInstance effect : sorted) {
			Text name = name(effect);
			Text duration = StatusEffectUtil.getDurationText(effect, 1.0f, tickRate);
			String nameText = name.getString();
			String timeText = duration.getString();
			float well = h - 6f;
			float textX = left + 3f + well + 5f;
			float w;
			if (iconsOnly) w = h;
			else if (twoLines) w = Math.min(room, textX - left + Math.max(nameFont.width(nameText, nameSize), timeFont.width(timeText, timeSize)) + 8f);
			else w = Math.min(room, textX - left + nameFont.width(nameText, nameSize) + 6f + timeFont.width(timeText, timeSize) + 8f);
			boolean hover = mouseX >= left && mouseX <= left + w && mouseY >= y && mouseY <= y + h;
			CustomUi.toastPanel(ctx, left, y, w, h, Math.min(RADIUS, h / 2f));
			if (effect.isAmbient()) Render2D.outline(ctx, left, y, w, h, Math.min(RADIUS, h / 2f), 1f, 0x7A5CD6FF);
			if (hover) Render2D.outline(ctx, left, y, w, h, Math.min(RADIUS, h / 2f), 1f, ColorUtil.withAlpha(Theme.accent(), 170));
			// The icon's well, tinted in the effect's colour.
			int tint = 0xFF000000 | effect.getEffectType().value().getColor();
			float wellX = iconsOnly ? left + (w - well) / 2f : left + 3f;
			CustomUi.well(ctx, wellX, y + 3f, well, well, Math.min(5f, well / 2f));
			Render2D.round(ctx, wellX, y + 3f, well, well, Math.min(5f, well / 2f), ColorUtil.withAlpha(tint, 52));
			int size = Math.round(icon);
			ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(effect.getEffectType()),
				Math.round(wellX + (well - icon) / 2f), Math.round(y + 3f + (well - icon) / 2f), size, size);
			boolean cut = false;
			if (!iconsOnly) {
				float textRoom = left + w - 6f - textX;
				boolean expiring = !effect.isInfinite() && effect.isDurationBelow(EXPIRING_TICKS);
				int timeColor = expiring ? BkHud.EXPIRING : Theme.textDim();
				float cy = y + h / 2f;
				if (twoLines) {
					String shown = GameToasts.fit(nameFont, nameText, nameSize, textRoom);
					cut = !shown.equals(nameText);
					GameToasts.text(ctx, tr, nameFont, shown, textX, cy - 4.5f, nameSize, Theme.text());
					GameToasts.text(ctx, tr, timeFont, timeText, textX, cy + 5f, timeSize, timeColor);
				} else {
					float timeW = timeFont.width(timeText, timeSize);
					String shown = GameToasts.fit(nameFont, nameText, nameSize, textRoom - timeW - 6f);
					cut = !shown.equals(nameText);
					GameToasts.text(ctx, tr, nameFont, shown, textX, cy, nameSize, Theme.text());
					GameToasts.text(ctx, tr, timeFont, timeText, left + w - 6f - timeW, cy, timeSize, timeColor);
				}
			}
			if (hover && (iconsOnly || cut)) ctx.drawTooltip(tr, List.of(name, duration), Optional.empty(), mouseX, mouseY);
			y += pitch;
		}
	}

	/** An effect's name with its level, as the game puts it ("Speed II"; from the second level to the tenth). */
	private static Text name(StatusEffectInstance effect) {
		MutableText name = effect.getEffectType().value().getName().copy();
		int amplifier = effect.getAmplifier();
		if (amplifier >= 1 && amplifier <= 9) name.append(Text.literal(" ")).append(Text.translatable("enchantment.level." + (amplifier + 1)));
		return name;
	}
}
