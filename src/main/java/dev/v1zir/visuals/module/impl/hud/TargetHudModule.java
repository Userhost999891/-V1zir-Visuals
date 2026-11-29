package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Heads;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.world.Effects;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import dev.v1zir.visuals.util.Tween;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;

import java.util.Locale;

/**
 * Panel with the head, name, health and distance of the current target, in one of three styles: Aesthetic (the
 * client's own), and Classic and Card, whose layouts and animations (contents sliding in from the panel's edges with
 * a small overshoot, health and absorption easing, the armour sliding out from under the panel, a food item pulsing
 * while it is eaten) are adapted from bkclient's Target HUD (Copyright (c) 2026 bkclient, see THIRD_PARTY_NOTICES.md).
 */
public final class TargetHudModule extends HudModule {
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
	private static final EquipmentSlot[] CARD_ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	public final ModeSetting style = add(new ModeSetting("Style", "Aesthetic", "Aesthetic", "Classic", "Card"));
	/** Classic: the armour under the panel, with its durability, as icons, or not at all. */
	public final ModeSetting armor = add(new ModeSetting("Armor", "Number", "None", "Number", "Icon").visibleIf(() -> look().equals("Classic")));
	public final BoolSetting cardArmor = add(new BoolSetting("Card armor", true).visibleIf(() -> look().equals("Card")));
	public final ModeSetting headSide = add(new ModeSetting("Head side", "Left", "Left", "Right").visibleIf(() -> look().equals("Card")));
	public final ModeSetting hpBadge = add(new ModeSetting("HP badge", "HP", "HP", "Heart").visibleIf(() -> look().equals("Card")));

	// Classic and Card: their tweens (bkclient's timings and curves).
	private final Tween content = new Tween(300, 0f, Tween.SIZE);
	private final Tween healthTween = new Tween(300, 0f, Tween.SNAPPY);
	private final Tween golden = new Tween(300, 0f, Tween.SNAPPY);
	private final Tween number = new Tween(300, 0f, Tween.EASE_IN_OUT);
	private final Tween itemsWidth = new Tween(300, 0f, Tween.SNAPPY);
	private final Tween eating = new Tween(150, 0f, Tween.SNAPPY);
	private final Tween[] items = {new Tween(300, 0f, Tween.SNAPPY), new Tween(300, 0f, Tween.SNAPPY),
		new Tween(300, 0f, Tween.SNAPPY), new Tween(300, 0f, Tween.SNAPPY)};
	/** Multiplied into a player's face at the height of a hit. */
	private static final int HURT_TINT = 0xFFFF7A7A;
	private final Anim health = new Anim(1f, 8f);
	private final Anim healthLag = new Anim(1f, 2.5f);
	private final Anim appear = new Anim(0f, 10f);
	private LivingEntity last;
	/** Texts rebuilt only when their value changes, not every frame. */
	private final NumberText info = new NumberText(1, " HP");
	private final NumberText distance = new NumberText(1, "m");
	private LivingEntity nameOf;
	private int nameSecond;
	private SdfFont nameFont;
	private float nameMax;
	private String name = "";

	public TargetHudModule() {
		super("Target Hud", "Information about your opponent", 0.56f, 0.6f);
		setSubCategory("Widgets");
	}

	@Override
	public boolean showInList() {
		return false;
	}

	@Override
	public boolean hasContent() {
		LivingEntity target = Effects.target();
		appear.target(target != null || editing() ? 1f : 0f);
		return appear.get() > 0.01f;
	}

	/** The style drawn: with the HUD in bkclient's look (Theme, HUD style) its Classic stands in for Aesthetic. */
	private String look() {
		return BkHud.on() && style.is("Aesthetic") ? "Classic" : style.get();
	}

