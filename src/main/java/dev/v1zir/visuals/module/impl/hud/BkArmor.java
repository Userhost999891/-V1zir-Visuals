package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.gui.hud.bk.BkMotion;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Armor in bkclient's look, its ArmorHud: a small pill for every piece worn, from the helmet down (or side by side),
 * with a ring that empties as the piece wears out, green, then orange, then red (or the percentage, or both), a thin
 * divider and the piece.
 * <p>
 * Ported from bkclient's ArmorHud (Copyright (c) 2026 bkclient, used under its licence, see THIRD_PARTY_NOTICES.md):
 * the sizes, the ring, the colours and the thresholds. Changes: this mod's renderer.
 */
final class BkArmor {
	private static final float PANEL_W = 40f;
	private static final float PANEL_H = 20f;
	private static final int HIGH = 0xFFA0DC2D;
	private static final int MID = 0xFFFF9628;
	private static final int LOW = 0xFFF03737;
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final List<ItemStack> PREVIEW = List.of(new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE),
		new ItemStack(Items.NETHERITE_LEGGINGS), new ItemStack(Items.NETHERITE_BOOTS));
	private static final float[] PREVIEW_DURABILITY = {0.84f, 0.61f, 0.38f, 0.18f};
	private static final String[] PERCENT = new String[101];

	static {
		for (int i = 0; i <= 100; i++) PERCENT[i] = i + "%";
	}

	private final ArmorModule settings;
	private final BkMotion motion = new BkMotion();
	private final List<ItemStack> stacks = new ArrayList<>(4);
	private boolean preview;

	BkArmor(ArmorModule settings) {
		this.settings = settings;
	}

	private float panelWidth() {
		return settings.wear.is("Rings and percent") ? 60f : PANEL_W;
	}

	private void refresh(boolean editing) {
		stacks.clear();
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null) {
			for (EquipmentSlot slot : SLOTS) {
				ItemStack stack = mc.player.getEquippedStack(slot);
				if (!stack.isEmpty()) stacks.add(stack);
			}
		}
		preview = stacks.isEmpty() && editing;
		if (preview) stacks.addAll(PREVIEW);
		motion.update(!stacks.isEmpty());
	}

	boolean hasContent(boolean editing) {
		refresh(editing);
		return motion.visible();
	}

	static float durability(ItemStack stack) {
		if (!stack.isDamageable() || stack.getMaxDamage() <= 0) return 1f;
		return Math.max(0f, Math.min(1f, (stack.getMaxDamage() - stack.getDamage()) / (float) stack.getMaxDamage()));
	}

	/** bkclient's durability colour: green over half, orange over a quarter, red under. */
	static int durabilityColor(float durability) {
		return durability > 0.5f ? HIGH : durability > 0.25f ? MID : LOW;
	}

	/** Draws at (x, y) and returns {width, height}. */
	float[] render(DrawContext ctx, float x, float y, boolean editing) {
		refresh(editing);
		int count = stacks.size();
		float spacing = settings.spacing.f();
		boolean horizontal = settings.horizontal.on();
		float pw = panelWidth();
		float w = horizontal ? Math.max(1, count) * pw + Math.max(0, count - 1) * spacing : pw;
		float h = horizontal || count == 0 ? PANEL_H : count * PANEL_H + (count - 1) * spacing;
		w = motion.width(w);
		h = motion.height(h);
		if (!motion.push(ctx, x, y, w, h, 1f)) return new float[]{w, h};
		float py = y;
		for (int i = 0; i < count; i++) {
			ItemStack stack = stacks.get(i);
			float durability = preview ? PREVIEW_DURABILITY[i % PREVIEW_DURABILITY.length] : durability(stack);
			piece(ctx, x + (horizontal ? i * (pw + spacing) : 0f), py, pw, stack, durability);
			if (!horizontal) py += PANEL_H + spacing;
		}
		motion.pop(ctx);
		return new float[]{w, h};
	}

	private void piece(DrawContext ctx, float px, float py, float pw, ItemStack stack, float durability) {
		BkHud.panel(ctx, px, py, pw, PANEL_H);
		float ringX = px + 11f;
		float ringY = py + 10f;
		int color = settings.accentRings.on() ? Theme.accent() : durabilityColor(durability);
		if (!settings.wear.is("Percent")) {
			BkHud.ring(ctx, ringX, ringY, 3.5f, 0.9f, durability, ColorUtil.withAlpha(0x000000, 72), color);
		}
		float extra = pw - PANEL_W;
		if (!settings.wear.is("Rings")) {
			SdfFont font = Fonts.medium();
			String label = PERCENT[Math.round(durability * 100f)];
			float cx = px + (settings.wear.is("Rings and percent") ? 28f : 11f);
			BkHud.centred(ctx, font, label, cx, ringY, 6f, color);
		}
		Render2D.round(ctx, px + 19f + extra, ringY - 2.5f, 1f, 5f, 0.5f, ColorUtil.withAlpha(0x000000, 96));
		if (Render2D.opacity() < 0.5f) return;
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(px + 23.5f + extra, py + 4.5f);
		m.scale(0.6875f, 0.6875f);
		ctx.drawItem(stack, 0, 0);
		m.popMatrix();
	}
}
