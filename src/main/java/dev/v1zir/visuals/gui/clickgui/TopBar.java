package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Logo;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.ui.TypingText;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;

/**
 * Top bar of the window: the logo, "Aesthetic Visuals" (shining) with a version tag, the HUD editor button and the
 * search field. A hairline fading out towards both ends separates it from the content.
 * The logo is the click GUI's own mark (render/ui/Logo.drawGui, the white AV), drawn in a 16x16 GUI pixel box.
 */
final class TopBar {
	private static final float LOGO_SIZE = 16f;
	private static final float BUTTON = 17f;
	private static final float SEARCH_H = 17f;
	private static final String PLACEHOLDER = "Search modules";
	private static final String SHORTCUT = "Ctrl F";
	private static final String BRAND = "Aesthetic Visuals";
	/** The product name shines (Render2D.TextStyle#shine): white flowing into a tint of the accent, a glint now and then. */
	private static final Render2D.TextStyle BRAND_STYLE = new Render2D.TextStyle().shine();

	private final String version = V1zir.version();
	private final Anim searchFocus = new Anim(0f, 18f);
	private final Anim searchHover = new Anim(0f, 20f);
	private final Anim hudHover = new Anim(0f, 22f);
	private final Anim hudPress = new Anim(0f, 30f);
	private final Label brandWidth = new Label();
	/** The search as it is typed: letters come in and go with a little motion, the caret glides. */
	private final TypingText typing = new TypingText();
	private final Label shortcutWidth = new Label();
	private String shownSearch = "";
	private String shownSearchFor = "";
	private boolean hudPressed;
	// Layout of the last frame.
	private float searchX;
	private float searchY;
	private float searchW;
	private float hudX;
	private float hudY;

	TopBar() {
		Logo.refresh();
	}

	void render(DrawContext ctx, float x, float y, float w, double mx, double my, String search, boolean focused) {
		float mid = y + Ui.BAR / 2f;
		float lx = x + 10f;
		Logo.drawGui(ctx, lx, mid - LOGO_SIZE / 2f, LOGO_SIZE);
		// Product name in the interface face, the version beside it as plain secondary text.
		SdfFont brand = Fonts.semibold();
		float tx = lx + LOGO_SIZE + 7f;
		BRAND_STYLE.color = Theme.text();
		BRAND_STYLE.colorEnd = ColorUtil.lerp(Theme.text(), Theme.accent(), 0.7f);
		Render2D.textMiddle(ctx, brand, BRAND, tx, mid, 7.5f, BRAND_STYLE);
		Render2D.textMiddle(ctx, Fonts.regular(), version, tx + brandWidth.width(brand, BRAND, 7.5f) + 6f, mid, Ui.TINY, Theme.textFaint());

		searchW = Math.max(100f, Math.min(150f, w * 0.26f));
		searchX = x + w - 10f - searchW;
		searchY = mid - SEARCH_H / 2f;
		renderSearch(ctx, mx, my, search, focused);

		hudX = searchX - 6f - BUTTON;
		hudY = mid - BUTTON / 2f;
		float hh = hudHover.target(Ui.inside(mx, my, hudX, hudY, BUTTON, BUTTON) ? 1f : 0f).get();
		float hp = hudPress.target(hudPressed ? 1f : 0f).get();
		Ui.iconButton(ctx, hudX, hudY, BUTTON, Icons.MOVE, hh, hp);

		Render2D.rect(ctx, x, y + Ui.BAR - 1f, w, 1f, Ui.HAIRLINE);
	}

	private void renderSearch(DrawContext ctx, double mx, double my, String search, boolean focused) {
		SdfFont font = Fonts.medium();
		float focus = searchFocus.target(focused ? 1f : 0f).get();
		float hv = searchHover.target(Ui.inside(mx, my, searchX, searchY, searchW, SEARCH_H) ? 1f : 0f).get();
		float r = Ui.CELL_RADIUS + 2f;
		int accent = Theme.accent();
		Render2D.matte(ctx, searchX, searchY, searchW, SEARCH_H, r, ColorUtil.withAlpha(0x000000, Math.round(40 + 16 * focus)), Ui.LIT);
		Render2D.rim(ctx, searchX, searchY, searchW, SEARCH_H, r,
			ColorUtil.lerp(ColorUtil.withAlpha(0xFFFFFF, Math.round(20 + 16 * hv)), ColorUtil.withAlpha(accent, 190), focus), Ui.LIT);
		float mid = searchY + SEARCH_H / 2f;
		Render2D.icon(ctx, Icons.SEARCH, searchX + 9f, mid, 6.5f, ColorUtil.lerp(Theme.textDim(), Theme.text(), focus));
		float tx = searchX + 18f;
		float size = 6f;
		if (search.isEmpty() && !focused) {
			Render2D.textMiddle(ctx, font, PLACEHOLDER, tx, mid, size, Theme.textFaint());
			float sw = shortcutWidth.width(Fonts.medium(), SHORTCUT, 5.5f);
			Render2D.textMiddle(ctx, Fonts.medium(), SHORTCUT, searchX + searchW - 8f - sw, mid, 5.5f, Theme.textFaint());
			return;
		}
		if (!search.equals(shownSearchFor)) {
			shownSearchFor = search;
			shownSearch = font.trim(search, size, searchW - 28f);
		}
		typing.draw(ctx, font, shownSearch, tx, mid, size, Theme.text());
		if (focused) {
			// Caret that breathes instead of blinking, gliding along as letters come and go.
			float pulse = 0.5f + 0.5f * (float) Math.cos(System.nanoTime() / 1.0e9 * Math.PI * 2.0);
			float caretX = typing.caret(tx) + 1f;
			Render2D.round(ctx, caretX, mid - 3.5f, 1f, 7f, 0.5f, ColorUtil.withAlpha(accent, Math.round(255 * pulse)));
		}
	}

	boolean overSearch(double mx, double my) {
		return Ui.inside(mx, my, searchX, searchY, searchW, SEARCH_H);
	}

	boolean overHudButton(double mx, double my) {
		return Ui.inside(mx, my, hudX, hudY, BUTTON, BUTTON);
	}

	void pressHud(boolean pressed) {
		hudPressed = pressed;
	}
}
