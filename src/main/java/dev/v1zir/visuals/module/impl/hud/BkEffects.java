package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkDigits;
import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.gui.hud.bk.BkMotion;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Tween;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Potions in bkclient's look, its Effects list: a "Potions" tab melted into a panel of rows, each the effect's icon,
 * its name (with its level) and the time left, whose seconds roll as they count down; rows slide in from the left and
 * down as an effect starts and leave the same way when it ends, with a faint line between them.
 * <p>
 * Ported from bkclient's Effects (Copyright (c) 2026 bkclient, used under its licence, see THIRD_PARTY_NOTICES.md):
 * the layout, the row and time animations, sorting and the warning colour. Changes: this mod's renderer, words, font
 * and time format.
 */
final class BkEffects {
	private static final String TITLE = "Potions";
	private final PotionsModule settings;
	private final BkMotion motion = new BkMotion();
	private final Map<RegistryEntry<StatusEffect>, Row> rows = new LinkedHashMap<>();
	private final List<Row> ordered = new ArrayList<>();
	private List<StatusEffectInstance> preview;

	BkEffects(PotionsModule settings) {
		this.settings = settings;
	}

	private static final class Row {
		final RegistryEntry<StatusEffect> type;
		StatusEffectInstance effect;
		final Tween shown = new Tween(300L, 0f, Tween.SNAPPY);
		final BkDigits seconds = new BkDigits(5f);
		String name = "";
		int amplifier = -1;
		int minutes = -1;
		String minutesText;
		boolean present;

		Row(RegistryEntry<StatusEffect> type) {
			this.type = type;
		}
	}

	private List<StatusEffectInstance> preview() {
		if (preview == null) {
			preview = List.of(new StatusEffectInstance(StatusEffects.SPEED, 1900, 1), new StatusEffectInstance(StatusEffects.STRENGTH, 960, 0),
				new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 3600, 0));
		}
		return preview;
	}

	boolean hasContent(boolean editing) {
		update(editing);
		return motion.visible();
	}

	private void update(boolean editing) {
		MinecraftClient mc = MinecraftClient.getInstance();
		List<StatusEffectInstance> live = new ArrayList<>();
		if (mc.player != null) {
			for (StatusEffectInstance effect : mc.player.getStatusEffects()) if (effect.shouldShowIcon()) live.add(effect);
		}
		boolean previewing = live.isEmpty() && editing;
		List<StatusEffectInstance> source = previewing ? preview() : live;
		for (Row row : rows.values()) row.present = false;
		for (StatusEffectInstance effect : source) {
			Row row = rows.computeIfAbsent(effect.getEffectType(), Row::new);
			row.effect = effect;
			row.present = true;
		}
		ordered.clear();
		rows.values().removeIf(row -> !row.present && row.shown.value() <= 0.001f && row.shown.target() < 0.5f);
		for (Row row : rows.values()) {
			row.shown.curve(row.present ? Tween.SNAPPY : Tween.BACK);
			row.shown.update(row.present);
			if (row.amplifier != row.effect.getAmplifier() || row.name.isEmpty()) {
				row.amplifier = row.effect.getAmplifier();
				row.name = row.type.value().getName().getString() + (settings.level.on() && row.amplifier > 0 ? " " + (row.amplifier + 1) : "");
			}
			ordered.add(row);
		}
		if (settings.sort.is("Time")) {
			ordered.sort(Comparator.comparingInt(row -> row.effect.isInfinite() ? Integer.MAX_VALUE : row.effect.getDuration()));
		} else {
			ordered.sort(Comparator.comparing(row -> row.name));
		}
		motion.update(!ordered.isEmpty() && (previewing || !live.isEmpty() || hasRows()) || settings.always.on() || editing);
	}

	private boolean hasRows() {
		for (Row row : ordered) if (row.shown.value() > 0.001f) return true;
		return false;
	}

	private boolean expiring(StatusEffectInstance effect) {
		return settings.warn.on() && !effect.isInfinite() && effect.getDuration() <= settings.warnSeconds.f() * 20f;
	}

	/** Draws at (x, y) and returns {width, height}. */
	float[] render(DrawContext ctx, float x, float y, boolean editing) {
		update(editing);
		SdfFont font = Fonts.regular();
		float w = 92f;
		float presence = 0f;
		for (Row row : ordered) {
			float anim = Math.max(0f, row.shown.value());
			w = Math.max(w, font.width(row.name, BkHud.LABEL) + 73f);
			presence += anim;
		}
		float h = presence <= 0.001f ? BkHud.TAB : BkHud.LIST_TOP + BkHud.ROW * presence + 3f;
		w = motion.width(w);
		h = motion.height(h);
		if (!motion.push(ctx, x, y, w, h, 1f)) return new float[]{w, h};
		float tab = BkHud.tabWidth(TITLE, true);
		if (presence <= 0.001f) {
			BkHud.panel(ctx, x + (w - tab) / 2f, y, tab, BkHud.TAB);
		} else {
			BkHud.joined(ctx, x, y, w, h, tab);
		}
		BkHud.tab(ctx, x, y, w, TITLE, Icons.FLASK_CONICAL, BkHud.white(1f));
		ctx.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + Math.max(20f, h)));
		float offset = BkHud.LIST_TOP;
		boolean first = true;
		for (Row row : ordered) {
			float anim = Math.max(0f, row.shown.value());
			if (anim <= 0f) continue;
			float a = Math.min(1f, anim);
			float off = -4.5f + 4.5f * anim;
			float rowY = y + offset + off;
			if (!first) Render2D.rect(ctx, x, rowY, w, 0.5f, BkHud.white(0.02f * a));
			first = false;
			int color = expiring(row.effect) ? BkHud.EXPIRING : 0xFFFFFFFF;
			int faded = BkHud.fade(color, a);
			// The effect's icon, pixel art: on whole pixels.
			ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(row.type), Math.round(x + 8f * anim), Math.round(rowY + 4f), 10, 10,
				a * Render2D.opacity());
			Render2D.textMiddle(ctx, font, row.name, x + 21f * anim, rowY + BkHud.ROW / 2f, BkHud.LABEL, faded);
			float right = x + w - 7f * anim;
			float textTop = Render2D.middle(font, rowY + BkHud.ROW / 2f, BkHud.LABEL);
			if (!row.effect.isInfinite() && row.effect.getDuration() < 999_999_999) {
				// This mod's "1:05", its seconds rolling as they count down.
				int total = row.effect.getDuration() / 20;
				if (row.minutes != total / 60 || row.minutesText == null) {
					row.minutes = total / 60;
					row.minutesText = row.minutes + ":";
				}
				row.seconds.update(total % 60, font, BkHud.LABEL);
				float secondsWidth = row.seconds.width(font, BkHud.LABEL);
				float start = right - font.width(row.minutesText, BkHud.LABEL) - secondsWidth;
				Render2D.text(ctx, font, row.minutesText, start, textTop, BkHud.LABEL, faded);
				row.seconds.render(ctx, font, start + font.width(row.minutesText, BkHud.LABEL), textTop, BkHud.LABEL, faded);
			} else {
				Render2D.text(ctx, font, "\u221E", right - font.width("\u221E", BkHud.LABEL), textTop, BkHud.LABEL, faded);
			}
			offset += BkHud.ROW * anim;
		}
		ctx.disableScissor();
		motion.pop(ctx);
		return new float[]{w, h};
	}
}
