package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.config.ConfigManager;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Heads;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.Arrays;
import java.util.List;

/**
 * Left column of the window: the tabs with icons from the top, Settings pinned at the bottom above the
 * profile footer, a soft accent pill that glides (spring) to the selected tab, and hover light on the
 * others. The footer (player and config profile) opens the {@link ProfileMenu}.
 */
final class Sidebar {
	private static final Category[] TABS = Category.values();
	private static final float TAB_H = 22f;
	private static final float TAB_GAP = 3f;
	private static final float TABS_TOP = 6f;
	private static final float FOOTER = 30f;

	/** Top of the selection pill relative to the sidebar, so it can glide to the pinned Settings tab too. */
	private final Anim pill;
	private final Anim pillFade = new Anim(1f, 16f);
	private final Anim[] hover = new Anim[TABS.length];
	private final Label[] countWidth = new Label[TABS.length];
	/** Enabled-module count per tab, rebuilt only when it changes. */
	private final int[] counts = new int[TABS.length];
	private final String[] countText = new String[TABS.length];
	private final int[] enabled = new int[TABS.length];
	private int countedFor = -1;
	/** Player name cut to the footer width, rebuilt only when it changes. */
	private String shownName = "";
	private String trimmedName = "";
	private float nameMax;
	private final ProfileMenu profiles = new ProfileMenu();
	private final Anim footerHover = new Anim(0f, 20f);
	/** "<profile> config" cut to the footer width, rebuilt only when the profile changes. */
	private String profileShown = "";
	private String profileLabel = "";
	private float profileMax;
	private float x;
	private float y;
	private float w;
	private float h;
	/** Tab height and gap of this frame: squeezed when the window is short (see render). */
	private float tabH = TAB_H;
	private float tabGap = TAB_GAP;
	/** The tabs' names and icons, scaled down a little when the tabs are squeezed hard. */
	private float textScale = 1f;
	/** The tab whose icon plays its motion, and since when (TabIcons). */
	private int animated = -1;
	private long animatedSince;
	/** Whether the footer was drawn (only in a world). */
	private boolean footer;

	Sidebar(int selected) {
		pill = new Anim(TABS_TOP + selected * (TAB_H + TAB_GAP), 16f);
		for (int i = 0; i < TABS.length; i++) {
			hover[i] = new Anim(0f, 20f);
			countWidth[i] = new Label();
			counts[i] = -1;
		}
	}

	static float width(float windowW) {
		return Math.max(96f, Math.min(126f, windowW * 0.2f));
	}

	/** selected is the tab's ordinal; searching dims the pill, since results span every tab. */
	void render(DrawContext ctx, float x, float y, float w, float h, int selected, boolean searching, double mx, double my) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		// Squeeze the tabs on short windows, so the listed tabs, the pinned Settings tab and the footer
		// never overlap: everything between the top inset and the footer must fit.
		int listed = TABS.length - 1;
		float room = h - FOOTER - 8f - TABS_TOP;
		float scale = Math.max(0.4f, Math.min(1f, room / ((listed + 1) * TAB_H + (listed + 2) * TAB_GAP)));
		tabH = TAB_H * scale;
		tabGap = TAB_GAP * scale;
		// Squeezed hard, the names and icons get a little smaller too, so they keep inside their rows.
		textScale = Math.max(0.8f, Math.min(1f, scale / 0.6f));
		float barInset = Math.min(6f, tabH * 0.28f);
		int accent = Theme.accent();
		Render2D.matte(ctx, x, y, w, h, Ui.PANEL_RADIUS, Theme.raised(), Ui.LIT);
		Render2D.rim(ctx, x, y, w, h, Ui.PANEL_RADIUS, Ui.HAIRLINE, Ui.LIT);

		float tx = x + 6f;
		float tw = w - 12f;
		float slide = pill.target(tabY(selected)).get();
		float fade = pillFade.target(searching ? 0.35f : 1f).get();
		float py = y + slide;
		// The selection: a neutral plate with a short accent bar on its left edge, gliding between tabs.
		float alpha = Render2D.alpha();
		Render2D.setAlpha(alpha * fade);
		Render2D.matte(ctx, tx, py, tw, tabH, Ui.CELL_RADIUS + 2f, 0x17FFFFFF, Ui.LIT);
		Render2D.rim(ctx, tx, py, tw, tabH, Ui.CELL_RADIUS + 2f, Ui.HAIRLINE, Ui.LIT);
		Render2D.round(ctx, tx, py + barInset, 2f, tabH - 2f * barInset, 1f, accent);
		Render2D.setAlpha(alpha);

