package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.Setting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * A tab's modules: rows in columns under small captions (Camera, Render, World), scrolling smoothly. The settings of one
 * row at a time are out: they push down what is under them in their own column, and beside them the list goes on as it
 * was. A search shows what matches from all of them: rows that stay glide to their new places, the others come in one
 * after another.
 */
final class ModuleList {
	/** Something above the rows that scrolls with them (the Settings tab's looks). */
	interface Top {
		float height(float w);

		void render(DrawContext ctx, float x, float y, float w, double mx, double my, float viewTop, float viewBottom);

		boolean mouseClicked(double mx, double my, int button);

		/** The settings it has on it, which the rows leave out. */
		Setting<?>[] holds();
	}

	/** A caption and where it stands in the list. */
	private record Caption(String text, float x, float y, float alpha) {
	}

	private static final Setting<?>[] NONE = new Setting<?>[0];

	private static final float COLUMN_GAP = 6f;
	private static final float CAPTION = 14f;
	private static final float CAPTION_GAP = 5f;
	private static final float TOP_GAP = 8f;
	/** Seconds between one row starting to come in and the next. */
	private static final float STAGGER = 0.014f;

	private final List<ModuleRow> rows = new ArrayList<>();
	private final List<ModuleRow> shown = new ArrayList<>();
	private final boolean captions;
	@Nullable
	private final Top top;
	private final Scroller scroller = new Scroller();
	private final Label emptyWidth = new Label();
	/** The last layout's captions, and how far down the settings that are out push each column. */
	private final List<Caption> captioned = new ArrayList<>();
	private float[] pushed = new float[0];
	private String query = "";
	@Nullable
	private ModuleRow opened;
	@Nullable
	private ModuleRow focus;
	/** The opened row is brought into view until its settings are out (or the wheel turns). */
	private boolean follow;
	/** The rows changed: those that stay glide from where they were. */
	private boolean relaid;
	private int columns = 2;
	private float x;
	private float y;
	private float w;
	private float h;

	ModuleList(List<Module> modules, boolean captions, @Nullable Top top) {
		this.captions = captions;
		this.top = top;
		for (Module module : modules) rows.add(new ModuleRow(module, top != null ? top.holds() : NONE));
		shown.addAll(rows);
	}

	/** The tab is shown (again): the rows come in one after another, from the top. */
	void show(boolean animate) {
		scroller.reset();
		long now = System.nanoTime();
		int i = 0;
		for (ModuleRow row : shown) {
			row.placed = false;
			row.cue = now + (animate ? (long) (Math.min(18, i++) * STAGGER * 1.0e9f) : 0L);
			if (animate) row.appear.snap(0f);
			else row.appear.snap(1f);
		}
	}

	void search(String text) {
		String next = text.strip().toLowerCase(Locale.ROOT);
		if (next.equals(query)) return;
		query = next;
		List<ModuleRow> before = List.copyOf(shown);
		shown.clear();
		// Names that start with it first, then those that hold it, then those whose description does.
		for (int pass = 0; pass < 3; pass++) {
			for (ModuleRow row : rows) {
				String name = row.module.name().toLowerCase(Locale.ROOT);
				int rank = name.startsWith(query) ? 0 : name.contains(query) ? 1
					: query.length() > 2 && row.module.description().toLowerCase(Locale.ROOT).contains(query) ? 2 : 3;
				if (rank == pass) shown.add(row);
			}
		}
		long now = System.nanoTime();
		int coming = 0;
		for (ModuleRow row : shown) {
			if (before.contains(row)) continue;
			row.placed = false;
			row.appear.snap(0f);
			row.cue = now + (long) (Math.min(18, coming++) * STAGGER * 1.0e9f);
		}
		relaid = true;
		scroller.toTop();
		if (focus != null && !shown.contains(focus)) focus = null;
	}

