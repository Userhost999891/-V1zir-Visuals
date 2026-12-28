package dev.v1zir.visuals.gui.menu;

import dev.v1zir.visuals.account.Accounts;
import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.gui.messages.MessagesUi;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Heads;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.SkinTextures;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

/**
 * The top of the home screen: on the left the account in use, with its head, in a capsule that opens the accounts
 * ({@link AccountsPanel}) under it; on the right a capsule with the small things (messages, Discord, the language, the
 * wallpaper). A drop of glass glides under the one pointed at, and its name comes up beneath.
 * <p>
 * All lengths are for a screen 360 high and grow with it (u).
 */
final class MenuBar {
	private static final float MARGIN = 12f;
	private static final float HEIGHT = 22f;
	private static final float CELL = 27f;
	private static final float PAD = 2f;
	private static final float NAME = 7.4f;
	private static final int ONLINE = 0xFF3BA55D;

	/** One of the small things. */
	static final class Cell extends Spot {
		/** What waits there, as a number on its corner, and whether it is live, as a green dot. */
		private final IntSupplier count;
		private final BooleanSupplier live;
		private final Anim hover = new Anim(0f, 18f);
		private final Anim press = new Anim(0f, 26f);

		Cell(int icon, String name, Runnable action, IntSupplier count, BooleanSupplier live) {
			super(icon, name, action);
			this.count = count;
			this.live = live;
		}

		Cell(int icon, String name, Runnable action) {
			this(icon, name, action, () -> 0, () -> false);
		}
	}

	private final List<Cell> cells = new ArrayList<>();
	/** The capsule of the account in use. */
	private Spot account = new Spot(Icons.USER, "", () -> {
	});
	private final Anim accountHover = new Anim(0f, 18f);
	private final Anim accountPress = new Anim(0f, 26f);
	private final Anim opened = new Anim(0f, 14f);
	/** The capsule's width, following the name in it; and a switch of account: the head turns over, the names roll. */
	private final Anim accountWidth = new Anim(-1f, 14f);
	private String user;
	private String oldUser = "";
	@Nullable
	private SkinTextures skin;
	@Nullable
	private SkinTextures oldSkin;
	private long switchedAt;
	/** The drop of glass under the cell pointed at: its front and its back run after each other, so it stretches. */
	private final Anim lead = new Anim(0f, 26f);
	private final Anim trail = new Anim(0f, 15f);
	private final Anim dropShown = new Anim(0f, 15f);
	private final MenuBubble bubble = new MenuBubble(false);

	void set(Runnable openAccounts, List<Cell> small) {
		account = new Spot(Icons.USER, "", openAccounts);
		cells.clear();
		cells.addAll(small);
		dropShown.snap(0f);
		bubble.hide();
		// A window of another size has it at once at the width it needs.
		accountWidth.snap(-1f);
	}

	Spot account() {
		return account;
	}

	List<Cell> cells() {
		return cells;
	}

	/** What is at a point; null for nothing. */
	@Nullable
	Spot at(double mx, double my) {
		if (over(account, mx, my)) return account;
		for (Cell cell : cells) if (over(cell, mx, my)) return cell;
		return null;
	}

	private static boolean over(Spot spot, double mx, double my) {
		return mx >= spot.x && mx < spot.x + spot.w && my >= spot.y && my <= spot.y + spot.h;
	}

	/**
	 * Draws it; the pointer at (mx, my), focus what the keys are on (null for none), pressed what is held down, in how far
	 * it has come in (0 to 1).
	 */
	void render(DrawContext ctx, MinecraftClient client, AccountsPanel accounts, int screenW, float u, float in, int mx, int my,
				@Nullable Spot focus, @Nullable Spot pressed) {
		float e = Anim.easeOutCubic(in);
		float y = MARGIN * u - (1f - e) * (HEIGHT + MARGIN) * u * 0.6f;
		float alpha = Render2D.alpha();
		Render2D.setAlpha(alpha * Anim.clamp01(in * 1.6f));
		renderAccount(ctx, client, accounts, MARGIN * u, y, u, mx, my, focus == account, pressed == account);
		renderCells(ctx, screenW, y, u, mx, my, focus, pressed, in >= 1f);
		Render2D.setAlpha(alpha);
	}

	private void renderCells(DrawContext ctx, int screenW, float y, float u, int mx, int my, @Nullable Spot focus, @Nullable Spot pressed,
							 boolean settled) {
		if (cells.isEmpty()) return;
		float h = HEIGHT * u;
		float pad = PAD * u;
		float cell = CELL * u;
		float w = cells.size() * cell + 2f * pad;
		float x = screenW - MARGIN * u - w;
		Ui.panelShadow(ctx, x, y, w, h, h / 2f);
		Ui.panel(ctx, x, y, w, h, h / 2f);

		Cell pointed = null;
		for (int i = 0; i < cells.size(); i++) {
			Cell c = cells.get(i);
			c.place(x + pad + i * cell, y, cell, h, h / 2f);
			Targets.add(c.x, c.y, c.w, c.h);
			if (over(c, mx, my) || pointed == null && c == focus) pointed = c;
		}
		float drop = dropShown.target(pointed != null ? 1f : 0f).get();
		if (pointed != null) {
			if (drop < 0.05f) {
				lead.snap(pointed.x);
				trail.snap(pointed.x);
			}
			lead.target(pointed.x);
			trail.target(pointed.x);
		}
		if (drop > 0.01f) {
			float a = lead.get();
			float b = trail.get();
			float left = Math.min(a, b);
			float right = Math.max(a, b) + cell;
			float before = Render2D.alpha();
			Render2D.setAlpha(before * drop);
			Ui.lens(ctx, left, y + pad, right - left, h - 2f * pad, h / 2f - pad, Anim.clamp01(Math.abs(a - b) / cell * 2f));
			Render2D.setAlpha(before);
		}
		for (Cell c : cells) {
			float hover = c.hover.target(c == pointed ? 1f : 0f).get();
			float press = c.press.target(c == pressed && c == pointed ? 1f : 0f).get();
			float cx = c.x + cell / 2f;
			float cy = y + h / 2f;
			Render2D.icon(ctx, c.icon, cx, cy, 10.6f * u * (1f - 0.1f * press), ColorUtil.lerp(0xDCFFFFFF, 0xFFFFFFFF, hover));
			if (c.live.getAsBoolean()) {
				Render2D.circle(ctx, cx + 5.4f * u, cy + 4.6f * u, 3f * u, 0xFF15171C);
				Render2D.circle(ctx, cx + 5.4f * u, cy + 4.6f * u, 2f * u, ONLINE);
			}
			MessagesUi.badge(ctx, cx + 6.5f * u, cy - 6f * u, c.count.getAsInt());
		}
		bubble.render(ctx, screenW, u, settled ? pointed : null);
	}

