package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.module.setting.Setting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;

/** The top of the Settings tab: glass or dark, and the colours, each theme a drop of its two. */
final class Appearance implements ModuleList.Top {
	private static final Theme.Preset[] PRESETS = Theme.Preset.values();
	private static final Theme.Style[] STYLES = Theme.Style.values();
	private static final float PAD = 9f;
	private static final float SWITCH_H = 20f;
	private static final float DROP = 7f;
	private static final float PITCH = 21f;

	private final ThemeModule theme;
	private final Anim plate = new Anim(0f, 14f);
	private final Anim[] styleHover = new Anim[STYLES.length];
	private final Anim[] hover = new Anim[PRESETS.length];
	private final Anim[] chosen = new Anim[PRESETS.length];
	private final Label[] styleWidth = new Label[STYLES.length];
	private boolean placed;
	private float x;
	private float y;
	private float w;
	private float dropsX;
	private float dropsY;
	private int perRow = PRESETS.length;

	Appearance(ThemeModule theme) {
		this.theme = theme;
		for (int i = 0; i < PRESETS.length; i++) {
			hover[i] = new Anim(0f, 18f);
			chosen[i] = new Anim(theme.preset.is(PRESETS[i].title()) ? 1f : 0f, 14f);
		}
		for (int i = 0; i < STYLES.length; i++) {
			styleHover[i] = new Anim(0f, 20f);
			styleWidth[i] = new Label();
		}
	}

	/** Glass first: the order of the two on the switch. */
	private static Theme.Style style(int i) {
		return STYLES[STYLES.length - 1 - i];
	}

	private static String title(Theme.Style style) {
		return style == Theme.Style.GLASS ? "Liquid Glass" : "Dark";
	}

	private void layout(float w) {
		perRow = Math.max(1, Math.min(PRESETS.length, (int) ((w - 2f * PAD) / PITCH)));
	}

	@Override
	public float height(float w) {
		layout(w);
		int rows = (PRESETS.length + perRow - 1) / perRow;
		return PAD + SWITCH_H + 7f + rows * PITCH + PAD - 3f;
	}

	@Override
	public void render(DrawContext ctx, float x, float y, float w, double mx, double my, float viewTop, float viewBottom) {
		this.x = x;
		this.y = y;
		this.w = w;
		float h = height(w);
		if (y + h < viewTop || y > viewBottom) return;
		float alpha = Render2D.alpha();
		Render2D.setAlpha(alpha * Ui.edgeFade(y, y + h, viewTop, viewBottom));
		Ui.cell(ctx, x, y, w, h, Ui.PANEL_RADIUS, 0f);

		// Glass or dark: a plate that glides under the chosen one.
		int at = Theme.style() == style(0) ? 0 : 1;
		if (!placed) {
			plate.snap(at);
			placed = true;
		}
		float t = plate.target(at).get();
		float sx = x + PAD;
		float sy = y + PAD;
		float half = (w - 2f * PAD) / STYLES.length;
		SdfFont font = Fonts.medium();
		Render2D.round(ctx, sx, sy, half * STYLES.length, SWITCH_H, SWITCH_H / 2f, 0x30000000);
		Render2D.round(ctx, sx + t * half + 1.5f, sy + 1.5f, half - 3f, SWITCH_H - 3f, SWITCH_H / 2f - 1.5f, 0x38FFFFFF);
		for (int i = 0; i < STYLES.length; i++) {
			float hv = styleHover[i].target(Ui.inside(mx, my, sx + i * half, sy, half, SWITCH_H) ? 1f : 0f).get();
			float near = Math.max(0f, 1f - Math.abs(t - i));
			String title = title(style(i));
			float tw = styleWidth[i].width(font, title, Ui.TEXT);
			Render2D.textMiddle(ctx, font, title, sx + (i + 0.5f) * half - tw / 2f, sy + SWITCH_H / 2f, Ui.TEXT,
				ColorUtil.lerp(Theme.textDim(), Theme.text(), Math.max(near, 0.7f * hv)));
		}

		dropsY = sy + SWITCH_H + 7f;
		int first = Math.min(perRow, PRESETS.length);
		float pitch = perRow >= PRESETS.length ? Math.min(30f, (w - 2f * PAD) / first) : (w - 2f * PAD) / perRow;
		dropsX = x + w / 2f - pitch * first / 2f;
		for (int i = 0; i < PRESETS.length; i++) {
			Theme.Preset p = PRESETS[i];
			float cx = dropsX + (i % perRow + 0.5f) * pitch;
			float cy = dropsY + (i / perRow + 0.5f) * PITCH;
			float hv = hover[i].target(Ui.inside(mx, my, cx - pitch / 2f, cy - PITCH / 2f, pitch, PITCH) ? 1f : 0f).get();
			float on = chosen[i].target(theme.preset.is(p.title()) ? 1f : 0f).get();
			int a = p == Theme.Preset.CUSTOM ? theme.accent.argb() : p.accent();
			int b = p == Theme.Preset.CUSTOM ? theme.accent2.argb() : p.accent2();
			float r = DROP * (1f + 0.12f * hv - 0.16f * on);
			Render2D.gradientV(ctx, cx - r, cy - r, 2f * r, 2f * r, r, a, b);
			if (on > 0.01f) Render2D.ring(ctx, cx, cy, DROP + 1.6f * on, 1.2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(235 * on)));
		}
		Render2D.setAlpha(alpha);
	}

	@Override
	public Setting<?>[] holds() {
		return new Setting<?>[]{theme.style, theme.preset};
	}

	/** The name of the colours under the pointer, or null. */
	String pointed() {
		for (int i = 0; i < PRESETS.length; i++) if (hover[i].target() > 0.5f) return PRESETS[i].title();
		return null;
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (mx < x || mx > x + w || my < y || my > y + height(w)) return false;
		float half = (w - 2f * PAD) / STYLES.length;
		for (int i = 0; i < STYLES.length; i++) {
			if (mx >= x + PAD + i * half && mx < x + PAD + (i + 1) * half && my >= y + PAD && my <= y + PAD + SWITCH_H) {
				theme.style.set(style(i).title());
				return true;
			}
		}
		for (int i = 0; i < PRESETS.length; i++) if (hover[i].target() > 0.5f) theme.preset.set(PRESETS[i].title());
		return true;
	}
}
