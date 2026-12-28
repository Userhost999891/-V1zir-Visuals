package dev.v1zir.visuals.gui.custom;

import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.gui.menu.PauseMenu;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.CustomUiModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.GlassFade;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * Drawing of the restyled vanilla widgets (Custom UI module). Every surface follows the Theme
 * style; hover only lights the widget up, nothing moves. With the PS5 style theme they take that style's look
 * ({@link ConsoleUi}); which of them are restyled is Custom UI's choice in either style. In the Glass style, over the
 * world or a wallpaper, they are LiquidGlassMC's liquid glass (Render2D.reglass): its buttons, sliders, fields,
 * inventory panel and slots.
 */
public final class CustomUi {
	private CustomUi() {
	}

	private static CustomUiModule module() {
		CustomUiModule module = ModuleManager.get(CustomUiModule.class);
		return module != null && module.isEnabled() ? module : null;
	}

	public static boolean buttons() {
		CustomUiModule m = module();
		return m != null && m.buttons.on();
	}

	public static boolean sliders() {
		CustomUiModule m = module();
		return m != null && m.sliders.on();
	}

	public static boolean textFields() {
		CustomUiModule m = module();
		return m != null && m.textFields.on();
	}

	public static boolean inventory() {
		CustomUiModule m = module();
		return m != null && m.inventory.on();
	}

	public static boolean hotbar() {
		CustomUiModule m = module();
		return m != null && m.hotbar.on();
	}

	public static boolean tooltips() {
		CustomUiModule m = module();
		return m != null && m.tooltips.on();
	}

	public static boolean smoothText() {
		CustomUiModule m = module();
		return m != null && m.smoothText.on();
	}

	public static boolean lists() {
		CustomUiModule m = module();
		return m != null && m.lists.on();
	}

	public static boolean toasts() {
		CustomUiModule m = module();
		return m != null && m.toasts.on();
	}

	/** The menus outside a world lie on a frosted pane already (MenuPane): their glass must not show the sharp picture under it. */
	private static float frost() {
		return MinecraftClient.getInstance().world == null ? Render2D.FULL_FROST : FROST;
	}

	private static void applyTheme() {
		ThemeModule theme = ModuleManager.get(ThemeModule.class);
		if (theme != null) theme.apply();
	}

	/** Whether the widgets are LiquidGlassMC's liquid glass: the Glass style, with the world or a wallpaper behind. */
	public static boolean liquidGlass() {
		return !Theme.ps5() && Theme.style() == Theme.Style.GLASS && BackdropBlur.available();
	}

	/**
	 * Whether the screen leaves the world behind it as it is (none of the game's blur and darkening): the pause menu
	 * (PauseMenu) and, in the Glass style, the restyled inventories, as LiquidGlassMC's screens do.
	 */
	public static boolean clearsBackground(Screen screen) {
		if (MinecraftClient.getInstance().world == null) return false;
		return PauseMenu.on(screen) || liquidGlass() && CustomInventory.handles(screen);
	}

	/** The smoke in the glass of a widget, and in a disabled one's (LiquidGlassMC's black at 0.4). */
	private static final int GLASS = 0x3C0A0A0E;
	private static final int GLASS_DISABLED = 0x66000000;
	/** How frosted the widgets' glass is over a world. */
	private static final float FROST = 0.75f;
	/** The labels on liquid glass: white as LiquidGlassMC leaves them (grey when disabled), with a soft shadow. */
	private static final Render2D.TextStyle GLASS_LABEL = new Render2D.TextStyle().shadow(0x70000000);
	private static final Render2D.TextStyle HEADING = new Render2D.TextStyle().shadow(0x50000000);