	void render(DrawContext ctx, float x, float y, float w, float h, double mx, double my) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		columns = w >= 560f ? 3 : w >= 290f ? 2 : 1;
		float columnW = (w - COLUMN_GAP * (columns - 1)) / columns;
		float content = place(w, columnW);
		if (follow && opened != null) {
			scroller.reveal(opened.placeY - 6f, opened.placeY + opened.restingHeight(columnW) + 10f, h);
			follow = opened.moving();
		}
		float scroll = scroller.update(content, h);
		boolean inView = Ui.inside(mx, my, x, y, w, h);
		double cmx = inView ? mx : -1000;
		double cmy = inView ? my : -1000;
		if (shown.isEmpty()) {
			SdfFont font = Fonts.medium();
			String text = "Nothing found";
			Render2D.textMiddle(ctx, font, text, x + w / 2f - emptyWidth.width(font, text, Ui.TEXT) / 2f, y + h * 0.42f, Ui.TEXT, Theme.textDim());
			return;
		}
		ctx.enableScissor((int) Math.floor(x - 6f), (int) Math.floor(y), (int) Math.ceil(x + w + 6f), (int) Math.ceil(y + h));
		float alpha = Render2D.alpha();
		if (top != null) top.render(ctx, x, y - scroll, w, cmx, cmy, y, y + h);
		for (Caption caption : captioned) {
			float cy = y + caption.y - scroll;
			if (cy > y + h || cy + CAPTION < y) continue;
			Render2D.setAlpha(alpha * caption.alpha * Ui.edgeFade(cy, cy + CAPTION, y, y + h));
			Render2D.textMiddle(ctx, Fonts.medium(), caption.text, x + caption.x + 3f, cy + CAPTION / 2f - 1f, Ui.TINY, Theme.textDim());
		}
		long now = System.nanoTime();
		for (ModuleRow row : shown) {
			if (now >= row.cue) row.appear.target(1f);
			float in = row.appear.get();
			float rx = x + row.placeX + row.fromX.target(0f).get();
			float ry = y + row.placeY + row.fromY.target(0f).get() - scroll + (1f - in) * 9f;
			float rh = row.height(columnW);
			if (in < 0.004f || ry > y + h || ry + rh < y) {
				row.hide();
				continue;
			}
			row.focused = row == focus;
			Render2D.setAlpha(alpha * in * Ui.edgeFade(ry, ry + rh, y, y + h));
			row.render(ctx, rx, ry, columnW, cmx, cmy, y, y + h);
		}
		Render2D.setAlpha(alpha);
		ctx.disableScissor();
		scroller.drawBar(ctx, x + w + 3.5f, y, h, content, inView);
	}

	/**
	 * Gives every row its place; returns how tall it all is. The rows stand on lines across the columns, and settings that
	 * are out move only their own column down from its lines.
	 */
	private float place(float w, float columnW) {
		if (pushed.length != columns) pushed = new float[columns];
		Arrays.fill(pushed, 0f);
		captioned.clear();
		boolean groups = captions && query.isEmpty();
		String group = null;
		float line = top == null || !query.isEmpty() ? 1f : top.height(w) + TOP_GAP;
		float bottom = line;
		int column = 0;
		for (int i = 0; i < shown.size(); i++) {
			ModuleRow row = shown.get(i);
			if (groups && !row.module.subCategory().equals(group)) {
				if (column > 0) line += Ui.ROW + Ui.ROW_GAP;
				if (group != null) line += CAPTION_GAP;
				group = row.module.subCategory();
				caption(group, i, line, columnW);
				line += CAPTION;
				column = 0;
			}
			float px = column * (columnW + COLUMN_GAP);
			float py = line + pushed[column];
			if (relaid && row.placed) {
				row.fromX.snap(row.placeX + row.fromX.value() - px);
				row.fromY.snap(row.placeY + row.fromY.value() - py);
			} else if (!row.placed) {
				row.fromX.snap(0f);
				row.fromY.snap(0f);
				row.placed = true;
			}
			row.placeX = px;
			row.placeY = py;
			float height = row.height(columnW);
			bottom = Math.max(bottom, py + height);
			pushed[column] += height - Ui.ROW;
			if (++column == columns) {
				column = 0;
				line += Ui.ROW + Ui.ROW_GAP;
			}
		}
		relaid = false;
		return bottom + Ui.PAD;
	}

	/** A group's caption, over its first column; another column gets its own while it is out of step with the one before. */
	private void caption(String group, int first, float line, float columnW) {
		for (int c = 0; c < columns; c++) {
			if (first + c >= shown.size() || !shown.get(first + c).module.subCategory().equals(group)) return;
			float alpha = c == 0 ? 1f : Anim.clamp01(Math.abs(pushed[c] - pushed[c - 1]) / CAPTION);
			if (alpha > 0f) captioned.add(new Caption(group, c * (columnW + COLUMN_GAP), line + pushed[c], alpha));
		}
	}

	/** The row whose name the pointer is on. */
	@Nullable
	ModuleRow hovered() {
		for (ModuleRow row : shown) if (row.over()) return row;
		return null;
	}

	/** Slides the row's settings out (any other's go in), or in when they are out. */
	private void open(ModuleRow row, boolean show) {
		if (opened != null && opened != row) opened.open(false);
		row.open(show);
		opened = show ? row : null;
		follow = show;
	}

	/** Slides a module's settings out; false when it is not in this list. */
	boolean open(Module module) {
		for (ModuleRow row : rows) {
			if (row.module != module) continue;
			open(row, true);
			return true;
		}
		return false;
	}

	/** Slides the settings that are out back in; false when none are. */
	boolean closeSettings() {
		if (opened == null) return false;
		open(opened, false);
		return true;
	}

	boolean mouseClicked(double mx, double my, int button) {
		if (mx < x || mx > x + w || my < y || my > y + h) return false;
		if (top != null && query.isEmpty() && top.mouseClicked(mx, my, button)) return true;
		for (ModuleRow row : shown) {
			if (!row.contains(mx, my)) continue;
			if (row.mouseClicked(mx, my, button)) open(row, !row.opened());
			return true;
		}
		return false;
	}

	void mouseDragged(double mx, double my) {
		if (opened != null) opened.mouseDragged(mx, my);
	}

	void mouseReleased() {
		for (ModuleRow row : rows) row.mouseReleased();
	}

	void scroll(double amount) {
		follow = false;
		scroller.scroll(amount);
	}

	boolean waiting() {
		for (ModuleRow row : rows) if (row.waiting()) return true;
		return false;
	}

	boolean keyPressed(int key) {
		for (ModuleRow row : rows) if (row.keyPressed(key)) return true;
		return false;
	}

	/** Moves the keyboard's focus (the first arrow lands on the first row) and brings it into view. */
	void moveFocus(int dx, int dy) {
		if (shown.isEmpty()) return;
		ModuleRow from = focus != null && shown.contains(focus) ? focus : null;
		ModuleRow best = from == null ? shown.get(0) : from;
		if (from != null) {
			float nearest = Float.MAX_VALUE;
			for (ModuleRow row : shown) {
				float ox = row.placeX - from.placeX;
				float oy = row.placeY - from.placeY;
				float along = dx != 0 ? ox * dx : oy * dy;
				if (along < 1f) continue;
				float cost = along + 4f * Math.abs(dx != 0 ? oy : ox);
				if (cost < nearest) {
					nearest = cost;
					best = row;
				}
			}
		}
		focus = best;
		follow = false;
		scroller.reveal(best.placeY - 20f, best.placeY + Ui.ROW + 10f, h);
	}

	void clearFocus() {
		focus = null;
	}

	/** Enter on the focused row: turns its module on or off, or opens its settings; false without a focus. */
	boolean activate(boolean settings) {
		if (focus == null || !shown.contains(focus)) return false;
		if (!settings && focus.module.canToggle()) focus.toggle();
		else open(focus, !focus.opened());
		return true;
	}
}
