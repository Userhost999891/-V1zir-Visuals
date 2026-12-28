package dev.v1zir.visuals.gui.menu;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.account.Accounts;
import dev.v1zir.visuals.chat.Messages;
import dev.v1zir.visuals.controller.KeyNavigation;
import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.discord.DiscordNotes;
import dev.v1zir.visuals.gui.discord.DiscordScreen;
import dev.v1zir.visuals.gui.messages.MessagesScreen;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.DiscordModule;
import dev.v1zir.visuals.module.impl.client.MainMenuModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.wallpaper.WallpaperRenderer;
import dev.v1zir.visuals.render.wallpaper.WallpaperStyle;
import dev.v1zir.visuals.render.wallpaper.Wallpapers;
import dev.v1zir.visuals.render.winter.WinterGui;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.AddServerScreen;
import net.minecraft.client.gui.screen.multiplayer.DirectConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerServerListWidget;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.screen.world.WorldListWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Replacement title screen, laid out like a desktop: the time in big glass digits over an animated wallpaper, the places
 * to go in a dock at the bottom ({@link MenuDock}), the account and the small things in capsules at the top
 * ({@link MenuBar}). It opens on the {@link LockScreen}, which has a wallpaper of its own; as that slides away the dock
 * and the capsules come in, and a swipe up from an empty spot brings the lock screen back. Holding the mouse button on an
 * empty spot of either screen opens the {@link WallpaperEditor} for it.
 * <p>
 * A place opens out of its tile: the tile's glass grows until it fills the screen ({@link MenuPane}) and the next screen
 * comes up on it ({@link ScreenTransition}); back from there the glass goes back into the tile. The classes of the screens
 * are loaded in the background while the menu shows, so opening them the first time does not stall a frame.
 */
public final class V1zirMainMenu extends Screen implements KeyNavigation {
	/** How long a tile's glass takes to fill the screen, and to go back into the tile; and how long quitting fades. */
	private static final float OPEN_SECONDS = 0.38f;
	private static final float HOME_SECONDS = 0.42f;
	private static final float QUIT_SECONDS = 0.26f;
	/** How far a pane has opened when it covers the whole screen (it goes on past its edges). */
	private static final float FILLED = 0.955f;
	private static boolean playedIntro;
	private static boolean warmedUp;

	private final MenuDock dock = new MenuDock();
	private final MenuBar bar = new MenuBar();
	private final LockScreen lock = new LockScreen();
	private final MenuClock clock = new MenuClock();
	private final LongPress hold = new LongPress();
	private final WallpaperEditor editor = new WallpaperEditor();
	/** The accounts dropdown under the capsule of the account in use. */
	private final AccountsPanel accounts = new AccountsPanel();
	/** The press that opened the wallpaper picker is still held: letting go of it does nothing. */
	private boolean swallowRelease;
	private final Anim parallaxX = new Anim(0f, 3.5f);
	private final Anim parallaxY = new Anim(0f, 3.5f);
	/** 1 for the first intro of the session, shorter when coming back to the menu later. */
	private final float introScale;
	private long introStart = -1L;
	private long lastFrame = System.nanoTime();
	/** What the left mouse button went down on; it does its thing when let go over it. */
	@Nullable
	private Spot pressed;
	/** What the keys (Tab or the arrow keys) are on, or -1: the dock's tiles, then the bar's. */
	private int focused = -1;
	/** Where the menu is leaving for (null when staying), out of which spot, how far it has left (0 to 1), whether it is gone. */
	@Nullable
	private Runnable leavingTo;
	@Nullable
	private Spot source;
	private float leave;
	private boolean left;
	/** On the way home: how much of the pane there still is (1 all of it, 0 back in its tile). */
	private float homing;
	/** Quitting: how far the screen has faded (0 to 1), below 0 while not. */
	private float quitting = -1f;

