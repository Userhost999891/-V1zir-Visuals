package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.render.winter.WinterGui;
import com.google.gson.JsonObject;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.config.ConfigManager;
import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.discord.DiscordNotes;
import dev.v1zir.visuals.gui.discord.DiscordScreen;
import dev.v1zir.visuals.gui.messages.MessagesUi;
import dev.v1zir.visuals.gui.UiSounds;
import dev.v1zir.visuals.gui.hud.HudDrag;
import dev.v1zir.visuals.gui.hud.bk.BkIsland;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.optimize.HitchMonitor;
import dev.v1zir.visuals.pack.PackMixer;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.module.impl.client.DiscordModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.module.impl.hud.HudModule;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.FrameUniforms;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Logo;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The click GUI: one compact black window over the world, in the manner of bkclient's dark one. Its bar holds the
 * logo, the client's name and the page, and the buttons that close it; dragging the bar moves the window (a double
 * click puts it back in the middle). The sidebar runs down its left (search, the tabs, the profile); the selected
 * tab's title and filters head the content, its modules below as a grid of cards. A card's settings slide in as a
 * column on the right. The Settings tab holds the theme editor and the GUI's own options, and the HUD editor is
 * reached from the Hud tab.
 * <p>
 * With the 3D window (ClickGuiModule) the window is a pane of glass floating in the world in front of you
 * ({@link FloatingWindow}, drawn by {@link WindowTransition}): it flies in, hovers, swings as it is dragged and flies
 * off as the GUI closes. The pointer is taken onto the pane wherever it is, so all of it stays clickable as it moves.
 * <p>
 * Switching tabs slides the content in from the side the new tab lies on. Resting on a card brings up
 * a tooltip; its star makes it a favourite. The sidebar footer opens the config profiles. Keys: arrows
 * move a focus ring over the cards (also through search results), Enter toggles the focused module
 * (Shift+Enter opens its settings), Tab and Shift+Tab switch tabs, Escape closes what is open.
 */
public final class ClickGuiScreen extends Screen {
	private static final Category[] TABS = Category.values();
	/** Height of the content's header row (title, count, filters). */
	private static final float HEADER = 20f;
	/** Size of the content's title. */
	private static final float TITLE = 9f;
	/** Height of the window's bar, and of its buttons, their width and the close button's red. */
	private static final float BAR = 17f;
	private static final float BUTTON_W = 15f;
	private static final float BUTTON_H = 11f;
	private static final int CLOSE_RED = 0xE5484D;
	/** Height of the Edit layout button in the Hud tab's header. */
	private static final float EDIT_H = 16f;
	/** Size of the Discord button at the header's right end, and Discord's colour. */
	private static final float DISCORD_D = 16f;
	private static final int DISCORD = 0xFF5865F2;
	/** Inset of the sidebar from the window's edge. */
	private static final float INSET = 4f;
	/** The HUD editor's name tags: height, text size and the colour of a disabled element's. */
	private static final float TAG_H = 11f;
	private static final float TAG_TEXT = 6.5f;
	private static final int TAG_OFF = 0xFF75767C;
	/** The HUD editor's toolbar: height, and its top's distance from the screen's bottom. */
	private static final float BAR_H = 22f;
	private static final float BAR_BOTTOM = 66f;
	/** Selected sub-category chip of every tab. */
	private static final Map<Category, String> SUBS = new EnumMap<>(Category.class);
	/** Selected tab (Category ordinal); static so it is remembered between openings. */
	private static int tab;
	/** Where the window was dragged to, from the middle (window space); kept between openings and saved. */
	private static float offsetX;
	private static float offsetY;

	private final List<ModuleCard> cards = new ArrayList<>();
	private final ModuleGrid[] grids = new ModuleGrid[TABS.length];
	private final ModuleGrid searchGrid;
	private final SettingsPage settingsPage;
	private final KnivesPage knivesPage;
	private final CosmeticsPage cosmeticsPage;
	private final PacksPage packsPage;
	private final CharactersPage charactersPage;
	private final PetsPage petsPage;
	private final EmotesPage emotesPage;
	private final Sidebar sidebar = new Sidebar(tab);
	private final SettingsDrawer drawer = new SettingsDrawer();
	private final Anim open;
	private final Anim editor = new Anim(0f, 12f);
	private final Anim editButtonHover = new Anim(0f, 22f);
	private final Anim doneHover = new Anim(0f, 22f);
	private final Anim discordHover = new Anim(0f, 22f);
	private final Anim closeHover = new Anim(0f, 22f);
	private final Anim minimiseHover = new Anim(0f, 22f);
	/** The window as a pane floating in the world (the 3D window), and whether this frame drew it so. */
	private final FloatingWindow body = new FloatingWindow();
	private boolean floatingNow;
	/** The pointer taken onto the window (screen GUI coordinates), and that in window space for an input event. */
	private double pointerX;
	private double pointerY;
	private double eventX;
	private double eventY;
	private final double[] point = new double[2];
	private final float[] rect = new float[5];
	/** Dragging the window by its bar: where the drag began (screen) and the offset then; when the bar was last pressed. */
	private boolean draggingBar;
	private double grabX;
	private double grabY;
	private float grabOffsetX;
	private float grabOffsetY;
	private long barPressedAt;
	/** 1 or -1 right after a tab switch (the side the new tab lies on), springing to 0: the content slides in. */
	private final Anim tabSlide = new Anim(0f, 12f);
	private final CardTooltip tooltip = new CardTooltip();
	private final Label titleWidth = new Label();
	private final Label countWidth = new Label();
	private final Label editWidth = new Label();
	private final Label toolbarWidth = new Label();
	private final Label toolbarTitleWidth = new Label();
	private String search = "";
	private boolean searchFocused;
	/**
	 * The key that was just bound, until it is let go: the letter it types right after it and its repeats while held
	 * go nowhere (not into the search, nor a held Escape on to closing the GUI).
	 */
	private int boundKey = GLFW.GLFW_KEY_UNKNOWN;
	private boolean initialized;
	private int lastMouseX;
	private int lastMouseY;
	private boolean hudEditor;
	@Nullable
	private ModuleCard pressedCard;
	@Nullable
	private HudModule draggingHud;
	// The HUD editor's frame: the places taken (x, y, w, h each: the enabled elements, the toolbar and the tags laid
	// out so far), the tags shown and their owners, the last tag place found and the toolbar's bounds.
	private float[] taken = new float[4 * 64];
	private int takenCount;
	private HudModule[] tagOwners = new HudModule[32];
	private float[] tagSpots = new float[4 * 32];
	/** Where the Dynamic Island is (BkIsland.bounds), refilled every frame. */
	private final float[] island = new float[4];
	private int tagCount;
	private float tagX;
	private float tagY;
	private float barX;
	private float barW;
	/** "n modules" under the content title, rebuilt only when the count changes. */
	private String countText = "";
	private int countFor = Integer.MIN_VALUE;
	// Layout of the last frame (window space).
	private float winX;
	private float winY;
	private float winW;
	private float winH;
	private float contentX;
	private float contentY;
	private float contentW;
	private float contentH;
	private float sideW;
	private float editX;
	private float editW;
	/** The bar's buttons: their top, and the left of each. */
	private float buttonY;
	private float closeX;
	private float minimiseX;
	/** The Discord button's top left corner. */
	private float discordX;
	private float discordY;
	private float doneX;
	private float doneY;
	private float doneW;

