package dev.v1zir.visuals.module.impl.visuals;

import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * bkclient's nametags, ported: one dark pill over each player holding, left to right, the off hand's item, the team
 * prefix, the name, the health in a chip coloured from green through orange to red, the armour from the helmet down
 * (a cross in an empty slot) and the main hand's item; the enchantments in short letters over each item and its
 * durability as a thin bar and a percentage under it. Items slide in and out as they come and go, and with Simplify
 * at distance only the name and health are left far away. Drawn over everything, like bkclient's, smaller further off.
 * A tag fades and grows in as its player comes into range, and fades out where they were when they go (or die).
 * With the Pills style the same placing, fading and sizing carries PillNametags' pills instead of the plate.
 * <p>
 * Ported from bkclient's SimpleNametags, NameTagCache, NameTagEntry and NameTagAnimations (Copyright (c) 2026
 * bkclient, used under its licence, see THIRD_PARTY_NOTICES.md). Changes: drawn on the screen over the world instead of
 * as a billboard in it (the same look, always on top); this mod's fonts and item drawing; no friends, voice chat icon
 * or server health sources; the size by distance is this mod's (bkclient's DistanceScale was not available).
 */
final class BkNametags {
	// bkclient's dark palette.
	private static final int BACKGROUND = 0xFF050505;
	private static final int BORDER = 0xFF2C2C2C;
	private static final int FOREGROUND = 0xFFFAFAFA;
	private static final int SUCCESS = 0xFF86EFAC;
	private static final int CAUTION = 0xFFC2410C;
	private static final int DANGER = 0xFFB91C1C;
	private static final int ENCHANT = 0xFFC9A6FF;
	/** bkclient's units (its 14 point text, 16 unit items) to GUI pixels at size 1. */
	private static final float UNIT = 0.5f;
	private static final float TEXT = 14f;
	private static final String[] PERCENT = new String[101];
	private static final Map<ItemEnchantmentsComponent, String[]> ENCHANTS = new WeakHashMap<>();
	private static final String[] NONE = new String[0];
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	static {
		for (int i = 0; i <= 100; i++) PERCENT[i] = i + "%";
	}

	private final NametagsModule settings;
	private final PillNametags pills;
	private final Int2ObjectOpenHashMap<Slots> slots = new Int2ObjectOpenHashMap<>();
	private final List<Slots> order = new ArrayList<>();
	/** The world the tags belong to: another one starts them over. */
	private Object world;
	/** How far the tag being drawn has come in: its items, which cannot fade, shrink with it instead. */
	private float fade = 1f;
	private final Matrix4f viewProjection = new Matrix4f();
	private final Vector4f point = new Vector4f();

	BkNametags(NametagsModule settings) {
		this.settings = settings;
		this.pills = new PillNametags(settings);
	}

	void clear() {
		slots.clear();
	}

	/**
	 * How far above a player's top their tag reaches, in blocks at a distance: it hangs from half a block over the
	 * head and reaches 16 of bkclient's units above that point on the screen (the plate), or half the pills' height.
	 */
	float top(float distance) {
		MinecraftClient mc = MinecraftClient.getInstance();
		float scale = settings.scale.f() * UNIT * MathHelper.clamp(1.25f - distance / 48f, 0.55f, 1f);
		double fov = Math.toRadians(mc.options.getFov().getValue());
		float perPixel = (float) (distance * 2.0 * Math.tan(fov / 2.0) / Math.max(1, mc.getWindow().getScaledHeight()));
		float above = settings.pills() ? PillNametags.HEIGHT / 2f : 16f;
		return 0.5f + above * scale * perPixel;
	}