	public V1zirMainMenu() {
		super(Text.literal(V1zir.NAME));
		introScale = playedIntro ? 0.45f : 1f;
		playedIntro = true;
		BootScreen.menuShown();
	}

	/** All lengths of the menu are for a screen 360 high (and 600 wide) and grow with it. */
	static float unit(int width, int height) {
		return Math.max(0.62f, Math.min(2.4f, Math.min(height / 360f, width / 600f)));
	}

	private float unit() {
		return unit(width, height);
	}

	@Override
	protected void init() {
		if (Theme.ps5()) {
			// The PS5 style theme was picked: its own menu.
			client.setScreen(MainMenus.create());
			return;
		}
		pressed = null;
		warmUp();
		// The account chosen last comes back before anything shows the player's name or head.
		Accounts.init(client);

		List<MenuDock.Item> items = new ArrayList<>();
		// The world or server played last, if it is still there, one click away.
		if (LastPlayed.available(client)) {
			LastPlayedIcon.refresh(client);
			items.add(item(LastPlayed.server ? Icons.SERVER : Icons.BOX, LastPlayed.label(), () -> LastPlayed.join(client, this), true));
		}
		int first = items.size();
		items.add(item(Icons.USER, label("menu.singleplayer"), () -> show(() -> new SelectWorldScreen(this)), false));
		items.add(item(Icons.USERS, label("menu.multiplayer"), () -> show(() -> new MultiplayerScreen(this)), false));
		if (!client.isDemo()) items.add(item(Icons.GLOBE, label("menu.online"), () -> show(() -> new RealmsMainScreen(this)), false));
		if (FabricLoader.getInstance().isModLoaded("modmenu")) items.add(item(Icons.PUZZLE, "Mods", this::openModMenu, false));
		items.add(item(Icons.SETTINGS, label("menu.options"), () -> show(() -> new OptionsScreen(this, client.options)), false));
		MenuDock.Item quit = new MenuDock.Item(Icons.POWER, label("menu.quit"), () -> quitting = 0f, true, false);
		quit.apart = true;
		items.add(quit);
		if (first > 0) items.get(first).apart = true;
		dock.set(items, MenuClock.polish(client) ? "Kontynuuj" : "Continue");

		boolean polish = MenuClock.polish(client);
		List<MenuBar.Cell> cells = new ArrayList<>();
		cells.add(cell(Icons.MESSAGE_CIRCLE, polish ? "Wiadomości" : "Messages", () -> new MessagesScreen(this, null, null), Messages::unread, () -> false));
		// Discord while Discord Overlay is on: a click opens Discord's window in the game. A green dot while its messages
		// come into the game, and how many were not seen yet.
		if (DiscordModule.on()) cells.add(cell(Icons.DISCORD, "Discord", () -> DiscordScreen.entry(this), DiscordModule::unseen, DiscordNotes::working));
		cells.add(cell(Icons.LANGUAGES, label("options.language.title"),
			() -> new LanguageOptionsScreen(this, client.options, client.getLanguageManager()), () -> 0, () -> false));
		cells.add(new MenuBar.Cell(Icons.IMAGE, polish ? "Tapeta" : "Wallpaper", () -> startEditing(false)));
		bar.set(accounts::toggle, cells);
		if (focused >= spots().size()) focused = -1;

		lock.init(client, () -> items.get(first).action.run(), () -> items.get(first + 1).action.run(), () -> items.getFirst().action.run());
		if (left) {
			// Back from the screen it left for: its pane goes back into the tile it came out of.
			lock.settle();
			comeHome();
		} else {
			leavingTo = null;
			leave = 0f;
		}
	}

	/** A place in the dock: the tile's glass opens, then action goes there. */
	private MenuDock.Item item(int icon, String name, Runnable action, boolean wide) {
		MenuDock.Item[] item = new MenuDock.Item[1];
		item[0] = new MenuDock.Item(icon, name, () -> open(item[0], action), false, wide);
		return item[0];
	}

