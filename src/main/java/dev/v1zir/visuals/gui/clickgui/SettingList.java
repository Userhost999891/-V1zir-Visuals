package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.setting.Setting;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Settings one under another. A setting that others show or hide (visibleIf) unfolds into its place or folds away, and
 * what is under it glides along.
 */
final class SettingList {
	private static final float GAP = 5f;
	private final List<SettingComponent<?>> components = new ArrayList<>();
	/** How far each is unfolded (0 hidden to 1). */
	private final List<Anim> shown = new ArrayList<>();

	SettingList(List<Setting<?>> settings, Setting<?>... without) {
		for (Setting<?> setting : settings) {
			boolean left = false;
			for (Setting<?> other : without) left |= other == setting;
			if (left) continue;
			SettingComponent<?> component = SettingComponent.of(setting);
			components.add(component);
			shown.add(new Anim(component.visible() ? 1f : 0f, 14f));
		}
	}

	boolean isEmpty() {
		return components.isEmpty();
	}

	private float part(int i) {
		return shown.get(i).target(components.get(i).visible() ? 1f : 0f).get();
	}

	float height() {
		float h = 0f;
		for (int i = 0; i < components.size(); i++) {
			float part = part(i);
			if (part > 0f) h += (components.get(i).height() + GAP) * part;
		}
		return h;
	}

	/** Draws them from y down in a scroll area from viewTop to viewBottom, at whose edges they fade; returns their height. */
	float render(DrawContext ctx, float x, float y, float w, double mx, double my, float viewTop, float viewBottom) {
		float alpha = Render2D.alpha();
		float cy = y;
		for (int i = 0; i < components.size(); i++) {
			float part = part(i);
			if (part <= 0.004f) continue;
			SettingComponent<?> c = components.get(i);
			float h = c.height();
			boolean folding = part < 0.996f;
			// Out of view it is only laid out (its shapes are clipped away), so its hit areas stay current.
			Render2D.setAlpha(alpha * part * Ui.edgeFade(cy, cy + Math.min(h, 22f), viewTop, viewBottom));
			if (folding) {
				ctx.enableScissor((int) Math.floor(x - 6f), (int) Math.floor(cy - 1f), (int) Math.ceil(x + w + 6f), (int) Math.ceil(cy + (h + GAP) * part));
			}
			float used = c.render(ctx, x, cy - (1f - part) * 6f, w, folding ? -1000 : mx, folding ? -1000 : my);
			if (folding) ctx.disableScissor();
			cy += (used + GAP) * part;
		}
		Render2D.setAlpha(alpha);
		return cy - y;
	}

	boolean mouseClicked(double mx, double my, int button) {
		for (int i = 0; i < components.size(); i++) {
			SettingComponent<?> c = components.get(i);
			if (c.visible() && shown.get(i).value() > 0.9f && c.mouseClicked(mx, my, button)) return true;
		}
		return false;
	}

	void mouseDragged(double mx, double my) {
		for (SettingComponent<?> c : components) c.mouseDragged(mx, my);
	}

	void mouseReleased() {
		for (SettingComponent<?> c : components) c.mouseReleased();
	}

	/** Whether a key setting waits for its key. */
	boolean waiting() {
		for (SettingComponent<?> c : components) if (c instanceof KeyComponent key && key.listening()) return true;
		return false;
	}

	boolean keyPressed(int key) {
		for (SettingComponent<?> c : components) if (c.keyPressed(key)) return true;
		return false;
	}
}
