package dev.v1zir.visuals.gui.custom;

import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.advancement.AdvancementDisplay;
import net.minecraft.advancement.AdvancementFrame;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.TutorialToast;
import net.minecraft.item.ItemStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The game's toasts (advancements, new recipes, tutorial hints, system messages, the music now playing) in the Theme
 * style, as the Custom UI module's Toasts option draws them (the toast mixins): each in its own box, at the size and
 * place the game gives it, so the game lays them out and slides them in as ever. A panel inset in the box, the toast's
 * icon on a well at its left, and its text in the client's font: a small coloured heading over the line it is about.
 * Text the client's font has no letters for (some scripts) is drawn in the game's own font instead.
 */
public final class GameToasts {
	/** Room left around the panel inside the toast's box, so stacked toasts stand apart. */
	private static final float INSET = 2f;
	private static final float RADIUS = 7f;
	/** Sizes of a heading and of the text under it. */
	private static final float HEADING = 6.5f;
	private static final float BODY = 7.5f;
	/** Where the text starts beside an icon, and the room kept at the panel's right. */
	private static final float TEXT_X = 32f;
	private static final float RIGHT = 8f;
	/** An advancement's heading: a challenge's purple, as the game marks it; the others take the accent. */
	private static final int CHALLENGE = 0xFFD38CFF;
	/** A long advancement title: its heading shows this long first, then the title fades in over two lines. */
	private static final long HEADING_MS = 1500L;
	private static final float FADE_MS = 300f;
	private static final String ELLIPSIS = "…";

	private GameToasts() {
	}

	public static boolean on() {
		return CustomUi.toasts();
	}

	/** An advancement made: its icon, "Advancement Made!" (or Goal Reached!, Challenge Complete!) over its title. */
	public static void advancement(DrawContext ctx, TextRenderer tr, @Nullable AdvancementDisplay display, long time, int w, int h) {
		panel(ctx, w, h);
		if (display == null) return;
		boolean challenge = display.getFrame() == AdvancementFrame.CHALLENGE;
		int heading = challenge ? CHALLENGE : Theme.accent();
		// A challenge glows faintly in its colour from the left.
		if (challenge) Render2D.gradientH(ctx, INSET, INSET, (w - INSET * 2f) * 0.6f, h - INSET * 2f, RADIUS, ColorUtil.withAlpha(CHALLENGE, 46), 0x00000000);
		float cy = h / 2f;
		iconWell(ctx, cy);
		SdfFont headFont = Fonts.semibold();
		SdfFont bodyFont = Fonts.medium();
		String head = display.getFrame().getToastText().getString();
		String title = display.getTitle().getString();
		float room = w - TEXT_X - RIGHT;
		float size = fitSize(bodyFont, title, BODY, 6.25f, room);
		if (size > 0f) {
			text(ctx, tr, headFont, fit(headFont, head, HEADING, room), TEXT_X, cy - 5f, HEADING, heading);
			text(ctx, tr, bodyFont, title, TEXT_X, cy + 5f, size, Theme.text());
		} else if (time < HEADING_MS) {
			// Too long for a line: its heading alone first, as the game does, then the title over two lines.
			float fade = Math.min(1f, (HEADING_MS - time) / FADE_MS);
			text(ctx, tr, headFont, fit(headFont, head, BODY, room), TEXT_X, cy, BODY, ColorUtil.withAlpha(heading, Math.round(255 * fade)));
		} else {
			float fade = Math.min(1f, (time - HEADING_MS) / FADE_MS);
			int color = ColorUtil.withAlpha(Theme.text(), Math.round(255 * fade));
			String[] lines = twoLines(bodyFont, title, 7f, room);
			if (lines[1] == null) text(ctx, tr, bodyFont, lines[0], TEXT_X, cy, 7f, color);
			else {
				text(ctx, tr, bodyFont, lines[0], TEXT_X, cy - 4.5f, 7f, color);
				text(ctx, tr, bodyFont, lines[1], TEXT_X, cy + 4.5f, 7f, color);
			}
		}
		ctx.drawItemWithoutEntity(display.getIcon(), 8, Math.round(cy) - 8);
	}

