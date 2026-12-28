package dev.v1zir.visuals.gui.clickgui;

import com.google.gson.JsonObject;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.config.ConfigManager;
import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.discord.DiscordNotes;
import dev.v1zir.visuals.gui.UiSounds;
import dev.v1zir.visuals.gui.discord.DiscordScreen;
import dev.v1zir.visuals.gui.messages.MessagesUi;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.module.impl.client.DiscordModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.optimize.HitchMonitor;
import dev.v1zir.visuals.pack.PackMixer;
import dev.v1zir.visuals.render.FrameUniforms;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.winter.WinterGui;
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
import java.util.List;

/**
 * The click GUI: a sheet of glass over the world (or solid dark, as the Theme's style says) and, floating under it, a
 * dock with the tabs. The sheet has the tab's name, the search and the modules, each a name and a switch: a left click
 * turns one on or off, a right click slides its settings out where it stands. Nothing else is on it.
 * <p>
 * The name's line also says what the module under the pointer does, and drags the window (a double click puts it back
 * in the middle). The libraries (Knives, Cosmetics, Characters, Pets, Emotes) and the packs have pages of their own;
 * the HUD editor is reached from the HUD tab. Keys: typing searches, arrows move over the modules, Enter turns the
 * chosen one on or off (Shift+Enter opens its settings), Tab and Shift+Tab go through the tabs, Escape closes what is
 * open.
 */
public final class ClickGuiScreen extends Screen {
	private static final Category[] TABS = Category.values();
	/** Height of the line with the tab's name and the search. */
	private static final float HEADER = 34f;
	private static final float TITLE = 11.5f;
	/** Space between the window and the dock under it. */
	static final float DOCK_GAP = 7f;
	private static final float BUTTON = 18f;
	private static final int DISCORD = 0xFF5865F2;
	/** Selected tab (Category ordinal); static so it is remembered between openings. */
	private static int tab;
	/** Where the window was dragged to, from the middle (window space); kept between openings and saved. */
	private static float offsetX;
	private static float offsetY;

	/** The tabs' modules (none for the libraries and the packs), and all of them for the search. */
	private final ModuleList[] lists = new ModuleList[TABS.length];
	private final ModuleList results;
	@Nullable
	private final Appearance appearance;
	private final KnivesPage knivesPage;
	private final CosmeticsPage cosmeticsPage;
	private final PacksPage packsPage;
	private final CharactersPage charactersPage;
	private final PetsPage petsPage;
	private final EmotesPage emotesPage;
	private final SettingsDrawer drawer = new SettingsDrawer();
	private final Dock dock = new Dock(tab);
	private final SearchField searchField = new SearchField();
	private final ProfileMenu profiles = new ProfileMenu();
	private final HudEditor hud = new HudEditor();
	private final Anim open;
	/** The dock comes a moment after the window. */
	private final Anim dockIn;
	private final Anim editor = new Anim(0f, 12f);
	private final Anim editHover = new Anim(0f, 22f);
	private final Anim profileHover = new Anim(0f, 22f);
	private final Anim discordHover = new Anim(0f, 22f);
	/** The page that leaves as another comes: how far that is (1 done), what left, and from which side the new one comes. */
	private final Anim turn = new Anim(1f, 11f);
	private int leaving = -1;
	private int side = 1;
	private final SwapText title = new SwapText(13f);
	private final SwapText about = new SwapText(17f);
	private final Label titleWidth = new Label();
	private final Label editWidth = new Label();
	private final Label profileWidth = new Label();
	private String search = "";
	private boolean searchFocused;
	/**
	 * The key that was just bound, until it is let go: the letter it types right after it and its repeats while held
	 * go nowhere (not into the search, nor a held Escape on to closing the GUI).
	 */
	private int boundKey = GLFW.GLFW_KEY_UNKNOWN;
	private boolean initialized;
	private boolean hudEditor;
	/** Hung in the world (WorldGui), never the game's screen; or its HUD editor, after which it hangs itself up again. */
	private final boolean inWorld;
	private boolean backToWorld;
	private int lastMouseX;
	private int lastMouseY;
	/** Dragging the window by its header: where the drag began (screen) and the offset then; when it was last pressed. */
	private boolean draggingWindow;
	private double grabX;
	private double grabY;
	private float grabOffsetX;
	private float grabOffsetY;
	private long pressedAt;
	// The last frame's layout (window space).
	private float winX;
	private float winY;
	private float winW;
	private float winH;
	private float editX = -10000f;
	private float editW;
	private float profileX = -10000f;
	private float profileW;
	private float discordX = -10000f;

