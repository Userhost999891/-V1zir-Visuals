package dev.v1zir.visuals.gui.custom;

import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.GlassFade;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TabButtonWidget;

import java.util.List;

/**
 * The tabs along the top of some of the game's screens (a new world, statistics) in one capsule, as the main menu's bar;
 * a drop of glass lies under the open one and glides over when another is opened.
 */
public final class TabsLook {
	/** Room between the capsule and the tabs' own box, above and below, and between the capsule and the drop. */
	private static final float INSET = 3f;
	private static final float GAP = 2f;
	private final Anim x = new Anim(0f, 15f);
	private final Anim w = new Anim(0f, 15f);
	private boolean placed;

	public void capsule(DrawContext ctx, List<TabButtonWidget> tabs) {
		if (tabs.isEmpty()) return;
		TabButtonWidget first = tabs.getFirst();
		float left = first.getX();
		float top = first.getY() + INSET;
		float width = tabs.getLast().getRight() - left;
		float height = first.getHeight() - 2f * INSET;
		Ui.panelShadow(ctx, left, top, width, height, height / 2f);
		Ui.panel(ctx, left, top, width, height, height / 2f);
		for (TabButtonWidget tab : tabs) {
			if (!tab.isCurrentTab()) continue;
			if (!placed) {
				x.snap(tab.getX());
				w.snap(tab.getWidth());
				placed = true;
			}
			x.target(tab.getX());
			w.target(tab.getWidth());
			float at = x.get();
			float motion = Anim.clamp01(Math.abs(tab.getX() - at) / Math.max(1f, tab.getWidth()) * 1.6f);
			float h = height - 2f * GAP;
			Ui.lens(ctx, at + GAP, top + GAP, w.get() - 2f * GAP, h, h / 2f, motion);
		}
	}

	/** A tab's name in the middle of its place. */
	public static void name(DrawContext ctx, TabButtonWidget tab) {
		GlassFade.State fade = GlassFade.ease(GlassFade.key(tab.getX(), tab.getY(), tab.getWidth(), tab.getHeight()), tab.isSelected(), tab.isCurrentTab());
		String text = CustomUi.label(tab.getMessage());
		SdfFont font = Fonts.medium();
		float size = 8f;
		float width = font.width(text, size);
		float room = tab.getWidth() - 8f;
		if (width > room) size = Math.max(5.5f, size * room / width);
		int alpha = tab.active ? Math.round(150 + 105 * Math.max(fade.focus, 0.6f * fade.hover)) : 80;
		Render2D.textCentered(ctx, font, text, tab.getX() + tab.getWidth() / 2f, Render2D.middle(font, tab.getY() + tab.getHeight() / 2f, size), size,
			ColorUtil.withAlpha(0xFFFFFF, alpha));
	}
}