	@Override
	protected void render(DrawContext ctx, float tickDelta, float x, float y) {
		LivingEntity target = Effects.target();
		if (target == null && editing()) target = mc.player;
		if (target != null) last = target;
		if (last == null) return;
		LivingEntity e = last;
		String look = look();
		if (!look.equals("Aesthetic")) {
			float a = appear.value();
			Render2D.setAlpha(a);
			// The contents come in once the panel is all there, and go before it.
			content.update(a >= 0.99f);
			float max = Math.max(1f, e.getMaxHealth());
			float hp = Math.max(0f, e.getHealth());
			healthTween.update(Math.min(1f, hp / max));
			golden.update(Math.min(1f, e.getAbsorptionAmount() / 20f));
			number.update(hp);
			eating.update(e.isUsingItem() && e.getActiveItem().contains(DataComponentTypes.FOOD));
			if (look.equals("Card")) card(ctx, e, x, y, hp, max);
			else classic(ctx, e, tickDelta, x, y);
			Render2D.setAlpha(1f);
			return;
		}

		SdfFont bold = Fonts.semibold();
		SdfFont font = Fonts.medium();
		float w = 128f;
		float h = 38f;
		width = w;
		height = h;
		float a = appear.value();
		Render2D.setAlpha(a);

		float max = Math.max(1f, e.getMaxHealth());
		float hp = Math.max(0f, e.getHealth());
		float absorption = e.getAbsorptionAmount();
		health.target(Math.min(1f, hp / max));
		healthLag.target(Math.min(1f, hp / max));
		float hpFrac = health.get();
		float lagFrac = healthLag.get();

		panel(ctx, x, y, w, h, 7f);
		// Hurt flash.
		if (e.hurtTime > 0) {
			Render2D.round(ctx, x, y, w, h, 7f, ColorUtil.withAlpha(0xFF3B4F, Math.round(e.hurtTime * 7f)));
		}
		float avatar = 26f;
		float ax = x + 6f;
		float ay = y + 6f;
		Render2D.shadow(ctx, ax, ay, avatar, avatar, 5f, 6f, ColorUtil.withAlpha(Theme.accent(), 90));
		// The face goes through the panel's own drawing (same fade and transform); a hit squashes and reddens it for a
		// moment. Players show their skin's face, other entities the face cut from their own texture, or an icon.
		float hurt = Math.min(1f, Math.max(0f, e.hurtTime - tickDelta) / 10f);
		float squash = 1f - hurt * 0.12f;
		float s = avatar * squash;
		float o = (avatar - s) / 2f;
		int tint = ColorUtil.lerp(0xFFFFFFFF, HURT_TINT, hurt);
		SkinTextures skin = Heads.skinOf(e);
		if (skin != null) {
			Heads.skin(ctx, skin, ax + o, ay + o, s, 5f * squash, tint);
		} else if (!Heads.face(ctx, e, tickDelta, ax + o, ay + o, s, 5f * squash, tint)) {
			Render2D.round(ctx, ax, ay, avatar, avatar, 5f, ColorUtil.withAlpha(Theme.accent(), 45));
			Render2D.icon(ctx, e instanceof PlayerEntity ? Icons.USER : Icons.SKULL, ax + avatar / 2f, ay + avatar / 2f, 14f, Theme.accent());
		}
		Render2D.outline(ctx, ax, ay, avatar, avatar, 5f, 1f, ColorUtil.withAlpha(0xFFFFFF, 30));

		float tx = ax + avatar + 6f;
		float tw = x + w - 6f - tx;
		// Checked again every second, so a renamed entity still updates.
		if (e != nameOf || e.age / 20 != nameSecond || bold != nameFont || tw != nameMax) {
			nameOf = e;
			nameSecond = e.age / 20;
			nameFont = bold;
			nameMax = tw;
			name = bold.trim(e.getName().getString(), 8f, tw);
		}
		Render2D.text(ctx, bold, name, tx, y + 5f, 8f, Theme.text());
		String info = this.info.set(hp + absorption);
		String dist = mc.player != null ? distance.set(e.distanceTo(mc.player)) : "";
		Render2D.text(ctx, font, info, tx, y + 15.5f, 6.5f, Theme.textDim());
		float dw = mc.player != null ? distance.width(font, 6.5f) : 0f;
		Render2D.text(ctx, font, dist, x + w - 6f - dw, y + 15.5f, 6.5f, Theme.textFaint());

		// Health bar: trailing "damage" part, then the animated gradient fill.
		float bx = tx;
		float by = y + h - 10f;
		float bw = tw;
		float bh = 4f;
		Render2D.round(ctx, bx, by, bw, bh, 2f, ColorUtil.withAlpha(0xFFFFFF, 20));
		if (lagFrac > hpFrac) Render2D.round(ctx, bx, by, bw * lagFrac, bh, 2f, ColorUtil.withAlpha(0xFFFFFF, 70));
		int accent = Theme.accent();
		int accent2 = Theme.accent2();
		Render2D.glow(ctx, bx, by, bw * hpFrac, bh, 2f, 5f, ColorUtil.withAlpha(accent, 90), ColorUtil.withAlpha(accent2, 90));
		Render2D.gradientH(ctx, bx, by, bw * hpFrac, bh, 2f, accent, accent2);
		if (absorption > 0) {
			float af = Math.min(1f, absorption / max);
			Render2D.round(ctx, bx, by - 2.5f, bw * af, 1.5f, 0.75f, 0xFFFFD34D);
		}
		Render2D.setAlpha(1f);
	}