	public ClickGuiScreen() {
		super(Text.literal(dev.v1zir.visuals.V1zir.NAME));
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		open = new Anim(0f, 9f * (gui != null ? gui.speed() : 1f));
		List<ModuleCard> clientCards = new ArrayList<>();
		for (Module module : ModuleManager.all()) {
			ModuleCard card = new ModuleCard(module);
			cards.add(card);
			// Click GUI and Theme live on the Settings page itself; the other client modules show as cards.
			if (module.category() == Category.SETTINGS && !(module instanceof ClickGuiModule) && !(module instanceof ThemeModule)) clientCards.add(card);
		}
		for (Category category : TABS) {
			if (category == Category.SETTINGS) continue;
			List<ModuleCard> tabCards = new ArrayList<>();
			for (ModuleCard card : cards) if (card.module.category() == category) tabCards.add(card);
			grids[category.ordinal()] = new ModuleGrid(tabCards, category.subCategories(), true, SUBS.get(category));
		}
		searchGrid = new ModuleGrid(cards, List.of(), false, null);
		settingsPage = new SettingsPage(clientCards);
		knivesPage = new KnivesPage(drawer::show);
		cosmeticsPage = new CosmeticsPage(drawer::show);
		packsPage = new PacksPage();
		charactersPage = new CharactersPage(drawer::show);
		petsPage = new PetsPage(drawer::show);
		emotesPage = new EmotesPage(drawer::show);
		if (category() == Category.PACKS) PackMixer.refresh();
		boolean animate = gui == null || gui.animations.on();
		for (ModuleGrid grid : grids) if (grid != null) grid.show(animate);
	}

	/** Opens straight into the HUD editor (Hud tab underneath). */
	public static ClickGuiScreen hudEditor() {
		tab = Category.HUD.ordinal();
		ClickGuiScreen screen = new ClickGuiScreen();
		screen.hudEditor = true;
		screen.editor.snap(1f);
		return screen;
	}

	/** Slides in the settings column of a module (as a right click on its card does). */
	public void openSettings(Module module) {
		drawer.show(module);
	}

	/** True while HUD elements are being placed: they then draw a preview even without content. */
	public boolean isHudEditor() {
		return hudEditor;
	}

	private Category category() {
		return TABS[Math.max(0, Math.min(TABS.length - 1, tab))];
	}

	/** A search over all modules; on the Packs tab the query filters its textures instead. */
	private boolean searching() {
		return !search.isEmpty() && category() != Category.PACKS;
	}

	// ------------------------------------------------------------------ layout & transforms

	private float baseScale() {
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		return gui != null ? gui.scale.f() : 1f;
	}

	/** Window space: the screen divided by the GUI scale setting, centred. */
	private float spaceW() {
		return width / baseScale();
	}

	private float spaceH() {
		return height / baseScale();
	}

	private double toSpaceX(double mx) {
		return (mx - width / 2.0) / baseScale() + spaceW() / 2.0;
	}

	private double toSpaceY(double my) {
		return (my - height / 2.0) / baseScale() + spaceH() / 2.0;
	}

	private void layout() {
		float sw = spaceW();
		float sh = spaceH();
		winW = Math.min(sw - 16f, Math.max(400f, Math.min(620f, sw * 0.6f)));
		winH = Math.min(sh - 16f, Math.max(270f, Math.min(396f, sh * 0.72f)));
		float baseX = (sw - winW) / 2f;
		float baseY = (sh - winH) / 2f;
		// Where its bar dragged it, never so far that the bar leaves the screen.
		offsetX = Math.max(-(baseX + winW - 80f), Math.min(sw - 80f - baseX, offsetX));
		offsetY = Math.max(-baseY, Math.min(sh - BAR - 6f - baseY, offsetY));
		winX = Math.round(baseX + offsetX);
		winY = Math.round(baseY + offsetY);
		sideW = Sidebar.width(winW);
		contentX = winX + INSET + sideW + 10f;
		contentY = winY + BAR + 1f;
		contentW = winX + winW - 10f - contentX;
		contentH = winY + winH - 8f - contentY;
	}

	/** Window rectangle in screen GUI coordinates (x, y, w, h) and the window's scale, for the transitions. */
	void windowRect(float[] out) {
		layout();
		float s = baseScale();
		out[0] = width / 2f + (winX - spaceW() / 2f) * s;
		out[1] = height / 2f + (winY - spaceH() / 2f) * s;
		out[2] = winW * s;
		out[3] = winH * s;
		out[4] = s;
	}

	/** The window as a pane in the world (the 3D window). */
	FloatingWindow body() {
		return body;
	}

	/** Whether the GUI's window is the 3D window (and it can be drawn so). */
	private static boolean window3d(@Nullable ClickGuiModule gui) {
		return gui != null && gui.animations.on() && gui.openAnimation.is(ClickGuiModule.OPEN_WINDOW) && WindowTransition.available();
	}

	/**
	 * Takes the pointer (screen GUI coordinates) onto the window: the place on the window under it as the window is
	 * drawn now (the 3D window may be anywhere and turned), into pointerX and pointerY.
	 */
	private void pointer(double mx, double my) {
		pointerX = mx;
		pointerY = my;
		if (!floatingNow || client == null) return;
		double sf = client.getWindow().getScaleFactor();
		if (body.unproject(mx * sf, my * sf, point)) {
			pointerX = point[0] / sf;
			pointerY = point[1] / sf;
		} else {
			pointerX = -10000.0;
			pointerY = -10000.0;
		}
	}

	/** An input event's pointer taken onto the window, in window space (eventX, eventY). */
	private void at(double mx, double my) {
		pointer(mx, my);
		eventX = toSpaceX(pointerX);
		eventY = toSpaceY(pointerY);
	}

	// ------------------------------------------------------------------ rendering

