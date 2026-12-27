package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.KeyNames;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

/** The "Bind" line of a module's settings: click it, then press the key that turns the module on and off (Esc, Backspace or Delete: none). */
final class BindRow {
	static final float HEIGHT = 16f;
	static final String WAITING = "Press a key";
	private final Module module;
	private final Anim hover = new Anim(0f, 22f);
	private final Anim listen = new Anim(0f, 16f);
	private final Label width = new Label();
	private int shownKey = Integer.MIN_VALUE;
	private String keyName = "";
	private float x;
	private float y;
	private float w;
	boolean waiting;

	BindRow(Module module) {
		this.module = module;
	}

	/** The name of the module's key, "" while it has none. */
	String key() {
		if (module.key() != shownKey) {
			shownKey = module.key();
			keyName = shownKey == GLFW.GLFW_KEY_UNKNOWN ? "" : KeyNames.name(shownKey);
		}
		return keyName;
	}

	void render(DrawContext ctx, float x, float y, float w, double mx, double my) {
		this.x = x;
		this.y = y;
		this.w = w;
		float hv = hover.target(Ui.inside(mx, my, x, y, w, HEIGHT) ? 1f : 0f).get();
		float t = listen.target(waiting ? 1f : 0f).get();
		float mid = y + HEIGHT / 2f;
		Render2D.textMiddle(ctx, Fonts.regular(), "Bind", x, mid, Ui.LABEL, ColorUtil.lerp(Theme.textDim(), Theme.text(), Math.max(hv, t)));
		String label = waiting ? WAITING : key().isEmpty() ? "None" : key();
		SdfFont font = Fonts.medium();
		float cw = Math.max(24f, width.width(font, label, Ui.SMALL) + 12f);
		Ui.chip(ctx, x + w - cw, mid - 6f, cw, 12f, label, Ui.SMALL, hv, t);
	}

	boolean mouseClicked(double mx, double my, int button) {
		if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && Ui.inside(mx, my, x, y, w, HEIGHT)) {
			waiting = !waiting;
			return true;
		}
		return false;
	}

	/** Returns true when the key was taken as the module's. */
	boolean keyPressed(int key) {
		if (!waiting) return false;
		boolean clear = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE;
		module.setKey(clear ? GLFW.GLFW_KEY_UNKNOWN : key);
		waiting = false;
		return true;
	}
}
