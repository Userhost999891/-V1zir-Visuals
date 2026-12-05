package dev.v1zir.visuals.module.impl.hud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.KeySetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.CreditsScreen;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.phase.PhaseType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.WorldSavePath;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * A timer for speedruns. In a new world it waits at zero and starts with the first step (or jump); /av timer start,
 * stop and restart run it by hand, and the Restart key begins a new attempt. It counts the time played: with Pause with
 * game it holds while the game is paused and between worlds. Entering the Nether and the End takes a split each, and the
 * run is over as the Ender Dragon gets its last hit (with Finish on dragon kill) or when the end credits roll. The best
 * finished run is kept (config/v1zir/speedrun.json); the splits and the final time show how far ahead (green) or behind
 * (red) of it they are, and a new best turns the time gold. Leaving the world and coming back to it goes on with the
 * run; another world starts a new one.
 * <p>
 * The card: a small stopwatch in the theme's colours whose hand sweeps once a minute and whose ring fills through one
 * minute and empties through the next, the time in big digits whose seconds roll over and its decimals smaller beside
 * them, a line under it with what the timer is doing, and the splits below as they are taken.
 */
public final class SpeedrunTimerModule extends HudModule {
	public final BoolSetting autoStart = add(new BoolSetting("Start on move", true));
	public final BoolSetting pauseWithGame = add(new BoolSetting("Pause with game", true));
	public final BoolSetting dragonFinish = add(new BoolSetting("Finish on dragon kill", true));
	public final NumberSetting decimals = add(new NumberSetting("Decimals", 2, 0, 3, 1));
	public final BoolSetting splits = add(new BoolSetting("Splits", true));
	public final BoolSetting best = add(new BoolSetting("Personal best", true));
	public final KeySetting restartKey = add(new KeySetting("Restart key", GLFW.GLFW_KEY_UNKNOWN));

	/** What the timer is doing. */
	public enum State {
		/** At zero, waiting for the first step (or /av timer start). */
		WAITING,
		RUNNING,
		/** Stopped by hand (/av timer stop): starting it again goes on from here. */
		STOPPED,
		/** The dragon was killed (or the end credits rolled): the time is final. */
		FINISHED
	}

	private static final float TAU = (float) (Math.PI * 2.0);
	/** How long a digit of the time takes to roll over (ms), and how far it travels (part of the digits' size). */
	private static final long ROLL = 260L;
	private static final float TRAVEL = 0.36f;
	/** The size of the time's digits; its decimals are a little over half of it. */
	private static final float SIZE = 12f;
	private static final float META = 6.5f;
	/** The height of the stopwatch and the time with its line, and of a split's row under them. */
	private static final float MAIN = 26f;
	private static final float ROW = 10.5f;
	/** Where the time and the rows' labels start, after the stopwatch; the stopwatch's radius. */
	private static final float TEXT = 28f;
	private static final float RADIUS = 8f;
	private static final int AHEAD = 0xFF5BE38A;
	private static final int BEHIND = 0xFFFF6B6B;
	private static final int GOLD = 0xFFFFC94D;
	private static final int NETHER = 0xFFFF8A4C;
	private static final int END = 0xFFC9A8FF;

	private State state = State.WAITING;
	/** Nanoseconds counted in the stretches that ended, and when the one counting now began (-1 while it holds). */
	private long banked;
	private long stretch = -1L;
	/** When (ms into the run) the Nether and the End were first entered and the run finished; -1 until then. */
	private long nether = -1L;
	private long end = -1L;
	private long finish = -1L;
	/** When (wall clock) the splits were taken and the stopwatch last started or finished, for the animations. */
	private long netherAt;
	private long endAt;
	private long popAt;
	private boolean newBest;
	/** The best run this one is measured against, as it was when this one began (-1 where it has none). */
	private long againstTime = -1L;
	private long againstNether = -1L;
	private long againstEnd = -1L;
	/** The world the run is played in: its folder and seed, or the server's address. */
	@Nullable
	private String runWorld;
	private final Record record = new Record();

	private final RollingText whole = new RollingText(ROLL);
	private final StringBuilder sb = new StringBuilder(16);
	private final Anim shownWidth = new Anim(92f, 12f);
	private final Anim shownHeight = new Anim(MAIN, 12f);
	/** 1 while the stopwatch runs or has finished, a little while stopped, 0 while it waits. */
	private final Anim live = new Anim(0f, 9f);
	/** 1 while the line under the time shows (the time then sits higher). */
	private final Anim lineShown = new Anim(1f, 10f);
	private boolean sized;

