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

import java.util.HashMap;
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
	/** Each row's light under the pointer, by its place among all accounts. */
	private final java.util.Map<Integer, Anim> hovers = new java.util.HashMap<>();
	private final Anim field = new Anim(0f, 12f);

	private final Anim open = new Anim(0f, 14f);
	private final Anim shake = new Anim(0f, 30f);
	private final Map<String, Supplier<SkinTextures>> skins = new HashMap<>();
	private boolean shown;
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
		if (shown) close();
		else shown = true;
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

	private Anim hover(int index) {
		return hovers.computeIfAbsent(index, i -> new Anim(0f, 14f));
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
		x = px;
		y = py - (1f - Anim.easeOutCubic(a)) * 6f;
		h = fixed + visible * ROW;
		float alpha = Render2D.alpha();
		Render2D.setAlpha(alpha * a);
		int accent = Theme.accent();
		boolean glass = BackdropBlur.available();
		Render2D.shadow(ctx, x, y + 3f, WIDTH, h, 12f, 18f, 0x66000000);
		int base = Theme.preset().base();
		// The panel frosted (the menu's background does not show through sharp), its buttons and rows liquid glass.
		if (glass) Render2D.glass(ctx, x, y, WIDTH, h, 12f, 0, ShapeElement.MATTE | ShapeElement.FROSTED, ColorUtil.withAlpha(base, 150));
		else Render2D.matte(ctx, x, y, WIDTH, h, 12f, ColorUtil.withAlpha(base, 235), 0);

		SdfFont bold = Fonts.semibold();
		SdfFont font = Fonts.medium();
		float iconY = y + HEADER / 2f + 1f;
		Render2D.icon(ctx, Icons.USERS, x + PAD + 6f, iconY, 8f, accent);
		Render2D.textMiddle(ctx, bold, "Accounts", x + PAD + 14f, iconY, 7.5f, 0xF2FFFFFF);
		String total = String.valueOf(count);
		Render2D.textMiddle(ctx, font, total, x + WIDTH - PAD - 4f - font.width(total, 6f), iconY, 6f, 0x80FFFFFF);

		listY = y + HEADER;
		Accounts.Account current = Accounts.current();
		for (int row = 0; row < visible; row++) {
			Accounts.Account account = accounts.get(first + row);
			float ry = listY + row * ROW;
			boolean over = Ui.inside(mouseX, mouseY, x + 3f, ry, WIDTH - 6f, ROW - 2f);
			boolean using = account.equals(current);
			// Each row slides in after the one above as the panel opens, and lights up smoothly under the pointer.
			float rowIn = Anim.easeOutCubic(Anim.clamp01(a * 1.7f - row * 0.12f));
			float lit = hover(first + row).target(over ? 1f : 0f).get();
			float rx = x + 4f + (1f - rowIn) * 12f, rw = WIDTH - 8f;
			Render2D.setAlpha(alpha * a * rowIn);
			if (using) {
				// The account in use: a pill of liquid glass with the theme's colour in it.
				if (glass) Render2D.liquid(ctx, rx, ry, rw, ROW - 2f, (ROW - 2f) / 2f, LockWidgets.liquidTint(accent, 0.25f + 0.35f * lit, 0f));
				else Render2D.round(ctx, rx, ry, rw, ROW - 2f, (ROW - 2f) / 2f, ColorUtil.withAlpha(accent, over ? 70 : 50));
			} else if (lit > 0.01f) {
				int tint = LockWidgets.liquidTint(base, lit, 0f);
				if (glass) Render2D.liquid(ctx, rx, ry, rw, ROW - 2f, (ROW - 2f) / 2f, ColorUtil.withAlpha(tint, Math.round((tint >>> 24) * lit)));
				else Render2D.round(ctx, rx, ry, rw, ROW - 2f, (ROW - 2f) / 2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(16 * lit)));
			}
			// The head a round, in the pill's rounded left end and sharing its middle; the cross or the tick in its right end.
			float pill = ROW - 2f;
			float head = pill - 4f;
			float hx = rx + 2f;
			float hy = ry + 2f;
			SkinTextures skin = skin(client, account);
			if (skin != null) Heads.skin(ctx, skin, hx, hy, head, head / 2f, 0xFFFFFFFF);
			else {
				Render2D.circle(ctx, hx + head / 2f, hy + head / 2f, head / 2f, ColorUtil.withAlpha(0xFFFFFF, 30));
				Render2D.icon(ctx, Icons.USER, hx + head / 2f, hy + head / 2f, head * 0.55f, 0xCCFFFFFF);
			}
			float tx = hx + head + 6f;
			float maxText = WIDTH - (tx - x) - 24f;
			Render2D.textMiddle(ctx, bold, bold.trim(account.name(), 7f, maxText), tx, ry + ROW / 2f - 4.5f, 7f, 0xF2FFFFFF);
			Render2D.textMiddle(ctx, font, account.launcher() ? "Launcher account" : "Offline · cracked servers", tx, ry + ROW / 2f + 3.5f,
				5.5f, 0x8CFFFFFF);
			float ix = rx + rw - pill / 2f;
			float iy = ry + pill / 2f;
			if (over && !account.launcher()) {
				boolean onCross = Ui.inside(mouseX, mouseY, ix - 7f, iy - 7f, 14f, 14f);
				if (glass) Render2D.liquid(ctx, ix - 6.5f, iy - 6.5f, 13f, 13f, 6.5f, LockWidgets.liquidTint(onCross ? DANGER : base, onCross ? 0.5f : 0.2f, 0f));
				else Render2D.circle(ctx, ix, iy, 6f, onCross ? DANGER : ColorUtil.withAlpha(0xFFFFFF, 26));
				Render2D.icon(ctx, Icons.X, ix, iy, 6f, onCross ? 0xFFFFFFFF : 0xCCFFFFFF);
			} else if (using) {
				Render2D.icon(ctx, Icons.CHECK, ix, iy, 7f, 0xFFFFFFFF);
			}
		}
		Render2D.setAlpha(alpha * a);
		if (visible < count) {
			// Where the shown rows are among all of them.
			float trackH = visible * ROW - 4f;
			float barH = Math.max(10f, trackH * visible / count);
			float barY = listY + 1f + (trackH - barH) * first / (float) (count - visible);
			Render2D.round(ctx, x + WIDTH - 4f, barY, 2f, barH, 1f, ColorUtil.withAlpha(0xFFFFFF, 60));
		}

		// The field for a new nickname, a pill of liquid glass, with its add button; a rejected name shakes it red.
		fieldY = listY + visible * ROW + PAD;
		boolean error = System.nanoTime() < errorUntil;
		float jolt = shake.target(0f).get();
		float fx = x + PAD + (float) Math.sin(jolt * 18f) * jolt * 3f;
		float fw = WIDTH - PAD * 2f;
		boolean overField = Ui.inside(mouseX, mouseY, fx, fieldY, fw, FIELD);
		float fieldLit = field.target(typing ? 1f : overField ? 0.5f : 0f).get();
		if (glass) Render2D.liquid(ctx, fx, fieldY, fw, FIELD, FIELD / 2f, LockWidgets.liquidTint(base, 0.1f + 0.4f * fieldLit, 0f));
		else Render2D.round(ctx, fx, fieldY, fw, FIELD, FIELD / 2f, ColorUtil.withAlpha(0x000000, Math.round(55 + 35 * fieldLit)));
		if (error) Render2D.outline(ctx, fx, fieldY, fw, FIELD, FIELD / 2f, 0.8f, DANGER);
		float cy = fieldY + FIELD / 2f;
		if (!typing && draft.isEmpty()) {
			Render2D.icon(ctx, Icons.PLUS, fx + 10f, cy, 6.5f, ColorUtil.lerp(0x99FFFFFF, 0xFFFFFFFF, fieldLit));
			Render2D.textMiddle(ctx, font, "Add a nickname", fx + 18f, cy, 6.5f, ColorUtil.lerp(0x80FFFFFF, 0xCCFFFFFF, fieldLit));
		} else {
			typed.draw(ctx, bold, draft, fx + 9f, cy, 6.5f, error ? DANGER : 0xF2FFFFFF);
			boolean caret = typing && (System.nanoTime() / 500_000_000L) % 2L == 0L;
			if (caret) Render2D.rect(ctx, typed.caret(fx + 9f) + 0.5f, cy - 4f, 0.8f, 8f, 0xE6FFFFFF);
			boolean ok = Accounts.valid(draft);
			float bx = fx + fw - FIELD / 2f;
			boolean overButton = ok && Ui.inside(mouseX, mouseY, bx - FIELD / 2f, fieldY, FIELD, FIELD);
			float br = FIELD / 2f - 3f;
			if (glass) Render2D.liquid(ctx, bx - br, cy - br, br * 2f, br * 2f, br, LockWidgets.liquidTint(ok ? accent : base, overButton ? 0.6f : 0.3f, 0f));
			else Render2D.circle(ctx, bx, cy, br, ok ? ColorUtil.lerp(accent, 0xFFFFFFFF, overButton ? 0.18f : 0f) : ColorUtil.withAlpha(0xFFFFFF, 26));
			Render2D.icon(ctx, Icons.PLUS, bx, cy, 6.5f, ok ? 0xFFFFFFFF : 0x80FFFFFF);
		}
		String hint = !Accounts.available() ? "Switching accounts is unavailable"
			: typing && !draft.isEmpty() && !Accounts.valid(draft) ? "3 to 16 letters, digits or _"
			: "Offline names join servers without premium login";
		Render2D.textMiddle(ctx, font, hint, x + PAD + 2f, fieldY + FIELD + HINT / 2f + 1f, 5.2f, 0x73FFFFFF);
		Render2D.setAlpha(alpha);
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
		for (int r = 0; r < visible; r++) {
			int index = first + r;
			float ry = listY + r * CONSOLE_ROW;
			boolean over = Ui.inside(mouseX, mouseY, x + 6f, ry, w - 12f, CONSOLE_ROW - 3f);
			boolean lit = keyed >= 0 ? keyed == index : over;
			if (lit) Render2D.round(ctx, x + 6f, ry, w - 12f, CONSOLE_ROW - 3f, (CONSOLE_ROW - 3f) / 2f, 0xFFFFFFFF);
			int ink = lit ? INK : 0xF2FFFFFF;
			float cy = ry + (CONSOLE_ROW - 3f) / 2f;
			float head = CONSOLE_ROW - 9f;
			float ix = x + 14f;
			if (index == count) {
				// Add Account, last.
				Render2D.circle(ctx, ix + head / 2f, cy, head / 2f, lit ? 0x1F121215 : 0x26FFFFFF);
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
				Render2D.circle(ctx, ex, cy, 6.5f, onCross ? DANGER : lit ? 0x1F121215 : 0x1FFFFFFF);
				Render2D.icon(ctx, Icons.X, ex, cy, 6f, onCross ? 0xFFFFFFFF : ink);
			} else if (account.equals(current)) {
				Render2D.icon(ctx, Icons.CHECK, ex, cy, 7.5f, lit ? INK : 0xFFFFFFFF);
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
			float ix = x + WIDTH - 4f - (ROW - 2f) / 2f;
			float iy = ry + (ROW - 2f) / 2f;
			if (!account.launcher() && Ui.inside(mx, my, ix - 7f, iy - 7f, 14f, 14f)) Accounts.remove(client, account);
			else Accounts.use(client, account);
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