	/** One of the small things at the top: a place that opens the same way. */
	private MenuBar.Cell cell(int icon, String name, Supplier<Screen> screen, IntSupplier count,
							  BooleanSupplier live) {
		MenuBar.Cell[] cell = new MenuBar.Cell[1];
		cell[0] = new MenuBar.Cell(icon, name, () -> open(cell[0], () -> show(screen)), count, live);
		return cell[0];
	}

	/** Everything the keys go through, in their order: the dock, the account, the small things. */
	private List<Spot> spots() {
		List<Spot> spots = new ArrayList<>(dock.items());
		spots.add(bar.account());
		spots.addAll(bar.cells());
		return spots;
	}

	private void openModMenu() {
		try {
			Class<?> screen = Class.forName("com.terraformersmc.modmenu.gui.ModsScreen");
			Screen mods = (Screen) screen.getConstructor(Screen.class).newInstance(this);
			show(() -> mods);
		} catch (ReflectiveOperationException | ClassCastException e) {
			V1zir.LOGGER.warn("Could not open Mod Menu", e);
		}
	}

	/** A button's name in the game's language, without the trailing dots some of them have ("Options..."). */
	private static String label(String key) {
		String text = Text.translatable(key).getString().strip();
		while (text.endsWith(".") || text.endsWith("…")) text = text.substring(0, text.length() - 1).strip();
		return text;
	}

	/** Leaves the menu: the spot's glass fills the screen, then action goes to the next one. */
	private void open(Spot from, Runnable action) {
		if (leavingTo != null || quitting >= 0f) return;
		leavingTo = action;
		source = from;
		leave = homing > 0f ? homing : 0f;
		homing = 0f;
		pressed = null;
		accounts.close();
	}

	/** The next screen comes in on the pane that fills the screen. */
	private void show(Supplier<Screen> next) {
		Screen screen = next.get();
		ScreenTransition.enter(screen);
		client.setScreen(screen);
	}

	/** Back at the menu: the pane goes back into the spot it came out of (the one there now, after a change of size). */
	private void comeHome() {
		left = false;
		leavingTo = null;
		leave = 0f;
		homing = 1f;
		if (source == null) return;
		int icon = source.icon;
		for (Spot spot : spots()) if (spot.icon == icon) source = spot;
	}

