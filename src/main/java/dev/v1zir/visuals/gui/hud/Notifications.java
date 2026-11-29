package dev.v1zir.visuals.gui.hud;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.gui.clickgui.ClickGuiScreen;
import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.gui.hud.bk.BkIsland;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.hud.NotificationsModule;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Module toggles and other messages: on the {@link DynamicIsland} at the top centre, or as toasts in the bottom
 * right corner (the Notifications module's style). The island also shows the click GUI opening and closing.
 */
public final class Notifications {
	private static final List<Toast> TOASTS = new ArrayList<>();
	private static final float DURATION = 2.2f;

	private Notifications() {
	}

	public static void moduleToggled(Module module) {
		NotificationsModule settings = settings();
		if (settings != null && settings.island()) {
			DynamicIsland.moduleToggled(module);
			BkIsland.toggled(module.name(), module.isEnabled());
		}
		else push(module.isEnabled() ? Icons.CHECK : Icons.X, module.name(), module.isEnabled() ? "Enabled" : "Disabled", module.isEnabled());
	}

	public static void push(int icon, String title, String text, boolean positive) {
		NotificationsModule settings = settings();
		if (settings == null) return;
		if (settings.island()) {
			DynamicIsland.message(icon, title, text, positive);
			BkIsland.notify(title, text, positive ? Theme.accent() : 0xFFEF4444, 2.4f);
			return;
		}
		TOASTS.removeIf(t -> t.title.equals(title));
		TOASTS.add(new Toast(icon, title, text, positive));
		while (TOASTS.size() > 6) TOASTS.remove(0);
	}

	/** The click GUI (or the HUD editor) opened or closed; island only. */
	public static void menu(boolean opened, boolean editor) {
		NotificationsModule settings = settings();
		if (settings == null || !settings.island() || !settings.menu.on()) return;
		String title = editor ? (opened ? "HUD editor" : "Layout saved") : opened ? "Menu opened" : "Menu closed";
		DynamicIsland.message(editor ? Icons.MOVE : Icons.LAYOUT_DASHBOARD, title, "", opened);
		BkIsland.notify(title, "", opened ? Theme.accent() : 0xFFEF4444, 1.6f);
	}

	/** The enabled Notifications module, or null. */
	private static NotificationsModule settings() {
		NotificationsModule settings = ModuleManager.get(NotificationsModule.class);
		return settings != null && settings.isEnabled() ? settings : null;
	}

	public static void tick() {
	}

	/** With the HUD: the toasts, or the island unless the click GUI draws it over itself (renderOverMenu). */
	public static void render(DrawContext ctx, int screenWidth, int screenHeight) {
		NotificationsModule settings = settings();
		if (settings != null && settings.island()) {
			if (!(V1zir.mc().currentScreen instanceof ClickGuiScreen)) island(ctx, screenWidth, screenHeight, settings);
			return;
		}
		if (TOASTS.isEmpty()) return;
		long now = System.nanoTime();
		SdfFont titleFont = Fonts.semibold();
		SdfFont textFont = Fonts.regular();
		float y = screenHeight - 8f;
		for (int i = TOASTS.size() - 1; i >= 0; i--) {
			if ((now - TOASTS.get(i).created) / 1.0e9f > DURATION + 0.4f) TOASTS.remove(i);
		}
		for (int i = TOASTS.size() - 1; i >= 0; i--) {
			Toast toast = TOASTS.get(i);
			float age = (now - toast.created) / 1.0e9f;
			float in = Anim.easeOutBack(Anim.progress(age, 0f, 0.35f));
			float out = 1f - Anim.easeInOutCubic(Anim.progress(age, DURATION, 0.35f));
			float h = 24f;
			float w = Math.max(titleFont.width(toast.title, 7.5f), textFont.width(toast.text, 6.5f)) + 36f;
			float slot = toast.slot.target(h + 4f).get() * out;
			y -= slot;
			float x = screenWidth - 8f - w + (1f - in) * (w + 12f);
			Render2D.setAlpha(Math.min(1f, out * 1.2f));
			int accent = toast.positive ? Theme.accent() : 0xFFFF5C6C;
			Render2D.panelShadow(ctx, x, y + 1f, w, h, 6f, 10f, 0x66000000, x, y, w, h);
			Render2D.panel(ctx, x, y, w, h, 6f);
			Render2D.circle(ctx, x + 12f, y + h / 2f, 7f, ColorUtil.withAlpha(accent, 50));
			Render2D.icon(ctx, toast.icon, x + 12f, y + h / 2f, 8f, accent);
			Render2D.text(ctx, titleFont, toast.title, x + 24f, y + 4f, 7.5f, Theme.text());
			Render2D.text(ctx, textFont, toast.text, x + 24f, y + 13f, 6.5f, Theme.textDim());
			float progress = 1f - Math.min(1f, age / DURATION);
			Render2D.round(ctx, x + 6f, y + h - 2f, (w - 12f) * progress, 1f, 0.5f, ColorUtil.withAlpha(accent, 160));
			Render2D.setAlpha(1f);
		}
	}

	/** After the click GUI is drawn: the island over it, so its events show while the menu is open. */
	public static void renderOverMenu(DrawContext ctx, int screenWidth, int screenHeight) {
		NotificationsModule settings = settings();
		if (settings == null || !settings.island() || V1zir.mc().player == null || V1zir.mc().options.hudHidden) return;
		island(ctx, screenWidth, screenHeight, settings);
	}

	/** The island in the HUD's style: bkclient's Dynamic Dock (BkIsland) or this mod's own. */
	private static void island(DrawContext ctx, int screenWidth, int screenHeight, NotificationsModule settings) {
		if (BkHud.on()) BkIsland.render(ctx, screenWidth, screenHeight, settings);
		else DynamicIsland.render(ctx, screenWidth, screenHeight, settings);
	}

	private static final class Toast {
		final int icon;
		final String title;
		final String text;
		final boolean positive;
		final long created = System.nanoTime();
		final Anim slot = new Anim(0f, 14f);

		Toast(int icon, String title, String text, boolean positive) {
			this.icon = icon;
			this.title = title;
			this.text = text;
			this.positive = positive;
		}
	}
}
