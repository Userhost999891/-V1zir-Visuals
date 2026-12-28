package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.gui.UiSounds;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.Setting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * A module in the list: its name and its switch, nothing else. A left click turns it on or off, a right click slides its
 * settings out under it in the same cell, a middle click waits for the key to bind it to. A module that is always on
 * has no switch; any click opens its settings.
 */
final class ModuleRow {
	private static final float PAD = 10f;
	private static final float LINE = 7.5f;

	final Module module;
	/** Coming in: 0 not there yet, 1 in its place. */
	final Anim appear = new Anim(0f, 11f);
	/** When it may start to come in (System.nanoTime). */
	long cue;
	/** Where it stood before the list was laid out anew, from its place now; closing to 0, so it glides there. */
	final Anim fromX = new Anim(0f, 13f);
	final Anim fromY = new Anim(0f, 13f);
	/** Its place in the list, from the list's top left. */
	float placeX;
	float placeY;
	boolean placed;
	/** Whether the keyboard's focus is on it. */
	boolean focused;
	private final Anim hover = new Anim(0f, 20f);
	private final Anim press = new Anim(0f, 26f);
	private final Anim enabled;
	private final Anim open = new Anim(0f, 11f);
	private final Anim focus = new Anim(0f, 18f);
	private final BindRow bind;
	private final Label keyWidth = new Label();
	/** The settings, made when they are first shown; those of the module the list has on it already stay out. */
	@Nullable
	private SettingList settings;
	private final Setting<?>[] without;
	private boolean opened;
	/** The description in lines that fit the row, laid out again when its width changes. */
	private List<String> lines = List.of();
	private float linesFor = -1f;
	// The last frame's layout.
	private float x = -10000f;
	private float y = -10000f;
	private float w;
	private float h;
	private boolean over;

	ModuleRow(Module module, Setting<?>... without) {
		this.module = module;
		this.without = without;
		this.bind = new BindRow(module);
		this.enabled = new Anim(module.isEnabled() && module.canToggle() ? 1f : 0f, 15f);
	}

	boolean opened() {
		return opened;
	}

	void open(boolean show) {
		opened = show;
		if (!show) bind.waiting = false;
		if (show && settings == null) settings = new SettingList(module.settings(), without);
	}

	private float body(float width) {
		if (settings == null) return 0f;
		if (width != linesFor) {
			linesFor = width;
			lines = Words.wrap(Fonts.regular(), module.description(), Ui.TINY, width - 2f * PAD);
		}
		return lines.size() * LINE + 5f + settings.height() + (module.canToggle() ? BindRow.HEIGHT : 0f) + 6f;
	}

	/** Its height in a column this wide, on its way while the settings slide. */
	float height(float width) {
		float t = open.target(opened ? 1f : 0f).get();
		return Ui.ROW + (t > 0f ? t * body(width) : 0f);
	}

	/** Its height once the settings are all the way out (or in). */
	float restingHeight(float width) {
		return Ui.ROW + (opened ? body(width) : 0f);
	}

	boolean moving() {
		return !open.settled();
	}

