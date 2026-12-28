package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.gui.hud.bk.BkMotion;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.util.KeyNames;
import dev.v1zir.visuals.util.Tween;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Keybinds in bkclient's look: a "Keybinds" tab melted into a panel of rows, each a module's tab icon, its name and
 * its key in an accent badge; rows of modules that are off are dimmed, rows slide open and shut as they come and go.
 * <p>
 * Ported from bkclient's KeyBinds (Copyright (c) 2026 bkclient, used under its licence, see THIRD_PARTY_NOTICES.md):
 * what it lists, sorts and limits, the sizes and the row animations. Changes: this mod's modules and keys.
 */
final class BkKeybinds {
	private static final String TITLE = "Keybinds";
	private final KeybindsModule settings;
	private final BkMotion motion = new BkMotion();
	private final Map<Module, Row> rows = new IdentityHashMap<>();
	private final List<Row> shown = new ArrayList<>();
	private final List<Row> preview = List.of(new Row(null, "Zoom", "C", Category.VISUALS), new Row(null, "Free Look", "Left Alt", Category.VISUALS));
	private int overflow;
	private int seen;

	BkKeybinds(KeybindsModule settings) {
		this.settings = settings;
	}

	private static final class Row {
		final Module module;
		String label;
		String key;
		int keyCode = Integer.MIN_VALUE;
		final int icon;
		boolean enabled;
		int seen;
		final Tween reveal = new Tween(220L, 0f, Tween.EASE_IN_OUT);
		final Tween active = new Tween(180L, 0f, Tween.EASE_IN_OUT);

		Row(Module module, String label, String key, Category category) {
			this.module = module;
			this.label = label;
			this.key = key;
			this.icon = category.icon();
		}
	}

	private boolean include(Module module) {
		boolean bound = module.key() != GLFW.GLFW_KEY_UNKNOWN;
		if (settings.show.is("All binds")) return bound;
		if (settings.show.is("Active modules")) return module.isEnabled() && module.showInList();
		return bound && module.isEnabled();
	}

	/** Whether there is something to draw: rows, or the panel still leaving. */
	boolean hasContent(boolean editing) {
		update(editing);
		return motion.visible();
	}

	private void update(boolean editing) {
		int frame = ++seen;
		List<Row> candidates = new ArrayList<>();
		int active = 0;
		for (Module module : ModuleManager.all()) {
			if (!module.canToggle()) continue;
			boolean include = include(module);
			Row row = rows.get(module);
			if (row == null && !include) continue;
			if (row == null) {
				row = new Row(module, module.name(), "", module.category());
				rows.put(module, row);
			}
			row.seen = frame;
			row.enabled = module.isEnabled();
			if (row.keyCode != module.key()) {
				row.keyCode = module.key();
				row.key = row.keyCode == GLFW.GLFW_KEY_UNKNOWN ? "ON" : KeyNames.name(row.keyCode);
			}
			row.reveal.update(include);
			row.active.update(row.enabled);
			if (include && row.enabled) active++;
			if (row.reveal.value() > 0.001f) candidates.add(row);
		}
		rows.values().removeIf(row -> row.seen != frame);
		boolean previewing = candidates.isEmpty() && editing;
		if (previewing) {
			candidates = new ArrayList<>(preview);
			for (Row row : preview) {
				row.enabled = true;
				row.reveal.update(true);
				row.active.update(true);
			}
		} else {
			for (Row row : preview) {
				row.reveal.snap(0f);
				row.active.snap(0f);
			}
		}
		candidates.sort(Comparator.comparing((Row row) -> row.label, String.CASE_INSENSITIVE_ORDER));
		if (settings.sort.is("Key")) candidates.sort(Comparator.comparing((Row row) -> row.key, String.CASE_INSENSITIVE_ORDER));
		else if (settings.sort.is("Active")) candidates.sort(Comparator.comparing((Row row) -> !row.enabled));
		int limit = settings.limit.i();
		overflow = Math.max(0, candidates.size() - limit);
		shown.clear();
		shown.addAll(candidates.subList(0, Math.min(limit, candidates.size())));
		motion.update(previewing || !shown.isEmpty() || active > 0 || settings.always.on() || editing);
	}

	/** Draws at (x, y) and returns {width, height}. */
	float[] render(DrawContext ctx, float x, float y, boolean editing) {
		update(editing);
		boolean icons = settings.icons.on();
		float w = Math.max(104f, Fonts.medium().width(TITLE, BkHud.TITLE) + 28f);
		float h = BkHud.LIST_TOP;
		for (Row row : shown) {
			w = Math.max(w, BkHud.rowWidth(row.label, row.key) - (icons ? 0f : 16f));
			h += BkHud.ROW * clamp(row.reveal.value());
		}
		w = Math.min(w, 240f);
		if (shown.isEmpty() || overflow > 0) h += BkHud.ROW;
		w = motion.width(w);
		h = motion.height(h);
		if (motion.push(ctx, x, y, w, h, 1f)) {
			float tab = BkHud.tabWidth(TITLE, true);
			BkHud.joined(ctx, x, y, w, h, tab);
			BkHud.tab(ctx, x, y, w, TITLE, Icons.KEYBOARD, BkHud.white(1f));
			float rowY = y + BkHud.LIST_TOP;
			for (Row row : shown) {
				float reveal = clamp(row.reveal.value());
				float rh = BkHud.ROW * reveal;
				if (rh > 0.5f) {
					ctx.enableScissor((int) Math.floor(x + 4f), (int) Math.floor(rowY), (int) Math.ceil(x + w - 4f), (int) Math.ceil(rowY + rh));
					float opacity = reveal * (0.4f + 0.6f * clamp(row.active.value()));
					BkHud.row(ctx, x, rowY, w, row.label, row.key, 0xFFFFFFFF, opacity,
						icons ? BkHud.glyph(row.icon, BkHud.white(opacity)) : null, settings.badges.on());
					ctx.disableScissor();
				}
				rowY += rh;
			}
			if (shown.isEmpty() || overflow > 0) {
				String text = shown.isEmpty() ? "No active binds" : "+" + overflow;
				BkHud.fadeText(ctx, Fonts.regular(), text, x + 9f, rowY + BkHud.ROW / 2f, BkHud.LABEL, BkHud.white(0.45f), w - 18f);
			}
			motion.pop(ctx);
		}
		return new float[]{w, h};
	}

	private static float clamp(float v) {
		return Math.max(0f, Math.min(1f, v));
	}
}