	/** New recipes: the item unlocked (its category as a small badge on it), the heading over the hint. */
	public static void recipe(DrawContext ctx, TextRenderer tr, Text title, Text description, ItemStack category, ItemStack unlocked,
							  int w, int h) {
		panel(ctx, w, h);
		float cy = h / 2f;
		iconWell(ctx, cy);
		float room = w - TEXT_X - RIGHT;
		SdfFont headFont = Fonts.semibold();
		SdfFont bodyFont = Fonts.medium();
		text(ctx, tr, headFont, fit(headFont, title.getString(), HEADING, room), TEXT_X, cy - 5f, HEADING, Theme.accent());
		text(ctx, tr, bodyFont, fit(bodyFont, description.getString(), BODY, room), TEXT_X, cy + 5f, BODY, Theme.text());
		int top = Math.round(cy) - 8;
		ctx.drawItemWithoutEntity(unlocked, 8, top);
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(18f, top + 9f);
		ctx.getMatrices().scale(0.6f, 0.6f);
		ctx.drawItemWithoutEntity(category, 0, 0);
		ctx.getMatrices().popMatrix();
	}

	/** A tutorial hint: its icon, its lines (the first one brighter), and how far along it is when it counts. */
	public static void tutorial(DrawContext ctx, TextRenderer tr, TutorialToast.Type type, List<OrderedText> lines, boolean bar,
								float progress, int w, int h) {
		panel(ctx, w, h);
		float barRoom = bar ? 3f : 0f;
		float cy = (h - barRoom) / 2f;
		float iconY = h <= 32 ? cy : INSET + 14f;
		iconWell(ctx, iconY);
		type.drawIcon(ctx, 6, Math.round(iconY) - 10);
		float room = w - TEXT_X - RIGHT;
		SdfFont font = Fonts.medium();
		int n = lines.size();
		float first = cy - (n - 1) * 5f;
		for (int i = 0; i < n; i++) {
			String line = fit(font, string(lines.get(i)), 7f, room);
			text(ctx, tr, i == 0 ? Fonts.semibold() : font, line, TEXT_X, first + i * 10f, 7f, i == 0 ? Theme.text() : Theme.textDim());
		}
		if (bar) {
			float x = TEXT_X;
			float bw = w - TEXT_X - RIGHT - INSET;
			float y = h - INSET - 5f;
			Render2D.round(ctx, x, y, bw, 2f, 1f, 0x2EFFFFFF);
			float p = Math.max(0f, Math.min(1f, progress));
			if (p > 0f) Render2D.gradientH(ctx, x, y, Math.max(2f, bw * p), 2f, 1f, Theme.accent(), Theme.accent2());
		}
	}

	/**
	 * A system message (a world backup, a pack that failed, the narrator toggled...): an accent mark at its left, the
	 * title over its lines, spaced as the game sizes the toast for them.
	 */
	public static void system(DrawContext ctx, TextRenderer tr, Text title, List<OrderedText> lines, int w, int h) {
		panel(ctx, w, h);
		float x = INSET + 12f;
		float room = w - x - RIGHT;
		Render2D.round(ctx, INSET + 5f, INSET + 6f, 2f, h - INSET * 2f - 12f, 1f, Theme.accent());
		SdfFont headFont = Fonts.semibold();
		SdfFont bodyFont = Fonts.medium();
		if (lines.isEmpty()) {
			text(ctx, tr, headFont, fit(headFont, title.getString(), BODY, room), x, h / 2f, BODY, Theme.text());
			return;
		}
		text(ctx, tr, headFont, fit(headFont, title.getString(), BODY, room), x, 11f, BODY, Theme.text());
		for (int i = 0; i < lines.size(); i++) {
			text(ctx, tr, bodyFont, fit(bodyFont, string(lines.get(i)), 7f, room), x, 22f + i * 12f, 7f, Theme.textDim());
		}
	}