	/** Draws it at (x, y) in a scroll area from viewTop to viewBottom; the pointer is -1000 while it is elsewhere. */
	void render(DrawContext ctx, float x, float y, float w, double mx, double my, float viewTop, float viewBottom) {
		this.x = x;
		this.y = y;
		this.w = w;
		h = height(w);
		over = Ui.inside(mx, my, x, y, w, Ui.ROW);
		float hv = hover.target(over ? 1f : 0f).get();
		float pr = press.target(0f).get();
		float on = enabled.target(module.isEnabled() && module.canToggle() ? 1f : 0f).get();
		float t = open.get();
		float f = focus.target(focused ? 1f : 0f).get();
		Ui.cell(ctx, x, y, w, h, Ui.CARD_RADIUS, 0.6f * hv + 0.7f * pr + 0.25f * t);
		if (f > 0.01f) Render2D.outline(ctx, x, y, w, h, Ui.CARD_RADIUS, 1f, ColorUtil.withAlpha(Theme.accent(), Math.round(210 * f)));

		float mid = y + Ui.ROW / 2f;
		float right = x + w - PAD + 1f;
		if (module.canToggle()) {
			Ui.toggle(ctx, right - Ui.SWITCH_W, mid - Ui.SWITCH_H / 2f, on, hv);
			right -= Ui.SWITCH_W + 7f;
		}
		SdfFont font = Fonts.medium();
		String key = bind.waiting ? BindRow.WAITING : bind.key();
		if (!key.isEmpty()) {
			float kw = keyWidth.width(font, key, Ui.TINY);
			Render2D.textMiddle(ctx, font, key, right - kw, mid, Ui.TINY, bind.waiting ? Theme.accent() : Theme.textFaint());
		}
		float lit = module.canToggle() ? Math.max(on, Math.max(0.6f * hv, t)) : 1f;
		Render2D.textMiddle(ctx, font, module.name(), x + PAD, mid, Ui.TEXT, ColorUtil.lerp(Theme.textDim(), Theme.text(), lit));

		if (t > 0.01f && settings != null) body(ctx, x, y + Ui.ROW, w, h - Ui.ROW, t, mx, my, viewTop, viewBottom);
	}

	/** What slides out: the description, the settings and the key. */
	private void body(DrawContext ctx, float x, float y, float w, float h, float t, double mx, double my, float viewTop, float viewBottom) {
		float alpha = Render2D.alpha();
		float in = Anim.clamp01((t - 0.2f) / 0.8f);
		ctx.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + h));
		Render2D.setAlpha(alpha * in * in);
		float cy = y - (1f - t) * 8f;
		for (String line : lines) {
			Render2D.textMiddle(ctx, Fonts.regular(), line, x + PAD, cy + LINE / 2f - 0.5f, Ui.TINY, Theme.textDim());
			cy += LINE;
		}
		cy += 5f;
		double cmx = t > 0.95f ? mx : -1000;
		double cmy = t > 0.95f ? my : -1000;
		cy += settings.render(ctx, x + PAD, cy, w - 2f * PAD, cmx, cmy, viewTop, viewBottom);
		if (module.canToggle()) bind.render(ctx, x + PAD, cy, w - 2f * PAD, cmx, cmy);
		ctx.disableScissor();
		Render2D.setAlpha(alpha);
	}

	/** Not drawn this frame (scrolled away): nothing of it reacts to the pointer. */
	void hide() {
		y = -10000f;
		over = false;
	}

	/** Whether the pointer is on its name and switch. */
	boolean over() {
		return over;
	}

	boolean contains(double mx, double my) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}

	/** Turns the module on or off. */
	void toggle() {
		press.snap(1f);
		module.toggle();
		UiSounds.play(module.isEnabled() ? UiSounds.CONFIRM : UiSounds.BACK);
	}

	/** A click somewhere on it; returns whether it asks for its settings to be opened or closed. */
	boolean mouseClicked(double mx, double my, int button) {
		if (my <= y + Ui.ROW) {
			if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
				if (module.canToggle()) bind.waiting = !bind.waiting;
				return false;
			}
			if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && module.canToggle()) {
				toggle();
				return false;
			}
			press.snap(0.7f);
			return true;
		}
		if (bind.mouseClicked(mx, my, button)) return false;
		bind.waiting = false;
		if (settings != null) settings.mouseClicked(mx, my, button);
		return false;
	}

	void mouseDragged(double mx, double my) {
		if (settings != null) settings.mouseDragged(mx, my);
	}

	void mouseReleased() {
		if (settings != null) settings.mouseReleased();
	}

	/** Whether it waits for a key (its own, or one of its settings'). */
	boolean waiting() {
		return bind.waiting || settings != null && settings.waiting();
	}

	boolean keyPressed(int key) {
		return bind.keyPressed(key) || settings != null && settings.keyPressed(key);
	}
}
