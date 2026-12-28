package dev.v1zir.visuals.util;

import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.ThemeModule;

/** Palette used by every UI element, derived from the Theme module. */
public final class Theme {
	public enum Preset {
		// Each one is two colours close on the colour wheel (the second a little deeper) over a near black tinted with
		// them, so panels, glows and accents read as one.
		/** The default: clear white into the blue of ice, which goes with any world behind the glass, over a neutral dark. */
		V1ZIR("Aesthetic", 0xFFF3F5FA, 0xFF9DB8F5, 0xFF0B0C10),
		MIDNIGHT("Midnight", 0xFF6B93FF, 0xFF9B72FF, 0xFF0A0D18),
		NEVERLOSE("Neverlose", 0xFF1AA7FF, 0xFF2EE6F5, 0xFF06101A),
		FATALITY("Fatality", 0xFFF0306E, 0xFFB53CFF, 0xFF13091A),
		SKEET("Skeet", 0xFFA6E04A, 0xFF3FC1A0, 0xFF0B110D),
		PRIMO("Primo", 0xFFFF7246, 0xFFFFC15A, 0xFF140D09),
		FEMBOY("Femboy", 0xFFFF93CC, 0xFFBBA8FF, 0xFF150D17),
		SAKURA("Sakura", 0xFFFFB7D0, 0xFFFF7FA8, 0xFF160C12),
		OCEAN("Ocean", 0xFF3DDBD9, 0xFF3A86FF, 0xFF07111A),
		AURORA("Aurora", 0xFF5EF2A0, 0xFF37C8FF, 0xFF07130F),
		SUNSET("Sunset", 0xFFFF8A5B, 0xFFE2467F, 0xFF150A0F),
		MONO("Mono", 0xFFF2F2F2, 0xFFA6A6A6, 0xFF0C0C0D),
		CATLEAN_GRAY("Catlean Gray", 0xFFC6CDDA, 0xFF8C98AE, 0xFF11141B),
		CUSTOM("Custom", 0, 0, 0xFF0D0E14);

		private final String title;
		private final int accent;
		private final int accent2;
		private final int base;

		Preset(String title, int accent, int accent2, int base) {
			this.title = title;
			this.accent = accent;
			this.accent2 = accent2;
			this.base = base;
		}

		public String title() {
			return title;
		}

		public int accent() {
			return accent;
		}

		public int accent2() {
			return accent2;
		}

		public int base() {
			return base;
		}

		public static String[] titles() {
			Preset[] values = values();
			String[] titles = new String[values.length];
			for (int i = 0; i < values.length; i++) titles[i] = values[i].title;
			return titles;
		}

		public static Preset byTitle(String title) {
			for (Preset preset : values()) if (preset.title.equals(title)) return preset;
			return V1ZIR;
		}
	}

	/** How panels are drawn: solid black, or glass: frosted panels and clear buttons with rounded glass edges. */
	public enum Style {
		NORMAL("Normal"),
		GLASS("Glass");

		private final String title;

		Style(String title) {
			this.title = title;
		}

		public String title() {
			return title;
		}

		public static String[] titles() {
			Style[] values = values();
			String[] titles = new String[values.length];
			for (int i = 0; i < values.length; i++) titles[i] = values[i].title;
			return titles;
		}

		public static Style byTitle(String title) {
			for (Style style : values()) if (style.title.equals(title)) return style;
			// Glass took the place of the Blur, Matte glass and Glassmorphism styles.
			return "Blur".equals(title) || "Matte glass".equals(title) || "Glassmorphism".equals(title) ? GLASS : NORMAL;
		}
	}

	/** Resolved once per settings change: every widget asks for these several times a frame. */
	private static ThemeModule module;
	private static String styleTitle;
	private static Style style = Style.NORMAL;
	private static String presetTitle;
	private static Preset preset = Preset.V1ZIR;

	private Theme() {
	}

	public static Style style() {
		ThemeModule m = module();
		if (m == null) return Style.NORMAL;
		String title = m.style.get();
		if (title != styleTitle) {
			styleTitle = title;
			style = Style.byTitle(title);
		}
		return style;
	}

	private static ThemeModule module() {
		if (module == null) module = ModuleManager.get(ThemeModule.class);
		return module;
	}

	private static String styleThemeTitle;
	private static boolean ps5;

	/** Whether the PS5 style theme is on: the menus and screens take the look of a console's home screen. */
	public static boolean ps5() {
		ThemeModule m = module();
		if (m == null) return false;
		String title = m.styleTheme.get();
		if (title != styleThemeTitle) {
			styleThemeTitle = title;
			ps5 = "PS5".equals(title);
		}
		return ps5;
	}