	private final float[] windowPart = new float[4];
	private final float[] dockPart = new float[4];

	public ClickGuiScreen() {
		this(false);
	}

	ClickGuiScreen(boolean inWorld) {
		super(Text.literal(V1zir.NAME));
		this.inWorld = inWorld;
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		float speed = gui != null ? gui.speed() : 1f;
		open = new Anim(0f, 9f * speed);
		dockIn = new Anim(0f, 9f * speed);
		ThemeModule theme = ModuleManager.get(ThemeModule.class);
		appearance = theme != null ? new Appearance(theme) : null;
		for (Category category : TABS) {
			List<Module> modules = new ArrayList<>();
			for (Module module : ModuleManager.all()) if (module.category() == category) modules.add(module);
			boolean library = switch (category) {
				case KNIVES, COSMETICS, CHARACTERS, PETS, EMOTES, PACKS -> true;
				default -> false;
			};
			if (library) continue;
			// In the order of the tab's groups, as they are captioned.
			modules.sort(java.util.Comparator.comparingInt(module -> category.subCategories().indexOf(module.subCategory())));
			lists[category.ordinal()] = new ModuleList(modules, category != Category.SETTINGS, category == Category.SETTINGS ? appearance : null);
		}
		results = new ModuleList(ModuleManager.all(), false, null);
		knivesPage = new KnivesPage(drawer::show);
		cosmeticsPage = new CosmeticsPage(drawer::show);
		packsPage = new PacksPage();
		charactersPage = new CharactersPage(drawer::show);
		petsPage = new PetsPage(drawer::show);
		emotesPage = new EmotesPage(drawer::show);
		if (category() == Category.PACKS) PackMixer.refresh();
		if (lists[tab] != null) lists[tab].show(animations());
	}

	/** Opens straight into the HUD editor (HUD tab underneath). */
	public static ClickGuiScreen hudEditor() {
		tab = Category.HUD.ordinal();
		ClickGuiScreen screen = new ClickGuiScreen();
		screen.hudEditor = true;
		screen.editor.snap(1f);
		return screen;
	}

	/** The HUD editor as the GUI in the world opens it: leaving it, the GUI hangs itself up in the world again. */
	static ClickGuiScreen hudEditor(boolean backToWorld) {
		ClickGuiScreen screen = hudEditor();
		screen.backToWorld = backToWorld;
		return screen;
	}

	/** Shows a module's settings: slid out on its tab, or in the sheet of its library. */
	public void openSettings(Module module) {
		int index = module.category().ordinal();
		if (index != tab) selectTab(index);
		if (lists[index] != null) lists[index].open(module);
		else if (drawer.module() != module) drawer.show(module);
	}

	/** True while HUD elements are being placed: they then draw a preview even without content. */
	public boolean isHudEditor() {
		return hudEditor;
	}

	private static Category category() {
		return TABS[Math.max(0, Math.min(TABS.length - 1, tab))];
	}

	private static boolean animations() {
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		return gui == null || gui.animations.on();
	}

	/** A search over all modules; on the Packs tab the query filters its textures instead. */
	private boolean searching() {
		return !search.isEmpty() && category() != Category.PACKS;
	}

	/** The list of modules shown (the search's or the tab's), or null on the other pages. */
	@Nullable
	private ModuleList list() {
		return searching() ? results : lists[tab];
	}

	// ------------------------------------------------------------------ layout & transforms