	/** What the line and the splits show, made again only when it changes. */
	private long textsKey = Long.MIN_VALUE;
	private boolean metaOn;
	private String metaText = "";
	private float metaWidth;
	private int metaIcon;
	/** The line's icon in the theme's colours (the hint while it waits). */
	private boolean metaAccent;
	private int metaColor;
	private int metaIconColor;
	private String metaSuffix = "";
	private float metaSuffixWidth;
	private int metaSuffixColor;
	private final Split netherRow = new Split("Nether", Icons.FLAME, NETHER);
	private final Split endRow = new Split("End", Icons.EYE, END);

	public SpeedrunTimerModule() {
		super("Speedrun Timer", "A timer for speedruns that starts with your first step in a new world", 0.995f, 0.46f);
		setSubCategory("Info");
		width = 92f;
		height = MAIN;
		// Heard even while the timer is off: a run belongs to the world it is played in.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> joined(worldKey(client)));
	}

	@Override
	public boolean showInList() {
		return false;
	}

	// ------------------------------------------------------------------ the run

	public State state() {
		return state;
	}

	/** The time shown: how long the run has gone (ms), or its final time once it finished. */
	public long time() {
		if (state == State.FINISHED) return finish;
		long n = banked;
		if (stretch >= 0L) n += System.nanoTime() - stretch;
		return n / 1_000_000L;
	}

	/** Starts the run now (/av timer start): from zero, or on from where it was stopped. False if it already runs. */
	public boolean start() {
		if (state == State.RUNNING) return false;
		if (state == State.FINISHED) reset();
		state = State.RUNNING;
		popAt = System.currentTimeMillis();
		sync();
		return true;
	}

	/** Stops the run where it is (/av timer stop). False if it was not running. */
	public boolean stop() {
		if (state != State.RUNNING) return false;
		state = State.STOPPED;
		sync();
		return true;
	}

	/** A new attempt (/av timer restart, the Restart key): back to zero, to start with the next step. */
	public void restart() {
		reset();
		if (!autoStart.on()) start();
	}

	private void reset() {
		record.load();
		state = State.WAITING;
		banked = 0L;
		stretch = -1L;
		nether = -1L;
		end = -1L;
		finish = -1L;
		newBest = false;
		againstTime = record.time;
		againstNether = record.nether;
		againstEnd = record.end;
	}

	private void finish(long t) {
		finish = t;
		state = State.FINISHED;
		popAt = System.currentTimeMillis();
		sync();
		newBest = record.offer(t, nether, end);
	}

	/** Whether time counts right now: while the run goes, unless the game is paused or between worlds. */
	private boolean counts() {
		if (state != State.RUNNING) return false;
		return !pauseWithGame.on() || mc.world != null && !mc.isPaused();
	}

	/** Banks the stretch that counted when time stops counting, and begins a new one when it counts again. */
	private void sync() {
		boolean counting = counts();
		if (counting && stretch < 0L) {
			stretch = System.nanoTime();
		} else if (!counting && stretch >= 0L) {
			banked += System.nanoTime() - stretch;
			stretch = -1L;
		}
	}

	/** A world was joined: back in the run's world it goes on, another world (or a finished run) makes way for a new one. */
	private void joined(@Nullable String world) {
		boolean same = world != null && world.equals(runWorld);
		runWorld = world;
		if (!same || state == State.FINISHED) reset();
	}

	/** The world being played: the folder and seed of a world of this computer, or a server's address. */
	@Nullable
	private static String worldKey(MinecraftClient client) {
		IntegratedServer server = client.getServer();
		if (server != null) {
			return "world:" + server.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize() + "#" + server.getOverworld().getSeed();
		}
		ServerInfo info = client.getCurrentServerEntry();
		return info == null ? null : "server:" + info.address;
	}

	@Override
	public void onTick() {
		sync();
		if (mc.player == null || mc.world == null) return;
		if (state == State.WAITING) {
			// The first step (or jump) in the world starts it.
			if (autoStart.on() && mc.currentScreen == null && moving(mc.player.input.playerInput)) start();
			return;
		}
		if (state != State.RUNNING) return;
		long t = time();
		RegistryKey<World> dimension = mc.world.getRegistryKey();
		if (dimension == World.NETHER && nether < 0L) {
			nether = t;
			netherAt = System.currentTimeMillis();
		} else if (dimension == World.END && end < 0L) {
			end = t;
			endAt = System.currentTimeMillis();
		}
		// The dragon killed, or through the End's exit portal (the credits roll): the run is over.
		if (dimension == World.END && (dragonFinish.on() && dragonKilled() || mc.currentScreen instanceof CreditsScreen)) finish(t);
	}

