package dev.v1zir.visuals.gui.hud;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.mixin.InGameHudAccessor;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.AntiCrashModule;
import dev.v1zir.visuals.module.impl.hud.HudModule;
import dev.v1zir.visuals.module.impl.hud.ScoreboardModule;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.scoreboard.number.NumberFormat;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The scoreboard as the Scoreboard module shows it: the game's own lines (their colours, the server's icons and
 * fonts, the scores at the right) on a HUD panel of the chosen style, Normal or Glass, the title in a header tab
 * melted into it. It sits where the game puts the scoreboard, at the right edge around the middle of the screen, and
 * slides just clear of a HUD element there (the module list) instead of being drawn under or over it.
 */
public final class ScoreboardHud {
	/** The game shows no more lines than this. */
	private static final int MAX_LINES = 15;
	/** Room either side of the lines, a line's height (the game's 9 pixel text and a pixel of air) and the air before a score. */
	private static final float PAD = 7f;
	private static final float LINE = 10f;
	private static final float SCORE_GAP = 8f;
	/** From the screen's right edge, and from the HUD elements it keeps clear of. */
	private static final float MARGIN = 4f;
	private static final float CLEAR = 4f;
	/** A tab this much narrower than the panel melts into it; one nearly as wide makes a plain panel with the title on top. */
	private static final float TAB_ROOM = 24f;
	/** Shown again after this long away, it is put in place at once instead of sliding there. */
	private static final long FRESH_NANOS = 300_000_000L;

	private static final Text[] NAMES = new Text[MAX_LINES];
	private static final Text[] SCORES = new Text[MAX_LINES];
	private static final int[] NAME_WIDTHS = new int[MAX_LINES];
	private static final int[] SCORE_WIDTHS = new int[MAX_LINES];
	private static final List<ScoreboardEntry> LINES = new ArrayList<>();
	/** The spans (top, bottom) of the HUD elements beside it, two floats each. */
	private static float[] inTheWay = new float[32];
	private static int spans;
	private static final Anim TOP = new Anim(0f, 14f);
	private static long drawn;
	/** Where it was drawn last (x, y, width, height on the scaled screen), for the client test's close-ups. */
	private static final float[] BOUNDS = new float[4];
	private static ScoreboardModule module;
	/** A line's owner (the score holder's name, which its team is looked up by), read whatever the mappings call it. */
	private static final MethodHandle OWNER = owner();

	private ScoreboardHud() {
	}

