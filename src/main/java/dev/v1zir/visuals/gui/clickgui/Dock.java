package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;

/**
 * The tabs: a bar of glass floating under the window, an icon and a name each. The chosen one lies under a drop of glass
 * that glides from tab to tab, stretching and turning clear on its way; its icon plays its little motion.
 */
final class Dock {
	static final float HEIGHT = 34f;
	private static final Category[] TABS = Category.values();
	private static final float PAD = 3f;
	private static final float TEXT = 5.2f;
	private static final float ICON = 9.5f;
	private static final float MAX_CELL = 43f;

	private final Anim[] hover = new Anim[TABS.length];
	private final Label[] width = new Label[TABS.length];
	/** The lens's two ends run after the chosen tab, one faster than the other. */
	private final Anim lead = new Anim(0f, 17f);
	private final Anim trail = new Anim(0f, 10f);
	private final Anim lit = new Anim(1f, 14f);
	/** Each icon's motion: since when it plays (System.nanoTime, 0 for none) and whether it is the light one. */
	private final long[] since = new long[TABS.length];
	private final boolean[] light = new boolean[TABS.length];
	private final boolean[] pointed = new boolean[TABS.length];
	private int chosen;
	private boolean placed;
	private float x;
	private float y;
	private float cell;

	Dock(int chosen) {
		this.chosen = chosen;
		for (int i = 0; i < TABS.length; i++) {
			hover[i] = new Anim(0f, 18f);
			width[i] = new Label();
		}
	}

	/** Its width under a window this wide. */
	static float width(float window) {
		return Math.min(MAX_CELL, (window - 2f * PAD) / TABS.length) * TABS.length + 2f * PAD;
	}

	/** Draws it at (x, y); searching, no tab is chosen, since the results come from all of them. */
	void render(DrawContext ctx, float x, float y, float w, int selected, boolean searching, double mx, double my) {
		this.x = x;
		this.y = y;
		cell = (w - 2f * PAD) / TABS.length;
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		boolean lively = gui == null || gui.animations.on();
		long now = System.nanoTime();
		if (selected != chosen) {
			chosen = selected;
			if (lively) play(selected, false, now);
		}
		if (!placed || !lively) {
			lead.snap(selected);
			trail.snap(selected);
			placed = true;
		}
		float a = lead.target(selected).get();
		float b = trail.target(selected).get();
		float show = lit.target(searching ? 0f : 1f).get();

		Ui.panelShadow(ctx, x, y, w, HEIGHT, HEIGHT / 2f);
		Ui.panel(ctx, x, y, w, HEIGHT, HEIGHT / 2f);
		float far = Math.abs(a - b);
		float lh = (HEIGHT - 2f * PAD) * (1f - 0.1f * Math.min(1f, far));
		float lx = x + PAD + Math.min(a, b) * cell;
		float lw = cell * (1f + far);
		if (show > 0.01f) {
			float alpha = Render2D.alpha();
			Render2D.setAlpha(alpha * show);
			Ui.lens(ctx, lx, y + (HEIGHT - lh) / 2f, lw, lh, lh / 2f, Math.min(1f, far * 2.2f));
			Render2D.setAlpha(alpha);
		}

		SdfFont font = Fonts.medium();
		for (int i = 0; i < TABS.length; i++) {
			float cx = x + PAD + (i + 0.5f) * cell;
			boolean over = Ui.inside(mx, my, cx - cell / 2f, y, cell, HEIGHT);
			if (over && !pointed[i] && lively) play(i, true, now);
			pointed[i] = over;
			float hv = hover[i].target(over ? 1f : 0f).get();
			// A tab takes the chosen one's colours as the lens comes over it.
			float near = Math.max(0f, 1f - Math.abs((a + b) / 2f - i)) * show;
			int ink = ColorUtil.lerp(Theme.textDim(), Theme.text(), Math.max(near, hv));
			float s = lively && since[i] != 0L ? (now - since[i]) / 1.0e9f : -1f;
			TabIcons.draw(ctx, TABS[i], TABS[i].icon(), cx, y + 13.2f, ICON * (1f + 0.07f * hv), Ui.glass() ? ink : ColorUtil.lerp(ink, Theme.accent(), near), s, light[i]);
			float tw = width[i].width(font, TABS[i].title(), TEXT);
			Render2D.textMiddle(ctx, font, TABS[i].title(), cx - tw / 2f, y + 24.6f, TEXT, ink);
		}
	}

	/** Starts an icon's motion; the light one lets one that plays finish. */
	private void play(int tab, boolean lightly, long now) {
		float playing = since[tab] == 0L ? Float.MAX_VALUE : (now - since[tab]) / 1.0e9f;
		if (lightly && playing < (light[tab] ? TabIcons.HOVERED : TabIcons.CHOSEN)) return;
		since[tab] = now;
		light[tab] = lightly;
	}

	/** The tab at a point, or -1. */
	int at(double mx, double my) {
		if (my < y || my > y + HEIGHT || mx < x + PAD || mx >= x + PAD + cell * TABS.length) return -1;
		return (int) ((mx - x - PAD) / cell);
	}
}