	/** A tag: its player, how far it has come in, and the items it shows, eased in and out. */
	private static final class Slots {
		/** The tag coming in (0 to 1) as its player is in range, going as they are not. */
		final Anim in = new Anim(0f, 11f);
		float shown;
		AbstractClientPlayerEntity player;
		final Anim left = new Anim(0f, 14f);
		final Anim right = new Anim(0f, 14f);
		final Anim[] armor = {new Anim(0f, 14f), new Anim(0f, 14f), new Anim(0f, 14f), new Anim(0f, 14f)};
		final Anim armorRow = new Anim(0f, 14f);
		/** Whether its items show: false once it is far with Simplify at distance (back when it is a little nearer). */
		boolean near = true;
		boolean seen;
	}

	void render(DrawContext ctx, float tickDelta, List<AbstractClientPlayerEntity> players) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null) return;
		if (mc.world != world) {
			world = mc.world;
			slots.clear();
		}
		if (players.isEmpty() && slots.isEmpty()) return;
		viewProjection.set(WorldEffectRenderer.projection()).mul(WorldEffectRenderer.view());
		float sw = ctx.getScaledWindowWidth();
		float sh = ctx.getScaledWindowHeight();
		for (Slots s : slots.values()) s.seen = false;
		for (AbstractClientPlayerEntity player : players) {
			Slots s = slots.computeIfAbsent(player.getId(), id -> new Slots());
			s.seen = true;
			s.player = player;
		}
		// The tags of players gone a moment ago fade out where they were.
		order.clear();
		for (Slots s : slots.values()) {
			s.shown = s.in.target(s.seen ? 1f : 0f).get();
			if (s.seen || s.shown > 0.01f) order.add(s);
		}
		slots.values().removeIf(s -> !s.seen && s.shown <= 0.01f);
		// Far ones first, so the near ones are drawn over them.
		order.sort(Comparator.comparingDouble(s -> -s.player.squaredDistanceTo(WorldEffectRenderer.camX, WorldEffectRenderer.camY, WorldEffectRenderer.camZ)));
		SdfFont font = Fonts.medium();
		for (Slots s : order) {
			AbstractClientPlayerEntity player = s.player;
			double x = MathHelper.lerp(tickDelta, player.lastRenderX, player.getX()) - WorldEffectRenderer.camX;
			double y = MathHelper.lerp(tickDelta, player.lastRenderY, player.getY()) + player.getHeight() + 0.5 - WorldEffectRenderer.camY;
			double z = MathHelper.lerp(tickDelta, player.lastRenderZ, player.getZ()) - WorldEffectRenderer.camZ;
			point.set((float) x, (float) y, (float) z, 1f);
			viewProjection.transform(point);
			if (point.w < 0.05f) continue;
			float sx = (point.x / point.w * 0.5f + 0.5f) * sw;
			float sy = (0.5f - point.y / point.w * 0.5f) * sh;
			if (sx < -200f || sy < -60f || sx > sw + 200f || sy > sh + 60f) continue;
			float distance = (float) Math.sqrt(x * x + y * y + z * z);
			// Coming in, the tag also grows the last bit to its size.
			float scale = settings.scale.f() * UNIT * MathHelper.clamp(1.25f - distance / 48f, 0.55f, 1f) * (0.9f + 0.1f * s.shown);
			// Behind the click GUI in the world it is behind it, as its player is.
			float shown = s.shown * (1f - WorldGui.hides(sx - 60f * scale, sy - 12f * scale, 120f * scale, 24f * scale, distance));
			if (shown < 0.01f) continue;
			float alpha = Render2D.alpha();
			Render2D.setAlpha(alpha * shown);
			fade = shown;
			if (settings.pills()) pills.draw(ctx, player, distance, sx, sy, scale);
			else draw(ctx, font, player, s, distance, sx, sy, scale);
			Render2D.setAlpha(alpha);
		}
		fade = 1f;
	}

	private void draw(DrawContext ctx, SdfFont font, AbstractClientPlayerEntity player, Slots s, float distance, float sx, float sy, float scale) {
		boolean simplify = settings.simplify.on();
		float far = settings.simplifyDistance.f();
		if (!simplify) s.near = true;
		else if (s.near && distance > far + 4f) s.near = false;
		else if (!s.near && distance < far) s.near = true;
		boolean hideEmpty = settings.hideEmpty.on();
		ItemStack off = player.getOffHandStack();
		ItemStack main = player.getMainHandStack();
		float left = s.left.target(settings.leftHand.on() && s.near && (!hideEmpty || !off.isEmpty()) ? 1f : 0f).get();
		float right = s.right.target(settings.rightHand.on() && s.near && (!hideEmpty || !main.isEmpty()) ? 1f : 0f).get();
		ItemStack[] armor = new ItemStack[4];
		boolean anyArmor = false;
		float[] slotIn = new float[4];
		for (int i = 0; i < 4; i++) {
			armor[i] = player.getEquippedStack(ARMOR[i]);
			anyArmor |= !armor[i].isEmpty();
			slotIn[i] = s.armor[i].target(!hideEmpty || !armor[i].isEmpty() ? 1f : 0f).get();
		}
		float row = s.armorRow.target(settings.armorItems.on() && s.near && (anyArmor || !hideEmpty) ? 1f : 0f).get();

		String prefix = settings.prefix.on() ? prefix(player) : "";
		String name = player.getName().getString();
		float hp = player.getHealth() + player.getAbsorptionAmount();
		float max = Math.max(1f, player.getMaxHealth());
		String health = settings.hearts.is("Hearts")
			? MathHelper.ceil(hp / 2f) + "/" + MathHelper.ceil(max / 2f)
			: MathHelper.ceil(hp) + "HP";
		// The layout in bkclient's units, from the left: 6 padding, then each part and the 6 after it.
		float prefixW = prefix.isEmpty() ? 0f : font.width(prefix, TEXT);
		float nameW = font.width(name, TEXT);
		float healthW = font.width(health, TEXT);
		float leftW = (16f + 6f) * left;
		float rightW = (6f + 16f) * right;
		float armorW = 0f;
		float widest = 0f;
		for (int i = 0; i < 4; i++) {
			armorW += 16f * slotIn[i];
			if (i > 0) armorW += 6f * Math.max(slotIn[i], slotIn[i - 1]);
			widest = Math.max(widest, slotIn[i]);
		}
		armorW = (6f * widest + armorW) * row;
		float width = 6f + leftW + (prefix.isEmpty() ? 0f : prefixW + 6f) + nameW + 6f + healthW + 8f + armorW + rightW + 6f;
		boolean durability = settings.durability.on() && s.near && (shows(off, left) || shows(main, right) || anyDurability(armor, slotIn, row));
		float height = durability ? 36f : 32f;

		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(sx, sy);
		m.scale(scale, scale);
		float x = -width / 2f;
		if (settings.pillBackground.on()) {
			int bg = ColorUtil.withAlpha(BACKGROUND, Math.round(255f * settings.pillOpacity.f() / 100f));
			Render2D.round(ctx, x, -16f, width, height, 8f, bg);
		}
		float cx = x + 6f;
		if (left > 0.001f) item(ctx, off, cx, -8f, left, durability);
		cx += leftW;
		if (!prefix.isEmpty()) {
			Render2D.text(ctx, font, prefix, cx, -7f, TEXT, FOREGROUND);
			cx += prefixW + 6f;
		}
		Render2D.text(ctx, font, name, cx, -7f, TEXT, FOREGROUND);
		cx += nameW + 6f;
		// The health in a chip of its own colour, from green at full through orange to red.
		int tone = settings.coloredHp.on() ? healthColor(hp / max) : 0;
		int chip = tone == 0 ? 0xFF191919 : shade(tone, 0.55f, 0.22f);
		int ink = tone == 0 ? FOREGROUND : shade(tone, 1f, 0.66f);
		Render2D.round(ctx, cx, -10f, healthW + 8f, 20f, 4f, chip);
		Render2D.text(ctx, font, health, cx + 4f, -7f, TEXT, ink);
		cx += healthW + 8f;
		if (row > 0.001f) {
			float ax = cx + 6f * row * widest;
			for (int i = 0; i < 4; i++) {
				if (slotIn[i] > 0.001f) {
					if (armor[i].isEmpty()) Render2D.icon(ctx, Icons.X, ax + 8f, 0f, 9f, ColorUtil.fade(BORDER, row * slotIn[i]));
					else item(ctx, armor[i], ax, -8f, row * slotIn[i], durability);
				}
				ax += 16f * slotIn[i] * row;
				if (i < 3) ax += 6f * Math.max(slotIn[i], slotIn[i + 1]) * row;
			}
		}
		cx += armorW;
		if (right > 0.001f) item(ctx, main, cx + 6f * right, -8f, right, durability);
		m.popMatrix();
	}

	private static boolean shows(ItemStack stack, float in) {
		return in > 0.001f && percent(stack) >= 0;
	}

	private static boolean anyDurability(ItemStack[] armor, float[] in, float row) {
		if (row <= 0.001f) return false;
		for (int i = 0; i < 4; i++) if (in[i] > 0.001f && percent(armor[i]) >= 0) return true;
		return false;
	}

	/** An item at (x, y) (its top left, 16 units), faded in by a, with its count, enchantments and durability. */
	private void item(DrawContext ctx, ItemStack stack, float x, float y, float a, boolean durability) {
		if (stack.isEmpty()) return;
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(x + 8f, y + 8f);
		m.scale(a * fade, a * fade);
		ctx.drawItem(stack, -8, -8);
		m.popMatrix();
		SdfFont font = Fonts.medium();
		float alpha = Render2D.alpha();
		Render2D.setAlpha(alpha * a);
		if (settings.itemCount.on() && stack.getCount() > 1) {
			String count = Integer.toString(stack.getCount());
			Render2D.text(ctx, font, count, x + 16f - font.width(count, 8f), y + 8f, 8f, FOREGROUND);
		}
		if (settings.enchantments.on()) {
			String[] labels = enchantments(stack);
			float ty = y - 1f - labels.length * 6.5f;
			for (String label : labels) {
				Render2D.text(ctx, font, label, x + (16f - font.width(label, 6f)) / 2f, ty, 6f, ENCHANT);
				ty += 6.5f;
			}
		}
		if (durability) {
			int percent = percent(stack);
			if (percent >= 0) {
				float left = MathHelper.clamp((stack.getMaxDamage() - stack.getDamage()) / (float) stack.getMaxDamage(), 0f, 1f);
				int tint = healthColor(left);
				Render2D.round(ctx, x, y + 17f, 16f, 1.5f, 0.6f, BORDER);
				if (left > 0f) Render2D.round(ctx, x, y + 17f, 16f * left, 1.5f, 0.6f, tint);
				String text = PERCENT[percent];
				Render2D.text(ctx, font, text, x + (16f - font.width(text, 7f)) / 2f, y + 20f, 7f, tint);
			}
		}
		Render2D.setAlpha(alpha);
	}

	/** bkclient's health colours: green at full, orange at half, red at none. */
	private static int healthColor(float fraction) {
		float f = MathHelper.clamp(fraction, 0f, 1f);
		return f >= 0.5f ? ColorUtil.lerp(CAUTION, SUCCESS, (f - 0.5f) / 0.5f) : ColorUtil.lerp(DANGER, CAUTION, f / 0.5f);
	}

	/** The colour with its saturation times s and its brightness set to b (bkclient's dark chips and their text). */
	private static int shade(int color, float s, float b) {
		float[] hsv = ColorUtil.toHsv(color);
		return ColorUtil.fromHsv(hsv[0], hsv[1] * s, b, 255);
	}

	/** The share of durability left as a whole percentage (at least 1 until it breaks), or -1 for items that do not wear. */
	private static int percent(ItemStack stack) {
		if (stack == null || stack.isEmpty() || !stack.isDamageable()) return -1;
		int max = stack.getMaxDamage();
		int left = MathHelper.clamp(max - stack.getDamage(), 0, max);
		return left == 0 ? 0 : Math.max(1, Math.round(left * 100f / max));
	}

	/** The team prefix before the name in the player's display name, without colours, or "". */
	private static String prefix(AbstractClientPlayerEntity player) {
		String display = Formatting.strip(player.getDisplayName().getString());
		String name = player.getName().getString();
		if (display == null) return "";
		int at = display.indexOf(name);
		return at > 0 ? display.substring(0, at).trim() : "";
	}

	/** bkclient's short enchantment names (P for Protection, S for Sharpness...), with the level; at most three. */
	private static String[] enchantments(ItemStack stack) {
		ItemEnchantmentsComponent enchantments = stack.getEnchantments();
		if (enchantments.isEmpty()) return NONE;
		String[] cached = ENCHANTS.get(enchantments);
		if (cached != null) return cached;
		List<String> labels = new ArrayList<>();
		List<Object2IntMap.Entry<RegistryEntry<Enchantment>>> entries = new ArrayList<>(enchantments.getEnchantmentEntries());
		entries.sort(Comparator.comparing(e -> e.getKey().getKey().map(k -> k.getValue().toString()).orElse("")));
		for (Object2IntMap.Entry<RegistryEntry<Enchantment>> entry : entries) {
			String id = entry.getKey().getKey().map(k -> k.getValue().getPath()).orElse("");
			int level = entry.getIntValue();
			int maxLevel = entry.getKey().value().getMaxLevel();
			labels.add(shortName(id) + (maxLevel > 1 || level > 1 ? Integer.toString(level) : ""));
		}
		if (labels.size() > 3) {
			int extra = labels.size() - 2;
			labels = new ArrayList<>(labels.subList(0, 2));
			labels.add("+" + extra);
		}
		String[] result = labels.toArray(String[]::new);
		ENCHANTS.put(enchantments, result);
		return result;
	}

	private static String shortName(String id) {
		return switch (id) {
			case "protection" -> "P";
			case "fire_protection" -> "FP";
			case "blast_protection" -> "BP";
			case "projectile_protection" -> "PP";
			case "feather_falling" -> "FF";
			case "thorns" -> "T";
			case "respiration" -> "R";
			case "aqua_affinity" -> "AA";
			case "depth_strider" -> "DS";
			case "frost_walker" -> "FW";
			case "soul_speed" -> "SS";
			case "swift_sneak" -> "SN";
			case "unbreaking" -> "U";
			case "mending" -> "M";
			case "sharpness" -> "S";
			case "smite" -> "Sm";
			case "bane_of_arthropods" -> "BA";
			case "knockback" -> "K";
			case "fire_aspect" -> "FA";
			case "looting" -> "L";
			case "sweeping_edge" -> "SE";
			case "efficiency" -> "E";
			case "silk_touch" -> "ST";
			case "fortune" -> "F";
			case "power" -> "Pw";
			case "punch" -> "Pu";
			case "flame" -> "Fl";
			case "infinity" -> "I";
			case "loyalty" -> "Ly";
			case "impaling" -> "Im";
			case "riptide" -> "Rt";
			case "channeling" -> "Ch";
			case "multishot" -> "MS";
			case "quick_charge" -> "QC";
			case "piercing" -> "Pi";
			case "density" -> "D";
			case "breach" -> "B";
			case "wind_burst" -> "WB";
			case "lunge" -> "Lu";
			case "binding_curse" -> "CB";
			case "vanishing_curse" -> "CV";
			default -> {
				StringBuilder initials = new StringBuilder();
				for (String part : id.split("_")) if (!part.isEmpty()) initials.append(Character.toUpperCase(part.charAt(0)));
				yield initials.isEmpty() ? "?" : initials.toString();
			}
		};
	}
}
