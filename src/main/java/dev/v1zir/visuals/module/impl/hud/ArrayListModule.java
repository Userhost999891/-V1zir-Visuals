package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * The enabled modules, each in a plain capsule of its own (glass, or dark in the dark look), the widest at the top. One
 * turned on comes in from the screen's edge, one turned off goes back to it, and the others glide to their new places.
 */
public final class ArrayListModule extends HudModule {
	private static final float SIZE = 7f;
	private static final float HEIGHT = 14f;
	private static final float GAP = 2.5f;
	/** The space at both ends of a capsule, and between a module's name and its suffix. */
	private static final float PAD = 7f;
	private static final float APART = 4f;

	public final BoolSetting suffixes = add(new BoolSetting("Suffixes", true));

	private static final Comparator<Row> WIDEST_FIRST = (a, b) -> Float.compare(b.width, a.width);

	/** One row per listable module, built once; shown holds the visible ones in drawing order. */
	private Row[] rows;
	private final List<Row> shown = new ArrayList<>();

	public ArrayListModule() {
		super("Array List", "Lists enabled modules", 0.995f, 0.012f);
		setSubCategory("Info");
	}

	@Override
	public boolean showInList() {
		return false;
	}

	@Override
	protected void render(DrawContext ctx, float tickDelta, float x, float y) {
		SdfFont font = Fonts.medium();
		if (rows == null) {
			List<Row> list = new ArrayList<>();
			for (Module module : ModuleManager.all()) if (module.showInList()) list.add(new Row(module));
			rows = list.toArray(new Row[0]);
		}
		boolean withSuffix = suffixes.on();
		shown.clear();
		for (Row row : rows) {
			row.anim.target(row.module.isEnabled() ? 1f : 0f);
			if (row.anim.get() > 0.01f) {
				row.measure(font, SIZE, withSuffix);
				shown.add(row);
			} else {
				row.placed = false;
			}
		}
		shown.sort(WIDEST_FIRST);
		float maxW = 40f;
		float total = 0f;
		for (int i = 0; i < shown.size(); i++) {
			Row row = shown.get(i);
			maxW = Math.max(maxW, row.width + 2f * PAD);
			total += (HEIGHT + GAP) * row.anim.value();
		}
		width = maxW;
		height = Math.max(HEIGHT, total - GAP);

		boolean right = anchoredRight();
		float top = 0f;
		Matrix3x2fStack m = ctx.getMatrices();
		for (int index = 0; index < shown.size(); index++) {
			Row row = shown.get(index);
			float t = row.anim.value();
			float cy = y + row.place(top) + HEIGHT / 2f;
			top += (HEIGHT + GAP) * t;
			float w = row.width + 2f * PAD;
			// Out of the edge the list stands at: it grows as it comes.
			float edge = right ? x + width : x;
			float s = 0.82f + 0.18f * t;
			m.pushMatrix();
			m.translate(edge + (1f - t) * (right ? 14f : -14f), cy);
			m.scale(s, s);
			Render2D.setAlpha(t);
			float left = right ? -w : 0f;
			BkHud.panel(ctx, left, -HEIGHT / 2f, w, HEIGHT, HEIGHT / 2f, false);
			float advance = Render2D.textMiddle(ctx, font, row.module.name(), left + PAD, 0f, SIZE, Theme.text());
			if (row.suffix != null) Render2D.textMiddle(ctx, font, row.suffix, left + PAD + advance + APART, 0f, SIZE, Theme.textDim());
			m.popMatrix();
		}
		Render2D.setAlpha(1f);
	}

	/** A listed module with its slide animation and label width, measured again only when its suffix or the font changes. */
	private static final class Row {
		final Module module;
		final Anim anim = new Anim(0f, 12f);
		/** Its place under the list's top: it glides when the order changes, a row coming in starts at its own. */
		private final Anim offset = new Anim(0f, 16f);
		boolean placed;
		String suffix;
		float width = -1f;
		private SdfFont font;
		private float size;

		Row(Module module) {
			this.module = module;
		}

		float place(float goal) {
			if (!placed) {
				offset.snap(goal);
				placed = true;
			}
			return offset.target(goal).get();
		}

		void measure(SdfFont font, float size, boolean withSuffix) {
			String current = withSuffix ? module.suffix() : null;
			if (width >= 0f && font == this.font && size == this.size && Objects.equals(current, suffix)) return;
			this.font = font;
			this.size = size;
			suffix = current;
			width = font.width(module.name(), size) + (current != null ? font.width(current, size) + APART : 0f);
		}
	}
}