	@Override
	protected void init() {
		if (initialized) return;
		// First showing: the 3D open draws the window through WindowTransition; anything else stops a close still playing.
		initialized = true;
		// How smoothly its frames come while it is open goes to the log as it closes (HitchMonitor).
		HitchMonitor.sessionStart(hudEditor ? "HUD editor" : "Click GUI");
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		if (!hudEditor && window3d(gui)) {
			// The 3D window flies in; if the last one is still flying off, it comes back from where that one is.
			FloatingWindow flying = WindowTransition.flying();
			if (flying != null) body.continueFrom(flying);
			else body.launch();
		}
		WindowTransition.finish();
	}

	@Override
	public void removed() {
		HitchMonitor.sessionEnd();
		super.removed();
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float deltaTicks) {
		ThemeModule theme = ModuleManager.get(ThemeModule.class);
		if (theme != null) theme.apply();
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		boolean animations = gui == null || gui.animations.on();
		if (!animations) open.snap(1f);
		float t = open.target(1f).get();
		float edit = editor.target(hudEditor ? 1f : 0f).get();
		// The keyboard focus goes as soon as the mouse moves.
		if (mouseX != lastMouseX || mouseY != lastMouseY) {
			ModuleGrid grid = activeGrid();
			if (grid != null) grid.clearFocus();
		}
		lastMouseX = mouseX;
		lastMouseY = mouseY;
		// The 3D window moves on before anything is drawn, so the pointer is found on it where it is now.
		boolean threeD = window3d(gui);
		boolean floating = threeD && gui.floating.on() && !hudEditor;
		if (threeD && edit < 0.999f && client != null) {
			windowRect(rect);
			float sf = (float) client.getWindow().getScaleFactor();
			body.alpha = 1f - edit;
			body.update(rect[0] * sf, rect[1] * sf, rect[2] * sf, rect[3] * sf, mouseX * sf, mouseY * sf, floating, draggingBar, gui.speed());
		}
		// It is drawn as the pane while it hovers or moves (or fades for the HUD editor), and as it is once it stands still.
		boolean pane = threeD && edit < 0.999f && (floating || edit > 0.001f || !body.still());
		floatingNow = pane;
		pointer(mouseX, mouseY);
		if (edit < 0.999f) FrameUniforms.cursor(pointerX, pointerY);

		// The blurred world behind the window, only lightly dimmed; the HUD editor shows the plain game.
		if (gui == null || gui.dimBackground.on()) {
			Render2D.setAlpha(t * (1f - edit));
			boolean inWorld = client != null && client.world != null;
			// The close animations (WindowTransition) redraw this backdrop while they fade it. Behind clear glass the
			// world stays sharp, only a little dimmed.
			if (inWorld && Theme.style() == Theme.Style.GLASS) Render2D.rect(ctx, 0, 0, width, height, 0x30000000);
			else if (inWorld && BackdropBlur.available()) Render2D.glass(ctx, 0, 0, width, height, 0, 0x34000000);
			else Render2D.rect(ctx, 0, 0, width, height, inWorld ? 0x80000000 : 0xB0000000);
		}
		Render2D.setAlpha(t * (1f - edit));
		WinterGui.snow(ctx, width, height, 1f);
		if (edit < 0.999f) {
			DrawContext target = pane ? WindowTransition.floatTarget(body, mouseX, mouseY) : null;
			floatingNow = target != null;
			if (target != null) {
				drawWindow(target, mouseX, mouseY, 1f, 1f, 0f, false);
			} else if (threeD) {
				drawWindow(ctx, mouseX, mouseY, 1f - edit, 1f, 0f, true);
			} else {
				// Normal open: the window grows from 94 % and rises into place while it fades in.
				float k = (0.94f + 0.06f * t) * (1f - 0.05f * edit);
				drawWindow(ctx, mouseX, mouseY, t * (1f - edit), k, (1f - t) * 10f, true);
			}
		}
		if (edit > 0.001f) {
			Render2D.setAlpha(edit);
			renderHudEditor(ctx, mouseX, mouseY);
		}
		Render2D.setAlpha(1f);
	}

	/**
	 * Draws the window in its own transform: scale around the screen centre and a vertical offset. Mouse coordinates
	 * are screen coordinates (taken onto the 3D window when it is one). shadow draws the window's own soft shadow (the
	 * 3D window's pane casts its own).
	 */
	void drawWindow(DrawContext ctx, int mouseX, int mouseY, float alpha, float scale, float rise, boolean shadow) {
		layout();
		float s = baseScale();
		float sw = spaceW();
		float sh = spaceH();
		pointer(mouseX, mouseY);
		double mx = toSpaceX(pointerX);
		double my = toSpaceY(pointerY);
		// The window's places, for a controller's D-pad, in the screen's coordinates.
		Targets.scale(s);
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(width / 2f, height / 2f + rise);
		ctx.getMatrices().scale(s * scale, s * scale);
		ctx.getMatrices().translate(-sw / 2f, -sh / 2f);
		Render2D.setAlpha(alpha);
		Render2D.setIconWeight(Ui.ICON_WEIGHT);
		if (hudEditor) {
			// Nothing in the window reacts while the HUD editor is in front of it.
			mx = -1000;
			my = -1000;
		}

		// One soft shadow and the flat black window with a thin rim: no glow, no sheen.
		if (shadow) Ui.panelShadow(ctx, winX, winY, winW, winH, Ui.RADIUS);
		Ui.panel(ctx, winX, winY, winW, winH, Ui.RADIUS);
		WinterGui.cap(ctx, winX, winY, winW, Ui.RADIUS);
		renderBar(ctx, mx, my);
		sidebar.render(ctx, winX + INSET, winY + BAR, sideW, winH - BAR - INSET, tab, searching(), search, searchFocused, mx, my);

		boolean mouseFree = !drawer.over(mx, my);
		renderHeader(ctx, mx, my, mouseFree);
		float bodyY = contentY + HEADER + 6f;
		float bodyH = contentH - HEADER - 6f;
		Module drawerModule = drawer.module();
		float slide = tabSlide.get();
		float windowAlpha = Render2D.alpha();
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(0f, slide * 18f);
		Render2D.setAlpha(windowAlpha * (1f - 0.85f * Math.abs(slide)));
		if (searching()) searchGrid.render(ctx, contentX, bodyY, contentW, bodyH, mx, my, drawerModule, mouseFree);
		else if (category() == Category.SETTINGS) settingsPage.render(ctx, contentX, bodyY, contentW, bodyH, mx, my, drawerModule, mouseFree);
		else if (category() == Category.KNIVES) knivesPage.render(ctx, contentX, bodyY, contentW, bodyH, mx, my, mouseFree);
		else if (category() == Category.COSMETICS) cosmeticsPage.render(ctx, contentX, bodyY, contentW, bodyH, mx, my, mouseFree);
		else if (category() == Category.PACKS) packsPage.render(ctx, contentX, bodyY, contentW, bodyH, mx, my, mouseFree);
		else if (library() != null) library().render(ctx, contentX, bodyY, contentW, bodyH, mx, my, mouseFree);
		else grids[tab].render(ctx, contentX, bodyY, contentW, bodyH, mx, my, drawerModule, mouseFree);
		Render2D.setAlpha(windowAlpha);
		ctx.getMatrices().popMatrix();
		if (drawer.visible()) {
			// Clipped to the window, so the column and its shadow emerge from the window edge.
			ctx.enableScissor((int) Math.floor(winX + 1f), (int) Math.floor(winY + 1f), (int) Math.ceil(winX + winW - 1f),
				(int) Math.ceil(winY + winH - 1f));
			drawer.render(ctx, contentX, contentY, contentW + 2f, contentH, mx, my);
			ctx.disableScissor();
		}
		ModuleGrid grid = activeGrid();
		tooltip.render(ctx, grid != null ? grid.hovered() : null, mx, my, winX, winY, winX + winW, winY + winH);
		sidebar.renderMenu(ctx, mx, my);
		Render2D.setIconWeight(0f);
		ctx.getMatrices().popMatrix();
		Targets.scale(1f);
	}