	/**
	 * Loads the classes of the screens the menu opens, and what their declarations name, on a background thread once
	 * per game: the first opening of the world or server list then has nothing to load. Loading runs no static
	 * initialisers, so nothing of the game is touched off its thread.
	 */
	private static void warmUp() {
		if (warmedUp) return;
		warmedUp = true;
		Thread thread = new Thread(() -> {
			Class<?>[] screens = {SelectWorldScreen.class, WorldListWidget.class, CreateWorldScreen.class, MultiplayerScreen.class,
				MultiplayerServerListWidget.class, ServerList.class, AddServerScreen.class, DirectConnectScreen.class, OptionsScreen.class,
				LanguageOptionsScreen.class, RealmsMainScreen.class};
			for (Class<?> type : screens) {
				try {
					type.getDeclaredMethods();
					type.getDeclaredFields();
					for (Class<?> inner : type.getDeclaredClasses()) {
						inner.getDeclaredMethods();
						inner.getDeclaredFields();
					}
				} catch (Throwable ignored) {
					// Whatever did not load now loads when the screen opens, as it did before.
				}
			}
		}, "V1zir menu warm-up");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		thread.start();
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		// The wallpaper is drawn in render().
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float deltaTicks) {
		ThemeModule theme = ModuleManager.get(ThemeModule.class);
		if (theme != null) theme.apply();
		MainMenuModule module = ModuleManager.get(MainMenuModule.class);
		long now = System.nanoTime();
		float dt = Math.min((now - lastFrame) / 1.0e9f, ScreenTransition.MAX_STEP);
		lastFrame = now;
		// The loading overlay renders this screen with a fake mouse at (0, 0) while it fades out,
		// so mouse input is ignored until it is gone. The intro starts on the first real frame.
		boolean overlay = client.getOverlay() != null;
		boolean firstFrame = introStart < 0L && !overlay;
		if (firstFrame) introStart = now;
		float time = introStart < 0L ? 0f : (now - introStart) / 1.0e9f;
		float t = time / introScale;

		boolean parallax = module == null || module.parallax.on();
		float targetX = parallax ? (mouseX / (float) Math.max(width, 1) - 0.5f) * 2f : 0f;
		float targetY = parallax ? (0.5f - mouseY / (float) Math.max(height, 1)) * 2f : 0f;
		if (firstFrame) {
			parallaxX.snap(targetX);
			parallaxY.snap(targetY);
		} else if (!overlay) {
			parallaxX.target(targetX);
			parallaxY.target(targetY);
		}
		float px = parallaxX.get();
		float py = parallaxY.get();

		WallpaperRenderer.advance(module != null ? module.speed.f() : 1f);
		Render2D.setAlpha(1f);

		clock.update(client, module);
		boolean widgets = module == null || module.widgets.on();
		float open = lock.update(module == null || module.lockScreen.on(), widgets);
		if (!overlay) lock.drag(mouseY, height);
		float pane = pane(dt);
		if (lock.dragged()) hold.cancel();
		if (hold.update(mouseX, mouseY)) startEditing(true);

		// The picker draws first: while it is open (or zooming) its cards stand in for the screen's wallpaper.
		boolean picker = editor.render(ctx, width, height, mouseX, mouseY, px, py);
		Wallpapers.Screen editing = picker ? editor.screen() : null;
		float fade = picker ? editor.contentAlpha() : 1f;
		boolean interactive = !overlay && !lock.locked() && !editor.active() && leavingTo == null && quitting < 0f;
		if (!interactive && !overlay) accounts.close();
		// The lock screen rising over the menu (a swipe up) sends it back as it comes.
		float shown = Anim.clamp01(open) * (1f - 0.6f * lock.risen());
		if (shown > 0.001f) {
			if (editing != Wallpapers.Screen.HOME) {
				WallpaperStyle style = Wallpapers.style(Wallpapers.Screen.HOME);
				int tint = style.tint(WallpaperEditor.LEVEL);
				if (WallpaperRenderer.queueScreen(WallpaperRenderer.HOME, Wallpapers.selected(Wallpapers.Screen.HOME), style, px, py)) {
					WallpaperRenderer.backdrop(WallpaperRenderer.HOME, tint);
					Render2D.wallpaper(ctx, WallpaperRenderer.HOME.textureSetup(), 0f, 0f, width, height, 0f, 0, tint);
				} else {
					Render2D.rect(ctx, 0f, 0f, width, height, 0xFF050505);
				}
			}
			if (editing == Wallpapers.Screen.HOME) editor.pushContentTransform(ctx);
			if (fade > 0.004f && pane < 1f) {
				Render2D.setAlpha(fade);
				WinterGui.snow(ctx, width, height, shown);
				renderHome(ctx, interactive ? mouseX : -10000, interactive ? mouseY : -10000, t, px, py, shown, fade, pane);
			}
			if (editing == Wallpapers.Screen.HOME) ctx.getMatrices().popMatrix();
		}

		// Intro: the wallpaper rises out of black under the lock screen's clock, or under the menu as it comes in.
		boolean locked = lock.visible();
		if (locked && editing != Wallpapers.Screen.LOCK) {
			WallpaperStyle style = Wallpapers.style(Wallpapers.Screen.LOCK);
			int tint = style.tint(WallpaperEditor.LEVEL);
			boolean ready = WallpaperRenderer.queueScreen(WallpaperRenderer.LOCK, Wallpapers.selected(Wallpapers.Screen.LOCK), style, px, py);
			// While its content shows, the lock screen's glass blurs its own wallpaper rather than the home screen's.
			if (ready && lock.contentShown()) WallpaperRenderer.backdrop(WallpaperRenderer.LOCK, tint);
			lock.renderSheet(ctx, width, height, ready ? WallpaperRenderer.LOCK.textureSetup() : null, tint);
		}
		float intro = Anim.easeInOutSine(Anim.progress(t, 0f, 1.1f));
		if (intro < 1f) Render2D.rect(ctx, 0, 0, width, height, ColorUtil.withAlpha(0x000000, Math.round((1f - intro) * 255)));
		if (locked) {
			if (editing == Wallpapers.Screen.LOCK) editor.pushContentTransform(ctx);
			boolean input = !overlay && !editor.active();
			lock.renderContent(ctx, client, width, height, t, time, clock, fade, input ? mouseX : -10000, input ? mouseY : -10000,
				widgets, module == null || module.notification.on());
			if (editing == Wallpapers.Screen.LOCK) ctx.getMatrices().popMatrix();
		}
		if (picker) editor.renderControls(ctx, mouseX, mouseY);
		hold.render(ctx);
		Render2D.setAlpha(1f);
		if (pane > 0f) renderPane(ctx, pane);
		if (quitting >= 0f) Render2D.rect(ctx, 0, 0, width, height, ColorUtil.withAlpha(0x000000, Math.round(255f * Anim.easeInOutSine(quitting))));
	}

