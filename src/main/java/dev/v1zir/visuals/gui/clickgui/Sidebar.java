package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.config.ConfigManager;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Heads;
import dev.v1zir.visuals.render.ui.Logo;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.ui.TypingText;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.Arrays;
import java.util.List;

/**
 * Left column of the window, below its bar (which holds the logo and the name): the search field at the top, then
 * the tabs in two groups (Modules and Library, labelled when there is room) with Settings pinned at the bottom above
 * the profile footer. A flat plate glides (spring) to the selected tab, whose icon takes the accent and plays its
 * motion (TabIcons); the others lighten on hover, their icons playing a lighter motion as the pointer comes over them.
 * Each tab shows how many of its modules are on as a plain number. On short windows the rows get a
 * little lower so that every tab always fits, never overlapping. The footer (player and config profile) opens the
 * {@link ProfileMenu}.
 */
final class Sidebar {
	private static final Category[] TABS = Category.values();
	/** The first tab of the second group (the libraries: knives, cosmetics, characters, pets, emotes, packs). */
	private static final int LIBRARY = Category.KNIVES.ordinal();
	private static final int SETTINGS = Category.SETTINGS.ordinal();
	/** Tabs listed from the top (all but the pinned Settings). */
	private static final int LISTED = TABS.length - 1;
	/** Room above the search field. */
	private static final float BRAND_H = 3f;
	private static final float SEARCH_H = 15f;
	/** Top of the first tab (or of the first group label) below the search field. */
	private static final float TABS_TOP = BRAND_H + SEARCH_H + 7f;
	private static final float ROW = 15f;
	private static final float MIN_ROW = 12f;
	private static final float ROW_GAP = 1f;
	private static final float LABEL_H = 12f;
	/** Space between the two groups when there is no room for their labels. */
	private static final float GROUP_GAP = 5f;
	private static final float FOOTER = 24f;
	private static final String PLACEHOLDER = "Search";
	private static final String SHORTCUT = "Ctrl F";

	/** Top of the selection plate relative to the sidebar, so it can glide to the pinned Settings tab too. */
	private final Anim plate = new Anim(0f, 16f);
	private final Anim plateFade = new Anim(1f, 16f);
	private final Anim[] hover = new Anim[TABS.length];
	private final Label[] countWidth = new Label[TABS.length];
	/** Enabled-module count per tab, rebuilt only when it changes. */
	private final int[] counts = new int[TABS.length];
	private final String[] countText = new String[TABS.length];
	private final int[] enabled = new int[TABS.length];
	private int countedFor = -1;
	/** Top of each tab relative to the sidebar, laid out every frame (see layout). */
	private final float[] tabTop = new float[TABS.length];
	private float rowH = ROW;
	private boolean labels;
	private float label1;
	private float label2;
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
	private final Anim searchFocus = new Anim(0f, 18f);
	private final Anim searchHover = new Anim(0f, 20f);
	/** The search as it is typed: letters come in and go with a little motion, the caret glides. */
	private final TypingText typing = new TypingText();
	private final Label shortcutWidth = new Label();
	private String shownSearch = "";
	private String shownSearchFor = "";
	private final String version = "Version " + V1zir.version();
	private float x;
	private float y;
	private float w;
	private float h;
	/** The tab chosen last, whose icon played its motion (TabIcons). */
	private int animated;
	/** Each tab icon's motion: since when it plays (System.nanoTime, 0 for none) and whether it is the light one. */
	private final long[] motionSince = new long[TABS.length];
	private final boolean[] motionLight = new boolean[TABS.length];
	/** Whether the pointer was over each tab last frame, so that coming over a tab starts its light motion. */
	private final boolean[] pointed = new boolean[TABS.length];
	/** Whether the footer was drawn (only in a world). */
	private boolean footer;
	/** Whether the selection plate stands on a tab yet (it is put there without gliding on the first frame). */
	private boolean placed;