	/** Rounded button with a centred SDF label. */
	public static void button(DrawContext ctx, int x, int y, int w, int h, Text message, boolean hovered, boolean active) {
		applyTheme();
		if (Theme.ps5()) {
			ConsoleUi.button(ctx, x, y, w, h, label(message), hovered, active);
			return;
		}
		if (liquidGlass()) {
			// LiquidGlassMC's button: a pill of glass that lights up under the pointer; frosted in its middle, where its
			// label reads over any world.
			GlassFade.State fade = GlassFade.ease(GlassFade.key(x, y, w, h), hovered && active, false);
			Render2D.reglass(ctx, x, y, w, h, Math.min(w, h) / 2f, 0, active ? GLASS : GLASS_DISABLED, 0.6f * fade.hover, fade.focus, frost());
			glassLabel(ctx, message, x + w / 2f, y + h / 2f, w - 8f, active);
			return;
		}
		float r = Math.min(6f, h / 2f);
		int accent = Theme.accent();
		Render2D.shadow(ctx, x, y + 1f, w, h, r, 6f, 0x3A000000);
		Render2D.panel(ctx, x, y, w, h, r);
		if (hovered && active) {
			Render2D.round(ctx, x, y, w, h, r, ColorUtil.withAlpha(accent, 34));
			Render2D.outline(ctx, x, y, w, h, r, 1f, ColorUtil.withAlpha(accent, 210));
		}
		int color = !active ? Theme.textFaint() : hovered ? 0xFFFFFFFF : Theme.text();
		label(ctx, message, x + w / 2f, y + h / 2f, w - 8f, color);
	}

	/** A button with a symbol in place of a label. */
	public static void iconButton(DrawContext ctx, int x, int y, int w, int h, int icon, boolean hovered, boolean active) {
		button(ctx, x, y, w, h, Text.empty(), hovered, active);
		Render2D.icon(ctx, icon, x + w / 2f, y + h / 2f, Math.min(w, h) * 0.48f, active ? hovered ? 0xFFFFFFFF : 0xE6FFFFFF : 0x80FFFFFF);
	}

