package dev.v1zir.visuals.gui.menu;

import dev.v1zir.visuals.account.Accounts;
import dev.v1zir.visuals.gui.UiSounds;
import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Heads;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.ui.TypingText;
import dev.v1zir.visuals.render.ui.ShapeElement;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.SkinTextures;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The accounts dropdown of the main menu's name pill ({@link Accounts}): every account with its head, the one in use
 * ticked; a click plays as another, the cross on an offline one forgets it. Under them a field takes a new nickname
 * (typed or pasted; Enter adds it and plays as it), and a line says where offline names work. It drops in under the
 * pill, scrolls when the accounts do not fit, and closes with a click outside it or Escape.
 */
final class AccountsPanel {
	static final float WIDTH = 184f;
	/** The PS5 style's card: the account in use at the top with its head, then the others to switch to, then Add. */
	static final float CONSOLE_WIDTH = 214f;
	private static final float CONSOLE_HEADER = 56f;
	private static final float CONSOLE_ROW = 25f;
	private static final int INK = 0xFF121215;
	private static final float ROW = 22f;
	private static final float HEADER = 20f;
	private static final float FIELD = 20f;
	private static final float HINT = 16f;
	private static final float PAD = 6f;
	private static final int MAX_NAME = 16;
	private static final int DANGER = 0xFFFF5A6A;
	/** How long the panel's pop, a tick's pop, a row's give under a click and the count's roll take (nanoseconds). */
	private static final float POP_NS = 0.34e9f;
	private static final float TICK_NS = 0.36e9f;
	private static final float PRESS_NS = 0.24e9f;
	private static final float ROLL_NS = 0.3e9f;
	private static final float ADDED_NS = 0.6e9f;
	/** Each row's light under the pointer, by its account. */
	private final Map<String, Anim> hovers = new HashMap<>();
	private final Anim field = new Anim(0f, 12f);

	private final Anim open = new Anim(0f, 14f);
	private final Anim shake = new Anim(0f, 30f);
	private final Map<String, Supplier<SkinTextures>> skins = new HashMap<>();
	/** Where each account's row is in the list (its y below the list's top), gliding when rows come, go or scroll. */
	private final Map<String, Anim> rowY = new HashMap<>();
	/** How far each account's row has come in: 1 once in, rising from 0 for one just added. */
	private final Map<String, Anim> rowIn = new HashMap<>();
	/** Each row's tick: up on the account in use, down on the others. */
	private final Map<String, Anim> ticks = new HashMap<>();
	/** The light under the pointer on each row not in use: the whole glass fades with it, so none stays behind. */
	private final Map<String, Anim> lights = new HashMap<>();
	/** Rows of accounts just forgotten, drawn closing up while the rows under them move up. */
	private final List<Leaving> leaving = new ArrayList<>();
	/** The panel's height, following its rows. */
	private final Anim height = new Anim(0f, 16f);
	/** The liquid pill under the account in use, gliding over to another when it is picked. */
	private final Anim activeY = new Anim(0f, 20f);
	/** The field's focus ring, its add button popping in, the button's colour once the name is good. */
	private final Anim focus = new Anim(0f, 14f);
	private final Anim addButton = new Anim(0f, 18f);
	private final Anim addReady = new Anim(0f, 14f);
	/** The scroll bar fading in when the accounts do not all fit, and gliding along. */
	private final Anim scrollShown = new Anim(0f, 10f);
	private final Anim scrollAt = new Anim(0f, 16f);
	/** The PS5 style's white focus pill gliding from row to row, and how much of it shows. */
	private final Anim focusY = new Anim(0f, 18f);
	private final Anim focusShown = new Anim(0f, 16f);
	/** When it opened (System.nanoTime), for its pop; true until its first frame, which puts everything in place. */
	private long openedAt;
	private boolean fresh;
	/** The account just picked and when (its tick pops in); the row clicked last and when (it gives a little). */
	private String pickedKey = "";
	private long pickedAt;
	private String pressedKey = "";
	private long pressedAt;
	/** The number of accounts in the header, rolling to a new one when it changes. */
	private int shownCount = -1;
	private int oldCount = -1;
	private long countAt;
	/** A name just added: the field glows once (System.nanoTime). */
	private long addedAt;
	private boolean shown;

	/** A forgotten account's row, where it was, closing up. */
	private record Leaving(Accounts.Account account, float y, Anim gone) {
	}
	private boolean typing;
	/** The nickname being typed: letters come in and go with a little motion, the caret glides. */
	private final TypingText typed = new TypingText();
	private String draft = "";
	/** A rejected name makes the field flash red until then (System.nanoTime). */
	private long errorUntil;
	/** The first account row shown, when they do not all fit. */
	private int first;
	/** The PS5 style's Add Account page, opened from the panel's last row (set by the menu). */
	private Consumer<Boolean> onAdd = keys -> {
	};
	/** In the PS5 style: the row the keys are on (the accounts, then Add), -1 until the keys are used. */
	private int keyed = -1;
	// Layout of the last frame.
	private float x;
	private float y;
	private float h;
	private float w = WIDTH;
	private float listY;
	private float fieldY;
	private int visible;

	boolean shown() {
		return shown;
	}