	/** The account in use: its head, its name and a chevron that turns over while the accounts are open under it. */
	private void renderAccount(DrawContext ctx, MinecraftClient client, AccountsPanel accounts, float x, float y, float u, int mx, int my,
							   boolean focused, boolean held) {
		String now = client.getSession().getUsername();
		SdfFont font = Fonts.semibold();
		float size = NAME * u;
		float h = HEIGHT * u;
		float inset = 3f * u;
		float head = h - 2f * inset;
		Accounts.Account current = Accounts.current();
		SkinTextures textures = current != null ? accounts.skin(client, current) : null;
		// Another account picked: the head turns over to the new one and the old name rolls up as the new one comes.
		if (user == null) {
			user = now;
		} else if (!user.equals(now)) {
			oldUser = user;
			oldSkin = skin;
			user = now;
			switchedAt = System.nanoTime();
		}
		skin = textures;
		float switched = Anim.clamp01((System.nanoTime() - switchedAt) / 0.45e9f);
		boolean switching = switched < 1f && !oldUser.isEmpty();
		float wanted = inset + head + 6f * u + font.width(now, size) + 19f * u;
		if (accountWidth.target() < 0f) accountWidth.snap(wanted);
		float w = accountWidth.target(wanted).get();
		account.place(x, y, w, h, h / 2f);
		Targets.add(x, y, w, h);

		boolean over = over(account, mx, my);
		float open = opened.target(accounts.shown() ? 1f : 0f).get();
		float lit = Math.max(accountHover.target(over || focused ? 1f : 0f).get(), open);
		float press = accountPress.target(held && over ? 1f : 0f).get();
		Ui.panelShadow(ctx, x, y, w, h, h / 2f);
		Ui.panel(ctx, x, y, w, h, h / 2f);
		if (lit > 0.01f) {
			float before = Render2D.alpha();
			Render2D.setAlpha(before * lit);
			Ui.lens(ctx, x + PAD * u, y + PAD * u, w - 2f * PAD * u, h - 2f * PAD * u, h / 2f - PAD * u, 0.35f * press);
			Render2D.setAlpha(before);
		}

		float hx = x + inset;
		float hy = y + inset;
		// The head turns over (narrowing to an edge and widening again), the old one before the turn, the new one after.
		float flip = switching ? Math.abs((float) Math.cos(Math.PI * Anim.easeInOutSine(switched))) : 1f;
		SkinTextures face = switching && switched < 0.5f ? oldSkin : textures;
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(hx + head / 2f, hy + head / 2f);
		ctx.getMatrices().scale(Math.max(0.02f, flip), 1f);
		ctx.getMatrices().translate(-(hx + head / 2f), -(hy + head / 2f));
		if (face != null) Heads.skin(ctx, face, hx, hy, head, head / 2f, 0xFFFFFFFF);
		else Render2D.icon(ctx, Icons.USER, hx + head / 2f, hy + head / 2f, 9f * u, 0xE6FFFFFF);
		ctx.getMatrices().popMatrix();

		float tx = hx + head + 6f * u;
		float cy = y + h / 2f;
		if (switching) {
			// The names roll inside the capsule: the old one up and out, the new one up from below.
			float out = Anim.easeInCubic(Anim.clamp01(switched / 0.6f));
			float come = Anim.easeOutCubic(Anim.clamp01((switched - 0.25f) / 0.75f));
			ctx.enableScissor((int) Math.floor(tx - 1f), (int) Math.floor(y + 1f), (int) Math.ceil(x + w - 15f * u), (int) Math.ceil(y + h - 1f));
			float before = Render2D.alpha();
			Render2D.setAlpha(before * (1f - out));
			Render2D.textMiddle(ctx, font, oldUser, tx, cy - 11f * u * out, size, 0xFFFFFFFF);
			Render2D.setAlpha(before * come);
			Render2D.textMiddle(ctx, font, now, tx, cy + 11f * u * (1f - come), size, 0xFFFFFFFF);
			Render2D.setAlpha(before);
			ctx.disableScissor();
		} else {
			Render2D.textMiddle(ctx, font, now, tx, cy, size, 0xFFFFFFFF);
		}
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(x + w - 10.5f * u, cy);
		ctx.getMatrices().rotate((float) Math.PI * Anim.easeInOutSine(open));
		Render2D.icon(ctx, Icons.CHEVRON_DOWN, 0f, 0f, 7f * u, ColorUtil.lerp(0xB4FFFFFF, 0xFFFFFFFF, lit));
		ctx.getMatrices().popMatrix();
	}
}
