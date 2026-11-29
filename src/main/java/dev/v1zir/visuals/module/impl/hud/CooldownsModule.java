package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.gui.hud.bk.BkMotion;
import dev.v1zir.visuals.mixin.ItemCooldownEntryAccessor;
import dev.v1zir.visuals.mixin.ItemCooldownManagerAccessor;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.util.Tween;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The item cooldowns running (ender pearls, chorus fruit, wind charges, shields...) in bkclient's look: a "Cooldowns"
 * tab melted into a panel of rows, each the item, its name and the time left in a dark badge with a ring that empties.
 * <p>
 * Ported from bkclient's Cooldowns and CooldownSnapshot (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): what it reads from the game, the time format, the layout and the animations. Changes: this
 * mod's renderer and settings.
 */
public final class CooldownsModule extends HudModule {
	private static final String TITLE = "Cooldowns";
	private static final String[] TENTHS = new String[601];
	private static final Map<Integer, String> MINUTES = new HashMap<>();

	public final BoolSetting header = add(new BoolSetting("Header", true));
	public final BoolSetting headerIcon = add(new BoolSetting("Header icon", true).visibleIf(header::on));
	/** The header tab melted into the panel of rows (bkclient's joined panel). */
	public final BoolSetting joined = add(new BoolSetting("Joined", true).visibleIf(header::on));
	public final BoolSetting fullHeader = add(new BoolSetting("Full header", false).visibleIf(header::on));
	public final BoolSetting itemIcons = add(new BoolSetting("Item icons", true));
	public final BoolSetting rings = add(new BoolSetting("Rings", true));
	public final BoolSetting badges = add(new BoolSetting("Badges", true));
	public final NumberSetting spacing = add(new NumberSetting("Spacing", 0, 0, 8, 1));
	public final ModeSetting order = add(new ModeSetting("Order", "Item", "Item", "Soonest"));
	public final BoolSetting always = add(new BoolSetting("Always display", false));

	private final BkMotion motion = new BkMotion();
	private final Map<Identifier, Label> labels = new HashMap<>();
	private final Map<Identifier, Row> rows = new LinkedHashMap<>();
	private final List<Row> visible = new ArrayList<>();
	private boolean hadContent;

	public CooldownsModule() {
		super("Cooldowns", "Item cooldowns with the time left", 0.2f, 0.12f);
		setSubCategory("Widgets");
	}

	@Override
	public boolean showInList() {
		return false;
	}

	private record Label(ItemStack stack, String name) {
	}

	/** One cooldown as read this frame. */
	record Entry(Identifier group, ItemStack item, String label, int remaining, int total) {
		float fraction() {
			return Math.max(0f, Math.min(1f, remaining / (float) Math.max(1, total)));
		}

		String time() {
			return formatTime(remaining);
		}
	}

	private static final class Row {
		Entry entry;
		final Tween reveal = new Tween(180L, 0f, Tween.EASE_IN_OUT);

		Row(Entry entry) {
			this.entry = entry;
		}
	}