	void toggle() {
		if (shown) {
			close();
		} else {
			shown = true;
			openedAt = System.nanoTime();
			fresh = true;
		}
	}

	/** Opened or closed with the keys (or a controller): in the PS5 style the keys start on the account in use. */
	void toggleKeyed() {
		toggle();
		if (shown && Theme.ps5()) keyed = Math.max(0, Accounts.all().indexOf(Accounts.current()));
	}

	void close() {
		shown = false;
		typing = false;
		keyed = -1;
	}

	/** What its Add Account row opens (the PS5 style's page for it); given whether the keys picked it. */
	void onAdd(Consumer<Boolean> action) {
		onAdd = action;
	}

	private Anim hover(String key) {
		return hovers.computeIfAbsent(key, k -> new Anim(0f, 14f));
	}

	/** An account's key: its kind and name (the same name can be a launcher account and an offline one). */
	private static String key(Accounts.Account account) {
		return (account.launcher() ? "launcher:" : "offline:") + account.name().toLowerCase(Locale.ROOT);
	}

	/** How far an animation that started at start (System.nanoTime) and lasts length nanoseconds has got, 0 to 1. */
	private static float since(long start, float length) {
		return Anim.clamp01((System.nanoTime() - start) / length);
	}

	/** Its width as it is drawn now (the PS5 style's card is wider). */
	float width() {
		return Theme.ps5() ? CONSOLE_WIDTH : WIDTH;
	}