	/**
	 * The window's bar, as a window of the desktop has: the logo, the client's name and the page; at its right end the
	 * buttons that send the window away (both close the GUI, with its close animation). Dragging the bar moves the
	 * window, a double click puts it back in the middle.
	 */
	private void renderBar(DrawContext ctx, double mx, double my) {
		float mid = winY + BAR / 2f + 0.5f;
		float logo = 10f;
		Logo.drawGui(ctx, winX + 10f, mid - logo / 2f, logo);
		float x = winX + 25f;
		x += Render2D.textMiddle(ctx, Fonts.semibold(), V1zir.NAME, x, mid, 6.3f, Theme.text()) + 5f;
		Render2D.icon(ctx, Icons.CHEVRON_RIGHT, x + 2.5f, mid, 5.5f, Theme.textFaint());
		Render2D.textMiddle(ctx, Fonts.medium(), searching() ? "Search" : category().title(), x + 8f, mid, 6f, Theme.textDim());
		buttonY = mid - BUTTON_H / 2f;
		closeX = winX + winW - 7f - BUTTON_W;
		minimiseX = closeX - 2f - BUTTON_W;
		float hc = closeHover.target(Ui.inside(mx, my, closeX, buttonY, BUTTON_W, BUTTON_H) ? 1f : 0f).get();
		float hm = minimiseHover.target(Ui.inside(mx, my, minimiseX, buttonY, BUTTON_W, BUTTON_H) ? 1f : 0f).get();
		if (hm > 0.01f) Render2D.round(ctx, minimiseX, buttonY, BUTTON_W, BUTTON_H, Ui.CELL_RADIUS, ColorUtil.withAlpha(0xFFFFFF, Math.round(24 * hm)));
		Render2D.icon(ctx, Icons.MINUS, minimiseX + BUTTON_W / 2f, mid, 6.5f, ColorUtil.lerp(Theme.textDim(), Theme.text(), hm));
		if (hc > 0.01f) Render2D.round(ctx, closeX, buttonY, BUTTON_W, BUTTON_H, Ui.CELL_RADIUS, ColorUtil.withAlpha(CLOSE_RED, Math.round(235 * hc)));
		Render2D.icon(ctx, Icons.X, closeX + BUTTON_W / 2f, mid, 6.5f, ColorUtil.lerp(Theme.textDim(), 0xFFFFFFFF, hc));
	}

	/** Whether the point is on the bar (its buttons included). */
	private boolean overBar(double mx, double my) {
		return mx >= winX && mx <= winX + winW && my >= winY && my <= winY + BAR;
	}