	/**
	 * Whether an Ender Dragon in the world has had its last hit: killed in the air it turns to its dying flight down to the
	 * portal (its health held at one until it gets there), killed where it perches it dies at once.
	 */
	private boolean dragonKilled() {
		for (Entity entity : mc.world.getEntities()) {
			if (entity instanceof EnderDragonEntity dragon
				&& (dragon.isDead() || dragon.getPhaseManager().getCurrent().getType() == PhaseType.DYING)) {
				return true;
			}
		}
		return false;
	}

	private static boolean moving(PlayerInput input) {
		return input.forward() || input.backward() || input.left() || input.right() || input.jump();
	}

	@Override
	public void onKeyPressed(int key) {
		if (restartKey.isSet() && key == restartKey.key()) restart();
	}

	// ------------------------------------------------------------------ drawing

	@Override
	protected void render(DrawContext ctx, float tickDelta, float x, float y) {
		sync();
		long now = System.currentTimeMillis();
		long t = time();
		int places = Math.max(0, Math.min(3, decimals.i()));
		// Running, but held while the game is paused.
		boolean held = state == State.RUNNING && stretch < 0L;
		texts(places, held);

		SdfFont digits = Fonts.clock(true);
		SdfFont font = Fonts.medium();
		float breath = 0.5f + 0.5f * (float) Math.cos((now % 2400L) / 2400f * TAU);

		// The time: the whole seconds in big digits that roll over, the decimals smaller after a point.
		sb.setLength(0);
		appendWhole(sb, t);
		whole.set(sb, now);
		float digit = digits.width("0", SIZE);
		float wholeW = whole.width(digits, SIZE, digit);
		float small = SIZE * 0.6f;
		float smallDigit = digits.width("0", small);
		float point = places > 0 ? small * 0.42f : 0f;
		float timeW = wholeW + (places > 0 ? point + places * smallDigit : 0f);

		boolean showNether = splits.on() && nether >= 0L;
		boolean showEnd = splits.on() && end >= 0L;
		int rows = (showNether ? 1 : 0) + (showEnd ? 1 : 0);
		float w = TEXT + timeW + 9f;
		if (metaOn) w = Math.max(w, TEXT + (metaIcon != 0 ? 9f : 0f) + metaWidth + (metaSuffix.isEmpty() ? 0f : 4f + metaSuffixWidth) + 9f);
		if (showNether) w = Math.max(w, netherRow.width);
		if (showEnd) w = Math.max(w, endRow.width);
		w = Math.max(w, 76f);
		float h = MAIN + (rows > 0 ? 1f + rows * ROW + 3f : 0f);
		if (!sized || editing()) {
			sized = true;
			shownWidth.snap(w);
			shownHeight.snap(h);
		}
		w = shownWidth.target(w).get();
		h = shownHeight.target(h).get();
		width = w;
		height = h;

		panel(ctx, x, y, w, h);

		float liveT = live.target(state == State.WAITING ? 0f : state == State.STOPPED ? 0.4f : 1f).get();
		float pop = popAt == 0L ? 0f : Math.max(0f, 1f - (now - popAt) / 520f);
		boolean gold = state == State.FINISHED && newBest && best.on();
		stopwatch(ctx, x + 5f + RADIUS, y + MAIN / 2f + 1f, RADIUS, t, liveT, pop, gold, state == State.WAITING ? breath : -1f);

		float lineT = lineShown.target(metaOn ? 1f : 0f).get();
		float rowY = y + 13f - 3f * lineT;
		float digitHeight = -(digits.glyph('0').y0() + SdfFont.PADDING) * digits.k(SIZE);
		float baseline = rowY + digitHeight / 2f;
		int color = switch (state) {
			case WAITING -> BkHud.white(0.5f);
			case STOPPED -> BkHud.white(0.62f);
			case FINISHED -> gold ? GOLD : 0xFFFFFFFF;
			case RUNNING -> held ? BkHud.white(0.5f + 0.3f * breath) : 0xFFFFFFFF;
		};
		float textX = x + TEXT;
		whole.render(ctx, digits, textX, baseline - digits.ascent(SIZE), SIZE, digit, SIZE * TRAVEL, color, color, now);
		if (places > 0) {
			int dim = BkHud.fade(color, 0.62f);
			float px = textX + wholeW;
			float dot = Math.max(0.65f, small * 0.085f);
			Render2D.circle(ctx, px + point * 0.5f, baseline - dot, dot, dim);
			px += point;
			float top = baseline - digits.ascent(small);
			int part = (int) (t % 1000L);
			for (int i = 0; i < places; i++) {
				int d = i == 0 ? part / 100 : i == 1 ? part / 10 % 10 : part % 10;
				RollingText.draw(ctx, digits, (char) ('0' + d), px, top, small, smallDigit, dim);
				px += smallDigit;
			}
		}

		if (lineT > 0.01f && !metaText.isEmpty()) {
			float metaY = y + 19.5f;
			float mx = textX;
			// Waiting, the hint breathes.
			float a = lineT * (state == State.WAITING ? 0.65f + 0.35f * breath : 1f);
			if (metaIcon != 0) {
				int iconColor = metaAccent ? Theme.accentWave(0.2f) : metaIconColor;
				Render2D.icon(ctx, metaIcon, mx + 3f, metaY, 7f, BkHud.fade(iconColor, a));
				mx += 9f;
			}
			Render2D.textMiddle(ctx, font, metaText, mx, metaY, META, BkHud.fade(metaColor, a));
			if (!metaSuffix.isEmpty()) Render2D.textMiddle(ctx, font, metaSuffix, mx + metaWidth + 4f, metaY, META, BkHud.fade(metaSuffixColor, a));
		}

		float rowTop = y + MAIN + 1f;
		if (showNether) {
			netherRow.render(ctx, font, x, rowTop, w, netherAt, now, y + h);
			rowTop += ROW;
		}
		if (showEnd) endRow.render(ctx, font, x, rowTop, w, endAt, now, y + h);
	}