	/** Draws it dropping in under (px, py) on a screen that tall; nothing once it has closed. */
	void render(DrawContext ctx, MinecraftClient client, float px, float py, float screenH, int mouseX, int mouseY) {
		float a = open.target(shown ? 1f : 0f).get();
		if (a <= 0.004f) {
			h = 0f;
			return;
		}
		if (Theme.ps5()) {
			renderConsole(ctx, client, px, py, screenH, mouseX, mouseY, a);
			return;
		}
		w = WIDTH;
		List<Accounts.Account> accounts = Accounts.all();
		int count = accounts.size();
		float fixed = HEADER + PAD + FIELD + HINT + PAD;
		// As many rows as fit under the pill, at least one (none when there is no account).
		visible = Math.min(count, Math.max(1, (int) ((screenH - py - fixed - 8f) / ROW)));
		first = Math.max(0, Math.min(first, count - visible));
		Accounts.Account current = Accounts.current();
		int using = current != null ? accounts.indexOf(current) : -1;
		if (fresh) {
			// Opening: the rows, the pill under the account in use and the panel's height start where they belong.
			rowY.clear();
			rowIn.clear();
			ticks.clear();
			lights.clear();
			leaving.clear();
			height.snap(fixed + visible * ROW);
			if (using >= 0) activeY.snap((using - first) * ROW);
			shownCount = count;
			oldCount = -1;
		}
		// Every account's row heads for its place (out of view too, so that scrolling glides); one just added comes in.
		for (int i = 0; i < count; i++) {
			String key = key(accounts.get(i));
			float place = (i - first) * ROW;
			Anim at = rowY.get(key);
			if (at == null) {
				rowY.put(key, new Anim(place, 16f));
				rowIn.put(key, new Anim(fresh ? 1f : 0f, 11f));
			} else {
				at.target(place);
			}
		}
		x = px;
		// It unrolls from the pill: from a little smaller, springing just past its size as it opens, held by its top left
		// corner under the pill, its height running down to the rows' as it comes; it shrinks back the same way.
		float grow = Anim.easeOutCubic(a);
		float pop = shown ? 0.92f + 0.08f * Anim.easeOutBack(since(openedAt, POP_NS)) : 0.95f + 0.05f * a;
		y = py - (1f - grow) * 6f;
		h = height.target(fixed + visible * ROW).get();
		float drawnH = h * (0.6f + 0.4f * grow);
		float alpha = Render2D.alpha();
		float shownAlpha = alpha * Math.min(1f, a * 1.3f);
		Render2D.setAlpha(shownAlpha);
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(x + 14f, y);
		ctx.getMatrices().scale(pop, pop);
		ctx.getMatrices().translate(-(x + 14f), -y);
		int accent = Theme.accent();
		boolean glass = BackdropBlur.available();
		Render2D.shadow(ctx, x, y + 3f, WIDTH, drawnH, 12f, 18f, 0x66000000);
		int base = Theme.preset().base();
		// The panel frosted (the menu's background does not show through sharp), its buttons and rows liquid glass.
		if (glass) Render2D.glass(ctx, x, y, WIDTH, drawnH, 12f, 0, ShapeElement.MATTE | ShapeElement.FROSTED, ColorUtil.withAlpha(base, 150));
		else Render2D.matte(ctx, x, y, WIDTH, drawnH, 12f, ColorUtil.withAlpha(base, 235), 0);
		ctx.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + WIDTH), (int) Math.ceil(y + drawnH));

		SdfFont bold = Fonts.semibold();
		SdfFont font = Fonts.medium();
		float iconY = y + HEADER / 2f + 1f;
		Render2D.icon(ctx, Icons.USERS, x + PAD + 6f, iconY, 8f, accent);
		Render2D.textMiddle(ctx, bold, "Accounts", x + PAD + 14f, iconY, 7.5f, 0xF2FFFFFF);
		count(ctx, font, count, x + WIDTH - PAD - 4f, iconY, shownAlpha);

		listY = y + HEADER;
		float listH = visible * ROW;
		ctx.enableScissor((int) Math.floor(x), (int) Math.floor(listY - 1f), (int) Math.ceil(x + WIDTH), (int) Math.ceil(listY + listH));
		float rw = WIDTH - 8f;
		float pill = ROW - 2f;
		// The account in use sits on a pill of liquid glass with the theme's colour in it, which glides over to the account
		// picked, drawn out a little the way it goes while it moves.
		if (using >= 0) {
			float to = (using - first) * ROW;
			float at = activeY.target(to).get();
			float stretch = Math.min(7f, Math.abs(to - at) * 0.3f);
			float top = listY + at - (to < at ? stretch : 0f);
			float slide = slideIn(a, using - first);
			float lit = hover(key(current)).value();
			Render2D.setAlpha(shownAlpha * slide);
			float rx = x + 4f + (1f - slide) * 12f;
			if (glass) Render2D.liquid(ctx, rx, top, rw, pill + stretch, pill / 2f, LockWidgets.liquidTint(accent, 0.25f + 0.35f * lit, 0f));
			else Render2D.round(ctx, rx, top, rw, pill + stretch, pill / 2f, ColorUtil.withAlpha(accent, Math.round(50 + 20 * lit)));
		}
		boolean inList = Ui.inside(mouseX, mouseY, x, listY, WIDTH, listH);
		for (int i = 0; i < count; i++) {
			Accounts.Account account = accounts.get(i);
			String key = key(account);
			float ry = listY + rowY.get(key).get();
			if (ry > listY + listH || ry + ROW < listY) continue;
			float come = rowIn.get(key).target(1f).get();
			float slide = slideIn(a, i - first);
			float rx = x + 4f + (1f - slide) * 12f - (1f - come) * 16f;
			boolean over = inList && Ui.inside(mouseX, mouseY, x + 3f, ry, WIDTH - 6f, pill);
			float lit = hover(key).target(over ? 1f : 0f).get();
			boolean inUse = i == using;
			float tick = ticks.computeIfAbsent(key, k -> new Anim(inUse ? 1f : 0f, 14f)).target(inUse ? 1f : 0f).get();
			float rowAlpha = shownAlpha * slide * come;
			Render2D.setAlpha(rowAlpha);
			// The light under the pointer, on the rows not in use (the one in use has its pill). The whole of its glass
			// fades with it, rim and lens too, so it goes from a row as the pointer leaves it (or as the row is picked and
			// the pill comes over) instead of staying there whole for a moment and then vanishing.
			float light = lights.computeIfAbsent(key, k -> new Anim(0f, 20f)).target(over && !inUse ? 1f : 0f).get();
			if (light > 0.01f) {
				Render2D.setAlpha(rowAlpha * light);
				if (glass) Render2D.liquid(ctx, rx, ry, rw, pill, pill / 2f, LockWidgets.liquidTint(base, light, 0f));
				else Render2D.round(ctx, rx, ry, rw, pill, pill / 2f, ColorUtil.withAlpha(0xFFFFFF, 16));
				Render2D.setAlpha(rowAlpha);
			}
			// A click makes the row give a little, as a button pressed.
			float give = key.equals(pressedKey) ? (float) Math.sin(Math.PI * since(pressedAt, PRESS_NS)) : 0f;
			boolean onCross = over && !account.launcher() && Ui.inside(mouseX, mouseY, rx + rw - pill / 2f - 7f, ry + pill / 2f - 7f, 14f, 14f);
			float shownTick = inUse && key.equals(pickedKey) ? Anim.easeOutBack(since(pickedAt, TICK_NS)) : tick;
			row(ctx, client, account, rx, ry, rw, lit, shownTick, onCross, give, glass, base, bold, font);
		}
		// Forgotten accounts close up where they were: they fade and slide off to the left while the rows under them move up.
		for (Iterator<Leaving> it = leaving.iterator(); it.hasNext(); ) {
			Leaving gone = it.next();
			float left = gone.gone().target(0f).get();
			if (left <= 0.01f) {
				it.remove();
				continue;
			}
			Render2D.setAlpha(shownAlpha * left);
			row(ctx, client, gone.account(), x + 4f - (1f - left) * 18f, listY + gone.y(), rw, 0f, 0f, false, 0f, glass, base, bold, font);
		}
		ctx.disableScissor();
		Render2D.setAlpha(shownAlpha);
		// Where the shown rows are among all of them, fading in when they do not all fit, gliding as they scroll.
		float bar = scrollShown.target(visible < count ? 1f : 0f).get();
		if (bar > 0.01f && count > 0) {
			float trackH = listH - 4f;
			float barH = Math.max(10f, trackH * visible / count);
			float barY = listY + 1f + scrollAt.target(count > visible ? (trackH - barH) * first / (float) (count - visible) : 0f).get();
			Render2D.round(ctx, x + WIDTH - 4f, barY, 2f, barH, 1f, ColorUtil.withAlpha(0xFFFFFF, Math.round(60 * bar)));
		}

		// The field for a new nickname, under the rows (it moves with the panel's height as rows come and go).
		fieldY = y + h - FIELD - HINT - PAD;
		field(ctx, x, fieldY, mouseX, mouseY, glass, base, accent, bold, font, shownAlpha);
		String hint = !Accounts.available() ? "Switching accounts is unavailable"
			: typing && !draft.isEmpty() && !Accounts.valid(draft) ? "3 to 16 letters, digits or _"
			: "Offline names join servers without premium login";
		Render2D.textMiddle(ctx, font, hint, x + PAD + 2f, fieldY + FIELD + HINT / 2f + 1f, 5.2f, 0x73FFFFFF);
		ctx.disableScissor();
		ctx.getMatrices().popMatrix();
		Render2D.setAlpha(alpha);
		fresh = false;
	}

	/** How far a row has slid in as the panel opens: each after the one above it. */
	private static float slideIn(float open, int place) {
		return Anim.easeOutCubic(Anim.clamp01(open * 1.7f - Math.max(0, place) * 0.12f));
	}

	/**
	 * One account's row: its head a round in the pill's rounded left end (a little larger under the pointer, the name
	 * moving aside for it), its name and kind, and in the right end the tick (the account in use, tick being how far it
	 * has come in) or, under the pointer on an offline account, the cross that forgets it, popping in. give shrinks the
	 * row a little (a click).
	 */
	private void row(DrawContext ctx, MinecraftClient client, Accounts.Account account, float rx, float ry, float rw, float lit, float tick,
					 boolean onCross, float give, boolean glass, int base, SdfFont bold, SdfFont font) {
		float pill = ROW - 2f;
		boolean pressed = give > 0.001f;
		if (pressed) {
			float s = 1f - 0.04f * give;
			ctx.getMatrices().pushMatrix();
			ctx.getMatrices().translate(rx + rw / 2f, ry + pill / 2f);
			ctx.getMatrices().scale(s, s);
			ctx.getMatrices().translate(-(rx + rw / 2f), -(ry + pill / 2f));
		}
		float head = pill - 4f;
		float hcx = rx + 2f + head / 2f;
		float hcy = ry + 2f + head / 2f;
		float hs = head * (1f + 0.08f * lit);
		SkinTextures skin = skin(client, account);
		if (skin != null) {
			Heads.skin(ctx, skin, hcx - hs / 2f, hcy - hs / 2f, hs, hs / 2f, 0xFFFFFFFF);
		} else {
			Render2D.circle(ctx, hcx, hcy, hs / 2f, ColorUtil.withAlpha(0xFFFFFF, 30));
			Render2D.icon(ctx, Icons.USER, hcx, hcy, hs * 0.55f, 0xCCFFFFFF);
		}
		float tx = rx + 2f + head + 6f + 1.5f * lit;
		float maxText = rw - (tx - rx) - 20f;
		Render2D.textMiddle(ctx, bold, bold.trim(account.name(), 7f, maxText), tx, ry + ROW / 2f - 4.5f, 7f, 0xF2FFFFFF);
		Render2D.textMiddle(ctx, font, account.launcher() ? "Launcher account" : "Offline · cracked servers", tx, ry + ROW / 2f + 3.5f, 5.5f,
			0x8CFFFFFF);
		float ix = rx + rw - pill / 2f;
		float iy = ry + pill / 2f;
		float rowAlpha = Render2D.alpha();
		// The cross pops in under the pointer on an offline account; the tick gives way to it.
		float cross = account.launcher() ? 0f : lit;
		if (cross > 0.02f) {
			float r = 6.5f * (0.6f + 0.4f * cross);
			Render2D.setAlpha(rowAlpha * cross);
			if (glass) Render2D.liquid(ctx, ix - r, iy - r, r * 2f, r * 2f, r, LockWidgets.liquidTint(onCross ? DANGER : base, onCross ? 0.5f : 0.2f, 0f));
			else Render2D.circle(ctx, ix, iy, r * 0.92f, onCross ? DANGER : ColorUtil.withAlpha(0xFFFFFF, 26));
			Render2D.icon(ctx, Icons.X, ix, iy, 6f * (0.6f + 0.4f * cross), onCross ? 0xFFFFFFFF : 0xCCFFFFFF);
		}
		float check = tick * (1f - cross);
		if (check > 0.02f) {
			Render2D.setAlpha(rowAlpha * Anim.clamp01(check));
			Render2D.icon(ctx, Icons.CHECK, ix, iy, 7f * check, 0xFFFFFFFF);
		}
		Render2D.setAlpha(rowAlpha);
		if (pressed) ctx.getMatrices().popMatrix();
	}

	/** The number of accounts, its right end at right: a new number rolls in (from below as it grows, from above as it shrinks). */
	private void count(DrawContext ctx, SdfFont font, int count, float right, float cy, float alpha) {
		if (shownCount != count) {
			oldCount = shownCount;
			shownCount = count;
			countAt = System.nanoTime();
		}
		float t = Anim.easeOutCubic(since(countAt, ROLL_NS));
		String now = String.valueOf(count);
		if (t >= 1f || oldCount < 0) {
			Render2D.textMiddle(ctx, font, now, right - font.width(now, 6f), cy, 6f, 0x80FFFFFF);
			return;
		}
		float dir = count > oldCount ? 1f : -1f;
		String before = String.valueOf(oldCount);
		Render2D.setAlpha(alpha * (1f - t));
		Render2D.textMiddle(ctx, font, before, right - font.width(before, 6f), cy - dir * 6f * t, 6f, 0x80FFFFFF);
		Render2D.setAlpha(alpha * t);
		Render2D.textMiddle(ctx, font, now, right - font.width(now, 6f), cy + dir * 6f * (1f - t), 6f, 0x80FFFFFF);
		Render2D.setAlpha(alpha);
	}

	/**
	 * The field for a new nickname, a pill of liquid glass: a ring of the theme's colour while it is typed in, the
	 * placeholder giving way to the name as it is typed, a soft blinking caret, the add button popping in with the first
	 * letter (its plus turning) and taking the theme's colour once the name is good, a glow spreading from it when a
	 * name was added; a rejected name shakes it red.
	 */
	private void field(DrawContext ctx, float px, float py, int mouseX, int mouseY, boolean glass, int base, int accent, SdfFont bold, SdfFont font,
					   float alpha) {
		boolean error = System.nanoTime() < errorUntil;
		float jolt = shake.target(0f).get();
		float fx = px + PAD + (float) Math.sin(jolt * 18f) * jolt * 3f;
		float fw = WIDTH - PAD * 2f;
		boolean overField = Ui.inside(mouseX, mouseY, fx, py, fw, FIELD);
		float fieldLit = field.target(typing ? 1f : overField ? 0.5f : 0f).get();
		float focused = focus.target(typing ? 1f : 0f).get();
		if (glass) Render2D.liquid(ctx, fx, py, fw, FIELD, FIELD / 2f, LockWidgets.liquidTint(base, 0.1f + 0.4f * fieldLit, 0f));
		else Render2D.round(ctx, fx, py, fw, FIELD, FIELD / 2f, ColorUtil.withAlpha(0x000000, Math.round(55 + 35 * fieldLit)));
		if (error) Render2D.outline(ctx, fx, py, fw, FIELD, FIELD / 2f, 0.8f, DANGER);
		else if (focused > 0.01f) Render2D.outline(ctx, fx, py, fw, FIELD, FIELD / 2f, 0.8f, ColorUtil.withAlpha(accent, Math.round(150 * focused)));
		// A name just added: a ring of the theme's colour spreading out from the field and fading.
		float added = since(addedAt, ADDED_NS);
		if (added < 1f) {
			float spread = 3f * Anim.easeOutCubic(added);
			Render2D.outline(ctx, fx - spread, py - spread, fw + spread * 2f, FIELD + spread * 2f, FIELD / 2f + spread, 1.2f,
				ColorUtil.withAlpha(accent, Math.round(200 * (1f - added))));
		}
		float cy = py + FIELD / 2f;
		// The placeholder fades and slides aside as the field takes the keys.
		if (draft.isEmpty() && focused < 0.99f) {
			float off = 4f * focused;
			Render2D.setAlpha(alpha * (1f - focused));
			Render2D.icon(ctx, Icons.PLUS, fx + 10f - off, cy, 6.5f, ColorUtil.lerp(0x99FFFFFF, 0xFFFFFFFF, fieldLit));
			Render2D.textMiddle(ctx, font, "Add a nickname", fx + 18f - off, cy, 6.5f, ColorUtil.lerp(0x80FFFFFF, 0xCCFFFFFF, fieldLit));
			Render2D.setAlpha(alpha);
		}
		if (typing || !draft.isEmpty()) {
			typed.draw(ctx, bold, draft, fx + 9f, cy, 6.5f, error ? DANGER : 0xF2FFFFFF);
			if (typing) {
				// A soft blink: the caret fades out and back in.
				float blink = 0.5f + 0.5f * (float) Math.cos(System.nanoTime() / 1.0e9 * Math.PI * 2.0);
				float caret = Anim.clamp01(blink * 1.6f - 0.3f);
				if (caret > 0.01f) Render2D.rect(ctx, typed.caret(fx + 9f) + 0.5f, cy - 4f, 0.8f, 8f, ColorUtil.withAlpha(0xFFFFFF, Math.round(230 * caret)));
			}
		}
		// The add button pops in with the first letter, and takes the theme's colour once the name is good.
		boolean ok = Accounts.valid(draft);
		float button = addButton.target(draft.isEmpty() ? 0f : 1f).get();
		float ready = addReady.target(ok ? 1f : 0f).get();
		if (button > 0.01f) {
			float bx = fx + fw - FIELD / 2f;
			boolean overButton = ok && Ui.inside(mouseX, mouseY, bx - FIELD / 2f, py, FIELD, FIELD);
			float br = (FIELD / 2f - 3f) * (0.5f + 0.5f * button);
			Render2D.setAlpha(alpha * button);
			if (glass) {
				Render2D.liquid(ctx, bx - br, cy - br, br * 2f, br * 2f, br, LockWidgets.liquidTint(ColorUtil.lerp(base, accent, ready), overButton ? 0.6f : 0.3f, 0f));
			} else {
				Render2D.circle(ctx, bx, cy, br, ColorUtil.lerp(ColorUtil.withAlpha(0xFFFFFF, 26), ColorUtil.lerp(accent, 0xFFFFFFFF, overButton ? 0.18f : 0f), ready));
			}
			// The plus turns a quarter round as it comes.
			ctx.getMatrices().pushMatrix();
			ctx.getMatrices().translate(bx, cy);
			ctx.getMatrices().rotate((float) (Math.PI / 2.0) * (1f - button));
			Render2D.icon(ctx, Icons.PLUS, 0f, 0f, 6.5f * (0.6f + 0.4f * button), ColorUtil.lerp(0x80FFFFFF, 0xFFFFFFFF, ready));
			ctx.getMatrices().popMatrix();
			Render2D.setAlpha(alpha);
		}
	}

	/** The account's skin as it will look in game (the launcher's own, an offline name's default), once it has loaded. */
	SkinTextures skin(MinecraftClient client, Accounts.Account account) {
		String key = (account.launcher() ? "launcher:" : "offline:") + account.name().toLowerCase(Locale.ROOT);
		try {
			return skins.computeIfAbsent(key, k -> client.getSkinProvider().supplySkinTextures(Accounts.profile(account), false)).get();
		} catch (RuntimeException e) {
			return null;
		}
	}

	/**
	 * The PS5 style's look, as the console's own account card: dark and plain, the account in use at the top with its
	 * head large, its name and what kind it is; under a line "Switch Account" and the accounts, the one in focus (under
	 * the pointer or the keys) a white pill with dark words, the one in use ticked, a cross on an offline one to forget
	 * it; last "Add Account", which opens a page of its own.
	 */
	private void renderConsole(DrawContext ctx, MinecraftClient client, float px, float py, float screenH, int mouseX, int mouseY, float a) {
		List<Accounts.Account> accounts = Accounts.all();
		int count = accounts.size();
		float top = CONSOLE_HEADER + 22f;
		int rows = count + 1;
		visible = Math.min(rows, Math.max(2, (int) ((screenH - py - top - 14f) / CONSOLE_ROW)));
		first = Math.max(0, Math.min(first, rows - visible));
		if (keyed >= 0) {
			// Keep the row the keys are on in view.
			if (keyed < first) first = keyed;
			if (keyed >= first + visible) first = keyed - visible + 1;
		}
		w = CONSOLE_WIDTH;
		x = px;
		y = py - (1f - Anim.easeOutCubic(a)) * 6f;
		h = top + visible * CONSOLE_ROW + 8f;
		float alpha = Render2D.alpha();
		Render2D.setAlpha(alpha * a);
		Render2D.shadow(ctx, x, y + 4f, w, h, 12f, 20f, 0x99000000);
		Render2D.round(ctx, x, y, w, h, 12f, 0xF21C1C21);
		Render2D.outline(ctx, x, y, w, h, 12f, 0.8f, 0x1FFFFFFF);
		SdfFont bold = Fonts.semibold();
		SdfFont font = Fonts.medium();

		Accounts.Account current = Accounts.current();
		float headS = 36f;
		float hx = x + 12f, hy = y + (CONSOLE_HEADER - headS) / 2f;
		SkinTextures own = current != null ? skin(client, current) : null;
		if (own != null) Heads.skin(ctx, own, hx, hy, headS, headS / 2f, 0xFFFFFFFF);
		else {
			Render2D.circle(ctx, hx + headS / 2f, hy + headS / 2f, headS / 2f, 0x33FFFFFF);
			Render2D.icon(ctx, Icons.USER, hx + headS / 2f, hy + headS / 2f, headS * 0.45f, 0xCCFFFFFF);
		}
		float tx = hx + headS + 10f;
		String name = current != null ? current.name() : "";
		Render2D.textMiddle(ctx, bold, bold.trim(name, 9f, x + w - tx - 10f), tx, y + CONSOLE_HEADER / 2f - 5f, 9f, 0xFFFFFFFF);
		Render2D.circle(ctx, tx + 2.5f, y + CONSOLE_HEADER / 2f + 7f, 2.5f, 0xFF3DDC84);
		Render2D.textMiddle(ctx, font, current != null && current.launcher() ? "Launcher account" : "Offline account", tx + 8f,
			y + CONSOLE_HEADER / 2f + 7f, 6.2f, 0x99FFFFFF);
		Render2D.rect(ctx, x + 10f, y + CONSOLE_HEADER, w - 20f, 0.8f, 0x1FFFFFFF);
		Render2D.textMiddle(ctx, font, "Switch Account", x + 14f, y + CONSOLE_HEADER + 11f, 6.2f, 0x80FFFFFF);

		listY = y + top;
		// The row in focus (the keys', else the pointer's) has the white pill, which glides from row to row; the words
		// under it turn dark as it reaches them.
		int focused = keyed;
		if (focused < 0) {
			for (int r = 0; r < visible; r++) {
				if (Ui.inside(mouseX, mouseY, x + 6f, listY + r * CONSOLE_ROW, w - 12f, CONSOLE_ROW - 3f)) focused = first + r;
			}
		}
		float pillShown = focusShown.target(focused >= 0 ? 1f : 0f).get();
		if (focused >= 0) {
			float to = (focused - first) * CONSOLE_ROW;
			// Appearing: it starts where it is wanted rather than gliding in from where it last was.
			if (pillShown < 0.05f) focusY.snap(to);
			else focusY.target(to);
		}
		float pillAt = focusY.get();
		ctx.enableScissor((int) Math.floor(x), (int) Math.floor(listY), (int) Math.ceil(x + w), (int) Math.ceil(listY + visible * CONSOLE_ROW));
		if (pillShown > 0.01f) {
			Render2D.setAlpha(alpha * a * pillShown);
			Render2D.round(ctx, x + 6f, listY + pillAt, w - 12f, CONSOLE_ROW - 3f, (CONSOLE_ROW - 3f) / 2f, 0xFFFFFFFF);
			Render2D.setAlpha(alpha * a);
		}
		ctx.disableScissor();
		for (int r = 0; r < visible; r++) {
			int index = first + r;
			float ry = listY + r * CONSOLE_ROW;
			boolean over = Ui.inside(mouseX, mouseY, x + 6f, ry, w - 12f, CONSOLE_ROW - 3f);
			float under = pillShown * Anim.clamp01(1f - Math.abs(pillAt - r * CONSOLE_ROW) / CONSOLE_ROW);
			int ink = ColorUtil.lerp(0xF2FFFFFF, INK, under);
			float cy = ry + (CONSOLE_ROW - 3f) / 2f;
			float head = CONSOLE_ROW - 9f;
			float ix = x + 14f;
			if (index == count) {
				// Add Account, last.
				Render2D.circle(ctx, ix + head / 2f, cy, head / 2f, ColorUtil.lerp(0x26FFFFFF, 0x1F121215, under));
				Render2D.icon(ctx, Icons.PLUS, ix + head / 2f, cy, head * 0.55f, ink);
				Render2D.textMiddle(ctx, bold, "Add Account", ix + head + 8f, cy, 7.2f, ink);
				continue;
			}
			Accounts.Account account = accounts.get(index);
			SkinTextures skin = skin(client, account);
			if (skin != null) Heads.skin(ctx, skin, ix, cy - head / 2f, head, head / 2f, 0xFFFFFFFF);
			else Render2D.icon(ctx, Icons.USER, ix + head / 2f, cy, head * 0.7f, ink);
			Render2D.textMiddle(ctx, bold, bold.trim(account.name(), 7.2f, w - 70f), ix + head + 8f, cy, 7.2f, ink);
			float ex = x + w - 20f;
			if (over && !account.launcher()) {
				boolean onCross = Ui.inside(mouseX, mouseY, ex - 7f, cy - 7f, 14f, 14f);
				Render2D.circle(ctx, ex, cy, 6.5f, onCross ? DANGER : ColorUtil.lerp(0x1FFFFFFF, 0x1F121215, under));
				Render2D.icon(ctx, Icons.X, ex, cy, 6f, onCross ? 0xFFFFFFFF : ink);
			} else if (account.equals(current)) {
				Render2D.icon(ctx, Icons.CHECK, ex, cy, 7.5f, ColorUtil.lerp(0xFFFFFFFF, INK, under));
			}
		}
		if (visible < rows) {
			float trackH = visible * CONSOLE_ROW - 6f;
			float barH = Math.max(10f, trackH * visible / rows);
			float barY = listY + 1f + (trackH - barH) * first / (float) (rows - visible);
			Render2D.round(ctx, x + w - 4f, barY, 2f, barH, 1f, 0x3DFFFFFF);
		}
		Render2D.setAlpha(alpha);
	}

	/** A click on the PS5 style's card: an account plays (or its cross forgets it), Add opens its page. */
	private boolean consoleClicked(MinecraftClient client, double mx, double my) {
		for (int r = 0; r < visible; r++) {
			int index = first + r;
			float ry = listY + r * CONSOLE_ROW;
			if (!Ui.inside(mx, my, x + 6f, ry, w - 12f, CONSOLE_ROW - 3f)) continue;
			choose(client, index, mx, my, ry);
			return true;
		}
		return true;
	}

	private void choose(MinecraftClient client, int index, double mx, double my, float ry) {
		List<Accounts.Account> accounts = Accounts.all();
		if (index >= accounts.size()) {
			add(false);
			return;
		}
		Accounts.Account account = accounts.get(index);
		float ex = x + w - 20f, cy = ry + (CONSOLE_ROW - 3f) / 2f;
		if (!account.launcher() && Ui.inside(mx, my, ex - 7f, cy - 7f, 14f, 14f)) {
			UiSounds.play(UiSounds.BACK);
			Accounts.remove(client, account);
		} else {
			play(client, account);
		}
	}

	/** Plays as the account picked on the card, which then closes (as switching user does on a console). */
	private void play(MinecraftClient client, Accounts.Account account) {
		UiSounds.play(UiSounds.CONFIRM);
		if (!account.equals(Accounts.current())) Accounts.use(client, account);
		close();
	}

	private void step(int row) {
		if (row != keyed && keyed >= 0) UiSounds.play(UiSounds.MOVE);
		keyed = row;
	}

	private void add(boolean keys) {
		UiSounds.play(UiSounds.CONFIRM);
		close();
		onAdd.accept(keys);
	}

	/** Whether the point is on the panel as last drawn. */
	boolean over(double mx, double my) {
		return shown && h > 0f && Ui.inside(mx, my, x, y, w, h);
	}

	/** A click while it shows: true when it was on the panel (and did what it hit); false means a click outside. */
	boolean mouseClicked(MinecraftClient client, double mx, double my) {
		if (!over(mx, my)) return false;
		keyed = -1;
		if (Theme.ps5()) return consoleClicked(client, mx, my);
		List<Accounts.Account> accounts = Accounts.all();
		for (int row = 0; row < visible && first + row < accounts.size(); row++) {
			float ry = listY + row * ROW;
			if (!Ui.inside(mx, my, x + 3f, ry, WIDTH - 6f, ROW - 2f)) continue;
			Accounts.Account account = accounts.get(first + row);
			String key = key(account);
			float ix = x + WIDTH - 4f - (ROW - 2f) / 2f;
			float iy = ry + (ROW - 2f) / 2f;
			if (!account.launcher() && Ui.inside(mx, my, ix - 7f, iy - 7f, 14f, 14f)) {
				// Forgotten: its row closes up where it is, the rows under it move up.
				UiSounds.play(UiSounds.BACK);
				Anim at = rowY.remove(key);
				rowIn.remove(key);
				ticks.remove(key);
				lights.remove(key);
				leaving.add(new Leaving(account, at != null ? at.get() : row * ROW, new Anim(1f, 14f)));
				Accounts.remove(client, account);
			} else {
				// The row gives a little; another account's tick pops in as the pill glides over to it.
				pressedKey = key;
				pressedAt = System.nanoTime();
				if (!account.equals(Accounts.current())) {
					UiSounds.play(UiSounds.CONFIRM);
					pickedKey = key;
					pickedAt = System.nanoTime();
				}
				Accounts.use(client, account);
			}
			typing = false;
			return true;
		}
		if (Ui.inside(mx, my, x + PAD, fieldY, WIDTH - PAD * 2f, FIELD)) {
			// The add button at the field's right end, or the field itself to type in.
			if (!draft.isEmpty() && mx > x + WIDTH - PAD - FIELD) submit(client);
			else typing = true;
			return true;
		}
		typing = false;
		return true;
	}

	/** The wheel over the list scrolls it when the accounts do not all fit. */
	boolean mouseScrolled(double mx, double my, double amount) {
		if (!over(mx, my)) return false;
		if (amount != 0) first = Math.max(0, first - (int) Math.signum(amount));
		return true;
	}

	/** Keys while it shows; returns whether it used them. */
	boolean keyPressed(MinecraftClient client, int key, int modifiers) {
		if (!shown) return false;
		if (Theme.ps5()) {
			// The PS5 style's card: up and down through the accounts and Add, Enter takes the one in focus.
			List<Accounts.Account> accounts = Accounts.all();
			int rows = accounts.size() + 1;
			switch (key) {
				case GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_BACKSPACE -> {
					UiSounds.play(UiSounds.BACK);
					close();
				}
				case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> step(keyed < 0 ? rows - 1 : Math.max(0, keyed - 1));
				case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> step(keyed < 0 ? 0 : Math.min(rows - 1, keyed + 1));
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
					if (keyed >= rows - 1) add(true);
					else if (keyed >= 0) play(client, accounts.get(keyed));
				}
				default -> {
				}
			}
			return true;
		}
		boolean shortcut = (modifiers & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
		switch (key) {
			case GLFW.GLFW_KEY_ESCAPE -> {
				if (typing) typing = false;
				else close();
			}
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
				if (typing && !draft.isEmpty()) submit(client);
				else typing = true;
			}
			case GLFW.GLFW_KEY_BACKSPACE -> {
				if (typing && !draft.isEmpty()) draft = shortcut ? "" : draft.substring(0, draft.length() - 1);
			}
			case GLFW.GLFW_KEY_V -> {
				if (!shortcut) return typing;
				charTyped(client.keyboard.getClipboard().strip());
			}
			default -> {
				return typing;
			}
		}
		return true;
	}

	/** Letters, digits and underscores of a nickname (up to 16): typing while it shows goes into the field. */
	boolean charTyped(String text) {
		if (!shown || Theme.ps5()) return shown;
		typing = true;
		StringBuilder name = new StringBuilder(draft);
		for (int i = 0; i < text.length() && name.length() < MAX_NAME; i++) {
			char c = text.charAt(i);
			if (c < 128 && (Character.isLetterOrDigit(c) || c == '_')) name.append(c);
		}
		draft = name.toString();
		return true;
	}

	private void submit(MinecraftClient client) {
		if (Accounts.add(client, draft)) {
			// Added and in use: the field glows, the new row comes in and the pill glides to it, its tick popping in.
			UiSounds.play(UiSounds.CONFIRM);
			addedAt = System.nanoTime();
			Accounts.Account now = Accounts.current();
			if (now != null) {
				pickedKey = key(now);
				pickedAt = System.nanoTime();
			}
			draft = "";
			typing = false;
			// Scrolled to the new account at the end of the list.
			first = Integer.MAX_VALUE;
		} else {
			errorUntil = System.nanoTime() + 700_000_000L;
			shake.snap(1f);
		}
	}
}