	/** The music now playing: the game's notes icon in its changing colour, and the song. */
	public static void nowPlaying(DrawContext ctx, TextRenderer tr, Text song, Identifier notes, int notesColor, int w, int h) {
		panel(ctx, w, h);
		float cy = h / 2f;
		iconWell(ctx, cy);
		ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, notes, 8, Math.round(cy) - 8, 16, 16, notesColor);
		SdfFont font = Fonts.medium();
		text(ctx, tr, font, fit(font, song.getString(), BODY, w - TEXT_X - RIGHT), TEXT_X, cy, BODY, Theme.text());
	}

	// ------------------------------------------------------------------ helpers

	private static void panel(DrawContext ctx, float w, float h) {
		CustomUi.toastPanel(ctx, INSET, INSET, w - INSET * 2f, h - INSET * 2f, RADIUS);
	}

	/** The well an icon sits on, at the panel's left, centred on cy. */
	private static void iconWell(DrawContext ctx, float cy) {
		CustomUi.well(ctx, 5f, cy - 11f, 22f, 22f, 6f);
	}

	/**
	 * Draws s from x, its capitals centred on cy: in the client's font when it has every letter of it, else in the
	 * game's own.
	 */
	static void text(DrawContext ctx, TextRenderer tr, SdfFont font, String s, float x, float cy, float size, int color) {
		if (s.isEmpty() || (color >>> 24) == 0) return;
		if (covers(font, s)) Render2D.textMiddle(ctx, font, s, x, cy, size, color);
		else ctx.drawText(tr, s, Math.round(x), Math.round(cy - 4f), color, false);
	}

	/** Whether the font has every letter of s (plain ASCII it always has). */
	private static boolean covers(SdfFont font, String s) {
		for (int i = 0; i < s.length(); ) {
			int cp = s.codePointAt(i);
			if (cp > 0x7E && !font.has(cp)) return false;
			i += Character.charCount(cp);
		}
		return true;
	}

	/** The largest size from size down to min at which s fits in room, or 0 when it does not even at min. */
	private static float fitSize(SdfFont font, String s, float size, float min, float room) {
		float width = font.width(s, size);
		if (width <= room) return size;
		float fitted = size * room / width;
		return fitted >= min ? fitted : 0f;
	}

	/** s cut to fit in room, an ellipsis where it is cut. */
	static String fit(SdfFont font, String s, float size, float room) {
		if (font.width(s, size) <= room) return s;
		float left = room - font.width(ELLIPSIS, size);
		int end = s.length();
		while (end > 0 && font.width(s.substring(0, end), size) > left) end--;
		return s.substring(0, end).stripTrailing() + ELLIPSIS;
	}

	/** s in at most two lines of room, broken between words; the second cut with an ellipsis if it runs on. */
	private static String[] twoLines(SdfFont font, String s, float size, float room) {
		String[] out = new String[2];
		if (font.width(s, size) <= room) {
			out[0] = s;
			return out;
		}
		int end = s.length();
		while (end > 0 && font.width(s.substring(0, end), size) > room) end--;
		int space = s.lastIndexOf(' ', end);
		int cut = space > 0 ? space : Math.max(1, end);
		out[0] = s.substring(0, cut).stripTrailing();
		out[1] = fit(font, s.substring(cut).stripLeading(), size, room);
		return out;
	}

	/** The letters of an already wrapped line of the game's. */
	static String string(OrderedText text) {
		StringBuilder sb = new StringBuilder();
		text.accept((index, style, codePoint) -> {
			sb.appendCodePoint(codePoint);
			return true;
		});
		return sb.toString();
	}
}