	/** "3.4s" under a minute (to a tenth, "3s" on whole seconds), "1:05" from a minute up. */
	static String formatTime(int ticks) {
		int positive = Math.max(0, ticks);
		if (positive >= 1200) {
			int seconds = (positive + 19) / 20;
			if (MINUTES.size() >= 256) MINUTES.clear();
			return MINUTES.computeIfAbsent(seconds, s -> String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60));
		}
		int tenths = (positive + 1) / 2;
		String cached = TENTHS[tenths];
		if (cached == null) {
			cached = tenths % 10 == 0 ? tenths / 10 + "s" : String.format(Locale.ROOT, "%.1fs", tenths / 10f);
			TENTHS[tenths] = cached;
		}
		return cached;
	}

	/** The cooldowns running now, named after the item in the inventory that caused them. */
	List<Entry> read() {
		List<Entry> out = new ArrayList<>();
		if (mc.player == null) return out;
		ItemCooldownManager manager = mc.player.getItemCooldownManager();
		ItemCooldownManagerAccessor accessor = (ItemCooldownManagerAccessor) manager;
		Map<Identifier, ?> entries = accessor.v1zir$entries();
		if (entries.isEmpty()) {
			labels.clear();
			return out;
		}
		PlayerInventory inventory = mc.player.getInventory();
		for (int slot = 0; slot < inventory.size(); slot++) {
			ItemStack stack = inventory.getStack(slot);
			if (stack.isEmpty()) continue;
			Identifier group = manager.getGroup(stack);
			if (entries.containsKey(group)) labels.putIfAbsent(group, new Label(stack.copy(), stack.getName().getString()));
		}
		labels.keySet().retainAll(entries.keySet());
		int tick = accessor.v1zir$tick();
		for (Map.Entry<Identifier, ?> e : entries.entrySet()) {
			if (!(e.getValue() instanceof ItemCooldownEntryAccessor timer)) continue;
			int remaining = timer.v1zir$endTick() - tick;
			if (remaining <= 0) continue;
			Label label = labels.get(e.getKey());
			if (label == null && Registries.ITEM.containsId(e.getKey())) {
				Item item = Registries.ITEM.get(e.getKey());
				label = new Label(new ItemStack(item), item.getName().getString());
			}
			if (label == null) continue;
			out.add(new Entry(e.getKey(), label.stack(), label.name(), remaining, Math.max(1, timer.v1zir$endTick() - timer.v1zir$startTick())));
		}
		out.sort(Comparator.comparing(entry -> entry.group().toString()));
		return out;
	}

	private static List<Entry> sample() {
		return List.of(new Entry(Identifier.ofVanilla("ender_pearl"), new ItemStack(Items.ENDER_PEARL), Items.ENDER_PEARL.getName().getString(), 100, 160),
			new Entry(Identifier.ofVanilla("chorus_fruit"), new ItemStack(Items.CHORUS_FRUIT), Items.CHORUS_FRUIT.getName().getString(), 46, 100));
	}

	private void update() {
		List<Entry> entries = read();
		if (entries.isEmpty() && editing()) entries = sample();
		boolean content = !entries.isEmpty();
		boolean entering = content && !hadContent;
		hadContent = content;
		if (entering) rows.clear();
		Set<Identifier> active = new HashSet<>();
		for (Entry entry : entries) {
			active.add(entry.group());
			rows.computeIfAbsent(entry.group(), g -> new Row(entry)).entry = entry;
		}
		for (Row row : rows.values()) {
			if (entering) row.reveal.snap(1f);
			row.reveal.update(active.contains(row.entry.group()));
		}
		rows.entrySet().removeIf(e -> !active.contains(e.getKey()) && e.getValue().reveal.value() <= 0.001f);
		visible.clear();
		visible.addAll(rows.values());
		if (order.is("Soonest")) visible.sort(Comparator.comparingInt(row -> row.entry.remaining()));
		else visible.sort(Comparator.comparing(row -> row.entry.group().toString()));
		motion.update(content || always.on() || editing());
	}

	@Override
	public boolean hasContent() {
		update();
		return motion.visible();
	}

	private float headerWidth() {
		return BkHud.tabWidth(TITLE, headerIcon.on()) + (headerIcon.on() ? 1f : 0f);
	}

	private float bodyTop() {
		return !header.on() ? 0f : joined.on() ? BkHud.JOINED_TOP : BkHud.TAB + 4f;
	}

	private float rowHeight() {
		return BkHud.TIMER_ROW + spacing.f();
	}

	@Override
	protected void render(DrawContext ctx, float tickDelta, float x, float y) {
		update();
		float w = Math.max(108f, headerWidth());
		float h = header.on() ? BkHud.TAB : 1f;
		if (!visible.isEmpty()) {
			h = bodyTop() + 6f;
			for (Row row : visible) {
				w = Math.max(w, BkHud.timerRowWidth(row.entry.label(), row.entry.time()));
				h += rowHeight() * clamp(row.reveal.value());
			}
		}
		w = motion.width(w);
		h = motion.height(h);
		width = w;
		height = h;
		if (!motion.push(ctx, x, y, w, h, 1f)) return;
		float tabW = fullHeader.on() ? w : headerWidth();
		float tabX = x + (w - tabW) / 2f;
		if (header.on()) {
			if (joined.on() && !visible.isEmpty()) {
				if (fullHeader.on()) BkHud.panel(ctx, x, y, w, h);
				else BkHud.joined(ctx, x, y, w, h, tabW);
			} else {
				BkHud.panel(ctx, tabX, y, tabW, BkHud.TAB);
			}
			BkHud.tab(ctx, x, y, w, TITLE, headerIcon.on() ? Icons.CLOCK : 0, BkHud.white(1f));
		}
		if (!visible.isEmpty()) {
			if (!header.on() || !joined.on()) BkHud.panel(ctx, x, y + bodyTop(), w, Math.max(1f, h - bodyTop()));
			float rowY = y + bodyTop() + 3f;
			for (Row row : visible) {
				float reveal = clamp(row.reveal.value());
				float rh = rowHeight() * reveal;
				if (rh > 0.5f) {
					ctx.enableScissor((int) Math.floor(x + 2f), (int) Math.floor(rowY), (int) Math.ceil(x + w - 2f), (int) Math.ceil(rowY + rh));
					ItemStack stack = row.entry.item();
					BkHud.timerRow(ctx, x, rowY + spacing.f() / 2f, w, row.entry.label(), row.entry.time(), row.entry.fraction(), reveal,
						(c, ix, iy, size) -> {
							Matrix3x2fStack m = c.getMatrices();
							m.pushMatrix();
							m.translate(ix, iy);
							m.scale(size / 16f, size / 16f);
							c.drawItem(stack, 0, 0);
							m.popMatrix();
						}, itemIcons.on(), rings.on(), badges.on());
					ctx.disableScissor();
				}
				rowY += rh;
			}
		}
		motion.pop(ctx);
	}

	private static float clamp(float v) {
		return Math.max(0f, Math.min(1f, v));
	}
}