	Sidebar(int selected) {
		animated = selected;
		for (int i = 0; i < TABS.length; i++) {
			hover[i] = new Anim(0f, 20f);
			countWidth[i] = new Label();
			counts[i] = -1;
		}
		Logo.refresh();
	}

	static float width(float windowW) {
		return Math.max(96f, Math.min(118f, windowW * 0.2f));
	}

	/**
	 * Lays out the tabs for a sidebar of height h: rows of 15 when they fit, lower down to 12 on short windows, and the
	 * group labels only while the rows keep their full height with them.
	 */
	private void layout(float h, boolean withFooter) {
		float bottom = h - (withFooter ? FOOTER : 4f) - 4f;
		// Room for the listed tabs between the search field and the line above Settings.
		float room = bottom - ROW - 6f - TABS_TOP;
		float full = LISTED * (ROW + ROW_GAP);
		labels = room >= full + 2f * LABEL_H;
		float rows = room - (labels ? 2f * LABEL_H : GROUP_GAP);
		float scale = Math.max(MIN_ROW / ROW, Math.min(1f, rows / full));
		rowH = ROW * scale;
		float pitch = rowH + ROW_GAP * scale;
		float top = TABS_TOP;
		label1 = top;
		if (labels) top += LABEL_H;
		for (int i = 0; i < TABS.length; i++) {
			if (i == SETTINGS) continue;
			if (i == LIBRARY) {
				label2 = top;
				top += labels ? LABEL_H : GROUP_GAP;
			}
			tabTop[i] = top;
			top += pitch;
		}
		tabTop[SETTINGS] = bottom - rowH;
	}

	/** selected is the tab's ordinal; searching dims the selection, since results span every tab. */
	void render(DrawContext ctx, float x, float y, float w, float h, int selected, boolean searching, String search, boolean searchFocused,
				double mx, double my) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		footer = MinecraftClient.getInstance().player != null;
		layout(h, footer);
		Render2D.round(ctx, x, y, w, h, Ui.PANEL_RADIUS, Ui.glass() ? 0x0CFFFFFF : 0x08FFFFFF);

		renderSearch(ctx, mx, my, search, searchFocused);

		float tx = x + 5f;
		float tw = w - 10f;
		if (!placed) {
			plate.snap(tabTop[selected]);
			placed = true;
		}
		float slide = plate.target(tabTop[selected]).get();
		float fade = plateFade.target(searching ? 0.35f : 1f).get();
		// The selection: one flat plate, gliding between the tabs.
		float alpha = Render2D.alpha();
		Render2D.setAlpha(alpha * fade);
		Render2D.round(ctx, tx, y + slide, tw, rowH, Ui.CELL_RADIUS, Ui.glass() ? 0x1CFFFFFF : 0x15FFFFFF);
		Render2D.setAlpha(alpha);

		if (labels) {
			SdfFont label = Fonts.medium();
			Render2D.textMiddle(ctx, label, "Modules", x + 9f, y + label1 + LABEL_H / 2f + 1f, 5.2f, Theme.textFaint());
			Render2D.textMiddle(ctx, label, "Library", x + 9f, y + label2 + LABEL_H / 2f + 1f, 5.2f, Theme.textFaint());
		}
		// A hairline separates the pinned Settings tab from the others.
		Ui.separator(ctx, x + 9f, y + tabTop[SETTINGS] - 4f, w - 18f, Ui.HAIRLINE);