	/**
	 * The record's first part is the line's owner, a String: its accessor, or the field behind it should the class not
	 * read as a record. Null when neither is there (the lines then go without their teams' prefixes and colours).
	 */
	private static MethodHandle owner() {
		MethodType type = MethodType.methodType(String.class, ScoreboardEntry.class);
		try {
			RecordComponent[] parts = ScoreboardEntry.class.getRecordComponents();
			if (parts != null && parts.length > 0 && parts[0].getType() == String.class) {
				return MethodHandles.lookup().unreflect(parts[0].getAccessor()).asType(type);
			}
			for (Field field : ScoreboardEntry.class.getDeclaredFields()) {
				if (field.getType() != String.class || Modifier.isStatic(field.getModifiers())) continue;
				field.setAccessible(true);
				return MethodHandles.lookup().unreflectGetter(field).asType(type);
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			V1zir.LOGGER.warn("Scoreboard: the lines' owners can not be read, teams are left out", e);
		}
		return null;
	}

	/** The line's team, which adds its prefix, suffix and colour; null without one. */
	private static Team team(Scoreboard scoreboard, ScoreboardEntry entry) {
		if (OWNER == null) return null;
		try {
			String owner = (String) OWNER.invokeExact(entry);
			return owner == null ? null : scoreboard.getScoreHolderTeam(owner);
		} catch (Throwable e) {
			return null;
		}
	}

	/** Draws the objective's sidebar in the HUD's style; false while the module is off (the game then draws its own). */
	public static boolean render(DrawContext ctx, ScoreboardObjective objective) {
		if (module == null) module = ModuleManager.get(ScoreboardModule.class);
		if (module == null || !module.isEnabled()) return false;
		try {
			draw(ctx, objective, module);
			return true;
		} catch (RuntimeException | LinkageError e) {
			// The game's own scoreboard from now on.
			AntiCrashModule.moduleFailed(module, "drawing", e);
			module.setEnabled(false, false);
			return false;
		}
	}

	private static void draw(DrawContext ctx, ScoreboardObjective objective, ScoreboardModule settings) {
		MinecraftClient mc = MinecraftClient.getInstance();
		TextRenderer tr = mc.textRenderer;
		Scoreboard scoreboard = objective.getScoreboard();
		NumberFormat format = objective.getNumberFormatOr(StyledNumberFormat.RED);
		// The lines the game would show, in its order.
		LINES.clear();
		for (ScoreboardEntry entry : scoreboard.getScoreboardEntries(objective)) {
			if (!entry.hidden()) LINES.add(entry);
		}
		LINES.sort(InGameHudAccessor.v1zir$scoreOrder());
		int n = Math.min(LINES.size(), MAX_LINES);
		boolean numbers = settings.numbers.on();
		float rows = 0f;
		for (int i = 0; i < n; i++) {
			ScoreboardEntry entry = LINES.get(i);
			NAMES[i] = Team.decorateName(team(scoreboard, entry), entry.name());
			SCORES[i] = numbers ? entry.formatted(format) : null;
			NAME_WIDTHS[i] = tr.getWidth(NAMES[i]);
			SCORE_WIDTHS[i] = SCORES[i] == null ? 0 : tr.getWidth(SCORES[i]);
			rows = Math.max(rows, NAME_WIDTHS[i] + (SCORE_WIDTHS[i] > 0 ? SCORE_GAP + SCORE_WIDTHS[i] : 0f));
		}
		LINES.clear();
		Text title = objective.getDisplayName();
		int titleWidth = tr.getWidth(title);
		float tab = titleWidth + 16f;
		float w = (float) Math.ceil(Math.max(rows + PAD * 2f, tab));
		float h = n == 0 ? BkHud.TAB : BkHud.LIST_TOP + 2f + n * LINE + 3f;
		boolean joined = n > 0 && tab + TAB_ROOM <= w;

		int sw = ctx.getScaledWindowWidth();
		int sh = ctx.getScaledWindowHeight();
		float scale = settings.scale.f();
		float width = w * scale;
		float height = h * scale;
		float x = Math.round(sw - MARGIN - width);
		// Centred where the game centres its own, then just clear of the HUD elements at the right edge.
		float wanted = sh / 2f - 1.5f * n - 5f - height / 2f;
		float top = clear(wanted, x, width, height, sw, sh);
		long now = System.nanoTime();
		if (now - drawn > FRESH_NANOS) TOP.snap(top);
		else TOP.target(top);
		drawn = now;
		float y = Math.round(TOP.get());
		BOUNDS[0] = x;
		BOUNDS[1] = y;
		BOUNDS[2] = width;
		BOUNDS[3] = height;

		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(x, y);
		m.scale(scale, scale);
		if (joined) {
			BkHud.joined(ctx, 0f, 0f, w, h, tab);
		} else {
			BkHud.panel(ctx, 0f, 0f, w, h);
			if (n > 0) Render2D.rect(ctx, PAD, BkHud.TAB, w - PAD * 2f, 1f, 0x1FFFFFFF);
		}
		ctx.drawText(tr, title, Math.round((w - titleWidth) / 2f), (int) ((BkHud.TAB - 8f) / 2f), 0xFFFFFFFF, false);
		float rowY = BkHud.LIST_TOP + 3f;
		for (int i = 0; i < n; i++) {
			int ty = Math.round(rowY + i * LINE);
			ctx.drawText(tr, NAMES[i], Math.round(PAD), ty, 0xFFFFFFFF, false);
			if (SCORES[i] != null) ctx.drawText(tr, SCORES[i], Math.round(w - PAD - SCORE_WIDTHS[i]), ty, 0xFFFFFFFF, false);
			NAMES[i] = null;
			SCORES[i] = null;
		}
		m.popMatrix();
	}

	/** Whether it lies over the click GUI in the world (where the game would draw its own, if it does). */
	static boolean overGui(float screenWidth, float screenHeight) {
		if (module != null && module.isEnabled() && BOUNDS[2] > 0f) return WorldGui.behind(BOUNDS[0], BOUNDS[1], BOUNDS[2], BOUNDS[3]);
		return WorldGui.behind(screenWidth - 110f, screenHeight * 0.3f, 110f, screenHeight * 0.35f);
	}

	/** Where it was drawn last: x, y, width and height on the scaled screen. */
	public static float[] bounds() {
		return BOUNDS.clone();
	}

	/**
	 * The top nearest to wanted at which a panel (x, width, height) covers none of the HUD elements beside it at the
	 * right edge, keeping CLEAR from them and on the screen; wanted itself when nothing is in the way or nothing fits.
	 */
	private static float clear(float wanted, float x, float width, float height, int sw, int sh) {
		float lowest = 2f;
		float highest = sh - height - 2f;
		float start = Math.max(lowest, Math.min(highest, wanted));
		spans = 0;
		for (HudModule hud : ModuleManager.hud()) {
			if (!hud.isEnabled() || !hud.hasContent()) continue;
			float hx = hud.x(sw);
			float hw = hud.width();
			if (hx > x + width + CLEAR || hx + hw < x - CLEAR) continue;
			if (spans * 2 + 2 > inTheWay.length) inTheWay = Arrays.copyOf(inTheWay, inTheWay.length * 2);
			float hy = hud.y(sh);
			inTheWay[spans * 2] = hy - CLEAR;
			inTheWay[spans * 2 + 1] = hy + hud.height() + CLEAR;
			spans++;
		}
		if (spans == 0) return start;
		float best = Float.NaN;
		float bestOff = Float.MAX_VALUE;
		// Where it was wanted, or just under or just over one of them.
		for (int i = -1; i < spans; i++) {
			for (int side = 0; side < (i < 0 ? 1 : 2); side++) {
				float candidate = i < 0 ? start : side == 0 ? inTheWay[i * 2 + 1] : inTheWay[i * 2] - height;
				if (candidate < lowest || candidate > highest || !free(candidate, height)) continue;
				float off = Math.abs(candidate - wanted);
				if (off < bestOff) {
					bestOff = off;
					best = candidate;
				}
			}
		}
		return Float.isNaN(best) ? start : best;
	}

	private static boolean free(float top, float height) {
		for (int i = 0; i < spans; i++) {
			if (top < inTheWay[i * 2 + 1] && top + height > inTheWay[i * 2]) return false;
		}
		return true;
	}
}
