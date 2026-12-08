package dev.v1zir.visuals.gui.custom;

import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.CustomUiModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Drawing of the restyled vanilla widgets (Custom UI module). Every surface follows the Theme
 * style; hover only lights the widget up, nothing moves. With the PS5 style theme they take that style's look
 * ({@link ConsoleUi}); which of them are restyled is Custom UI's choice in either style.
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

	public static boolean toasts() {
		CustomUiModule m = module();
		return m != null && m.toasts.on();
	}

	private static void applyTheme() {
		ThemeModule theme = ModuleManager.get(ThemeModule.class);
		if (theme != null) theme.apply();
	}

	/** Rounded button with a centred SDF label. */
	public static void button(DrawContext ctx, int x, int y, int w, int h, Text message, boolean hovered, boolean active) {
		applyTheme();
		if (Theme.ps5()) {
			ConsoleUi.button(ctx, x, y, w, h, label(message), hovered, active);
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

	/**
	 * Slider: the filled part shows the value, a slim handle marks it. Where the handle passes the label it steps
	 * aside, above and below the letters, so it never cuts through them.
	 */
	public static void slider(DrawContext ctx, int x, int y, int w, int h, double value, Text message, boolean hovered, boolean active) {
		applyTheme();
		if (Theme.ps5()) {
			ConsoleUi.slider(ctx, x, y, w, h, value, label(message), hovered, active);
			return;
		}
		float r = Math.min(6f, h / 2f);
		int accent = Theme.accent();
		int accent2 = Theme.accent2();
		float v = (float) Math.max(0.0, Math.min(1.0, value));
		Render2D.shadow(ctx, x, y + 1f, w, h, r, 6f, 0x3A000000);
		Render2D.panel(ctx, x, y, w, h, r);
		float fill = Math.max(r * 2f, w * v);
		Render2D.gradientH(ctx, x, y, fill, h, r, ColorUtil.withAlpha(accent, 70), ColorUtil.withAlpha(accent2, 70));
		if (hovered && active) Render2D.outline(ctx, x, y, w, h, r, 1f, ColorUtil.withAlpha(accent, 210));
		float hx = Math.max(x + 3f, Math.min(x + w - 5f, x + w * v - 1f));
		int handle = active ? 0xF2FFFFFF : 0x80FFFFFF;
		String text = message == null ? "" : string(message);
		SdfFont font = Fonts.medium();
		float size = labelSize(font, text, w - 8f);
		float half = font.width(text, size) / 2f + 2f;
		float cx = x + w / 2f;
		float cy = y + h / 2f;
		if (text.isEmpty() || hx + 2.5f < cx - half || hx > cx + half) {
			Render2D.round(ctx, hx, y + 3f, 2.5f, h - 6f, 1.25f, handle);
		} else {
			// Beside the letters: from the slider's edge to a pixel and a half off the label's caps.
			float gap = font.capHeight(size) / 2f + 2.5f;
			float top = cy - gap - (y + 3f);
			float bottom = y + h - 3f - (cy + gap);
			if (top >= 1.5f) Render2D.round(ctx, hx, y + 3f, 2.5f, top, Math.min(1.25f, top / 2f), handle);
			if (bottom >= 1.5f) Render2D.round(ctx, hx, cy + gap, 2.5f, bottom, Math.min(1.25f, bottom / 2f), handle);
		}
		int color = !active ? Theme.textFaint() : hovered ? 0xFFFFFFFF : Theme.text();
		label(ctx, message, cx, cy, w - 8f, color);
	}

	/** Background of a text field; vanilla still draws the text, selection and cursor on top. */
	public static void textField(DrawContext ctx, int x, int y, int w, int h, boolean focused, boolean hovered, boolean active) {
		applyTheme();
		if (Theme.ps5()) {
			ConsoleUi.textField(ctx, x, y, w, h, focused, hovered, active);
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
		Render2D.shadow(ctx, bx, by + 1.5f, bw, bh, 5f, 10f, 0x60000000);
		Render2D.panel(ctx, bx, by, bw, bh, 5f);
		Render2D.outline(ctx, bx, by, bw, bh, 5f, 1f,
			ColorUtil.withAlpha(Theme.accent(), 150), ColorUtil.withAlpha(Theme.accent2(), 90),
			ColorUtil.withAlpha(0xFFFFFF, 20), ColorUtil.withAlpha(0xFFFFFF, 30));
	}

	/** The panel of one of the game's toasts (GameToasts), or of a row of the effects beside the inventory. */
	public static void toastPanel(DrawContext ctx, float x, float y, float w, float h, float radius) {
		applyTheme();
		if (Theme.ps5()) {
			// The PS5 style's tooltip surface, laid out from its text area.
			ConsoleUi.tooltip(ctx, x + 4f, y + 4f, w - 8f, h - 8f);
			return;
		}
		Render2D.shadow(ctx, x, y + 1.5f, w, h, radius, 9f, 0x5C000000);
		Render2D.panel(ctx, x, y, w, h, radius);
		// The rim catches the light along the top left, in the accent, and fades round to the bottom.
		Render2D.outline(ctx, x, y, w, h, radius, 1f, ColorUtil.withAlpha(Theme.accent(), 96), ColorUtil.withAlpha(Theme.accent2(), 52),
			0x12FFFFFF, 0x1AFFFFFF);
	}

	/** Container panel behind an inventory screen. */
	public static void containerPanel(DrawContext ctx, int x, int y, int w, int h) {
		applyTheme();
		if (Theme.ps5()) {
			ConsoleUi.panel(ctx, x, y, w, h);
			return;
		}
		Render2D.shadow(ctx, x, y + 3f, w, h, 8f, 18f, 0x70000000);
		Render2D.panel(ctx, x, y, w, h, 8f);
	}

	/** One 18x18 inventory slot frame; (x, y) is the item position (slot interior). */
	public static void slot(DrawContext ctx, int x, int y) {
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
		int accent = Theme.accent();
		int accent2 = Theme.accent2();
		Render2D.shadow(ctx, x - 1f, y - 1f, 18f, 18f, 4f, 5f, ColorUtil.withAlpha(accent, Math.round(80 * strength)));
		Render2D.gradientV(ctx, x - 1f, y - 1f, 18f, 18f, 4f, ColorUtil.withAlpha(accent, Math.round(70 * strength)),
			ColorUtil.withAlpha(accent2, Math.round(40 * strength)));
		Render2D.outline(ctx, x - 1f, y - 1f, 18f, 18f, 4f, 1f, ColorUtil.withAlpha(accent, Math.round(230 * strength)),
			ColorUtil.withAlpha(accent, Math.round(230 * strength)), ColorUtil.withAlpha(accent2, Math.round(150 * strength)),
			ColorUtil.withAlpha(accent2, Math.round(150 * strength)));
	}

	/** A framed area (player preview, result box...). */
	public static void frame(DrawContext ctx, float x, float y, float w, float h) {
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

	/** A label's size: 8, made smaller (to 5.5 at the least) where it would be wider than maxWidth. */
	private static float labelSize(SdfFont font, String text, float maxWidth) {
		float size = 8f;
		float width = font.width(text, size);
		if (width > maxWidth && width > 0f) size = Math.max(5.5f, size * maxWidth / width);
		return size;
	}
}
