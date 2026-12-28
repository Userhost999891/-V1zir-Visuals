package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.util.Anim;
import net.minecraft.client.gui.DrawContext;

import java.util.function.Consumer;

/** What a library page has in the window's header: its module's switch, and a button for its settings. */
final class PageControls {
	private static final float SIZE = 18f;
	private final Consumer<Module> openSettings;
	private final Anim power = new Anim(0f, 15f);
	private final Anim powerHover = new Anim(0f, 22f);
	private final Anim gearHover = new Anim(0f, 22f);
	private boolean seeded;
	private float powerX = -10000f;
	private float gearX = -10000f;
	private float y;

	PageControls(Consumer<Module> openSettings) {
		this.openSettings = openSettings;
	}

	/** Draws them ending at right, centred on mid; returns their left end. */
	float render(DrawContext ctx, Module module, float right, float mid, double mx, double my) {
		if (module == null) return right;
		boolean on = module.isEnabled();
		if (!seeded) {
			power.snap(on ? 1f : 0f);
			seeded = true;
		}
		y = mid - SIZE / 2f;
		gearX = right - SIZE;
		Ui.iconButton(ctx, gearX, y, SIZE, Icons.SETTINGS, gearHover.target(Ui.inside(mx, my, gearX, y, SIZE, SIZE) ? 1f : 0f).get(), 0f);
		powerX = gearX - 8f - Ui.SWITCH_W;
		float hv = powerHover.target(Ui.inside(mx, my, powerX - 2f, y, Ui.SWITCH_W + 4f, SIZE) ? 1f : 0f).get();
		Ui.toggle(ctx, powerX, mid - Ui.SWITCH_H / 2f, power.target(on ? 1f : 0f).get(), hv);
		return powerX;
	}

	boolean mouseClicked(Module module, double mx, double my) {
		if (module == null || my < y || my > y + SIZE) return false;
		if (mx >= powerX - 2f && mx <= powerX + Ui.SWITCH_W + 2f) {
			module.toggle();
			return true;
		}
		if (mx >= gearX && mx <= gearX + SIZE) {
			openSettings.accept(module);
			return true;
		}
		return false;
	}
}