	/**
	 * Slider: a lighter fill up to the value and a slim handle at it, which dims as it passes behind the label. pointer: it
	 * is over the slider; focused: the slider has the keys.
	 */
	public static void slider(DrawContext ctx, int x, int y, int w, int h, double value, Text message, boolean pointer, boolean focused,
							  boolean active) {
		applyTheme();
		if (Theme.ps5()) {
			ConsoleUi.slider(ctx, x, y, w, h, value, label(message), pointer || focused, active);
			return;
		}
		boolean glass = liquidGlass();
		float r = glass ? h / 2f : Math.min(6f, h / 2f);
		GlassFade.State fade = GlassFade.ease(GlassFade.key(x, y, w, h), pointer && active, focused);
		float lit = Math.max(fade.hover, fade.focus);
		if (glass) {
			Render2D.reglass(ctx, x, y, w, h, r, 0, active ? GLASS : GLASS_DISABLED, 0.5f * fade.hover, fade.focus, frost());
		} else {
			Render2D.shadow(ctx, x, y + 1f, w, h, r, 6f, 0x3A000000);
			Render2D.panel(ctx, x, y, w, h, r);
		}
		// Where the game puts the value under the pointer: four pixels in at either end.
		float at = x + 4f + (float) Math.max(0.0, Math.min(1.0, value)) * (w - 8);
		ctx.enableScissor(x, y, Math.round(at), y + h);
		Render2D.round(ctx, x + 1f, y + 1f, w - 2f, h - 2f, r - 1f, ColorUtil.withAlpha(0xFFFFFF, Math.round((active ? 36 : 16) + 16 * lit)));
		ctx.disableScissor();
		String text = label(message);
		SdfFont font = Fonts.medium();
		float half = font.width(text, labelSize(font, text, w - 8f)) / 2f;
		float cx = x + w / 2f;
		float cy = y + h / 2f;
		float hw = 2.5f + 0.6f * lit;
		// Beside the label it is at its brightest, behind it only a hint.
		float clear = text.isEmpty() ? 1f : Anim.clamp01((Math.abs(at - cx) - half - 1f) / 5f);
		float shown = (active ? 0.86f + 0.14f * lit : 0.4f) * (0.26f + 0.74f * clear);
		Render2D.round(ctx, at - hw / 2f, y + 4f, hw, h - 8f, hw / 2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(255 * shown)));
		if (glass) glassLabel(ctx, message, cx, cy, w - 8f, active);
		else label(ctx, message, cx, cy, w - 8f, !active ? Theme.textFaint() : lit > 0.5f ? 0xFFFFFFFF : Theme.text());
	}

	/** Background of a text field; vanilla still draws the text, selection and cursor on top. */
	public static void textField(DrawContext ctx, int x, int y, int w, int h, boolean focused, boolean hovered, boolean active) {
		applyTheme();
		if (Theme.ps5()) {
			ConsoleUi.textField(ctx, x, y, w, h, focused, hovered, active);
			return;
		}
		if (liquidGlass()) {
			GlassFade.State fade = GlassFade.ease(GlassFade.key(x, y, w, h), hovered, focused);
			Render2D.reglass(ctx, x, y, w, h, Math.min(h / 2f, 11f), 0, GLASS, 0.5f * fade.hover, fade.focus, frost());
			return;
		}
		float r = Math.min(5f, h / 2f);
		int accent = Theme.accent();
		if (focused) Render2D.shadow(ctx, x, y, w, h, r, 7f, ColorUtil.withAlpha(accent, 70));
		Render2D.round(ctx, x, y, w, h, r, ColorUtil.withAlpha(0x000000, active ? 125 : 80));
		// The border is brightest along the top, like light catching the lip of an inset field.
		Render2D.outline(ctx, x, y, w, h, r, 1f, focused ? ColorUtil.withAlpha(accent, 235)
			: hovered ? ColorUtil.withAlpha(0xFFFFFF, 70) : ColorUtil.withAlpha(0xFFFFFF, 26),
			focused ? ColorUtil.withAlpha(Theme.accent2(), 200) : hovered ? ColorUtil.withAlpha(0xFFFFFF, 45) : ColorUtil.withAlpha(0xFFFFFF, 16),
			ColorUtil.withAlpha(0xFFFFFF, focused ? 40 : 12), ColorUtil.withAlpha(0xFFFFFF, focused ? 60 : 20));
	}

	/** A check box, side by side pixels: a soft plate that fills with the accent, its tick growing in. */
	public static void checkbox(DrawContext ctx, int x, int y, int side, boolean checked, boolean hovered, int alpha) {
		applyTheme();
		GlassFade.State fade = GlassFade.ease(GlassFade.key(x, y, side, side), hovered, checked);
		float t = fade.focus;
		float s = side - 3f;
		float left = x + 1.5f;
		float top = y + 1.5f;
		float r = s * 0.32f;
		int off = ColorUtil.withAlpha(0xFFFFFF, Math.round((30 + 26 * fade.hover) * alpha / 255f));
		Render2D.round(ctx, left, top, s, s, r, ColorUtil.lerp(off, ColorUtil.withAlpha(Theme.accent(), alpha), t));
		if (t < 0.99f) Render2D.outline(ctx, left, top, s, s, r, 1f, ColorUtil.withAlpha(0xFFFFFF, Math.round((40 + 60 * fade.hover) * (1f - t) * alpha / 255f)));
		if (t > 0.01f) Render2D.icon(ctx, Icons.CHECK, x + side / 2f, y + side / 2f, s * 0.72f * (0.5f + 0.5f * t), ColorUtil.withAlpha(Ui.onAccent(), Math.round(alpha * t)));
	}

	/** The name of one of the game's screens, larger than the text under it. */
	public static void heading(DrawContext ctx, Text title, float cx, float cy, float maxWidth) {
		String text = string(title);
		SdfFont font = Fonts.semibold();
		float size = 12f;
		float width = font.width(text, size);
		if (width > maxWidth && width > 0f) size = Math.max(8f, size * maxWidth / width);
		Render2D.textCentered(ctx, font, text, cx, Render2D.middle(font, cy, size), size, HEADING);
	}

	/** Tooltip background (x, y, w, h are the text area, as vanilla passes them). */
	public static void tooltip(DrawContext ctx, int x, int y, int w, int h) {
		applyTheme();
		if (Theme.ps5()) {
			ConsoleUi.tooltip(ctx, x, y, w, h);
			return;
		}
		float pad = 4f;
		float bx = x - pad;
		float by = y - pad;
		float bw = w + pad * 2f;
		float bh = h + pad * 2f;
		boolean glass = liquidGlass();
		Render2D.shadow(ctx, bx, by + 2f, bw, bh, 6f, 10f, glass ? 0x40000000 : 0x60000000);
		// Darker glass than the panes: it lies over items and slots, whose places the text must not be lost in.
		if (glass && Render2D.reglass(ctx, bx, by, bw, bh, 6f, 0, 0xB40B0B10, 0f, 0f, 1f)) return;
		Render2D.panel(ctx, bx, by, bw, bh, 6f);
	}

	/** The panel of one of the game's toasts (GameToasts), or of a row of the effects beside the inventory. */
	public static void toastPanel(DrawContext ctx, float x, float y, float w, float h, float radius) {
		applyTheme();
		if (Theme.ps5()) {
			// The PS5 style's tooltip surface, laid out from its text area.
			ConsoleUi.tooltip(ctx, x + 4f, y + 4f, w - 8f, h - 8f);
			return;
		}
		Render2D.shadow(ctx, x, y + 2f, w, h, radius, 10f, liquidGlass() ? 0x30000000 : 0x5C000000);
		Render2D.panel(ctx, x, y, w, h, radius);
	}

	/** Container panel behind an inventory screen. */
	public static void containerPanel(DrawContext ctx, int x, int y, int w, int h) {
		applyTheme();
		if (Theme.ps5()) {
			ConsoleUi.panel(ctx, x, y, w, h);
			return;
		}
		// LiquidGlassMC's inventory, one pane of liquid glass with rounded corners; frosted, as the click GUI's window.
		if (liquidGlass()) {
			Render2D.shadow(ctx, x, y + 4f, w, h, 10f, 18f, 0x34000000);
			if (Render2D.reglass(ctx, x, y, w, h, 10f, 0, Theme.smoke(), 0f, 0f, 1f)) return;
		}
		Render2D.shadow(ctx, x, y + 3f, w, h, 8f, 18f, 0x70000000);
		Render2D.panel(ctx, x, y, w, h, 8f);
	}

	/** The light tint of a slot's glass. */
	private static final int SLOT = 0x1CFFFFFF;

	/** One 18x18 inventory slot frame; (x, y) is the item position (slot interior). */
	public static void slot(DrawContext ctx, int x, int y) {
		// LiquidGlassMC's slot: a cell of lighter glass under the item.
		if (liquidGlass() && Render2D.reglass(ctx, x - 0.5f, y - 0.5f, 17f, 17f, 5f, 0, SLOT, 0f, 0f, 1f)) return;
		well(ctx, x - 1f, y - 1f, 18f, 18f, 4f);
	}

	/**
	 * A recessed well (slots, the player preview): darkest under the top lip, whose edge is in shadow,
	 * while the bottom edge catches the light.
	 */
	public static void well(DrawContext ctx, float x, float y, float w, float h, float radius) {
		if (Theme.ps5()) {
			ConsoleUi.well(ctx, x, y, w, h, radius);
			return;
		}
		Render2D.gradientV(ctx, x, y, w, h, radius, 0x7A000000, 0x4C000000);
		Render2D.outline(ctx, x, y, w, h, radius, 1f, 0x42000000, 0x42000000, 0x1EFFFFFF, 0x1EFFFFFF);
	}

	/** Hover highlight of a slot at the given strength (0..1); it only lights up, nothing moves. */
	public static void slotHighlight(DrawContext ctx, float x, float y, float strength) {
		if (Theme.ps5()) {
			ConsoleUi.slotHighlight(ctx, x, y, strength);
			return;
		}
		// LiquidGlassMC's highlight: the slot's cell lit up as glass is under the pointer.
		if (liquidGlass() && Render2D.reglass(ctx, x - 0.5f, y - 0.5f, 17f, 17f, 5f, 0, ColorUtil.withAlpha(0xFFFFFF, Math.round(28 + 70 * strength)), 0.35f * strength, 0f, 1f)) return;
		int accent = Theme.accent();
		int accent2 = Theme.accent2();
		Render2D.shadow(ctx, x - 1f, y - 1f, 18f, 18f, 4f, 5f, ColorUtil.withAlpha(accent, Math.round(80 * strength)));
		Render2D.gradientV(ctx, x - 1f, y - 1f, 18f, 18f, 4f, ColorUtil.withAlpha(accent, Math.round(70 * strength)),
			ColorUtil.withAlpha(accent2, Math.round(40 * strength)));
		Render2D.outline(ctx, x - 1f, y - 1f, 18f, 18f, 4f, 1f, ColorUtil.withAlpha(accent, Math.round(230 * strength)),
			ColorUtil.withAlpha(accent, Math.round(230 * strength)), ColorUtil.withAlpha(accent2, Math.round(150 * strength)),
			ColorUtil.withAlpha(accent2, Math.round(150 * strength)));
	}

	/** A framed area (player preview, result box...); none on liquid glass, where the pane is all there is. */
	public static void frame(DrawContext ctx, float x, float y, float w, float h) {
		if (liquidGlass()) return;
		well(ctx, x, y, w, h, 5f);
	}

	/**
	 * Strings of recently drawn widget messages, by identity: widgets keep their Text between frames, and
	 * flattening it again for every widget every frame is what vanilla's own buttons avoid too.
	 */
	private static final Text[] LABEL_KEYS = new Text[64];
	private static final String[] LABEL_TEXTS = new String[64];

	/** A widget's message as a string, kept between frames. */
	public static String label(Text message) {
		return message == null ? "" : string(message);
	}

	private static String string(Text message) {
		int slot = System.identityHashCode(message) & (LABEL_KEYS.length - 1);
		if (LABEL_KEYS[slot] != message) {
			LABEL_KEYS[slot] = message;
			LABEL_TEXTS[slot] = message.getString();
		}
		return LABEL_TEXTS[slot];
	}

	private static void label(DrawContext ctx, Text message, float cx, float cy, float maxWidth, int color) {
		if (message == null) return;
		String text = string(message);
		if (text.isEmpty()) return;
		SdfFont font = Fonts.medium();
		float size = labelSize(font, text, maxWidth);
		Render2D.textCentered(ctx, font, text, cx, Render2D.middle(font, cy, size), size, color);
	}

	/** A label on liquid glass: white, grey when disabled, with a soft shadow that keeps it readable over a bright world. */
	private static void glassLabel(DrawContext ctx, Text message, float cx, float cy, float maxWidth, boolean active) {
		if (message == null) return;
		String text = string(message);
		if (text.isEmpty()) return;
		SdfFont font = Fonts.medium();
		float size = labelSize(font, text, maxWidth);
		GLASS_LABEL.color = active ? 0xFFFFFFFF : 0xFFA0A0A0;
		Render2D.textCentered(ctx, font, text, cx, Render2D.middle(font, cy, size), size, GLASS_LABEL);
	}

	/** A label's size: 8, made smaller (to 5.5 at the least) where it would be wider than maxWidth. */
	private static float labelSize(SdfFont font, String text, float maxWidth) {
		float size = 8f;
		float width = font.width(text, size);
		if (width > maxWidth && width > 0f) size = Math.max(5.5f, size * maxWidth / width);
		return size;
	}
}