	private static boolean over(double mx, double my, float x, float y, float w, float h) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}

	/** The grid of cards being shown (the search results or the tab's), null on the Settings tab. */
	@Nullable
	private ModuleGrid activeGrid() {
		return searching() ? searchGrid : category() == Category.KNIVES || category() == Category.COSMETICS || category() == Category.PACKS
			|| library() != null ? null : grids[tab];
	}

	/** The library page of the tab (Characters, Pets, Emotes), or null. */
	@Nullable
	private LibraryPage library() {
		return switch (category()) {
			case CHARACTERS -> charactersPage;
			case PETS -> petsPage;
			case EMOTES -> emotesPage;
			default -> null;
		};
	}

	/**
	 * Content title with its module count on the left; Discord's button at the far right, the sub-category chips (and
	 * Edit layout on the Hud tab) before it. The count gives way when the chips need its room.
	 */
	private void renderHeader(DrawContext ctx, double mx, double my, boolean mouseFree) {
		float mid = contentY + HEADER / 2f;
		SdfFont font = Fonts.semibold();
		String title = searching() ? "Search" : category().title();
		Render2D.textMiddle(ctx, font, title, contentX, mid, TITLE, Theme.text());
		float after = contentX + titleWidth.width(font, title, TITLE) + 7f;
		double hx = mouseFree ? mx : -1000;
		double hy = mouseFree ? my : -1000;
		// Discord's button while Discord Overlay is on (none, and nothing to click, while it is off).
		discordX = -10000f;
		discordY = -10000f;
		float right = DiscordModule.on() ? renderDiscord(ctx, contentX + contentW, mid, hx, hy) - 6f : contentX + contentW;
		if (category() == Category.SETTINGS && !searching()) {
			drawCount(ctx, after, mid, -1, right);
			return;
		}
		if (category() == Category.KNIVES && !searching()) {
			knivesPage.renderHeader(ctx, after, right, mid, hx, hy);
			return;
		}
		if (category() == Category.COSMETICS && !searching()) {
			cosmeticsPage.renderHeader(ctx, after, right, mid, hx, hy);
			return;
		}
		if (category() == Category.PACKS) {
			packsPage.renderHeader(ctx, after, right, mid, hx, hy);
			return;
		}
		if (library() != null && !searching()) {
			library().renderHeader(ctx, after, right, mid, hx, hy);
			return;
		}
		ModuleGrid grid = searching() ? searchGrid : grids[tab];
		if (!searching()) {
			if (category() == Category.HUD) {
				// Edit layout: opens the HUD editor.
				editW = editWidth.width(Fonts.medium(), "Edit layout", Ui.SMALL) + 26f;
				editX = right - editW;
				float hv = editButtonHover.target(Ui.inside(hx, hy, editX, mid - EDIT_H / 2f, editW, EDIT_H) ? 1f : 0f).get();
				Render2D.round(ctx, editX, mid - EDIT_H / 2f, editW, EDIT_H, Ui.CELL_RADIUS, ColorUtil.withAlpha(0xFFFFFF, Math.round(12 + 12 * hv)));
				Render2D.icon(ctx, Icons.MOVE, editX + 10f, mid, 6.5f, ColorUtil.lerp(Theme.textDim(), Theme.text(), hv));
				Render2D.textMiddle(ctx, Fonts.medium(), "Edit layout", editX + 18f, mid, Ui.SMALL, Theme.text());
				right = editX - 6f;
			}
			right = grid.renderChips(ctx, right, mid, hx, hy) - 6f;
		}
		drawCount(ctx, after, mid, grid.count(), right);
	}

	/**
	 * Discord's button, ending at right, on every tab (the main menu has the same one in its corner): Discord's window
	 * in the game. A green dot on its corner while Discord's messages come into the game, and over it the count of
	 * those not seen yet. Returns its left edge.
	 */
	private float renderDiscord(DrawContext ctx, float right, float mid, double hx, double hy) {
		float r = DISCORD_D / 2f;
		discordX = right - DISCORD_D;
		discordY = mid - r;
		float cx = discordX + r;
		float hv = discordHover.target(Ui.inside(hx, hy, discordX, discordY, DISCORD_D, DISCORD_D) ? 1f : 0f).get();
		float rr = r * (1f + 0.06f * hv);
		Render2D.shadow(ctx, cx - rr, mid - rr + 1f, rr * 2f, rr * 2f, rr, rr * (0.6f + 0.3f * hv),
			ColorUtil.withAlpha(0x000000, Math.round(55 + 35 * hv)));
		Render2D.circle(ctx, cx, mid, rr, ColorUtil.lerp(DISCORD, 0xFFFFFFFF, 0.14f * hv));
		Render2D.icon(ctx, Icons.DISCORD, cx, mid, rr * 1.1f, 0xFFFFFFFF);
		if (DiscordNotes.working()) {
			float dx = cx + r * 0.72f;
			float dy = mid + r * 0.72f;
			Render2D.circle(ctx, dx, dy, 3.2f, 0xFF15171C);
			Render2D.circle(ctx, dx, dy, 2.2f, 0xFF3BA55D);
		}
		MessagesUi.badge(ctx, cx + r * 0.75f, mid - r * 0.75f, DiscordModule.unseen());
		return discordX;
	}

	/** "n modules" next to the title (n < 0 draws the Settings subtitle), only where it fits before limit. */
	private void drawCount(DrawContext ctx, float x, float mid, int n, float limit) {
		if (n != countFor) {
			countFor = n;
			countText = n < 0 ? "Theme, interface and animations" : n == 1 ? "1 module" : n + " modules";
		}
		if (x + countWidth.width(Fonts.medium(), countText, Ui.TINY) > limit) return;
		Render2D.textMiddle(ctx, Fonts.medium(), countText, x, mid + 0.5f, Ui.TINY, Theme.textFaint());
	}

	// ------------------------------------------------------------------ HUD editor

	/**
	 * Every element's box; the disabled ones' name tags (with an "off" mark), each laid out where it is clear of the
	 * other tags, of what the enabled elements show and of the toolbar: above its box, in its top, below it or further
	 * down in it. A tag with no clear place left shows only while its element is under the pointer. The element under
	 * the pointer, or being dragged, is lit, and its tag is drawn last, over everything.
	 */
	private void renderHudEditor(DrawContext ctx, int mouseX, int mouseY) {
		SdfFont font = Fonts.semibold();
		HudModule pointed = draggingHud != null ? draggingHud : hudAt(mouseX, mouseY);
		takenCount = 0;
		for (Module module : ModuleManager.all()) {
			if (!(module instanceof HudModule hud)) continue;
			float x = hud.x(width) - 2f;
			float y = hud.y(height) - 2f;
			float w = hud.width() + 4f;
			float h = hud.height() + 4f;
			// Tested only to be a place the controller's D-pad goes to: what is under the pointer is hudAt's to say.
			Ui.inside(mouseX, mouseY, x, y, w, h);
			boolean lit = hud == pointed;
			int color = hud.isEnabled() ? Theme.accent() : TAG_OFF;
			Render2D.round(ctx, x, y, w, h, 5f, ColorUtil.withAlpha(color, lit ? 40 : 16));
			Render2D.outline(ctx, x, y, w, h, 5f, 1f, ColorUtil.withAlpha(color, lit ? 220 : 110));
			// The one being dragged is left out, so the tags do not jump about under it.
			if (hud.isEnabled() && hud != draggingHud) take(x, y, w, h);
		}
		take(barX, height - BAR_BOTTOM, barW, BAR_H);
		// The Dynamic Island at the top centre, with its clock and connection.
		if (BkIsland.bounds(island)) take(island[0], island[1], island[2], island[3]);
		tagCount = 0;
		float pointedX = 0f;
		float pointedY = 0f;
		boolean pointedPlaced = false;
		for (Module module : ModuleManager.all()) {
			if (!(module instanceof HudModule hud) || hud.isEnabled() || hud == draggingHud) continue;
			float w = tagWidth(font, hud);
			if (!placeTag(hud, w)) continue;
			take(tagX, tagY, w, TAG_H);
			if (tagCount == tagOwners.length) {
				tagOwners = Arrays.copyOf(tagOwners, tagCount * 2);
				tagSpots = Arrays.copyOf(tagSpots, tagCount * 8);
			}
			tagOwners[tagCount] = hud;
			tagSpots[tagCount * 4] = tagX;
			tagSpots[tagCount * 4 + 1] = tagY;
			tagSpots[tagCount * 4 + 2] = w;
			tagSpots[tagCount * 4 + 3] = TAG_H;
			tagCount++;
			if (hud == pointed) {
				pointedX = tagX;
				pointedY = tagY;
				pointedPlaced = true;
			} else drawTag(ctx, font, hud, tagX, tagY, w, false);
		}
		if (pointed != null) {
			float w = tagWidth(font, pointed);
			if (!pointedPlaced) {
				// Enabled (its tag only shows now), dragged, or with no clear place: above its box, below it at the top.
				float x = pointed.x(width) - 2f;
				float y = pointed.y(height) - 2f;
				pointedX = Math.max(2f, Math.min(width - 2f - w, x));
				pointedY = y - TAG_H - 1f >= 2f ? y - TAG_H - 1f : y + pointed.height() + 6f;
			}
			drawTag(ctx, font, pointed, pointedX, pointedY, w, true);
		}
		HudDrag.renderEditor(ctx, mouseX, mouseY, width, height);
		renderToolbar(ctx, mouseX, mouseY);
	}

	/**
	 * Finds a clear place for hud's tag, w wide (into tagX and tagY): above its box, in its top, below it, or further
	 * down in it, in that order; false if none is clear.
	 */
	private boolean placeTag(HudModule hud, float w) {
		float x = hud.x(width) - 2f;
		float y = hud.y(height) - 2f;
		float h = hud.height() + 4f;
		float left = Math.max(2f, Math.min(width - 2f - w, x));
		float inside = Math.max(2f, Math.min(width - 2f - w, x + 3f));
		if (clear(left, y - TAG_H - 1f, w)) return true;
		if (y + 3f + TAG_H <= y + h - 3f && clear(inside, y + 3f, w)) return true;
		if (clear(left, y + h + 2f, w)) return true;
		for (float ty = y + 3f + TAG_H + 2f; ty + TAG_H <= y + h - 3f; ty += TAG_H + 2f) {
			if (clear(inside, ty, w)) return true;
		}
		return false;
	}

	/** Whether a tag w wide at x, y is on the screen and a pixel clear of every place taken; if so it goes to tagX, tagY. */
	private boolean clear(float x, float y, float w) {
		if (y < 2f || y + TAG_H > height - 2f) return false;
		for (int i = 0; i < takenCount * 4; i += 4) {
			if (x < taken[i] + taken[i + 2] + 1f && x + w + 1f > taken[i] && y < taken[i + 1] + taken[i + 3] + 1f && y + TAG_H + 1f > taken[i + 1]) return false;
		}
		tagX = x;
		tagY = y;
		return true;
	}

	private void take(float x, float y, float w, float h) {
		if (takenCount * 4 == taken.length) taken = Arrays.copyOf(taken, taken.length * 2);
		int i = takenCount++ * 4;
		taken[i] = x;
		taken[i + 1] = y;
		taken[i + 2] = w;
		taken[i + 3] = h;
	}

	private static float tagWidth(SdfFont font, HudModule hud) {
		return font.width(hud.name(), TAG_TEXT) + 8f + (hud.isEnabled() ? 0f : 14f);
	}

	private static void drawTag(DrawContext ctx, SdfFont font, HudModule hud, float x, float y, float w, boolean lit) {
		int color = hud.isEnabled() ? Theme.accent() : TAG_OFF;
		float mid = y + TAG_H / 2f;
		Render2D.round(ctx, x, y, w, TAG_H, 3.5f, ColorUtil.withAlpha(color, lit ? 240 : 200));
		Render2D.textMiddle(ctx, font, hud.name(), x + 4f, mid, TAG_TEXT, 0xFFFFFFFF);
		if (!hud.isEnabled()) Render2D.textMiddle(ctx, font, "off", x + 4f + font.width(hud.name(), TAG_TEXT) + 3f, mid, TAG_TEXT, 0x99FFFFFF);
	}

	/**
	 * The element a click there takes: a tag shown last frame first (they lie over the boxes), then a box, an enabled
	 * element's before a disabled one's under it, and of two alike the smaller, so one lying in a larger one's box can
	 * be taken too.
	 */
	@Nullable
	private HudModule hudAt(double mx, double my) {
		for (int i = tagCount - 1; i >= 0; i--) {
			int k = i * 4;
			if (mx >= tagSpots[k] && mx <= tagSpots[k] + tagSpots[k + 2] && my >= tagSpots[k + 1] && my <= tagSpots[k + 1] + tagSpots[k + 3]) return tagOwners[i];
		}
		HudModule found = null;
		float foundArea = 0f;
		for (Module module : ModuleManager.all()) {
			if (!(module instanceof HudModule hud)) continue;
			float x = hud.x(width);
			float y = hud.y(height);
			if (mx < x - 2f || mx > x + hud.width() + 2f || my < y - 2f || my > y + hud.height() + 2f) continue;
			float area = hud.width() * hud.height();
			boolean better = found == null
				|| hud.isEnabled() && !found.isEnabled()
				|| hud.isEnabled() == found.isEnabled() && area < foundArea;
			if (better) {
				found = hud;
				foundArea = area;
			}
		}
		return found;
	}

	/** Floating bar low on the screen: what the editor does, and a Done button back to the window. */
	private void renderToolbar(DrawContext ctx, int mouseX, int mouseY) {
		SdfFont font = Fonts.semibold();
		String hint = "Drag to move  ·  Right click to toggle";
		float hw = toolbarWidth.width(Fonts.regular(), hint, Ui.TINY);
		float h = BAR_H;
		doneW = 40f;
		float w = 12f + 10f + 6f + toolbarTitleWidth.width(font, "HUD layout", 7f) + 10f + hw + 10f + doneW + 4f;
		float x = width / 2f - w / 2f;
		barX = x;
		barW = w;
		// Low in the screen, above the hotbar: the top centre usually holds the compass.
		float y = height - BAR_BOTTOM;
		float mid = y + h / 2f;
		Ui.panelShadow(ctx, x, y, w, h, Ui.PANEL_RADIUS);
		Ui.panel(ctx, x, y, w, h, Ui.PANEL_RADIUS);
		Render2D.icon(ctx, Icons.MOVE, x + 15f, mid, 7f, Theme.textDim());
		float tx = Render2D.textMiddle(ctx, font, "HUD layout", x + 25f, mid, 7f, Theme.text()) + x + 25f + 10f;
		Render2D.textMiddle(ctx, Fonts.regular(), hint, tx, mid, Ui.TINY, Theme.textDim());
		doneX = x + w - 4f - doneW;
		doneY = y + 3f;
		// The one primary action here, so it carries the accent.
		float hv = doneHover.target(Ui.inside(mouseX, mouseY, doneX, doneY, doneW, h - 6f) ? 1f : 0f).get();
		int accent = Theme.accent();
		Render2D.round(ctx, doneX, doneY, doneW, h - 6f, Ui.CELL_RADIUS, ColorUtil.withAlpha(accent, Math.round(200 + 40 * hv)));
		Render2D.textCentered(ctx, font, "Done", doneX + doneW / 2f, Render2D.middle(font, mid, 6.5f), 6.5f, 0xFFFFFFFF);
	}

	private void exitHudEditor() {
		hudEditor = false;
		draggingHud = null;
	}

	// ------------------------------------------------------------------ input

	/** Turns a module on or off from its card, with the PS5 style's sound. */
	private static void toggle(ModuleCard card) {
		card.module.toggle();
		UiSounds.play(card.module.isEnabled() ? UiSounds.CONFIRM : UiSounds.BACK);
	}

	private void selectTab(int index) {
		search = "";
		searchFocused = false;
		drawer.close();
		if (index == tab) return;
		UiSounds.play(UiSounds.TAB);
		tabSlide.snap(index > tab ? 1f : -1f);
		tabSlide.target(0f);
		tab = index;
		if (grids[tab] != null) grids[tab].show(true);
		else settingsPage.reset();
		if (library() != null) library().reset();
		// Packs put in the folder since the game started show up too.
		if (category() == Category.PACKS) PackMixer.refresh();
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		int button = click.button();
		if (hudEditor) return hudEditorClicked(click.x(), click.y(), button);
		at(click.x(), click.y());
		double mx = eventX;
		double my = eventY;
		if (sidebar.menuClicked(mx, my, button)) return true;
		searchFocused = false;
		if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && (over(mx, my, closeX, buttonY, BUTTON_W, BUTTON_H)
			|| over(mx, my, minimiseX, buttonY, BUTTON_W, BUTTON_H))) {
			close();
			return true;
		}
		if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && overBar(mx, my)) {
			long now = System.currentTimeMillis();
			if (now - barPressedAt < 320L) {
				// A double click on the bar puts the window back in the middle (the 3D window glides there).
				barPressedAt = 0L;
				offsetX = 0f;
				offsetY = 0f;
				return true;
			}
			barPressedAt = now;
			draggingBar = true;
			grabX = click.x();
			grabY = click.y();
			grabOffsetX = offsetX;
			grabOffsetY = offsetY;
			return true;
		}
		if (!Ui.inside(mx, my, winX, winY, winW, winH)) {
			drawer.close();
			return false;
		}
		if (sidebar.overSearch(mx, my)) {
			searchFocused = true;
			return true;
		}
		int tabAt = sidebar.tabAt(mx, my);
		if (tabAt >= 0) {
			selectTab(tabAt);
			return true;
		}
		if (drawer.mouseClicked(mx, my, button)) return true;
		if (drawer.module() != null && Ui.inside(mx, my, contentX, contentY, contentW, contentH)) {
			// A click beside the open settings column closes it instead of reaching the grid.
			drawer.close();
			return true;
		}
		if (Ui.inside(mx, my, discordX, discordY, DISCORD_D, DISCORD_D)) {
			// Discord's window; closing it comes back here.
			if (client != null) client.setScreen(DiscordScreen.entry(this));
			return true;
		}
		float mid = contentY + HEADER / 2f;
		if (!searching()) {
			if (category() == Category.HUD && Ui.inside(mx, my, editX, mid - EDIT_H / 2f, editW, EDIT_H)) {
				hudEditor = true;
				return true;
			}
			if (category() == Category.KNIVES) {
				if (knivesPage.mouseClicked(mx, my, button)) return true;
				return super.mouseClicked(click, doubled);
			}
			if (category() == Category.COSMETICS) {
				if (cosmeticsPage.mouseClicked(mx, my, button)) return true;
				return super.mouseClicked(click, doubled);
			}
			if (category() == Category.PACKS) {
				if (packsPage.mouseClicked(mx, my, button)) return true;
				return super.mouseClicked(click, doubled);
			}
			if (library() != null) {
				if (library().mouseClicked(mx, my, button)) return true;
				return super.mouseClicked(click, doubled);
			}
			if (grids[tab] != null && grids[tab].clickChip(mx, my)) return true;
			if (category() == Category.SETTINGS && settingsPage.mouseClicked(mx, my, button)) return true;
		}
		ModuleCard card = searching() ? searchGrid.cardAt(mx, my)
			: category() == Category.SETTINGS ? settingsPage.cardAt(mx, my) : grids[tab].cardAt(mx, my);
		if (card != null) {
			switch (button) {
				case GLFW.GLFW_MOUSE_BUTTON_LEFT -> {
					card.press();
					pressedCard = card;
				}
				case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> {
					if (card.hasSettings()) drawer.show(card.module);
				}
				case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> card.toggleBinding();
				default -> {
				}
			}
			return true;
		}
		return super.mouseClicked(click, doubled);
	}

	private boolean hudEditorClicked(double mx, double my, int button) {
		if (Ui.inside(mx, my, doneX, doneY, doneW, 16f)) {
			exitHudEditor();
			return true;
		}
		HudModule hud = hudAt(mx, my);
		if (hud == null) return false;
		// Buttons inside an element (Spotify controls) work here too.
		if (hud.isEnabled() && hud.mouseClicked(mx, my, button)) return true;
		if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) hud.toggle();
		else {
			draggingHud = hud;
			HudDrag.begin(hud, mx, my, width, height);
		}
		return true;
	}

	@Override
	public boolean mouseDragged(Click click, double deltaX, double deltaY) {
		if (draggingHud != null) {
			// It follows the pointer, snapping to the screen's lines and the other elements (HudDrag).
			HudDrag.follow(click.x(), click.y(), width, height);
			return true;
		}
		if (draggingBar) {
			// The window follows the pointer on the screen (layout keeps its bar on the screen).
			float s = baseScale();
			offsetX = grabOffsetX + (float) ((click.x() - grabX) / s);
			offsetY = grabOffsetY + (float) ((click.y() - grabY) / s);
			return true;
		}
		at(click.x(), click.y());
		double mx = eventX;
		double my = eventY;
		drawer.mouseDragged(mx, my);
		if (category() == Category.SETTINGS) settingsPage.mouseDragged(mx, my);
		if (category() == Category.KNIVES) knivesPage.mouseDragged(mx, my);
		if (category() == Category.COSMETICS) cosmeticsPage.mouseDragged(mx, my);
		if (library() != null) library().mouseDragged(mx, my);
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		draggingHud = null;
		HudDrag.release();
		draggingBar = false;
		at(click.x(), click.y());
		double mx = eventX;
		double my = eventY;
		if (pressedCard != null) {
			ModuleCard card = pressedCard;
			pressedCard = null;
			if (card.release(mx, my)) {
				if (card.overStar(mx, my)) card.toggleFavourite();
				else if (card.module.canToggle() && !card.overChevron(mx, my)) toggle(card);
				else drawer.show(card.module);
			}
		}
		drawer.mouseReleased();
		settingsPage.mouseReleased();
		knivesPage.mouseReleased();
		cosmeticsPage.mouseReleased();
		charactersPage.mouseReleased();
		petsPage.mouseReleased();
		emotesPage.mouseReleased();
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (hudEditor) return false;
		at(mouseX, mouseY);
		double mx = eventX;
		double my = eventY;
		if (drawer.mouseScrolled(mx, my, verticalAmount)) return true;
		if (searching()) searchGrid.scroll(verticalAmount);
		else if (category() == Category.SETTINGS) settingsPage.scroll(verticalAmount);
		else if (category() == Category.KNIVES) knivesPage.scroll(verticalAmount);
		else if (category() == Category.COSMETICS) cosmeticsPage.scroll(verticalAmount);
		else if (category() == Category.PACKS) packsPage.scroll(mx, my, verticalAmount);
		else if (library() != null) library().scroll(verticalAmount);
		else grids[tab].scroll(verticalAmount);
		return true;
	}

	private boolean anyBinding() {
		if (drawer.isBinding() || settingsPage.isBinding()) return true;
		for (ModuleCard card : cards) if (card.isBinding()) return true;
		return false;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		int key = input.key();
		if (boundKey != GLFW.GLFW_KEY_UNKNOWN && key == boundKey) return true;
		boundKey = anyBinding() ? key : GLFW.GLFW_KEY_UNKNOWN;
		if (hudEditor) {
			if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) {
				exitHudEditor();
				return true;
			}
			return super.keyPressed(input);
		}
		if (sidebar.menuKeyPressed(key)) return true;
		for (ModuleCard card : cards) if (card.keyPressed(key)) return true;
		if (drawer.keyPressed(key) || settingsPage.keyPressed(key)) return true;
		if (navigate(key, (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0)) return true;
		if (key == GLFW.GLFW_KEY_F && (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
			searchFocused = true;
			return true;
		}
		if (searchFocused) {
			if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
				setSearch(search.substring(0, search.length() - 1));
				return true;
			}
			if (key == GLFW.GLFW_KEY_ENTER) {
				searchFocused = false;
				return true;
			}
			if (key == GLFW.GLFW_KEY_ESCAPE) {
				searchFocused = false;
				setSearch("");
				return true;
			}
		}
		if (key == GLFW.GLFW_KEY_ESCAPE && drawer.module() != null) {
			drawer.close();
			return true;
		}
		if (key == GLFW.GLFW_KEY_ESCAPE && !search.isEmpty()) {
			setSearch("");
			return true;
		}
		// The GUI's own key closes it, also while the search has the keys (a letter typed by chance, as W while trying to
		// walk, puts it there); only a key that types (bound to a letter) goes on into the search then.
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		if (key == GLFW.GLFW_KEY_ESCAPE || gui != null && key == gui.key() && !(searchFocused && types(key))) {
			close();
			return true;
		}
		return super.keyPressed(input);
	}

	/** Whether the key types a character (letters, digits, punctuation, space, the keypad's digits and signs). */
	private static boolean types(int key) {
		return key >= GLFW.GLFW_KEY_SPACE && key <= GLFW.GLFW_KEY_GRAVE_ACCENT
			|| key == GLFW.GLFW_KEY_WORLD_1 || key == GLFW.GLFW_KEY_WORLD_2
			|| key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_ADD || key == GLFW.GLFW_KEY_KP_EQUAL;
	}

	@Override
	public boolean keyReleased(KeyInput input) {
		if (input.key() == boundKey) boundKey = GLFW.GLFW_KEY_UNKNOWN;
		return super.keyReleased(input);
	}

	@Override
	public boolean charTyped(CharInput input) {
		if (!input.isValidChar() || hudEditor) return false;
		if (boundKey != GLFW.GLFW_KEY_UNKNOWN) return true;
		if (sidebar.menuCharTyped(input.asString())) return true;
		if (anyBinding()) return true;
		searchFocused = true;
		if (search.length() < 32) setSearch(search + input.asString());
		return true;
	}

	/** Keyboard navigation over the cards and tabs; returns whether the key was used. */
	private boolean navigate(int key, boolean shift) {
		if (key == GLFW.GLFW_KEY_TAB) {
			selectTab(Math.floorMod(tab + (shift ? -1 : 1), TABS.length));
			return true;
		}
		ModuleGrid grid = activeGrid();
		if (grid == null) return false;
		switch (key) {
			case GLFW.GLFW_KEY_LEFT -> grid.moveFocus(-1, 0);
			case GLFW.GLFW_KEY_RIGHT -> grid.moveFocus(1, 0);
			case GLFW.GLFW_KEY_UP -> grid.moveFocus(0, -1);
			case GLFW.GLFW_KEY_DOWN -> grid.moveFocus(0, 1);
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
				ModuleCard card = grid.focused();
				if (card == null) return false;
				if (!shift && card.module.canToggle()) toggle(card);
				else if (card.hasSettings()) drawer.show(card.module);
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	private void setSearch(String text) {
		if (text.isEmpty() == search.isEmpty() && text.equals(search)) return;
		search = text;
		drawer.close();
		searchGrid.search(text);
		packsPage.search(text);
	}

	/** Closes at once (the game takes input again); the close animation plays from a snapshot of the window. */
	@Override
	public void close() {
		remember();
		ConfigManager.save();
		// Textures picked in the Packs tab and not applied yet are put in as the GUI closes: picking is enough.
		if (PackMixer.dirty() && !PackMixer.reloading()) PackMixer.apply();
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		if (gui != null && gui.animations.on() && !hudEditor) {
			boolean inWorld = client != null && client.world != null;
			boolean dim = gui.dimBackground.on();
			boolean blur = dim && inWorld && BackdropBlur.available();
			float dimAmount = !dim ? 0f : blur ? 0x34 / 255f : inWorld ? 0x80 / 255f : 0xB0 / 255f;
			WindowTransition.close(this, gui.closeAnimation.get(), lastMouseX, lastMouseY, gui.speed(), dimAmount, blur);
		}
		super.close();
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	// ------------------------------------------------------------------ persistence

	/** Keeps the selected chips for the next time the GUI opens. */
	private void remember() {
		for (Category category : TABS) {
			ModuleGrid grid = grids[category.ordinal()];
			String sub = grid != null ? grid.selectedSub() : null;
			if (sub != null) SUBS.put(category, sub);
		}
	}

	public static JsonObject saveLayout() {
		JsonObject json = new JsonObject();
		json.addProperty("page", TABS[tab].name());
		json.addProperty("x", offsetX);
		json.addProperty("y", offsetY);
		JsonObject subs = new JsonObject();
		for (Map.Entry<Category, String> entry : SUBS.entrySet()) subs.addProperty(entry.getKey().name(), entry.getValue());
		json.add("subs", subs);
		return json;
	}

	/** Reads the saved tab and chips; layouts of the old panel GUI (numeric "tab", "panels") are ignored. */
	public static void loadLayout(JsonObject json) {
		if (json.has("page")) {
			String page = json.get("page").getAsString();
			for (Category category : TABS) if (category.name().equals(page)) tab = category.ordinal();
		}
		if (json.has("x") && json.has("y")) {
			offsetX = json.get("x").getAsFloat();
			offsetY = json.get("y").getAsFloat();
		}
		if (json.has("subs")) {
			JsonObject subs = json.getAsJsonObject("subs");
			for (Category category : TABS) {
				if (subs.has(category.name())) SUBS.put(category, subs.get(category.name()).getAsString());
			}
		}
	}
}
