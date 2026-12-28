package dev.v1zir.visuals.gui.menu;

import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.MainMenuModule;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.wallpaper.WallpaperRenderer;
import dev.v1zir.visuals.render.wallpaper.WallpaperStyle;
import dev.v1zir.visuals.render.wallpaper.Wallpapers;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;

/**
 * The pane the places of the main menu open on: the home screen's wallpaper behind frosted glass, nearly black in the
 * dark look. It grows out of the tile or button that was clicked until it fills the screen, the next screen comes up on
 * it, and on the way home it shrinks back into the tile (V1zirMainMenu). Every screen of the game outside a world lies
 * on it (ScreenMixin), so nothing jumps between them.
 */
public final class MenuPane {
	/** How far past the screen's edges the pane reaches while it fills the screen: its rim is out of sight. */
	static final float OUT = 36f;
	private static final int DARK = 0xFF08080A;

	private MenuPane() {
	}

	private static int tint() {
		return Theme.style() == Theme.Style.GLASS ? ColorUtil.withAlpha(0x0A0A10, 150) : DARK;
	}

	/** The pane at (x, y), as far on its way to the whole screen as t (0 to 1): a tile's light glass turns into it. */
	static void draw(DrawContext ctx, float x, float y, float w, float h, float radius, float t) {
		int tint = tint();
		if (t < 1f) tint = ColorUtil.lerp(ColorUtil.withAlpha(tint, Math.round(ColorUtil.alpha(tint) * 0.4f)), tint, t);
		if (!Render2D.frosted(ctx, x, y, w, h, radius, tint)) Render2D.round(ctx, x, y, w, h, radius, 0xFF0C0C0F);
	}

	/** The pane filling a screen of that size, over the wallpaper as it moves. */
	public static void fill(DrawContext ctx, int width, int height) {
		MainMenuModule module = ModuleManager.get(MainMenuModule.class);
		WallpaperRenderer.advance(module != null ? module.speed.f() : 1f);
		WallpaperStyle style = Wallpapers.style(Wallpapers.Screen.HOME);
		if (WallpaperRenderer.queueScreen(WallpaperRenderer.HOME, Wallpapers.selected(Wallpapers.Screen.HOME), style, 0f, 0f)) {
			WallpaperRenderer.backdrop(WallpaperRenderer.HOME, style.tint(WallpaperEditor.LEVEL));
		}
		cover(ctx, width, height);
	}

	/** The pane alone over the whole screen (over what is drawn there), its wallpaper drawn already this frame. */
	public static void cover(DrawContext ctx, int width, int height) {
		draw(ctx, -OUT, -OUT, width + 2f * OUT, height + 2f * OUT, 0f, 1f);
	}
}