		SdfFont font = Fonts.medium();
		countEnabled();
		if (Category.SETTINGS.ordinal() < TABS.length) {
			// A hairline separates the pinned Settings tab from the others.
			Render2D.rect(ctx, tx + 4f, y + tabY(Category.SETTINGS.ordinal()) - tabGap - 1f, tw - 8f, 1f, Ui.HAIRLINE);
		}
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		boolean lively = gui == null || gui.animations.on();
		long now = System.nanoTime();
		if (selected != animated) {
			animated = selected;
			animatedSince = now;
		}
		for (int i = 0; i < TABS.length; i++) {
			float ry = y + tabY(i);
			boolean active = i == selected && !searching;
			// A tab brightens while the selection glides over it.
			float near = Math.max(0f, 1f - Math.abs(slide - tabY(i)) / (tabH + tabGap)) * fade;
			float hv = hover[i].target(!active && Ui.inside(mx, my, tx, ry, tw, tabH) ? 1f : 0f).get();
			if (hv > 0.01f) Render2D.matte(ctx, tx, ry, tw, tabH, Ui.CELL_RADIUS + 2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(9 * hv)), Ui.LIT);
			float light = Math.max(near, hv * 0.7f);
			int iconColor = ColorUtil.lerp(ColorUtil.lerp(Theme.textDim(), Theme.text(), hv), accent, near);
			float since = lively && active ? (now - animatedSince) / 1.0e9f : -1f;
			TabIcons.draw(ctx, TABS[i], TABS[i].icon(), tx + 12f, ry + tabH / 2f, Ui.ICON * textScale, iconColor, since, lively ? hv : 0f);
			Render2D.textMiddle(ctx, font, TABS[i].title(), tx + 22f, ry + tabH / 2f, 6.8f * textScale, ColorUtil.lerp(Theme.textDim(), Theme.text(), light));
			if (enabled[i] > 0 && TABS[i] != Category.SETTINGS) {
				if (enabled[i] != counts[i]) {
					counts[i] = enabled[i];
					countText[i] = Integer.toString(enabled[i]);
				}
				float cw = countWidth[i].width(Fonts.medium(), countText[i], 5.5f);
				Render2D.textMiddle(ctx, Fonts.medium(), countText[i], tx + tw - 7f - cw, ry + tabH / 2f, 5.5f, Theme.textFaint());
			}
		}
		footer = false;
		renderFooter(ctx, x, y + h - FOOTER, w, mx, my);
	}

	/** Counts enabled (toggleable) modules per tab in one pass over the module list, only after a module was toggled. */
	private void countEnabled() {
		if (countedFor == ModuleManager.version()) return;
		countedFor = ModuleManager.version();
		Arrays.fill(enabled, 0);
		List<Module> modules = ModuleManager.all();
		for (int i = 0; i < modules.size(); i++) {
			Module module = modules.get(i);
			if (module.isEnabled() && module.canToggle()) enabled[module.category().ordinal()]++;
		}
	}

	/** Player head (rounded, fading with the window) and name over the config profile, which opens the profiles; only drawn in a world. */
	private void renderFooter(DrawContext ctx, float fx, float fy, float fw, double mx, double my) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null) return;
		footer = true;
		Render2D.rect(ctx, fx + 8f, fy, fw - 16f, 1f, Ui.HAIRLINE);
		float hv = footerHover.target(profiles.isOpen() || overFooter(mx, my) ? 1f : 0f).get();
		if (hv > 0.01f) Render2D.matte(ctx, fx + 6f, fy + 4f, fw - 12f, FOOTER - 7f, Ui.CELL_RADIUS + 2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(10 * hv)), Ui.LIT);
		Render2D.icon(ctx, profiles.isOpen() ? Icons.CHEVRON_DOWN : Icons.CHEVRON_UP, fx + fw - 16f, fy + FOOTER / 2f, 6.5f,
			ColorUtil.lerp(Theme.textFaint(), Theme.text(), hv));
		float head = 14f;
		float hx = fx + 10f;
		float hy = fy + (FOOTER - head) / 2f;
		Heads.skin(ctx, mc.player.getSkin(), hx, hy, head, Ui.CELL_RADIUS, 0xFFFFFFFF);
		Render2D.outline(ctx, hx, hy, head, head, Ui.CELL_RADIUS, 1f, ColorUtil.withAlpha(0xFFFFFF, 30));
		String name = mc.getSession().getUsername();
		float maxName = fw - 56f;
		if (!name.equals(shownName) || maxName != nameMax) {
			shownName = name;
			nameMax = maxName;
			trimmedName = Fonts.semibold().trim(name, 6.5f, maxName);
		}
		Render2D.textMiddle(ctx, Fonts.semibold(), trimmedName, hx + head + 7f, hy + 3.5f, 6.5f, Theme.text());
		String profile = ConfigManager.profile();
		if (!profile.equals(profileShown) || maxName != profileMax) {
			profileShown = profile;
			profileMax = maxName;
			profileLabel = Fonts.regular().trim(profile + " config", 5.5f, maxName);
		}
		Render2D.textMiddle(ctx, Fonts.regular(), profileLabel, hx + head + 7f, hy + 10.5f, 5.5f, Theme.textDim());
	}

	private boolean overFooter(double mx, double my) {
		return Ui.inside(mx, my, x + 6f, y + h - FOOTER + 4f, w - 12f, FOOTER - 7f);
	}

	/** The profiles menu, drawn last so it lies over the content. */
	void renderMenu(DrawContext ctx, double mx, double my) {
		profiles.render(ctx, x + 6f, y + h - FOOTER + 4f, Math.max(w - 12f, 150f), mx, my);
	}

	/** A click for the footer or the open profiles menu; returns whether it used it. */
	boolean menuClicked(double mx, double my, int button) {
		if (profiles.mouseClicked(mx, my, button)) return true;
		if (!footer || !overFooter(mx, my)) return false;
		profiles.toggle();
		return true;
	}

	boolean menuKeyPressed(int key) {
		return profiles.keyPressed(key);
	}

	boolean menuCharTyped(String text) {
		return profiles.charTyped(text);
	}

	/** The tab under the mouse, or -1. */
	int tabAt(double mx, double my) {
		float tx = x + 6f;
		float tw = w - 12f;
		for (int i = 0; i < TABS.length; i++) {
			if (Ui.inside(mx, my, tx, y + tabY(i), tw, tabH)) return i;
		}
		return -1;
	}

	/** Top of a tab relative to the sidebar: listed from the top, Settings just above the footer. */
	private float tabY(int index) {
		if (TABS[index] == Category.SETTINGS) return h - FOOTER - 6f - tabH;
		return TABS_TOP + index * (tabH + tabGap);
	}
}