	/**
	 * Moves the pane of a place on, opening or going back, and what comes at its end; how far it has opened (0 in its tile,
	 * 1 the whole screen). Quitting fades on the same clock.
	 */
	private float pane(float dt) {
		if (quitting >= 0f) {
			if (quitting >= 1f) client.scheduleStop();
			quitting = Math.min(1f, quitting + dt / QUIT_SECONDS);
		}
		if (leavingTo != null) {
			leave = Math.min(1f, leave + dt / OPEN_SECONDS);
			// Past the screen's edges already: the rest of the way is out of sight, the next screen need not wait for it.
			if (ScreenTransition.spring(leave) >= FILLED && !left) {
				left = true;
				Runnable next = leavingTo;
				// Outside this frame.
				client.execute(() -> {
					next.run();
					// Nothing came of it (the world is gone, say): back into the tile.
					if (client.currentScreen == this && client.getOverlay() == null) comeHome();
				});
			}
			return ScreenTransition.spring(leave);
		}
		if (homing > 0f) homing = Math.max(0f, homing - dt / HOME_SECONDS);
		return 1f - ScreenTransition.spring(1f - homing);
	}

	/** The glass of the place that is opening, t on its way from its tile to the whole screen, its symbol fading in it. */
	private void renderPane(DrawContext ctx, float t) {
		Spot from = source;
		float out = MenuPane.OUT;
		if (from == null || t >= 1f) {
			MenuPane.cover(ctx, width, height);
			return;
		}
		float x = from.x + (-out - from.x) * t;
		float y = from.y + (-out - from.y) * t;
		float right = from.x + from.w + (width + out - from.x - from.w) * t;
		float bottom = from.y + from.h + (height + out - from.y - from.h) * t;
		float u = unit();
		float radius = from.radius + (Math.max(from.radius, 30f * u) - from.radius) * Anim.clamp01(t * 3f);
		// Out of the tile (and into it) it fades over the first bit of its way: the tile itself is under it there.
		float alpha = Anim.clamp01(t / 0.06f);
		Render2D.setAlpha(alpha);
		Render2D.shadow(ctx, x, y + 6f * u * t, right - x, bottom - y, radius, 26f * u, ColorUtil.withAlpha(0x000000, Math.round(110 * t)));
		MenuPane.draw(ctx, x, y, right - x, bottom - y, radius, t);
		float symbol = alpha * (1f - Anim.clamp01((t - 0.05f) / 0.5f));
		if (symbol > 0.004f) {
			Render2D.setAlpha(symbol);
			float size = Math.min(from.w, from.h) * 0.5f * (1f + 2.6f * t);
			Render2D.icon(ctx, from.icon, (x + right) / 2f, (y + bottom) / 2f, size, 0xFFFFFFFF);
		}
		Render2D.setAlpha(1f);
	}