		countEnabled();
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		boolean lively = gui == null || gui.animations.on();
		long now = System.nanoTime();
		if (selected != animated) {
			animated = selected;
			if (lively) startMotion(selected, false, now);
		}
		SdfFont font = Fonts.medium();
		float textSize = rowH >= 14f ? 6.3f : 6f;
		for (int i = 0; i < TABS.length; i++) {
			float ry = y + tabTop[i];
			float mid = ry + rowH / 2f;
			boolean active = i == selected && !searching;
			// A tab takes the selection's colours as the plate glides over it.
			float near = Math.max(0f, 1f - Math.abs(slide - tabTop[i]) / (rowH + 1f)) * fade;
			boolean over = Ui.inside(mx, my, tx, ry, tw, rowH);
			if (over && !pointed[i] && lively) startMotion(i, true, now);
			pointed[i] = over;
			float hv = hover[i].target(!active && over ? 1f : 0f).get();
			if (hv > 0.01f) Render2D.round(ctx, tx, ry, tw, rowH, Ui.CELL_RADIUS, ColorUtil.withAlpha(0xFFFFFF, Math.round(9 * hv)));
			int ink = ColorUtil.lerp(Theme.textDim(), Theme.text(), Math.max(near, hv));
			float since = lively && motionSince[i] != 0L ? (now - motionSince[i]) / 1.0e9f : -1f;
			TabIcons.draw(ctx, TABS[i], TABS[i].icon(), tx + 9f, mid, Ui.ICON, ColorUtil.lerp(ink, Theme.accent(), near), since,
				motionLight[i]);
			Render2D.textMiddle(ctx, font, TABS[i].title(), tx + 19f, mid, textSize, ink);
			if (i != SETTINGS) renderCount(ctx, i, tx + tw - 6f, mid, near);
		}
		if (footer) renderFooter(ctx, x, y + h - FOOTER, w, mx, my);
		else Render2D.textMiddle(ctx, Fonts.regular(), version, x + 9f, y + h - 9f, 5f, Theme.textFaint());
	}

	/**
	 * Starts a tab icon's motion: the full one when the tab is chosen, the light one when the pointer comes over it (that
	 * one lets a motion already playing finish).
	 */
	private void startMotion(int tab, boolean light, long now) {
		float playing = motionSince[tab] == 0L ? Float.MAX_VALUE : (now - motionSince[tab]) / 1.0e9f;
		if (light && playing < (motionLight[tab] ? TabIcons.HOVERED : TabIcons.CHOSEN)) return;
		motionSince[tab] = now;
		motionLight[tab] = light;
	}

	/** The search field under the name: typing anywhere in the window searches too. */
	private void renderSearch(DrawContext ctx, double mx, double my, String search, boolean focused) {
		float sx = x + 6f;
		float sy = y + BRAND_H + 2f;
		float sw = w - 12f;
		float focus = searchFocus.target(focused ? 1f : 0f).get();
		float hv = searchHover.target(Ui.inside(mx, my, sx, sy, sw, SEARCH_H) ? 1f : 0f).get();
		Ui.field(ctx, sx, sy, sw, SEARCH_H, hv, focus);
		float mid = sy + SEARCH_H / 2f;
		Render2D.icon(ctx, Icons.SEARCH, sx + 7.5f, mid, 6.5f, ColorUtil.lerp(Theme.textFaint(), Theme.text(), Math.max(focus, hv * 0.5f)));
		SdfFont font = Fonts.medium();
		float tx = sx + 14f;
		float size = 5.8f;
		if (search.isEmpty() && !focused) {
			Render2D.textMiddle(ctx, font, PLACEHOLDER, tx, mid, size, Theme.textFaint());
			float kw = shortcutWidth.width(font, SHORTCUT, 5f);
			if (sw - 14f - font.width(PLACEHOLDER, size) - kw > 12f) Render2D.textMiddle(ctx, font, SHORTCUT, sx + sw - 6f - kw, mid, 5f, Theme.textFaint());
			return;
		}
		if (!search.equals(shownSearchFor)) {
			shownSearchFor = search;
			shownSearch = font.trim(search, size, sw - 20f);
		}
		typing.draw(ctx, font, shownSearch, tx, mid, size, Theme.text());
		if (focused) {
			// A caret that breathes instead of blinking, gliding along as letters come and go.
			float pulse = 0.5f + 0.5f * (float) Math.cos(System.nanoTime() / 1.0e9 * Math.PI * 2.0);
			Render2D.round(ctx, typing.caret(tx) + 1f, mid - 3.5f, 1f, 7f, 0.5f, ColorUtil.withAlpha(Theme.accent(), Math.round(255 * pulse)));
		}
	}

	boolean overSearch(double mx, double my) {
		return Ui.inside(mx, my, x + 6f, y + BRAND_H + 2f, w - 12f, SEARCH_H);
	}

	/** How many of the tab's modules are on, a plain number at the end of the row (none while there are none). */
	private void renderCount(DrawContext ctx, int i, float right, float mid, float near) {
		int n = enabled[i];
		if (n <= 0) return;
		if (n != counts[i]) {
			counts[i] = n;
			countText[i] = Integer.toString(n);
		}
		SdfFont font = Fonts.medium();
		float size = 5.2f;
		float tw = countWidth[i].width(font, countText[i], size);
		Render2D.textMiddle(ctx, font, countText[i], right - tw, mid, size, ColorUtil.lerp(Theme.textFaint(), Theme.textDim(), near));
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

	/** Player head and name over the config profile, which opens the profiles; only drawn in a world. */
	private void renderFooter(DrawContext ctx, float fx, float fy, float fw, double mx, double my) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null) return;
		Ui.separator(ctx, fx + 9f, fy, fw - 18f, Ui.HAIRLINE);
		float hv = footerHover.target(profiles.isOpen() || overFooter(mx, my) ? 1f : 0f).get();
		if (hv > 0.01f) Render2D.round(ctx, fx + 5f, fy + 3f, fw - 10f, FOOTER - 6f, Ui.CELL_RADIUS, ColorUtil.withAlpha(0xFFFFFF, Math.round(9 * hv)));
		float mid = fy + FOOTER / 2f;
		Render2D.icon(ctx, profiles.isOpen() ? Icons.CHEVRON_DOWN : Icons.CHEVRON_UP, fx + fw - 13f, mid, 6f,
			ColorUtil.lerp(Theme.textFaint(), Theme.text(), hv));
		float head = 12f;
		float hx = fx + 9f;
		Heads.skin(ctx, mc.player.getSkin(), hx, mid - head / 2f, head, 3f, 0xFFFFFFFF);
		String name = mc.getSession().getUsername();
		float maxName = fw - 46f;
		if (!name.equals(shownName) || maxName != nameMax) {
			shownName = name;
			nameMax = maxName;
			trimmedName = Fonts.semibold().trim(name, 6f, maxName);
		}
		float tx = hx + head + 6f;
		Render2D.textMiddle(ctx, Fonts.semibold(), trimmedName, tx, mid - 3.3f, 6f, Theme.text());
		String profile = ConfigManager.profile();
		if (!profile.equals(profileShown) || maxName != profileMax) {
			profileShown = profile;
			profileMax = maxName;
			profileLabel = Fonts.regular().trim(profile + " config", 5.2f, maxName);
		}
		Render2D.textMiddle(ctx, Fonts.regular(), profileLabel, tx, mid + 3.6f, 5.2f, Theme.textDim());
	}

	private boolean overFooter(double mx, double my) {
		return Ui.inside(mx, my, x + 5f, y + h - FOOTER + 3f, w - 10f, FOOTER - 6f);
	}

	/** The profiles menu, drawn last so it lies over the content. */
	void renderMenu(DrawContext ctx, double mx, double my) {
		profiles.render(ctx, x + 5f, y + h - FOOTER + 3f, Math.max(w - 10f, 150f), mx, my);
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
		float tx = x + 5f;
		float tw = w - 10f;
		for (int i = 0; i < TABS.length; i++) {
			if (Ui.inside(mx, my, tx, y + tabTop[i], tw, rowH)) return i;
		}
		return -1;
	}
}
