package dev.v1zir.visuals.gui.emote;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.gui.clickgui.Label;
import dev.v1zir.visuals.gui.clickgui.Previews;
import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.render.emote.Emote;
import dev.v1zir.visuals.render.emote.EmoteFigure;
import dev.v1zir.visuals.render.emote.EmotePlayer;
import dev.v1zir.visuals.render.emote.EmotePose;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Spring;
import dev.v1zir.visuals.util.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;

/**
 * The emote wheel as it is drawn: a ring of liquid glass (solid black in the dark look) round a disc of the same. On the
 * ring eight emotes, each a little figure and its name; in the disc your own player, doing the one pointed at. A tile of
 * clearer glass lies under that one and glides round the ring after the pointer, its figure comes alive, and the disc
 * reaches out to it like a drop.
 * <p>
 * It opens out of the middle: the disc comes first and the ring parts from it, as one piece of glass that comes
 * undone; closing, it goes back the same way, over the game which already goes on ({@link #ghost}).
 */
final class EmoteWheel {
	static final int SLOTS = 8;
	private static final float EIGHTH = 360f / SLOTS;
	/** The ring's outer radius and width, and the disc's radius. */
	private static final float OUTER = 126f;
	private static final float WIDTH = 47f;
	private static final float DISC = 67f;
	/** The tile under the emote pointed at: how far inside the ring's edges, its corners, and the gap to its neighbours. */
	private static final float INSET = 4.5f;
	private static final float CORNER = 14f;
	private static final float GAP = 4f;
	/** Pointing closer to the middle than this chooses nothing. */
	private static final float DEAD_ZONE = 34f;
	private static final float DEG = (float) (Math.PI / 180.0);
	private static final float CLOSE_SECONDS = 0.2f;

	/** The wheel that closes over the game. */
	@Nullable
	private static EmoteWheel closing;

	private long last = System.nanoTime();
	private float time;
	private float closed = -1f;
	/** How far the ring has come out of the disc. */
	private final Spring ring = new Spring(2.5f, 0.68f, 0f);
	private final Spring disc = new Spring(3.1f, 0.62f, 0f);
	private float ringAtClose;
	private float discAtClose;

	private int page;
	/** The page shown, on its way to the one wanted. */
	private final Anim turned = new Anim(0f, 9f);
	private int pointed = -1;
	/** The tile: how much of it there is, and where (degrees clockwise from the top, any number of turns). */
	private final Anim tile = new Anim(0f, 17f);
	private final Anim angle = new Anim(0f, 15f);
	private float angleBefore;
	private float speed;
	private final Anim[] grow = new Anim[Emote.ALL.size()];
	/** How far each figure is into its emote: it goes on while it is pointed at and stays as it is after. */
	private final float[] figureTime = new float[Emote.ALL.size()];
	private final EmoteFigure figure = new EmoteFigure();

	/** The player in the disc: what it does, going over from what it did. */
	@Nullable
	private Emote shown;
	@Nullable
	private Emote before;
	private float shownFor = 1f;
	private final EmotePose from = new EmotePose();
	private final EmotePose to = new EmotePose();
	private final EmotePose pose = new EmotePose();
	private final Anim facing = new Anim(18f, 7f);
	private final Label nameWidth = new Label();
	private final Label beforeWidth = new Label();
	private final Label hintWidth = new Label();
	private float cx;
	private float cy;
	private float scale = 1f;

	EmoteWheel() {
		ring.rest = 1f;
		disc.rest = 1f;
		ring.value = 0f;
		disc.value = 0f;
		for (int i = 0; i < grow.length; i++) {
			grow[i] = new Anim(0f, 15f);
			figureTime[i] = Emote.ALL.get(i).still;
		}
	}

	static void register() {
		HudElementRegistry.addLast(V1zir.id("emote_wheel"), (ctx, tickCounter) -> ghost(ctx));
	}

	static int pages() {
		return Math.max(1, (Emote.ALL.size() + SLOTS - 1) / SLOTS);
	}

	void turnPage(int by) {
		if (pages() < 2) return;
		page += by;
		turned.target(page);
	}

	@Nullable
	private static Emote emote(int page, int slot) {
		int index = Math.floorMod(page, pages()) * SLOTS + slot;
		return slot >= 0 && slot < SLOTS && index < Emote.ALL.size() ? Emote.ALL.get(index) : null;
	}