	/** The picker opens for the screen it is made on; held, the mouse button is still down. */
	private void startEditing(boolean held) {
		lock.cancelPress();
		pressed = null;
		swallowRelease = held;
		editor.open(lock.locked() ? Wallpapers.Screen.LOCK : Wallpapers.Screen.HOME, clock.polish());
	}

	/**
	 * The time, the bar and the dock. shown is how far the lock screen has slid away: the time fades in and rises, the bar
	 * comes down from the top and the dock up from the bottom, tile by tile. Under an opening pane it all steps back.
	 */
	private void renderHome(DrawContext ctx, int mouseX, int mouseY, float t, float px, float py, float shown, float fade, float pane) {
		float u = unit();
		Matrix3x2fStack matrices = ctx.getMatrices();
		boolean back = pane > 0.001f;
		if (back) {
			float scale = 1f - 0.05f * pane;
			matrices.pushMatrix();
			matrices.translate(width / 2f, height / 2f);
			matrices.scale(scale, scale);
			matrices.translate(-width / 2f, -height / 2f);
			fade *= 1f - 0.55f * pane;
		}
		float in = Math.min(shown, Anim.progress(t, 0.35f, 0.95f));
		renderTime(ctx, u, Math.min(shown, Anim.easeOutQuart(Anim.progress(t, 0.25f, 0.9f))) * fade, px, py);

		// Under the open accounts panel nothing else is pointed at.
		boolean panel = accounts.over(mouseX / u, mouseY / u);
		int mx = panel ? -10000 : mouseX;
		int my = panel ? -10000 : mouseY;
		List<Spot> spots = focused >= 0 ? spots() : List.of();
		Spot focus = focused >= 0 && focused < spots.size() ? spots.get(focused) : null;
		Render2D.setAlpha(fade);
		dock.render(ctx, width, height, u, in, mx, my, focus instanceof MenuDock.Item item ? item : null, pressed);
		bar.render(ctx, client, accounts, width, u, in, mx, my, focus, pressed);
		// The accounts open under their capsule, as large as the rest.
		Spot account = bar.account();
		matrices.pushMatrix();
		matrices.scale(u, u);
		Targets.scale(u);
		accounts.render(ctx, client, account.x / u, (account.y + account.h) / u + 6f, height / u, Math.round(mouseX / u), Math.round(mouseY / u));
		Targets.scale(1f);
		matrices.popMatrix();
		Render2D.setAlpha(1f);
		if (back) matrices.popMatrix();
	}

	/** The date over the time in big digits, the greeting under them. */
	private void renderTime(DrawContext ctx, float u, float appear, float px, float py) {
		if (appear <= 0.004f) return;
		Render2D.setAlpha(appear);
		float cx = width / 2f - px * 3f * u;
		float baseline = height * 0.395f + py * 2f * u + (1f - appear) * 10f * u;
		float size = clock.big(ctx, cx, baseline, 82f * u, 1f);
		clock.caption(ctx, clock.date, cx, baseline - clock.digitHeight(size) - 12.5f * u, 10f * u, 0xF5FFFFFF);
		if (!clock.greeting.isEmpty()) clock.caption(ctx, clock.greeting, cx, baseline + 16.5f * u, 8.6f * u, 0xE6FFFFFF);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (client.getOverlay() != null || leavingTo != null || quitting >= 0f) return true;
		boolean left = click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT;
		if (editor.active()) {
			if (left) editor.mouseClicked(click.x(), click.y());
			return true;
		}
		if (lock.locked()) {
			if (left) {
				lock.press(click.x(), click.y(), height);
				// Held still on the wallpaper (not on a widget or button), it opens the wallpaper picker.
				if (!lock.occupied(click.x(), click.y())) hold.start(click.x(), click.y());
			}
			return true;
		}
		if (left) {
			if (accounts.shown()) {
				// A click outside the open panel closes it and does nothing else.
				float u = unit();
				if (!accounts.mouseClicked(client, click.x() / u, click.y() / u)) accounts.close();
				return true;
			}
			Spot spot = at(click.x(), click.y());
			if (spot != null) {
				pressed = spot;
				focused = -1;
				return true;
			}
			if (dock.covers(click.x(), click.y())) return true;
			// An empty spot: held long enough, it opens the wallpaper picker; swiped up, it brings the lock screen back.
			hold.start(click.x(), click.y());
			if (lockScreenOn()) lock.pressRaise(click.y());
			return true;
		}
		return super.mouseClicked(click, doubled);
	}