	private static float baseScale() {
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

	void layout() {
		float sw = spaceW();
		float sh = spaceH();
		float under = DOCK_GAP + Dock.HEIGHT;
		winW = Math.round(Math.min(sw - 16f, Math.max(400f, Math.min(560f, sw * 0.6f))));
		winH = Math.round(Math.min(sh - 16f - under, Math.max(230f, Math.min(380f, sh * 0.64f))));
		float baseX = (sw - winW) / 2f;
		float baseY = (sh - winH - under) / 2f;
		if (inWorld) {
			// It is moved in the world, not on the screen it is laid out for.
			winX = Math.round(baseX);
			winY = Math.round(baseY);
			return;
		}
		// Where its header dragged it, never so far that the header leaves the screen.
		offsetX = Math.max(-(baseX + winW - 80f), Math.min(sw - 80f - baseX, offsetX));
		offsetY = Math.max(-baseY, Math.min(sh - HEADER - baseY, offsetY));
		winX = Math.round(baseX + offsetX);
		winY = Math.round(baseY + offsetY);
	}

	/** What the window and the dock take together, in screen GUI coordinates (x, y, w, h), and the window's scale, for the close animations. */
	void windowRect(float[] out) {
		layout();
		float s = baseScale();
		out[0] = width / 2f + (winX - spaceW() / 2f) * s;
		out[1] = height / 2f + (winY - spaceH() / 2f) * s;
		out[2] = winW * s;
		out[3] = (winH + DOCK_GAP + Dock.HEIGHT) * s;
		out[4] = s;
	}

	// ------------------------------------------------------------------ rendering

	@Override
	protected void init() {
		if (initialized) return;
		initialized = true;
		// How smoothly its frames come while it is open goes to the log as it closes (HitchMonitor).
		HitchMonitor.sessionStart(hudEditor ? "HUD editor" : "Click GUI");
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
		if (!animations()) {
			open.snap(1f);
			dockIn.snap(1f);
		}
		float t = open.target(1f).get();
		float edit = editor.target(hudEditor ? 1f : 0f).get();
		pointerMoved(mouseX, mouseY);
		if (edit < 0.999f) FrameUniforms.cursor(mouseX, mouseY);

		// The world behind the window, only a little dimmed; the HUD editor shows the plain game.
		if (gui == null || gui.dimBackground.on()) {
			Render2D.setAlpha(t * (1f - edit));
			Render2D.rect(ctx, 0, 0, width, height, dim());
		}
		Render2D.setAlpha(t * (1f - edit));
		WinterGui.snow(ctx, width, height, 1f);
		if (edit < 0.999f) drawWindow(ctx, mouseX, mouseY, t * (1f - edit), (0.93f + 0.07f * t) * (1f - 0.04f * edit));
		if (edit > 0.001f) {
			Render2D.setAlpha(edit);
			hud.render(ctx, mouseX, mouseY, width, height);
		}
		Render2D.setAlpha(1f);
	}

	/** How the screen behind the window is dimmed. */
	private int dim() {
		if (client == null || client.world == null) return 0xB0000000;
		return Theme.style() == Theme.Style.GLASS ? 0x24000000 : 0x5C000000;
	}

	/** Draws the window and the dock in their own space, shrunk about the screen's middle by scale; the mouse in screen coordinates. */
	void drawWindow(DrawContext ctx, int mouseX, int mouseY, float alpha, float scale) {
		layout();
		// Nothing in the window reacts while the HUD editor is in front of it.
		double mx = hudEditor ? -1000 : toSpaceX(mouseX);
		double my = hudEditor ? -1000 : toSpaceY(mouseY);
		enterSpace(ctx, scale);
		pane(ctx, mx, my, alpha);
		// The dock rises from below as the window has opened a little.
		float d = open.value() > 0.25f ? dockIn.target(1f).get() : dockIn.get();
		dock(ctx, mx, my, alpha * d, (1f - d) * 16f);
		Render2D.setAlpha(alpha);
		leaveSpace(ctx);
	}

	/** Into window space, shrunk about the screen's middle by scale. */
	private void enterSpace(DrawContext ctx, float scale) {
		float s = baseScale();
		// The window's places, for a controller's D-pad, in the screen's coordinates.
		Targets.scale(s);
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(width / 2f, height / 2f);
		ctx.getMatrices().scale(s * scale, s * scale);
		ctx.getMatrices().translate(-spaceW() / 2f, -spaceH() / 2f);
		Render2D.setIconWeight(Ui.ICON_WEIGHT);
	}

	private void leaveSpace(DrawContext ctx) {
		Render2D.setIconWeight(0f);
		ctx.getMatrices().popMatrix();
		Targets.scale(1f);
	}

	private void pane(DrawContext ctx, double mx, double my, float alpha) {
		Render2D.setAlpha(alpha);
		Ui.panelShadow(ctx, winX, winY, winW, winH, Ui.RADIUS);
		Ui.panel(ctx, winX, winY, winW, winH, Ui.RADIUS);
		WinterGui.cap(ctx, winX, winY, winW, Ui.RADIUS);
		renderHeader(ctx, mx, my);
		renderPages(ctx, mx, my);
	}

	private void dock(DrawContext ctx, double mx, double my, float alpha, float below) {
		float dockW = Dock.width(winW);
		Render2D.setAlpha(alpha);
		dock.render(ctx, winX + (winW - dockW) / 2f, winY + winH + DOCK_GAP + below, dockW, tab, searching(), mx, my);
	}

	// ------------------------------------------------------------------ in the world (WorldGui)

	/** The window alone, at full size, for its pane in the world; the pointer in the coordinates of the screen it is laid out for. */
	void drawWindow(DrawContext ctx, float pointerX, float pointerY, float alpha) {
		enterSpace(ctx, 1f);
		pane(ctx, toSpaceX(pointerX), toSpaceY(pointerY), alpha);
		leaveSpace(ctx);
	}

	/** The dock alone, for its own pane. */
	void drawDock(DrawContext ctx, float pointerX, float pointerY, float alpha) {
		enterSpace(ctx, 1f);
		dock(ctx, toSpaceX(pointerX), toSpaceY(pointerY), alpha, 0f);
		leaveSpace(ctx);
	}

	/** Where the window is on the screen it is laid out for (x, y, w, h); the array is reused. */
	float[] windowPart() {
		return part(windowPart, winX, winY, winW, winH);
	}

	float[] dockPart() {
		float dockW = Dock.width(winW);
		return part(dockPart, winX + (winW - dockW) / 2f, winY + winH + DOCK_GAP, dockW, Dock.HEIGHT);
	}

	private float[] part(float[] out, float x, float y, float w, float h) {
		float s = baseScale();
		out[0] = width / 2f + (x - spaceW() / 2f) * s;
		out[1] = height / 2f + (y - spaceH() / 2f) * s;
		out[2] = w * s;
		out[3] = h * s;
		return out;
	}

	boolean overWindow(double x, double y) {
		return in(toSpaceX(x), toSpaceY(y), winX, winY, winW, winH);
	}

	/** Between the window and the dock: nothing is there, but the pointer is on its way from one to the other. */
	boolean between(double x, double y) {
		float dockW = Dock.width(winW);
		return in(toSpaceX(x), toSpaceY(y), winX + (winW - dockW) / 2f, winY + winH, dockW, DOCK_GAP * 2f);
	}

	boolean overDock(double x, double y) {
		float dockW = Dock.width(winW);
		return in(toSpaceX(x), toSpaceY(y), winX + (winW - dockW) / 2f, winY + winH + DOCK_GAP, dockW, Dock.HEIGHT);
	}

	/** The keyboard's focus goes as soon as the pointer moves. */
	void pointerMoved(int x, int y) {
		if ((x != lastMouseX || y != lastMouseY) && list() != null) list().clearFocus();
		lastMouseX = x;
		lastMouseY = y;
	}

	/** Whether the keyboard is the GUI's: something is being typed, or a key waits to be bound (or let go after it). */
	boolean takesKeys() {
		return searchFocused || waiting() || profiles.typing() || boundKey != GLFW.GLFW_KEY_UNKNOWN;
	}

	void unfocus() {
		searchFocused = false;
	}

	// ------------------------------------------------------------------ the header and the pages

	/** The tab's name and what the module under the pointer does; at the right the search and what the tab has to offer. */
	private void renderHeader(DrawContext ctx, double mx, double my) {
		float mid = winY + HEADER / 2f + 1f;
		boolean covered = profiles.isOpen();
		double hx = covered ? -1000 : mx;
		double hy = covered ? -1000 : my;
		float right = searchField.render(ctx, winX + winW - Ui.PAD, mid, search, searchFocused, hx, hy) - 7f;
		discordX = -10000f;
		if (DiscordModule.on()) right = renderDiscord(ctx, right, mid, hx, hy) - 7f;
		editX = -10000f;
		profileX = -10000f;
		if (!searching()) {
			right = switch (category()) {
				case HUD -> renderEdit(ctx, right, mid, hx, hy);
				case SETTINGS -> renderProfile(ctx, right, mid, hx, hy);
				case KNIVES -> knivesPage.renderHeader(ctx, right, mid, hx, hy);
				case COSMETICS -> cosmeticsPage.renderHeader(ctx, right, mid, hx, hy);
				case PACKS -> packsPage.renderHeader(ctx, right, mid, hx, hy);
				case CHARACTERS, PETS, EMOTES -> library(category()).renderHeader(ctx, right, mid, hx, hy);
				default -> right;
			};
		}
		SdfFont font = Fonts.semibold();
		String name = searching() ? "Search" : category().title();
		title.set(name);
		float x = winX + Ui.PAD + 3f;
		title.draw(ctx, font, x, mid, TITLE, Theme.text());
		float after = x + titleWidth.width(font, name, TITLE) + 10f;
		if (right - after < 40f) return;
		String text = "";
		ModuleRow row = list() != null ? list().hovered() : null;
		if (row != null) text = row.module.description();
		else if (category() == Category.SETTINGS && !searching() && appearance != null && appearance.pointed() != null) text = appearance.pointed();
		about.set(Fonts.regular(), text, Ui.SMALL, right - after - 8f);
		about.draw(ctx, Fonts.regular(), after, mid + 1.2f, Ui.SMALL, Theme.textDim());
	}

	/** The button to the HUD editor; returns its left end. */
	private float renderEdit(DrawContext ctx, float right, float mid, double mx, double my) {
		editW = editWidth.width(Fonts.medium(), "Edit layout", Ui.SMALL) + 20f;
		editX = right - editW;
		float hv = editHover.target(Ui.inside(mx, my, editX, mid - BUTTON / 2f, editW, BUTTON) ? 1f : 0f).get();
		Ui.cell(ctx, editX, mid - BUTTON / 2f, editW, BUTTON, BUTTON / 2f, hv);
		Render2D.textMiddle(ctx, Fonts.medium(), "Edit layout", editX + 10f, mid, Ui.SMALL, Theme.text());
		return editX;
	}

	/** The config profile in use, which opens the list of them; returns its left end. */
	private float renderProfile(DrawContext ctx, float right, float mid, double mx, double my) {
		String name = ConfigManager.profile();
		profileW = profileWidth.width(Fonts.medium(), name, Ui.SMALL) + 27f;
		profileX = right - profileW;
		float hv = profileHover.target(profiles.isOpen() || Ui.inside(mx, my, profileX, mid - BUTTON / 2f, profileW, BUTTON) ? 1f : 0f).get();
		Ui.cell(ctx, profileX, mid - BUTTON / 2f, profileW, BUTTON, BUTTON / 2f, hv);
		Render2D.textMiddle(ctx, Fonts.medium(), name, profileX + 10f, mid, Ui.SMALL, Theme.text());
		Render2D.icon(ctx, Icons.CHEVRON_DOWN, profileX + profileW - 10.5f, mid, 6.5f, Theme.textDim());
		return profileX;
	}

	/**
	 * Discord's window in the game (the main menu has the same button in its corner). A green dot on it while Discord's
	 * messages come into the game, and over it the count of those not seen yet. Returns its left end.
	 */
	private float renderDiscord(DrawContext ctx, float right, float mid, double mx, double my) {
		float r = BUTTON / 2f;
		discordX = right - BUTTON;
		float cx = discordX + r;
		float hv = discordHover.target(Ui.inside(mx, my, discordX, mid - r, BUTTON, BUTTON) ? 1f : 0f).get();
		Render2D.circle(ctx, cx, mid, r, ColorUtil.lerp(Ui.cell(0f), DISCORD, hv));
		Render2D.icon(ctx, Icons.DISCORD, cx, mid, r * 1.1f, ColorUtil.lerp(Theme.textDim(), 0xFFFFFFFF, hv));
		if (DiscordNotes.working()) {
			Render2D.circle(ctx, cx + r * 0.72f, mid + r * 0.72f, 3f, 0xFF15171C);
			Render2D.circle(ctx, cx + r * 0.72f, mid + r * 0.72f, 2.1f, 0xFF3BA55D);
		}
		MessagesUi.badge(ctx, cx + r * 0.75f, mid - r * 0.75f, DiscordModule.unseen());
		return discordX;
	}

	/** The page under the header; as another tab is chosen, the old one leaves to one side while the new one comes from the other. */
	private void renderPages(DrawContext ctx, double mx, double my) {
		float x = winX + Ui.PAD;
		float y = winY + HEADER;
		float w = winW - 2f * Ui.PAD;
		float h = winH - HEADER - 1f;
		float t = turn.target(1f).get();
		float alpha = Render2D.alpha();
		if (t < 0.99f && leaving >= 0) {
			float out = Anim.clamp01(1f - t * 2.4f);
			if (out > 0.01f) {
				ctx.getMatrices().pushMatrix();
				ctx.getMatrices().translate(-side * 26f * t, 0f);
				Render2D.setAlpha(alpha * out * out);
				renderPage(ctx, leaving, x, y, w, h, -1000, -1000);
				ctx.getMatrices().popMatrix();
			}
			ctx.getMatrices().pushMatrix();
			ctx.getMatrices().translate(side * 30f * (1f - t), 0f);
			Render2D.setAlpha(alpha * Anim.clamp01((t - 0.15f) / 0.85f));
		} else {
			leaving = -1;
			ctx.getMatrices().pushMatrix();
		}
		boolean free = !drawer.over(mx, my) && !profiles.isOpen();
		if (searching()) results.render(ctx, x, y, w, h, free ? mx : -1000, free ? my : -1000);
		else renderPage(ctx, tab, x, y, w, h, free ? mx : -1000, free ? my : -1000);
		Render2D.setAlpha(alpha);
		ctx.getMatrices().popMatrix();
		if (drawer.visible()) drawer.render(ctx, x, y, w, h - Ui.PAD + 1f, mx, my);
		profiles.render(ctx, profileX + profileW, winY + HEADER + 1f, 160f, mx, my);
	}

	private void renderPage(DrawContext ctx, int page, float x, float y, float w, float h, double mx, double my) {
		if (lists[page] != null) {
			lists[page].render(ctx, x, y, w, h, mx, my);
			return;
		}
		// The libraries keep a margin below: their previews are panels of their own.
		float ph = h - Ui.PAD + 1f;
		switch (TABS[page]) {
			case KNIVES -> knivesPage.render(ctx, x, y, w, ph, mx, my, true);
			case COSMETICS -> cosmeticsPage.render(ctx, x, y, w, ph, mx, my, true);
			case PACKS -> packsPage.render(ctx, x, y, w, ph, mx, my, true);
			default -> library(TABS[page]).render(ctx, x, y, w, ph, mx, my, true);
		}
	}

	/** The library page of a tab (Characters, Pets, Emotes), or null. */
	@Nullable
	private LibraryPage library(Category category) {
		return switch (category) {
			case CHARACTERS -> charactersPage;
			case PETS -> petsPage;
			case EMOTES -> emotesPage;
			default -> null;
		};
	}

	// ------------------------------------------------------------------ input

	private void selectTab(int index) {
		boolean fromSearch = searching();
		setSearch("");
		searchFocused = false;
		drawer.close();
		if (index == tab && !fromSearch) return;
		if (index != tab) UiSounds.play(UiSounds.TAB);
		side = index >= tab ? 1 : -1;
		leaving = fromSearch || !animations() ? -1 : tab;
		turn.snap(animations() ? 0f : 1f);
		tab = index;
		if (lists[tab] != null) lists[tab].show(animations());
		if (library(category()) != null) library(category()).reset();
		// Packs put in the folder since the game started show up too.
		if (category() == Category.PACKS) PackMixer.refresh();
	}

	private static boolean in(double mx, double my, float x, float y, float w, float h) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		int button = click.button();
		if (hudEditor) return hud.mouseClicked(click.x(), click.y(), button, this::leaveEditor);
		double mx = toSpaceX(click.x());
		double my = toSpaceY(click.y());
		if (profiles.mouseClicked(mx, my, button)) return true;
		searchFocused = false;
		int tabAt = dock.at(mx, my);
		if (tabAt >= 0) {
			selectTab(tabAt);
			return true;
		}
		if (!in(mx, my, winX, winY, winW, winH)) {
			drawer.close();
			return false;
		}
		if (my <= winY + HEADER) return headerClicked(click, mx, my, button);
		if (drawer.mouseClicked(mx, my, button)) return true;
		if (drawer.module() != null) {
			// A click beside the open settings closes them instead of reaching the page.
			drawer.close();
			return true;
		}
		ModuleList list = list();
		if (list != null) return list.mouseClicked(mx, my, button);
		return pageClicked(mx, my, button);
	}

