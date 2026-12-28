package dev.v1zir.visuals.gui.menu;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.chat.Messages;
import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.gui.custom.CustomUi;
import dev.v1zir.visuals.gui.messages.MessagesUi;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The game menu (Escape) as Custom UI's buttons show it, made like the main menu and laid over the world, which stays
 * clear: at the top a wide tile with the picture and the name of the world or server that goes back to the game, under it
 * a tile for each place with its symbol over its name, at the bottom the way out and, small and round beside it, what
 * hardly anyone needs.
 * <p>
 * The tiles are the game's own buttons, laid out anew here and drawn by {@link #draw} (PressableWidgetMixin): keys, the
 * narrator and a controller know them as before, and a button another mod adds becomes a tile like the rest. They come in
 * one after another, and when the game goes on they fade over it ({@link #ghost}).
 */
public final class PauseMenu {
	// All lengths are for a screen 360 high and grow with it.
	private static final float TILE_W = 58f;
	private static final float TILE_H = 52f;
	private static final float GAP = 7f;
	private static final float HEAD = 48f;
	private static final float FOOT = 27f;
	private static final float ROUND = 13f;
	/** At most this many tiles beside each other. */
	private static final int ROW = 6;
	/** The words on the wide tile are smaller than the dock's would be at its height. */
	private static final float WORDS = 0.94f;
	private static final float OPEN_SECONDS = 0.36f;
	private static final float CLOSE_SECONDS = 0.2f;
	private static final float LEAVE_SECONDS = 0.16f;

	private static final Identifier LAST = V1zir.id("last");
	@Nullable
	private static PauseMenu open;

	private enum Kind {
		BACK, TILE, QUIT, SMALL
	}

	/** One of the menu's buttons. */
	private static final class Part extends Spot {
		private final ClickableWidget widget;
		private final Kind kind;
		/** The Messages button of ours, with the unread count on it. */
		private final boolean messages;
		private final Anim hover = new Anim(0f, 18f);
		private final Anim press = new Anim(0f, 26f);
		/** When it comes in, in seconds after the menu opened. */
		private float delay;
		/** Its name as it is written: one line or two, and in which size. */
		private String line = "";
		private String second = "";
		private float size;

		private Part(int icon, String name, ClickableWidget widget, Kind kind, boolean messages) {
			super(icon, name, () -> {
			});
			this.widget = widget;
			this.kind = kind;
			this.messages = messages;
		}
	}

	private final GameMenuScreen screen;
	private final List<Part> parts = new ArrayList<>();
	private final MenuBubble bubble = new MenuBubble(false);
	private float u = 1f;
	private String world = "";
	private int worldIcon = Icons.BOX;
	private long openedAt;
	private long drawnAt;
	/** When the game went on, 0 while the menu is open. */
	private long closedAt;

	private PauseMenu(GameMenuScreen screen) {
		this.screen = screen;
	}

	public static void register() {
		// After every other mod has added its buttons.
		ScreenEvents.AFTER_INIT.addPhaseOrdering(Event.DEFAULT_PHASE, LAST);
		ScreenEvents.AFTER_INIT.register(LAST, (client, screen, width, height) -> {
			if (!(screen instanceof GameMenuScreen menu)) {
				if (client.world == null) open = null;
				return;
			}
			if (Theme.ps5() || !CustomUi.buttons()) {
				open = null;
				return;
			}
			PauseMenu made = open != null && open.screen == menu ? open : new PauseMenu(menu);
			open = made.layout(client, width, height) ? made : null;
		});
		HudElementRegistry.addLast(V1zir.id("pause_menu"), (ctx, tickCounter) -> ghost(ctx));
	}

	/** Whether this screen is the game menu in this layout. */
	public static boolean on(Screen screen) {
		return open != null && open.screen == screen;
	}

	// ------------------------------------------------------------------ layout

	/** Takes the screen's buttons and puts them in their places; false when it is not the menu (paused with F3 and Escape). */
	private boolean layout(MinecraftClient client, int width, int height) {
		List<ClickableWidget> widgets = Screens.getButtons(screen);
		List<ClickableWidget> loose = new ArrayList<>();
		List<Part> tiles = new ArrayList<>();
		List<Part> small = new ArrayList<>();
		List<ClickableWidget> titles = new ArrayList<>();
		Part back = null;
		Part quit = null;
		parts.clear();
		for (ClickableWidget widget : widgets) {
			if (widget instanceof TextWidget) {
				titles.add(widget);
				continue;
			}
			Part part = part(widget);
			if (part == null) loose.add(widget);
			else if (part.kind == Kind.BACK && back == null) back = part;
			else if (part.kind == Kind.QUIT && quit == null) quit = part;
			else if (part.kind == Kind.SMALL) small.add(part);
			else tiles.add(part);
		}
		if (back == null || quit == null) return false;
		for (ClickableWidget title : titles) title.visible = false;

		u = V1zirMainMenu.unit(width, height);
		int rows = Math.max(1, (tiles.size() + ROW - 1) / ROW);
		int columns = Math.max(1, (tiles.size() + rows - 1) / rows);
		float w = Math.min(width - 40f, Math.max(250f, columns * TILE_W + (columns - 1) * GAP) * u);
		float total = (HEAD + GAP + rows * (TILE_H + GAP) + FOOT) * u;
		float x = (width - w) / 2f;
		float y = Math.max(8f, (height - total) / 2f - 6f * u);
		place(back, x, y, w, HEAD * u, ROUND * u, 0f);
		y += (HEAD + GAP) * u;
		for (int row = 0, i = 0; row < rows; row++) {
			// The last row shares the width among what is left for it.
			int count = Math.min(columns, tiles.size() - i);
			float tile = (w - (count - 1) * GAP * u) / Math.max(1, count);
			for (int column = 0; column < count; column++, i++) {
				Part part = tiles.get(i);
				place(part, x + column * (tile + GAP * u), y, tile, TILE_H * u, ROUND * u, 0.03f + 0.028f * i);
				write(part, tile - 8f * u);
			}
			y += (TILE_H + GAP) * u;
		}
		float foot = FOOT * u;
		float rest = w - small.size() * (foot + GAP * u);
		place(quit, x, y, rest, foot, foot / 2f, 0.12f);
		for (int i = 0; i < small.size(); i++) place(small.get(i), x + rest + GAP * u + i * (foot + GAP * u), y, foot, foot, foot / 2f, 0.15f + 0.03f * i);
		parts.add(back);
		parts.addAll(tiles);
		parts.add(quit);
		parts.addAll(small);

		// What another mod draws itself keeps its size, in a row under the rest.
		int across = Math.max(0, loose.size() - 1) * 4;
		for (ClickableWidget widget : loose) across += widget.getWidth();
		int at = (width - across) / 2;
		for (ClickableWidget widget : loose) {
			widget.setPosition(at, Math.round(y + foot + 8f * u));
			at += widget.getWidth() + 4;
		}

		IntegratedServer local = client.getServer();
		ServerInfo entry = client.getCurrentServerEntry();
		String name = local != null ? local.getSaveProperties().getLevelName() : entry == null ? "" : entry.isRealm() ? entry.name : LastPlayed.label();
		worldIcon = local != null ? Icons.BOX : Icons.SERVER;
		LastPlayedIcon.refresh(client);
		float k = HEAD * u / 34f;
		SdfFont font = Fonts.semibold();
		float room = w - (HEAD + 40f) * u;
		world = font.trim(name, 7.4f * k * WORDS, room);

		long now = System.nanoTime();
		// Opened now, or back from one of its places: it comes in; only laid out again (another size of the window): it stays.
		if (now - drawnAt > 250_000_000L) {
			openedAt = now;
			for (Part part : parts) {
				part.hover.snap(0f);
				part.press.snap(0f);
			}
			bubble.hide();
		}
		closedAt = 0L;
		return true;
	}

	private static void place(Part part, float x, float y, float w, float h, float radius, float delay) {
		part.place(x, y, w, h, radius);
		part.delay = delay;
		part.widget.setDimensionsAndPosition(Math.round(w), Math.round(h), Math.round(x), Math.round(y));
	}

	/** Breaks a tile's name into two lines where one is too narrow for it. */
	private void write(Part part, float room) {
		SdfFont font = Fonts.medium();
		part.size = 6.1f * u;
		part.line = part.name;
		part.second = "";
		float width = font.width(part.name, part.size);
		if (width <= room) return;
		int best = -1;
		for (int i = part.name.indexOf(' '); i >= 0; i = part.name.indexOf(' ', i + 1)) {
			if (best < 0 || Math.abs(i - part.name.length() / 2) < Math.abs(best - part.name.length() / 2)) best = i;
		}
		if (best > 0) {
			part.line = part.name.substring(0, best);
			part.second = part.name.substring(best + 1);
			width = Math.max(font.width(part.line, part.size), font.width(part.second, part.size));
		}
		if (width > room) part.size *= Math.max(0.72f, room / width);
		part.line = font.trim(part.line, part.size, room);
		part.second = font.trim(part.second, part.size, room);
	}

	/** What a button of the menu is; null for one that is no button with a name (another mod draws it itself). */
	@Nullable
	private static Part part(ClickableWidget widget) {
		if (MessagesUi.isPauseKey(widget)) {
			return new Part(Icons.MESSAGE_CIRCLE, MenuClock.polish(MinecraftClient.getInstance()) ? "Wiadomości" : "Messages", widget, Kind.TILE, true);
		}
		if (!(widget instanceof ButtonWidget) || widget.getMessage() == null) return null;
		String key = widget.getMessage().getContent() instanceof TranslatableTextContent text ? text.getKey() : "";
		String name = widget.getMessage().getString().strip();
		while (name.endsWith(".") || name.endsWith("…")) name = name.substring(0, name.length() - 1).strip();
		if (name.isEmpty()) return null;
		int icon;
		Kind kind = Kind.TILE;
		switch (key) {
			case "menu.returnToGame" -> {
				icon = Icons.PLAY;
				kind = Kind.BACK;
			}
			case "menu.returnToMenu", "menu.disconnect" -> {
				icon = Icons.LOG_OUT;
				kind = Kind.QUIT;
			}
			case "menu.sendFeedback", "menu.feedback" -> {
				icon = Icons.MESSAGE_SQUARE;
				kind = Kind.SMALL;
			}
			case "menu.reportBugs" -> {
				icon = Icons.BUG;
				kind = Kind.SMALL;
			}
			case "gui.advancements" -> icon = Icons.TROPHY;
			case "gui.stats" -> icon = Icons.CHART_BAR;
			case "menu.options" -> icon = Icons.SETTINGS;
			case "menu.shareToLan" -> icon = Icons.RADIO_TOWER;
			case "menu.playerReporting" -> icon = Icons.USERS;
			case "menu.server_links" -> icon = Icons.EXTERNAL_LINK;
			case "menu.custom_options" -> icon = Icons.LIST;
			default -> {
				if (key.startsWith("modmenu")) {
					icon = Icons.PUZZLE;
					name = "Mods";
				} else {
					// A picture of a button (another mod's round or square one) stays as it is.
					if (widget.getWidth() < 40) return null;
					icon = Icons.CIRCLE_DOT;
				}
			}
		}
		return new Part(icon, name, widget, kind, false);
	}

	// ------------------------------------------------------------------ drawing

	/** What lies between the world and the menu, in place of the game's blur and darkening. */
	public static void background(DrawContext ctx, Screen screen) {
		if (open != null) open.drawnAt = System.nanoTime();
		WorldMenus.behind(ctx, screen.width, screen.height);
	}

	/** Draws one of the menu's buttons; false when the widget is none of them. */
	public static boolean draw(DrawContext ctx, ClickableWidget widget) {
		PauseMenu menu = open;
		if (menu == null || MinecraftClient.getInstance().currentScreen != menu.screen) return false;
		for (int i = 0; i < menu.parts.size(); i++) {
			Part part = menu.parts.get(i);
			if (part.widget != widget) continue;
			boolean over = widget.isHovered() && widget.active;
			boolean lit = over || widget.isFocused();
			float hover = part.hover.target(lit ? 1f : 0f).get();
			boolean held = over && MinecraftClient.getInstance().mouse.wasLeftButtonClicked();
			float press = part.press.target(held ? 1f : 0f).get();
			float t = Anim.clamp01(((System.nanoTime() - menu.openedAt) / 1.0e9f - part.delay) / OPEN_SECONDS);
			menu.draw(ctx, part, hover, press, 0.86f + 0.14f * Anim.easeOutBack(t), Anim.clamp01(t * 2.4f));
			// The last one drawn lies over the rest: the name of a small one under it.
			if (i == menu.parts.size() - 1) menu.bubble.render(ctx, menu.screen.width, menu.u, menu.pointed());
			return true;
		}
		return false;
	}

	@Nullable
	private Part pointed() {
		for (Part part : parts) if (part.kind == Kind.SMALL && (part.widget.isHovered() || part.widget.isFocused())) return part;
		return null;
	}

	private void draw(DrawContext ctx, Part part, float hover, float press, float pop, float alpha) {
		if (alpha <= 0.004f) return;
		float s = pop * (1f + (part.kind == Kind.BACK || part.kind == Kind.QUIT ? 0.012f : 0.045f) * hover - 0.05f * press);
		float w = part.w * s;
		float h = part.h * s;
		float cx = part.x + part.w / 2f;
		float cy = part.y + part.h / 2f;
		float x = cx - w / 2f;
		float y = cy - h / 2f;
		boolean off = !part.widget.active;
		float before = Render2D.alpha();
		Render2D.setAlpha(before * alpha);
		plate(ctx, x, y, w, h, Math.min(part.radius * s, h / 2f), hover, press);
		if (off) Render2D.setAlpha(before * alpha * 0.45f);
		int ink = ColorUtil.lerp(0xF0FFFFFF, 0xFFFFFFFF, hover);
		switch (part.kind) {
			case BACK -> MenuDock.content(ctx, worldIcon, world.isEmpty() ? "" : part.name, world.isEmpty() ? part.name : world, x, y, w, h, h / 34f, WORDS, hover);
			case TILE -> {
				boolean two = !part.second.isEmpty();
				Render2D.icon(ctx, part.icon, cx, y + h * (two ? 0.33f : 0.38f), 15f * u * s, ink);
				SdfFont font = Fonts.medium();
				int words = ColorUtil.lerp(0xDCFFFFFF, 0xFFFFFFFF, hover);
				float size = part.size * s;
				if (two) {
					Render2D.textCentered(ctx, font, part.line, cx, Render2D.middle(font, y + h * 0.66f, size), size, words);
					Render2D.textCentered(ctx, font, part.second, cx, Render2D.middle(font, y + h * 0.82f, size), size, words);
				} else {
					Render2D.textCentered(ctx, font, part.line, cx, Render2D.middle(font, y + h * 0.75f, size), size, words);
				}
				if (part.messages) MessagesUi.badge(ctx, x + w - 10f * u, y + 10f * u, Messages.unread());
			}
			case QUIT -> {
				SdfFont font = Fonts.semibold();
				float size = 6.9f * u * s;
				String text = font.trim(part.name, size, w - 34f * u);
				float icon = 9.5f * u * s;
				float gap = 5f * u;
				float left = cx - (icon + gap + font.width(text, size)) / 2f;
				int color = ColorUtil.lerp(ink, 0xFFFF7D87, hover);
				Render2D.icon(ctx, part.icon, left + icon / 2f, cy, icon, color);
				Render2D.textMiddle(ctx, font, text, left + icon + gap, cy, size, color);
			}
			case SMALL -> Render2D.icon(ctx, part.icon, cx, cy, 10.5f * u * s, ink);
		}
		Render2D.setAlpha(before);
	}

	/** A tile's glass, which lights up under the pointer (solid in the dark look). */
	private static void plate(DrawContext ctx, float x, float y, float w, float h, float radius, float hover, float press) {
		Ui.panelShadow(ctx, x, y, w, h, radius);
		if (Ui.glass()) {
			int tint = ColorUtil.lerp(Theme.smoke(), 0x46FFFFFF, 0.55f * hover * (1f - 0.6f * press));
			if (Render2D.reglass(ctx, x, y, w, h, radius, 0, tint, 0.28f * hover, 0f, 1f)) return;
		}
		int fill = ColorUtil.lerp(0xFA141416, 0xFC2B2B30, hover * (1f - 0.5f * press));
		Render2D.round(ctx, x, y, w, h, radius, fill);
		Render2D.outline(ctx, x, y, w, h, radius, 1f, ColorUtil.withAlpha(0xFFFFFF, Math.round(28 + 24 * hover)));
	}

	/** One of the menu's places has just been opened: the tiles fade under it. */
	static void leave(DrawContext ctx) {
		PauseMenu menu = open;
		if (menu == null) return;
		long now = System.nanoTime();
		if (menu.closedAt == 0L) {
			if (now - menu.drawnAt > 250_000_000L) return;
			menu.closedAt = now;
		}
		float t = (now - menu.closedAt) / 1.0e9f / LEAVE_SECONDS;
		if (t >= 1f) return;
		float e = Anim.easeOutCubic(t);
		for (Part part : menu.parts) menu.draw(ctx, part, part.hover.target(0f).get(), part.press.target(0f).get(), 1f + 0.05f * e, 1f - e);
	}

	/** The game went on: the menu fades over it, from the HUD. */
	private static void ghost(DrawContext ctx) {
		PauseMenu menu = open;
		if (menu == null) return;
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.currentScreen != null) return;
		long now = System.nanoTime();
		if (menu.closedAt == 0L) {
			// Only from the menu itself, not from a place opened out of it.
			if (now - menu.drawnAt > 250_000_000L) {
				open = null;
				return;
			}
			menu.closedAt = now;
		}
		float t = (now - menu.closedAt) / 1.0e9f / CLOSE_SECONDS;
		if (t >= 1f) {
			open = null;
			return;
		}
		float e = Anim.easeInOutSine(t);
		for (Part part : menu.parts) menu.draw(ctx, part, part.hover.target(0f).get(), part.press.target(0f).get(), 1f - 0.07f * e, 1f - e);
	}
}