	/** Makes the texts of the line and the splits again when what they show changed. */
	private void texts(int places, boolean held) {
		boolean compare = best.on();
		long key = state.ordinal();
		key = key * 2L + (held ? 1L : 0L);
		key = key * 4L + places;
		key = key * 2L + (newBest ? 1L : 0L);
		key = key * 2L + (autoStart.on() ? 1L : 0L);
		key = key * 2L + (compare ? 1L : 0L);
		key = key * 1_000_003L + againstTime;
		key = key * 1_000_003L + againstNether;
		key = key * 1_000_003L + againstEnd;
		key = key * 1_000_003L + nether;
		key = key * 1_000_003L + end;
		key = key * 1_000_003L + finish;
		if (key == textsKey) return;
		textsKey = key;

		int shortPlaces = Math.min(places, 2);
		String text = "";
		int icon = 0;
		boolean accentIcon = false;
		int color = BkHud.white(0.6f);
		int iconColor = BkHud.white(0.6f);
		String suffix = "";
		int suffixColor = 0;
		switch (state) {
			case WAITING -> {
				text = autoStart.on() ? "Move to start" : "/av timer start";
				icon = Icons.FOOTPRINTS;
				accentIcon = true;
			}
			case STOPPED -> {
				text = "Stopped";
				icon = Icons.PAUSE;
			}
			case RUNNING -> {
				if (held) {
					text = "Paused";
					icon = Icons.PAUSE;
				} else if (compare && againstTime >= 0L) {
					text = "Best " + format(againstTime, shortPlaces);
					icon = Icons.CROWN;
					color = BkHud.white(0.55f);
					iconColor = BkHud.fade(GOLD, 0.85f);
				}
			}
			case FINISHED -> {
				if (compare && newBest) {
					text = "New best";
					icon = Icons.CROWN;
					color = GOLD;
					iconColor = GOLD;
					if (againstTime >= 0L) {
						suffix = delta(finish - againstTime, places);
						suffixColor = AHEAD;
					}
				} else {
					text = "Finished";
					icon = Icons.CHECK;
					color = BkHud.white(0.75f);
					iconColor = BkHud.white(0.75f);
					if (compare && againstTime >= 0L) {
						suffix = delta(finish - againstTime, places);
						suffixColor = finish <= againstTime ? AHEAD : BEHIND;
					}
				}
			}
		}
		SdfFont font = Fonts.medium();
		metaOn = !text.isEmpty();
		// Without a line the last one stays as it was while it fades out.
		if (metaOn) {
			metaText = text;
			metaIcon = icon;
			metaAccent = accentIcon;
			metaColor = color;
			metaIconColor = iconColor;
			metaSuffix = suffix;
			metaSuffixColor = suffixColor;
			metaWidth = font.width(text, META);
			metaSuffixWidth = suffix.isEmpty() ? 0f : font.width(suffix, META);
		}
		netherRow.set(font, nether, compare ? againstNether : -1L, shortPlaces, places);
		endRow.set(font, end, compare ? againstEnd : -1L, shortPlaces, places);
	}