	// ------------------------------------------------------------------ Classic

	private void classic(DrawContext ctx, LivingEntity e, float tickDelta, float x, float y) {
		float w = 103f;
		float h = 31f;
		width = w;
		height = h;
		float c = content.value();
		SdfFont regular = Fonts.medium();
		SdfFont semibold = Fonts.semibold();
		// The armour first, so that it slides out from under the panel.
		if (!armor.is("None")) armorRow(ctx, e, x, y, w, h, c, semibold);
		panel(ctx, x, y, w, h, 7f);
		ctx.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + h));
		face(ctx, e, tickDelta, x + 6f * c, y + 6f, 19f, 3f);
		String value = formatHealth(number.value());
		float vw = semibold.width(value, 6f);
		String name = regular.trim(e.getName().getString(), 7f, Math.max(10f, w - 40f - vw));
		Render2D.text(ctx, regular, name, x + 30f, y + 3f + 6f * c, 7f, Theme.text());
		Render2D.text(ctx, semibold, value, x + w - 7f - vw, y + 4f + 6f * c, 6f, Theme.accent());
		float by = y + h - 6f - 6f * c;
		float bw = 65f;
		Render2D.round(ctx, x + 30f, by, bw, 3f, 0.7f, ColorUtil.withAlpha(0xFFFFFF, 30));
		Render2D.round(ctx, x + 30f, by, bw * Anim.clamp01(healthTween.value()), 3f, 0.7f, Theme.accent());
		float gold = Anim.clamp01(golden.value());
		if (gold > 0.001f) Render2D.round(ctx, x + 30f + bw * (1f - gold), by, bw * gold, 3f, 0.7f, 0xFFFFDC51);
		ctx.disableScissor();
	}

	/** Classic: the armour (feet to head) and the held items in small pills sliding out from under the panel. */
	private void armorRow(DrawContext ctx, LivingEntity e, float x, float y, float w, float h, float c, SdfFont font) {
		boolean icons = armor.is("Icon");
		ItemStack[] hands = {e.getMainHandStack(), e.getOffHandStack()};
		float total = 0f;
		for (EquipmentSlot slot : ARMOR) {
			ItemStack stack = e.getEquippedStack(slot);
			if (stack.isEmpty()) continue;
			total += (icons ? 11f : 5f + font.width(durability(stack), 6f)) + 2f;
		}
		if (icons) for (ItemStack hand : hands) if (!hand.isEmpty()) total += 13f;
		float off = -itemsWidth.update(total - 2f) / 2f;
		int pill = ColorUtil.withAlpha(Theme.preset().base(), 200);
		for (int i = 0; i < ARMOR.length; i++) {
			ItemStack stack = e.getEquippedStack(ARMOR[i]);
			float anim = c * items[i].update(!stack.isEmpty());
			if (stack.isEmpty() && anim < 0.01f) continue;
			String percent = durability(stack);
			float pw = icons ? 11f : 5f + font.width(percent, 6f);
			float ph = icons ? 11f : 9f;
			float px = x + w / 2f + off;
			float py = y + h - 4f + 6f * anim;
			Render2D.setAlpha(appear.value() * anim);
			Render2D.round(ctx, px, py, pw, ph, 1.5f, pill);
			if (!stack.isEmpty() && anim > 0.5f) {
				if (icons) item(ctx, stack, px + pw / 2f - 8f, py + ph / 2f - 8f, 0.7f);
				else Render2D.text(ctx, font, percent, px + 3f, py + 2f, 6f, Theme.text());
			}
			off += (pw + 2f) * anim;
		}
		if (icons) {
			boolean eatingNow = e.isUsingItem() && e.getActiveItem().contains(DataComponentTypes.FOOD);
			for (ItemStack hand : hands) {
				if (hand.isEmpty()) continue;
				float px = x + w / 2f + off;
				float py = y + h - 4f + 6f * c;
				// The food being eaten pulses.
				float pulse = eatingNow && e.getActiveItem() == hand ? 0.5f + 0.5f * eating.value() * (0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 100.0)) : 1f;
				Render2D.setAlpha(appear.value() * c * pulse);
				Render2D.round(ctx, px, py, 11f, 11f, 1.5f, pill);
				if (c > 0.5f) item(ctx, hand, px + 5.5f - 8f, py + 5.5f - 8f, 0.7f);
				off += 13f * c;
			}
		}
		Render2D.setAlpha(appear.value());
	}

	// ------------------------------------------------------------------ Card

	private void card(DrawContext ctx, LivingEntity e, float x, float y, float hp, float max) {
		float w = 132f;
		float h = cardArmor.on() ? 40f : 30f;
		width = w;
		height = h;
		float c = Anim.clamp01(content.value());
		Render2D.setAlpha(appear.value() * Math.max(c, 0.001f));
		panel(ctx, x, y, w, h, 7f);
		Render2D.setAlpha(appear.value() * c);
		float pad = 6f;
		boolean right = headSide.is("Right");
		float head = h - pad * 2f;
		float headX = right ? x + w - pad - head : x + pad;
		float left = right ? x + pad : headX + head + 6f;
		float rightEdge = right ? headX - 6f : x + w - pad;
		ctx.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + h));
		face(ctx, e, 0f, headX, y + pad, head, 3f);
		float fraction = Anim.clamp01(hp / max);
		int tone = fraction > 0.6f ? 0xFF4ADE80 : fraction > 0.3f ? 0xFFFACC15 : 0xFFF87171;
		SdfFont badgeFont = Fonts.semibold();
		boolean heart = hpBadge.is("Heart");
		String value = String.valueOf(Math.round(number.value()));
		String label = heart ? value : value + " HP";
		float badgeW = badgeFont.width(label, 6f) + 8f + (heart ? 7f : 0f);
		float badgeX = rightEdge - badgeW;
		float badgeY = y + pad;
		Render2D.round(ctx, badgeX, badgeY, badgeW, 10f, 3f, ColorUtil.withAlpha(tone, 46));
		Render2D.textMiddle(ctx, badgeFont, label, badgeX + 4f, badgeY + 5f, 6f, tone);
		if (heart) Render2D.icon(ctx, Icons.HEART, badgeX + badgeW - 7f, badgeY + 5f, 6f, tone);
		SdfFont nameFont = Fonts.medium();
		String name = nameFont.trim(e.getName().getString(), 7f, Math.max(10f, badgeX - 4f - left));
		Render2D.text(ctx, nameFont, name, left, y + pad + 1f, 7f, Theme.text());
		if (cardArmor.on()) {
			float slotY = y + h - pad - 10f;
			float slotX = left;
			for (EquipmentSlot slot : CARD_ARMOR) {
				ItemStack stack = e.getEquippedStack(slot);
				if (stack.isEmpty()) Render2D.icon(ctx, Icons.X, slotX + 5f, slotY + 4.5f, 6f, ColorUtil.withAlpha(Theme.textDim(), 120));
				else if (c > 0.5f) item(ctx, stack, slotX - 3f, slotY - 3.5f, 0.75f);
				slotX += 13f;
			}
			float handX = rightEdge - 12f;
			for (ItemStack hand : new ItemStack[]{e.getMainHandStack(), e.getOffHandStack()}) {
				if (hand.isEmpty()) continue;
				if (c > 0.5f) item(ctx, hand, handX - 2f, slotY - 4.5f, 0.75f);
				handX -= 13f;
			}
		}
		ctx.disableScissor();
	}

	// ------------------------------------------------------------------ shared

	/** The target's face (a player's skin, another entity's own face, or an icon) in a rounded square. */
	private void face(DrawContext ctx, LivingEntity e, float tickDelta, float x, float y, float size, float radius) {
		SkinTextures skin = Heads.skinOf(e);
		if (skin != null) {
			Heads.skin(ctx, skin, x, y, size, radius, 0xFFFFFFFF);
		} else if (!Heads.face(ctx, e, tickDelta, x, y, size, radius, 0xFFFFFFFF)) {
			Render2D.round(ctx, x, y, size, size, radius, ColorUtil.withAlpha(Theme.accent(), 45));
			Render2D.icon(ctx, e instanceof PlayerEntity ? Icons.USER : Icons.SKULL, x + size / 2f, y + size / 2f, size * 0.55f, Theme.accent());
		}
	}

	private static String formatHealth(float hp) {
		float rounded = Math.round(hp * 10f) / 10f;
		return rounded % 1f == 0f ? Integer.toString((int) rounded) : String.format(Locale.ROOT, "%.1f", rounded);
	}

	/** The share of an item's durability left, as a percentage (100% for items that do not wear). */
	private static String durability(ItemStack stack) {
		if (stack.isEmpty() || !stack.isDamageable()) return "100%";
		int max = stack.getMaxDamage();
		if (stack.getDamage() >= max) return "0%";
		return Math.round(100.0 - stack.getDamage() * 100.0 / max) + "%";
	}
}