	@Nullable
	Emote at(int slot) {
		return emote(page, slot);
	}

	/** The emote pointed at, or null. */
	@Nullable
	Emote pointed() {
		return at(pointed);
	}

	float openFor() {
		return time;
	}

	/** Lets it go: it closes over the game. */
	void leave() {
		closed = time;
		ringAtClose = ring.value;
		discAtClose = disc.value;
		closing = this;
	}

	private static void ghost(DrawContext ctx) {
		EmoteWheel wheel = closing;
		if (wheel == null) return;
		if (wheel.time - wheel.closed > CLOSE_SECONDS || MinecraftClient.getInstance().currentScreen instanceof EmoteWheelScreen) {
			closing = null;
			return;
		}
		wheel.draw(ctx, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), "");
	}

	/** The wheel on its screen, the pointer at (mx, my); hint: what the emote pointed at waits for ("Release to play"). */
	void render(DrawContext ctx, int width, int height, float mx, float my, String hint) {
		layout(width, height);
		float dx = (mx - cx) / scale;
		float dy = (my - cy) / scale;
		pointed = -1;
		if (dx * dx + dy * dy > DEAD_ZONE * DEAD_ZONE) {
			double around = Math.toDegrees(Math.atan2(dx, -dy)) + EIGHTH / 2f;
			int slot = Math.floorMod((int) Math.floor(around / EIGHTH), SLOTS);
			if (at(slot) != null) pointed = slot;
		}
		draw(ctx, width, height, hint);
		float middle = OUTER - WIDTH / 2f;
		for (int slot = 0; slot < SLOTS; slot++) {
			if (at(slot) == null) continue;
			double a = slot * EIGHTH * DEG;
			Targets.add(cx + ((float) Math.sin(a) * middle - 18f) * scale, cy - ((float) Math.cos(a) * middle + 18f) * scale, 36f * scale, 36f * scale);
		}
	}

	private void layout(int width, int height) {
		cx = width / 2f;
		cy = height / 2f;
		scale = Math.min(1f, (Math.min(width, height) - 14f) / (OUTER * 2f));
	}

	private void draw(DrawContext ctx, int width, int height, String hint) {
		layout(width, height);
		long now = System.nanoTime();
		float dt = Math.max(0f, Math.min(0.1f, (now - last) / 1.0e9f));
		last = now;
		time += dt;
		float out;
		float size;
		float seen;
		if (closed < 0f) {
			// The ring follows the disc by a moment.
			size = disc.step(dt);
			out = time < 0.05f ? 0f : ring.step(dt);
			seen = Anim.clamp01(time / 0.08f);
		} else {
			float t = Anim.clamp01((time - closed) / CLOSE_SECONDS);
			out = ringAtClose * (1f - Anim.easeInOutCubic(Math.min(1f, t * 1.15f)));
			size = discAtClose * (1f - 0.22f * Anim.easeInCubic(t));
			seen = 1f - Anim.easeInOutSine(Anim.clamp01((t - 0.3f) / 0.7f));
		}
		Render2D.setAlpha(seen);
		Render2D.rect(ctx, 0f, 0f, width, height, 0x4C000000);
		float discR = DISC * (0.62f + 0.38f * size);
		float outer = discR + 2f + (OUTER - DISC - 2f) * out;
		float thick = Math.max(6f, 8f + (WIDTH - 8f) * out);
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(cx, cy);
		m.scale(scale, scale);
		glide(dt);
		glass(ctx, outer, thick, discR);
		items(ctx, dt, outer - thick / 2f);
		middle(ctx, dt, discR, hint);
		m.popMatrix();
		Render2D.setAlpha(1f);
	}

	/** The tile goes the short way round to the emote pointed at. */
	private void glide(float dt) {
		boolean on = pointed >= 0 && (closed < 0f || pointed() != null);
		if (on) {
			float want = pointed * EIGHTH;
			float is = angle.target();
			float to = is + ((want - is) % 360f + 540f) % 360f - 180f;
			if (tile.value() < 0.02f) angle.snap(to);
			else angle.target(to);
		}
		tile.target(on ? 1f : 0f).get();
		float a = angle.get();
		if (dt > 0f) {
			float v = Math.abs(a - angleBefore) / dt;
			speed += (v - speed) * Math.min(1f, dt * 24f);
		}
		angleBefore = a;
	}

	private void glass(DrawContext ctx, float outer, float thick, float discR) {
		float drop = tile.value() * Anim.clamp01((outer - thick - discR) / 8f);
		Render2D.shadow(ctx, -outer, -outer + 5f, outer * 2f, outer * 2f, outer, 30f, Ui.glass() ? 0x40000000 : 0x78000000);
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.rotate(angle.value() * DEG);
		if (!Ui.glass() || !Render2D.wheelGlass(ctx, 0f, 0f, outer, thick, discR, drop, Theme.smoke())) {
			Render2D.wheel(ctx, 0f, 0f, outer, thick, discR, drop, 0f, Theme.solidPanel());
			Render2D.wheel(ctx, 0f, 0f, outer, thick, discR, drop, 1f, Theme.outline());
		}
		float on = tile.value();
		if (on > 0.01f && thick > INSET * 2f + 6f) {
			// Fast, it is drawn out along the ring and the glass clears.
			float motion = Math.min(1f, speed / 700f);
			float inset = INSET + 5f * (1f - on);
			float radius = outer - inset;
			float width = thick - inset * 2f;
			float degrees = EIGHTH - GAP / (radius - width / 2f) / DEG - 9f * (1f - on) + 12f * motion;
			m.rotate(-degrees / 2f * DEG);
			float alpha = Render2D.alpha();
			Render2D.setAlpha(alpha * on);
			int accent = Theme.accent();
			if (Ui.glass()) {
				int tint = ColorUtil.withAlpha(accent, Math.round(236 - 130 * motion));
				if (!Render2D.arcGlass(ctx, 0f, 0f, radius, width, degrees, CORNER, tint, 0.55f - 0.35f * motion)) {
					Render2D.arcTile(ctx, 0f, 0f, radius, width, degrees, CORNER, tint);
				}
			} else {
				Render2D.arcTile(ctx, 0f, 0f, radius, width, degrees, CORNER, accent);
			}
			Render2D.setAlpha(alpha);
		}
		m.popMatrix();
	}

	/** The emotes round the ring; a page turned goes round with the ring, the next one after it. */
	private void items(DrawContext ctx, float dt, float middle) {
		float at = turned.get();
		int first = (int) Math.floor(at);
		Emote playing = EmotePlayer.current();
		Emote chosen = pointed();
		for (int i = 0; i < grow.length; i++) {
			Emote emote = Emote.ALL.get(i);
			float g = grow[i].target(emote == chosen ? 1f : 0f).get();
			float go = emote == playing ? 1f : g;
			// It moves while it is pointed at, and comes to rest where it is.
			figureTime[i] = (figureTime[i] + dt * go) % (emote.length + (emote.loop ? 0f : 0.5f));
		}
		for (int p = first; p <= first + 1; p++) {
			float away = p - at;
			if (Math.abs(away) >= 1f || pages() < 2 && p != 0) continue;
			for (int slot = 0; slot < SLOTS; slot++) {
				Emote emote = emote(p, slot);
				if (emote != null) item(ctx, emote, slot, away, middle, emote == playing);
			}
		}
	}

	private void item(DrawContext ctx, Emote emote, int slot, float away, float middle, boolean playing) {
		float come = closed >= 0f ? 1f - Anim.easeInCubic(Anim.clamp01((time - closed) / (CLOSE_SECONDS * 0.7f)))
			: Anim.progress(time, 0.08f + 0.014f * slot, 0.27f);
		float shows = Math.min(1f, come * 2.2f) * (1f - Math.abs(away)) * (1f - Math.abs(away));
		if (shows <= 0.01f) return;
		int index = Emote.ALL.indexOf(emote);
		float g = grow[index].value();
		float pop = (closed >= 0f ? 0.6f + 0.4f * come : 0.45f + 0.55f * Anim.easeOutBack(come)) * (1f - 0.25f * Math.abs(away));
		double a = (slot * EIGHTH + away * 64f) * DEG;
		float x = (float) Math.sin(a) * middle;
		float y = -(float) Math.cos(a) * middle;
		float alpha = Render2D.alpha();
		Render2D.setAlpha(alpha * shows);
		// On the tile, which has the accent's colour, in the ink that reads on it.
		int lit = Theme.onAccent();
		int ink = ColorUtil.lerp(playing ? 0xFF000000 | Theme.accent() : 0xFFE3E4E9, lit, g);
		int name = ColorUtil.lerp(playing ? 0xFF000000 | Theme.accent() : Theme.textDim(), lit, g);
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(x, y);
		m.scale(pop, pop);
		int edge = ColorUtil.withAlpha(g > 0.5f && lit != 0xFFFFFFFF ? 0xFFFFFF : 0x000000, 150);
		figure.draw(ctx, emote, figureTime[index], 0f, -5f - 0.5f * g, 23.5f + 2f * g, emote.side, ink, edge);
		SdfFont font = g > 0.5f ? Fonts.semibold() : Fonts.medium();
		Render2D.textCentered(ctx, font, emote.title, 0f, 10f + 0.6f * g, 6.2f, name);
		m.popMatrix();
		Render2D.setAlpha(alpha);
	}

	/** The disc: your player, the emote's name and what plays it. */
	private void middle(DrawContext ctx, float dt, float discR, String hint) {
		Emote playing = EmotePlayer.current();
		Emote emote = pointed() != null ? pointed() : playing;
		if (emote != shown) {
			// From the pose it is in now.
			from.set(pose);
			before = shown;
			shown = emote;
			shownFor = 0f;
		}
		shownFor += dt;
		float over = Anim.easeInOutSine(Anim.clamp01(shownFor / 0.24f));
		if (shown == null) to.clear();
		else to.show(shown, shown.loop ? shown.wrap(shownFor) : Math.min(shownFor % (shown.length + 0.6f), shown.length));
		pose.blend(from, to, over);

		float come = closed >= 0f ? 1f - Anim.clamp01((time - closed) / (CLOSE_SECONDS * 0.8f)) : Anim.progress(time, 0.04f, 0.22f);
		if (come <= 0.01f) return;
		float alpha = Render2D.alpha();
		Render2D.setAlpha(alpha * come);
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		float s = discR / DISC;
		m.scale(s, s);
		// It turns a little to where the pointer is.
		float look = pointed >= 0 ? (float) Math.sin(pointed * EIGHTH * DEG) * 30f : 0f;
		float yaw = facing.target(look).get();
		m.pushMatrix();
		m.translate(0f, 29f);
		m.scale(1f, 0.22f);
		Render2D.shadow(ctx, -11f, -11f, 22f, 22f, 11f, 13f, 0x82000000);
		m.popMatrix();
		Previews.player(ctx, -DISC * 0.94f, -63f, DISC * 1.88f, 100f, yaw, 6f, 0.76f, null, pose, time * 20f, 0f, 0f);
		// The name rises out of the one before it.
		float in = Anim.easeOutCubic(Anim.clamp01(shownFor / 0.22f));
		if (in < 1f) title(ctx, before, beforeWidth, -4f * in, alpha * come * (1f - in) * (1f - in));
		title(ctx, shown, nameWidth, 4f * (1f - in), alpha * come * in);
		Render2D.setAlpha(alpha * come);
		String line = shown == null ? "Point at one" : shown == playing && pointed() == null ? "Playing" : hint;
		SdfFont font = Fonts.medium();
		if (!line.isEmpty()) Render2D.text(ctx, font, line, -hintWidth.width(font, line, 5.6f) / 2f, 47f, 5.6f, Theme.textDim());
		int pages = pages();
		if (pages > 1) {
			float at = turned.value();
			float w = (pages - 1) * 6.5f;
			for (int i = 0; i < pages; i++) {
				float near = Math.floorMod(Math.round(at), pages) == i ? 1f - 2f * Math.abs(at - Math.round(at)) : 0f;
				Render2D.circle(ctx, -w / 2f + i * 6.5f, 58f, 1.5f + 0.3f * near, ColorUtil.withAlpha(0xFFFFFF, Math.round(80 + 160 * near)));
			}
		}
		m.popMatrix();
		Render2D.setAlpha(alpha);
	}

	private static void title(DrawContext ctx, @Nullable Emote emote, Label width, float down, float alpha) {
		if (alpha <= 0.01f) return;
		SdfFont font = Fonts.semibold();
		String text = emote != null ? emote.title : "Emotes";
		Render2D.setAlpha(alpha);
		Render2D.text(ctx, font, text, -width.width(font, text, 9.4f) / 2f, 35.2f + down, 9.4f, Theme.text());
	}
}