	/**
	 * The stopwatch: its button on top, its face grey while it waits and in the theme's colours while it runs (gold for
	 * a new best), the ring filling through one minute and emptying through the next, the hand sweeping once a minute.
	 * It swells a moment as it starts and finishes; waiting, a thin ring round it breathes (ready below 0: not waiting).
	 */
	private static void stopwatch(DrawContext ctx, float cx, float cy, float r, long t, float live, float pop, boolean gold, float ready) {
		int accent = gold ? GOLD : Theme.accent();
		int accent2 = gold ? GOLD : Theme.accent2();
		float d = r * 2f;
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(cx, cy);
		float scale = 1f + 0.14f * (float) Math.sin(pop * Math.PI);
		if (scale != 1f) m.scale(scale, scale);
		// The button on top, its foot just under the face's edge.
		Render2D.round(ctx, -1.7f, -r - 2.4f, 3.4f, 2.8f, 1f, ColorUtil.lerp(BkHud.white(0.32f), accent, live));
		int glow = Math.round(70f * live + 150f * pop * pop);
		if (glow > 2) Render2D.glow(ctx, -r, -r, d, d, r, 5f + 3f * pop, ColorUtil.withAlpha(accent, glow), ColorUtil.withAlpha(accent2, glow));
		if (ready >= 0f) Render2D.ring(ctx, 0f, 0f, r + 1.6f, 0.8f, ColorUtil.withAlpha(Theme.accent(), Math.round(40f + 90f * ready)));
		Render2D.circle(ctx, 0f, 0f, r, BkHud.white(0.14f));
		if (live > 0.01f) {
			int a = BkHud.fade(accent, live);
			int b = BkHud.fade(accent2, live);
			Render2D.round(ctx, -r, -r, d, d, r, a, b, b, a);
			Render2D.gradientV(ctx, -r, -r, d, d, r, ColorUtil.withAlpha(0xFFFFFF, Math.round(50f * live)), ColorUtil.withAlpha(0xFFFFFF, 0));
		}

		// The seconds of each minute: the ring fills through an even minute and empties through the odd one after it.
		float p = (t % 60_000L) / 60_000f;
		float ringR = r - 0.8f;
		float ringT = 1.1f;
		Render2D.ring(ctx, 0f, 0f, ringR, ringT, BkHud.white(0.2f));
		if (t / 60_000L % 2L == 0L) {
			if (p > 0f) Render2D.arc(ctx, 0f, 0f, ringR, ringT, p, 0xF0FFFFFF);
		} else {
			m.pushMatrix();
			m.rotate(p * TAU);
			Render2D.arc(ctx, 0f, 0f, ringR, ringT, 1f - p, 0xF0FFFFFF);
			m.popMatrix();
		}
		m.pushMatrix();
		m.rotate(p * TAU);
		float length = r * 0.62f;
		Render2D.round(ctx, -0.625f, -length, 1.25f, length + 1.2f, 0.625f, 0xFFFFFFFF);
		m.popMatrix();
		Render2D.circle(ctx, 0f, 0f, 1.4f, 0xFFFFFFFF);
		Render2D.circle(ctx, 0f, 0f, 0.55f, live > 0.5f ? accent : BkHud.white(0.45f));
		m.popMatrix();
	}

	/** A split's row under the time: its icon under the stopwatch, its name under the time, the time it was taken at the right. */
	private static final class Split {
		private final String label;
		private final int icon;
		private final int iconColor;
		private String time = "";
		private String delta = "";
		private int deltaColor;
		private float labelWidth;
		private float timeWidth;
		private float deltaWidth;
		/** The row's width, for the card's. */
		float width;

		Split(String label, int icon, int iconColor) {
			this.label = label;
			this.icon = icon;
			this.iconColor = iconColor;
		}

		void set(SdfFont font, long at, long against, int places, int deltaPlaces) {
			time = at >= 0L ? format(at, places) : "";
			delta = at >= 0L && against >= 0L ? delta(at - against, deltaPlaces) : "";
			deltaColor = at <= against ? AHEAD : BEHIND;
			labelWidth = font.width(label, META);
			timeWidth = font.width(time, META);
			deltaWidth = delta.isEmpty() ? 0f : font.width(delta, 6f);
			width = TEXT + labelWidth + 10f + (delta.isEmpty() ? 0f : deltaWidth + 5f) + timeWidth + 9f;
		}