	private boolean headerClicked(Click click, double mx, double my, int button) {
		float top = winY + HEADER / 2f + 1f - BUTTON / 2f;
		if (searchField.over(mx, my)) {
			searchFocused = true;
			// A right click on the search empties it.
			if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) setSearch("");
			return true;
		}
		if (in(mx, my, discordX, top, BUTTON, BUTTON)) {
			// Discord's window; closing it comes back here.
			if (client != null) client.setScreen(DiscordScreen.entry(inWorld ? null : this));
			return true;
		}
		if (in(mx, my, editX, top, editW, BUTTON)) {
			if (inWorld) WorldGui.editLayout();
			else hudEditor = true;
			return true;
		}
		if (in(mx, my, profileX, top, profileW, BUTTON)) {
			profiles.toggle();
			return true;
		}
		if (list() == null && pageClicked(mx, my, button)) return true;
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
		long now = System.currentTimeMillis();
		if (now - pressedAt < 320L) {
			// A double click puts the window back in the middle.
			pressedAt = 0L;
			if (inWorld) {
				WorldGui.recall();
				return true;
			}
			offsetX = 0f;
			offsetY = 0f;
			return true;
		}
		pressedAt = now;
		if (inWorld) {
			WorldGui.grab();
			return true;
		}
		draggingWindow = true;
		grabX = click.x();
		grabY = click.y();
		grabOffsetX = offsetX;
		grabOffsetY = offsetY;
		return true;
	}

	/** A click for the libraries and the packs, whose switch and buttons are in the header too. */
	private boolean pageClicked(double mx, double my, int button) {
		return switch (category()) {
			case KNIVES -> knivesPage.mouseClicked(mx, my, button);
			case COSMETICS -> cosmeticsPage.mouseClicked(mx, my, button);
			case PACKS -> packsPage.mouseClicked(mx, my, button);
			case CHARACTERS, PETS, EMOTES -> library(category()).mouseClicked(mx, my, button);
			default -> false;
		};
	}

	private void leaveEditor() {
		hud.mouseReleased();
		if (backToWorld) {
			close();
			WorldGui.open();
			return;
		}
		hudEditor = false;
	}

	@Override
	public boolean mouseDragged(Click click, double deltaX, double deltaY) {
		if (hud.mouseDragged(click.x(), click.y())) return true;
		if (draggingWindow) {
			// The window follows the pointer on the screen (layout keeps its header on the screen).
			float s = baseScale();
			offsetX = grabOffsetX + (float) ((click.x() - grabX) / s);
			offsetY = grabOffsetY + (float) ((click.y() - grabY) / s);
			return true;
		}
		double mx = toSpaceX(click.x());
		double my = toSpaceY(click.y());
		drawer.mouseDragged(mx, my);
		if (list() != null) list().mouseDragged(mx, my);
		else switch (category()) {
			case KNIVES -> knivesPage.mouseDragged(mx, my);
			case COSMETICS -> cosmeticsPage.mouseDragged(mx, my);
			case CHARACTERS, PETS, EMOTES -> library(category()).mouseDragged(mx, my);
			default -> {
			}
		}
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		hud.mouseReleased();
		draggingWindow = false;
		drawer.mouseReleased();
		results.mouseReleased();
		for (ModuleList list : lists) if (list != null) list.mouseReleased();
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
		double mx = toSpaceX(mouseX);
		double my = toSpaceY(mouseY);
		if (drawer.mouseScrolled(mx, my, verticalAmount)) return true;
		if (dock.at(mx, my) >= 0) {
			// The wheel over the dock goes through the tabs.
			if (verticalAmount != 0.0) selectTab(Math.max(0, Math.min(TABS.length - 1, tab + (verticalAmount > 0 ? -1 : 1))));
			return true;
		}
		if (list() != null) list().scroll(verticalAmount);
		else switch (category()) {
			case KNIVES -> knivesPage.scroll(verticalAmount);
			case COSMETICS -> cosmeticsPage.scroll(verticalAmount);
			case PACKS -> packsPage.scroll(mx, my, verticalAmount);
			case CHARACTERS, PETS, EMOTES -> library(category()).scroll(verticalAmount);
			default -> {
			}
		}
		return true;
	}

	/** Whether something waits for a key to bind. */
	private boolean waiting() {
		if (drawer.waiting() || results.waiting()) return true;
		for (ModuleList list : lists) if (list != null && list.waiting()) return true;
		return false;
	}

	private boolean bound(int key) {
		if (drawer.keyPressed(key) || results.keyPressed(key)) return true;
		for (ModuleList list : lists) if (list != null && list.keyPressed(key)) return true;
		return false;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		int key = input.key();
		if (boundKey != GLFW.GLFW_KEY_UNKNOWN && key == boundKey) return true;
		boundKey = waiting() ? key : GLFW.GLFW_KEY_UNKNOWN;
		if (hudEditor) {
			if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) {
				leaveEditor();
				return true;
			}
			return super.keyPressed(input);
		}
		if (profiles.keyPressed(key)) return true;
		if (bound(key)) return true;
		if (navigate(key, (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0)) return true;
		if (key == GLFW.GLFW_KEY_F && (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
			searchFocused = true;
			return true;
		}
		if (searchFocused) {
			if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
				// With Control the whole of it goes.
				setSearch((input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0 ? "" : search.substring(0, search.length() - 1));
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
		if (key == GLFW.GLFW_KEY_ESCAPE) {
			if (drawer.module() != null) {
				drawer.close();
				return true;
			}
			if (!search.isEmpty()) {
				setSearch("");
				return true;
			}
			if (list() != null && list().closeSettings()) return true;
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
		if (profiles.charTyped(input.asString())) return true;
		if (waiting()) return true;
		searchFocused = true;
		if (search.length() < 32) setSearch(search + input.asString());
		return true;
	}

	/** The keys that go over the modules and the tabs; returns whether the key was used. */
	private boolean navigate(int key, boolean shift) {
		if (key == GLFW.GLFW_KEY_TAB) {
			selectTab(Math.floorMod(tab + (shift ? -1 : 1), TABS.length));
			return true;
		}
		ModuleList list = list();
		if (list == null) return false;
		switch (key) {
			case GLFW.GLFW_KEY_LEFT -> list.moveFocus(-1, 0);
			case GLFW.GLFW_KEY_RIGHT -> list.moveFocus(1, 0);
			case GLFW.GLFW_KEY_UP -> list.moveFocus(0, -1);
			case GLFW.GLFW_KEY_DOWN -> list.moveFocus(0, 1);
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
				return list.activate(shift);
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	private void setSearch(String text) {
		if (text.equals(search)) return;
		boolean was = searching();
		search = text;
		drawer.close();
		if (!was && searching()) results.show(false);
		results.search(text);
		packsPage.search(text);
	}

	/** Closes at once (the game takes input again); the close animation plays from a snapshot of the window. */
	@Override
	public void close() {
		if (inWorld) {
			WorldGui.close();
			return;
		}
		keep();
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		if (gui != null && gui.animations.on() && !hudEditor) {
			WindowTransition.close(this, gui.closeAnimation.get(), lastMouseX, lastMouseY, gui.speed(), gui.dimBackground.on() ? dim() : 0);
		}
		super.close();
	}

	/** Keeps what was set, as the GUI closes. */
	void keep() {
		ConfigManager.save();
		// Textures picked in the Packs tab and not applied yet are put in as the GUI closes: picking is enough.
		if (PackMixer.dirty() && !PackMixer.reloading()) PackMixer.apply();
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	// ------------------------------------------------------------------ persistence

	public static JsonObject saveLayout() {
		JsonObject json = new JsonObject();
		json.addProperty("page", TABS[tab].name());
		json.addProperty("x", offsetX);
		json.addProperty("y", offsetY);
		return json;
	}

	/** Reads the saved tab and place; layouts of the old panel GUI (numeric "tab", "panels") are ignored. */
	public static void loadLayout(JsonObject json) {
		if (json.has("page")) {
			String page = json.get("page").getAsString();
			for (Category category : TABS) if (category.name().equals(page)) tab = category.ordinal();
		}
		if (json.has("x") && json.has("y")) {
			offsetX = json.get("x").getAsFloat();
			offsetY = json.get("y").getAsFloat();
		}
	}
}