	/** What can be clicked at a point of the home screen; null for nothing. */
	@Nullable
	private Spot at(double x, double y) {
		Spot spot = bar.at(x, y);
		return spot != null ? spot : dock.at(x, y);
	}

	private static boolean lockScreenOn() {
		MainMenuModule module = ModuleManager.get(MainMenuModule.class);
		return module == null || module.lockScreen.on();
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		if (editor.active()) {
			editor.mouseDragged(click.x());
			return true;
		}
		if (lock.locked()) {
			lock.drag(click.y(), height);
			return true;
		}
		if (lock.dragRaise(click.y(), height)) {
			hold.cancel();
			return true;
		}
		return super.mouseDragged(click, offsetX, offsetY);
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			hold.cancel();
			if (swallowRelease) {
				swallowRelease = false;
				return true;
			}
			if (editor.active()) {
				editor.mouseReleased(click.x(), click.y());
				return true;
			}
			lock.release(click.x(), click.y(), height);
			lock.releaseRaise();
			Spot spot = pressed;
			pressed = null;
			// It goes when let go over it, so the press can be seen (and taken back by moving away).
			if (spot != null && at(click.x(), click.y()) == spot) {
				spot.action.run();
				return true;
			}
		}
		return super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (editor.active()) {
			editor.mouseScrolled(verticalAmount != 0 ? verticalAmount : -horizontalAmount);
			return true;
		}
		if (lock.locked()) {
			if (verticalAmount != 0) lock.unlock();
			return true;
		}
		float u = unit();
		if (accounts.mouseScrolled(mouseX / u, mouseY / u, verticalAmount)) return true;
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	/**
	 * The D-pad is the arrow keys on the lock screen (any key opens it) and in the wallpaper picker; otherwise it moves
	 * the pointer to each thing here.
	 */
	@Override
	public boolean keysNow() {
		return lock.locked() || editor.active();
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (leavingTo != null || quitting >= 0f) return true;
		if (editor.active()) {
			editor.keyPressed(input.key());
			return true;
		}
		if (lock.locked()) {
			// Any key opens it, once the loading overlay is gone and the lock screen can be seen.
			if (client.getOverlay() == null) lock.unlock();
			return true;
		}
		if (accounts.keyPressed(client, input.key(), input.modifiers())) return true;
		int key = input.key();
		boolean back = key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP
			|| key == GLFW.GLFW_KEY_TAB && (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
		if (back || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_TAB) {
			int n = spots().size();
			focused = focused < 0 ? (back ? n - 1 : 0) : Math.floorMod(focused + (back ? -1 : 1), n);
			return true;
		}
		if (focused >= 0 && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE)) {
			spots().get(focused).action.run();
			return true;
		}
		return super.keyPressed(input);
	}

	/** Typing goes into the accounts panel's nickname field while it is open. */
	@Override
	public boolean charTyped(CharInput input) {
		if (input.isValidChar() && !lock.locked() && !editor.active() && accounts.charTyped(input.asString())) return true;
		return super.charTyped(input);
	}

	@Override
	public void tick() {
		lock.tick();
	}

	@Override
	public void removed() {
		editor.dispose();
		lock.dispose();
		swallowRelease = false;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
