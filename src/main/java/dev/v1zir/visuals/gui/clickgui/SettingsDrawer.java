package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.impl.cosmetics.CosmeticsModule;
import dev.v1zir.visuals.module.impl.knives.KnivesModule;
import dev.v1zir.visuals.module.impl.visuals.CharactersModule;
import dev.v1zir.visuals.module.impl.visuals.PetsModule;
import dev.v1zir.visuals.module.setting.Setting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

/**
 * The settings of the libraries (Knives, Cosmetics, Characters, Pets, Emotes), whose pages have no rows for them to slide
 * out of: a sheet that comes in over the right of the page.
 */
final class SettingsDrawer {
	private static final float HEADER = 28f;
	private static final float PAD = 12f;
	private static final float CLOSE = 16f;

	private final Anim open = new Anim(0f, 12f);
	private final Anim closeHover = new Anim(0f, 22f);
	private final Scroller scroller = new Scroller();
	@Nullable
	private Module module;
	private SettingList settings;
	private BindRow bind;
	private boolean closing;
	private float x;
	private float y;
	private float w;
	private float h;

	/** The module whose settings are shown, or null while closed (or on the way out). */
	@Nullable
	Module module() {
		return closing ? null : module;
	}

	boolean visible() {
		return module != null;
	}

	void show(Module next) {
		if (next == module && !closing) {
			close();
			return;
		}
		closing = false;
		open.target(1f);
		if (next == module) return;
		module = next;
		settings = new SettingList(next.settings(), onPage(next));
		bind = new BindRow(next);
		scroller.reset();
	}

	/** What a library's page has on it already: its sheet leaves that out. */
	private static Setting<?>[] onPage(Module module) {
		return switch (module) {
			case KnivesModule m -> new Setting<?>[]{m.knife, m.finish};
			case CosmeticsModule m -> new Setting<?>[]{m.hat, m.wings, m.cape, m.back, m.ears, m.tail, m.paws, m.stockings, m.head};
			case CharactersModule m -> new Setting<?>[]{m.character};
			case PetsModule m -> new Setting<?>[]{m.animal};
			default -> new Setting<?>[0];
		};
	}

	void close() {
		if (module == null) return;
		closing = true;
		bind.waiting = false;
		open.target(0f);
	}

	/** Draws the sheet against the right edge of the page at (px, py). */
	void render(DrawContext ctx, float px, float py, float pw, float ph, double mx, double my) {
		float t = open.get();
		if (closing && t < 0.005f) {
			module = null;
			closing = false;
			return;
		}
		if (module == null) return;
		w = Math.max(180f, Math.min(240f, pw * 0.5f));
		h = ph;
		x = px + pw - w + (1f - t) * 26f;
		y = py;
		float alpha = Render2D.alpha();
		Render2D.setAlpha(alpha * Anim.clamp01(t));
		Ui.popup(ctx, x, y, w, h, Ui.PANEL_RADIUS);
		float mid = y + HEADER / 2f + 1f;
		Render2D.textMiddle(ctx, Fonts.semibold(), module.name(), x + PAD, mid, 8f, Theme.text());
		float cx = x + w - 7f - CLOSE;
		float ch = closeHover.target(Ui.inside(mx, my, cx, mid - CLOSE / 2f, CLOSE, CLOSE) ? 1f : 0f).get();
		Ui.cell(ctx, cx, mid - CLOSE / 2f, CLOSE, CLOSE, CLOSE / 2f, ch);
		Render2D.icon(ctx, Icons.X, cx + CLOSE / 2f, mid, 7f, ColorUtil.lerp(Theme.textDim(), Theme.text(), ch));

		float top = y + HEADER;
		float viewH = h - HEADER - 1f;
		float content = settings.height() + BindRow.HEIGHT + 10f;
		float scroll = scroller.update(content, viewH);
		boolean inView = Ui.inside(mx, my, x, top, w, viewH);
		double cmx = inView ? mx : -1000;
		double cmy = inView ? my : -1000;
		ctx.enableScissor((int) Math.floor(x), (int) Math.floor(top), (int) Math.ceil(x + w), (int) Math.ceil(top + viewH));
		float cy = top + 2f - scroll;
		cy += settings.render(ctx, x + PAD, cy, w - 2f * PAD, cmx, cmy, top, top + viewH);
		float fade = Render2D.alpha();
		Render2D.setAlpha(fade * Ui.edgeFade(cy, cy + BindRow.HEIGHT, top, top + viewH));
		bind.render(ctx, x + PAD, cy, w - 2f * PAD, cmx, cmy);
		Render2D.setAlpha(alpha);
		ctx.disableScissor();
		scroller.drawBar(ctx, x + w - 4.5f, top, viewH, content, inView);
	}

	boolean over(double mx, double my) {
		return module != null && !closing && Ui.inside(mx, my, x, y, w, h);
	}

	/** Returns true when the click landed on the sheet (it is used either way). */
	boolean mouseClicked(double mx, double my, int button) {
		if (!over(mx, my)) return false;
		if (my < y + HEADER) {
			if (mx > x + w - 10f - CLOSE) close();
			return true;
		}
		if (bind.mouseClicked(mx, my, button)) return true;
		bind.waiting = false;
		settings.mouseClicked(mx, my, button);
		return true;
	}

	void mouseDragged(double mx, double my) {
		if (settings != null) settings.mouseDragged(mx, my);
	}

	void mouseReleased() {
		if (settings != null) settings.mouseReleased();
	}

	boolean mouseScrolled(double mx, double my, double amount) {
		if (!over(mx, my)) return false;
		scroller.scroll(amount);
		return true;
	}

	boolean waiting() {
		return module != null && (bind.waiting || settings.waiting());
	}

	/** Returns true when the key was taken by what waits for one. */
	boolean keyPressed(int key) {
		return module != null && (bind.keyPressed(key) || settings.keyPressed(key));
	}
}