	public static Preset preset() {
		ThemeModule m = module();
		if (m == null) return Preset.V1ZIR;
		String title = m.preset.get();
		if (title != presetTitle) {
			presetTitle = title;
			preset = Preset.byTitle(title);
		}
		return preset;
	}

	public static int accent() {
		Preset p = preset();
		ThemeModule m = module();
		return p == Preset.CUSTOM && m != null ? m.accent.argb() : p.accent();
	}

	public static int accent2() {
		Preset p = preset();
		ThemeModule m = module();
		return p == Preset.CUSTOM && m != null ? m.accent2.argb() : p.accent2();
	}

	private static int inkFor;
	private static int ink = 0xFFFFFFFF;

	/** The colour of words and signs on the accent: white, or on a light accent a deep shade of its own hue. */
	public static int onAccent() {
		int accent = accent();
		if (accent != inkFor) {
			inkFor = accent;
			ink = ColorUtil.on(accent);
		}
		return ink;
	}

	/** Animated mix of both accents; offset lets neighbouring elements wave. */
	public static int accentWave(float offset) {
		return ColorUtil.wave(accent(), accent2(), offset, 0.25f);
	}

	public static float panelOpacity() {
		ThemeModule m = module();
		return m == null ? 0.85f : m.panelOpacity.f();
	}

	/** The black the panels are made of: near black, with a breath of the preset's own base in it. */
	private static int black() {
		return ColorUtil.lerp(0xFF030304, preset().base(), 0.3f);
	}

	/** A dark panel colour for plain backgrounds (the array list's rows in the Normal style). */
	public static int panel() {
		return ColorUtil.withAlpha(black(), Math.round(255 * Math.max(0.72f, panelOpacity())));
	}

	/**
	 * The tint of the Glass style's frosted panels, which keeps what is on them, dim text too, readable over a bright
	 * world (Panel opacity sets it: 0.53 at the default 0.85).
	 */
	public static int frostTint() {
		return ColorUtil.withAlpha(black(), Math.round(255 * Math.min(0.8f, Math.max(0.2f, panelOpacity() * 0.62f))));
	}

	/**
	 * The tint of liquid glass with text on it (Render2D.panel, the click GUI's window): a smoke as strong as the panel
	 * opacity says, so what is on it reads over any world.
	 */
	public static int smoke() {
		return ColorUtil.withAlpha(0x08080B, Math.round(255 * Math.max(0.12f, Math.min(0.78f, panelOpacity() * 0.6f))));
	}

	/** Whether panels are glass (the Glass style): their cards and rims are drawn lighter on it. */
	private static boolean glass() {
		return style() == Style.GLASS;
	}

	/** The Normal style's panel: solid black. */
	public static int solidPanel() {
		return ColorUtil.withAlpha(black(), Math.round(255 * Math.max(0.96f, panelOpacity())));
	}

	/** Header strip / slightly raised surfaces. */
	public static int surface() {
		return ColorUtil.withAlpha(ColorUtil.brighten(black(), 0.03f), Math.round(255 * Math.max(0.9f, panelOpacity())));
	}

	/** Raised sub-surface (cards, panels in the window): a flat layer a little lighter than the black under it. */
	public static int raised() {
		return glass() ? 0x10FFFFFF : 0x0BFFFFFF;
	}

	/** A raised surface that is hovered or selected: a step lighter again, still neutral. */
	public static int raisedLit() {
		return glass() ? 0x1AFFFFFF : 0x16FFFFFF;
	}

	/** Recessed well (tracks, fields) cut into a surface. */
	public static int well() {
		return 0x40000000;
	}

	/** Soft 1 px rim of panels and cards; a little brighter on glass, whose edges catch the light. */
	public static int outline() {
		return ColorUtil.withAlpha(0xFFFFFF, glass() ? 30 : 20);
	}

	public static int text() {
		return 0xFFEFEFF1;
	}

	/** Secondary text: descriptions, labels, idle icons (lighter on glass, behind which the world is). */
	public static int textDim() {
		return glass() ? 0xFFCBCED6 : 0xFFA3A5AB;
	}

	/** Tertiary text: hints, placeholders, counts (lighter on glass, as textDim). */
	public static int textFaint() {
		return glass() ? 0xFFB0B3BC : 0xFF76787E;
	}

	public static int shadow() {
		return 0xA0000000;
	}

	public static boolean textShadow() {
		ThemeModule m = module();
		return m == null || m.textShadow.on();
	}
}