		/** Slides in as it is taken; it shows as far as the growing card reaches (bottom). */
		void render(DrawContext ctx, SdfFont font, float x, float top, float w, long at, long now, float bottom) {
			float e = Anim.easeOutCubic(at == 0L ? 1f : Anim.clamp01((now - at) / 320f));
			float a = e * Anim.clamp01((bottom - top) / ROW);
			if (a <= 0.01f) return;
			float cy = top + ROW / 2f;
			float slide = (1f - e) * 4f;
			Render2D.icon(ctx, icon, x + 5f + RADIUS, cy, 7f, BkHud.fade(iconColor, a));
			Render2D.textMiddle(ctx, font, label, x + TEXT + slide, cy, META, BkHud.white(0.7f * a));
			float tx = x + w - 9f - timeWidth;
			Render2D.textMiddle(ctx, font, time, tx, cy, META, BkHud.white(0.92f * a));
			if (!delta.isEmpty()) Render2D.textMiddle(ctx, font, delta, tx - 5f - deltaWidth, cy, 6f, BkHud.fade(deltaColor, a));
		}
	}

	// ------------------------------------------------------------------ times as text

	/** A time as m:ss or h:mm:ss, and its decimals after a point (places 0 to 3). */
	public static String format(long ms, int places) {
		StringBuilder out = new StringBuilder(14);
		appendWhole(out, ms);
		if (places > 0) {
			int part = (int) (Math.max(0L, ms) % 1000L);
			out.append('.');
			out.append(part / 100);
			if (places > 1) out.append(part / 10 % 10);
			if (places > 2) out.append(part % 10);
		}
		return out.toString();
	}

	private static void appendWhole(StringBuilder out, long ms) {
		long s = Math.max(0L, ms) / 1000L;
		long hours = s / 3600L;
		int minutes = (int) (s / 60L % 60L);
		int seconds = (int) (s % 60L);
		if (hours > 0L) {
			out.append(hours).append(':');
			two(out, minutes);
		} else {
			out.append(minutes);
		}
		out.append(':');
		two(out, seconds);
	}

	/** A difference to the best: its sign, then s.d (m:ss.d from a minute up), with at most one decimal. */
	private static String delta(long ms, int places) {
		StringBuilder out = new StringBuilder(10);
		out.append(ms <= 0L ? '-' : '+');
		long a = Math.abs(ms);
		if (a >= 60_000L) appendWhole(out, a);
		else out.append(a / 1000L);
		if (places > 0) out.append('.').append(a % 1000L / 100L);
		return out.toString();
	}

	private static void two(StringBuilder out, int value) {
		if (value < 10) out.append('0');
		out.append(value);
	}

	/** The best finished run and its splits (config/v1zir/speedrun.json), -1 where there is none. */
	private static final class Record {
		long time = -1L;
		long nether = -1L;
		long end = -1L;
		private boolean loaded;

		private static Path file() {
			return FabricLoader.getInstance().getConfigDir().resolve(V1zir.MOD_ID).resolve("speedrun.json");
		}

		void load() {
			if (loaded) return;
			loaded = true;
			Path path = file();
			if (!Files.isRegularFile(path)) return;
			try {
				JsonObject json = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
				time = number(json, "best");
				nether = number(json, "nether");
				end = number(json, "end");
			} catch (IOException | RuntimeException e) {
				V1zir.LOGGER.warn("Could not read the speedrun record {}", path, e);
			}
		}

		private static long number(JsonObject json, String key) {
			return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsLong() : -1L;
		}

		/** Keeps a finished run if it is the best so far; true if it is. */
		boolean offer(long runTime, long runNether, long runEnd) {
			load();
			if (time >= 0L && runTime >= time) return false;
			time = runTime;
			nether = runNether;
			end = runEnd;
			Path path = file();
			JsonObject json = new JsonObject();
			json.addProperty("best", time);
			json.addProperty("nether", nether);
			json.addProperty("end", end);
			try {
				Files.createDirectories(path.getParent());
				Files.writeString(path, json.toString(), StandardCharsets.UTF_8);
			} catch (IOException e) {
				V1zir.LOGGER.warn("Could not save the speedrun record {}", path, e);
			}
			return true;
		}
	}
}
