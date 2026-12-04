package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.render.winter.WinterGui;
import com.google.gson.JsonObject;
import dev.v1zir.visuals.config.ConfigManager;
import dev.v1zir.visuals.controller.Targets;
import dev.v1zir.visuals.gui.UiSounds;
import dev.v1zir.visuals.gui.hud.HudDrag;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.pack.PackMixer;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.module.impl.hud.HudModule;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.FrameUniforms;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The click GUI: one landscape window over the blurred world. A top bar (logo, title, search), the
 * tabs on the left, and the selected tab's modules as a grid of cards; a card's settings slide in as
 * a column on the right. The Settings tab holds the theme editor and the GUI's own options, and the
 * HUD editor is reached from the Hud tab or the top bar.
 * <p>
 * Switching tabs slides the content in from the side the new tab lies on. Resting on a card brings up
 * a tooltip; its star makes it a favourite. The sidebar footer opens the config profiles. Keys: arrows
 * move a focus ring over the cards (also through search results), Enter toggles the focused module
 * (Shift+Enter opens its settings), Tab and Shift+Tab switch tabs, Escape closes what is open.
 */
public final class ClickGuiScreen extends Screen {
	private static final Category[] TABS = Category.values();
	private static final float HEADER = 20f;
	/** Selected sub-category chip of every tab. */
	private static final Map<Category, String> SUBS = new EnumMap<>(Category.class);
	/** Selected tab (Category ordinal); static so it is remembered between openings. */
	private static int tab;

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
	private final TopBar topBar = new TopBar();
	private final SettingsDrawer drawer = new SettingsDrawer();
	private final Anim open;
	private final Anim editor = new Anim(0f, 12f);
	private final Anim editButtonHover = new Anim(0f, 22f);
	private final Anim doneHover = new Anim(0f, 22f);
	/** 1 or -1 right after a tab switch (the side the new tab lies on), springing to 0: the content slides in. */
	private final Anim tabSlide = new Anim(0f, 12f);
	private final CardTooltip tooltip = new CardTooltip();
	private final Label titleWidth = new Label();
	private final Label editWidth = new Label();
	private final Label toolbarWidth = new Label();
	private final Label toolbarTitleWidth = new Label();
	private String search = "";
	private boolean searchFocused;
	private boolean initialized;
	private int lastMouseX;
	private int lastMouseY;
	private boolean hudEditor;
	@Nullable
	private ModuleCard pressedCard;
	@Nullable
	private HudModule draggingHud;
	private double hudDragX;
	private double hudDragY;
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
	private float editX;
	private float editW;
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
		winW = Math.min(sw - 16f, Math.max(400f, Math.min(660f, sw * 0.6f)));
		winH = Math.min(sh - 16f, Math.max(236f, Math.min(390f, sh * 0.64f)));
		winX = Math.round((sw - winW) / 2f);
		winY = Math.round((sh - winH) / 2f);
		float side = Sidebar.width(winW);
		contentX = winX + Ui.PAD + side + 10f;
		contentY = winY + Ui.BAR + Ui.PAD;
		contentW = winX + winW - 10f - contentX;
		contentH = winH - Ui.BAR - Ui.PAD * 2f;
	}

	/** Window rectangle in screen GUI coordinates (x, y, w, h), for the transitions. */
	void windowRect(float[] out) {
		layout();
		float s = baseScale();
		out[0] = width / 2f + (winX - spaceW() / 2f) * s;
		out[1] = height / 2f + (winY - spaceH() / 2f) * s;
		out[2] = winW * s;
		out[3] = winH * s;
	}

	// ------------------------------------------------------------------ rendering

	@Override
	protected void init() {
		if (initialized) return;
		// First showing: the 3D open draws the window through WindowTransition; anything else stops a close still playing.
		initialized = true;
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		if (!hudEditor && gui != null && gui.animations.on() && gui.openAnimation.is(ClickGuiModule.OPEN_3D)) WindowTransition.open(gui.speed());
		else WindowTransition.finish();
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
		if (edit < 0.999f) FrameUniforms.cursor(mouseX, mouseY);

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
			DrawContext swing = edit < 0.001f ? WindowTransition.openTarget(mouseX, mouseY) : null;
			if (swing != null) {
				drawWindow(swing, mouseX, mouseY, 1f, 1f, 0f);
			} else {
				// Normal open: the window grows from 94 % and rises into place while it fades in.
				float k = (0.94f + 0.06f * t) * (1f - 0.05f * edit);
				drawWindow(ctx, mouseX, mouseY, t * (1f - edit), k, (1f - t) * 10f);
			}
		}
		if (edit > 0.001f) {
			Render2D.setAlpha(edit);
			renderHudEditor(ctx, mouseX, mouseY);
		}
		Render2D.setAlpha(1f);
	}

	/**
	 * Draws the window in its own transform: scale around the screen centre and a vertical offset.
	 * Mouse coordinates are screen coordinates.
	 */
	void drawWindow(DrawContext ctx, int mouseX, int mouseY, float alpha, float scale, float rise) {
		layout();
		float s = baseScale();
		float sw = spaceW();
		float sh = spaceH();
		double mx = toSpaceX(mouseX);
		double my = toSpaceY(mouseY);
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

		// Two shadows, as a thing floating above a surface casts: a wide, faint one far below and a tighter, deeper one
		// close under it.
		Render2D.panelShadow(ctx, winX, winY + 12f, winW, winH, Ui.RADIUS, 46f, 0x5C000000, winX, winY, winW, winH);
		Render2D.panelShadow(ctx, winX, winY + 3f, winW, winH, Ui.RADIUS, 16f, 0x8C000000, winX, winY, winW, winH);
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		boolean glow = gui == null || gui.windowGlow.on();
		boolean lively = gui == null || gui.animations.on();
		double time = lively ? System.nanoTime() / 1.0e9 : 0.0;
		if (glow) {
			// A soft aura of the accents around the window, breathing slowly.
			int a = Math.round(30f + 10f * (float) Math.sin(time * 0.9));
			Render2D.glowAround(ctx, winX, winY, winW, winH, Ui.RADIUS, 34f, ColorUtil.withAlpha(Theme.accent(), a),
				ColorUtil.withAlpha(Theme.accent2(), a));
		}
		Render2D.panel(ctx, winX, winY, winW, winH, Ui.RADIUS, 0, Ui.LIT);
		if (glow) {
			drawLightLeak(ctx, time);
			drawRim(ctx, time);
		}
		// A hairline of the accents along the top edge, fading out towards the corners.
		float lineW = winW * 0.4f;
		Render2D.gradientH(ctx, winX + (winW - lineW) * 0.5f, winY, lineW * 0.5f, 1f, 0f, ColorUtil.withAlpha(Theme.accent(), 0),
			ColorUtil.withAlpha(Theme.accent(), 120));
		Render2D.gradientH(ctx, winX + winW * 0.5f, winY, lineW * 0.5f, 1f, 0f, ColorUtil.withAlpha(Theme.accent2(), 120),
			ColorUtil.withAlpha(Theme.accent2(), 0));
		WinterGui.cap(ctx, winX, winY, winW, Ui.RADIUS);
		topBar.render(ctx, winX, winY, winW, mx, my, search, searchFocused);
		sidebar.render(ctx, winX + Ui.PAD, contentY, Sidebar.width(winW), contentH, tab, searching(), mx, my);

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
			// Clipped to the window below the top bar, so the column and its shadow emerge from the window edge.
			ctx.enableScissor((int) Math.floor(winX + 1f), (int) Math.floor(winY + Ui.BAR + 1f), (int) Math.ceil(winX + winW - 1f),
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
	 * A soft light of the accents coming in through the top of the window, as through the top of a pane of glass, under
	 * the top bar's things; it drifts slowly from side to side. It stays inside the window, clear of its corners.
	 */
	private void drawLightLeak(DrawContext ctx, double time) {
		float soft = 24f;
		float w = winW * 0.34f;
		float cx = winX + winW * 0.5f + (float) Math.sin(time * 0.21) * winW * 0.06f;
		int a = Theme.style() == Theme.Style.GLASS ? 30 : 22;
		Render2D.glow(ctx, cx - w / 2f, winY + soft + 1f, w, 1f, 0f, soft, ColorUtil.withAlpha(Theme.accent(), a),
			ColorUtil.withAlpha(Theme.accent2(), a));
	}

	/**
	 * The window's rim in the accents, with a light slowly travelling round it clockwise: every corner takes its turn at
	 * the brightest, and the colours blend along the edges between them.
	 */
	private void drawRim(DrawContext ctx, double time) {
		float phase = (float) (time * 0.11 % 1.0);
		int accent = Theme.accent();
		int accent2 = Theme.accent2();
		Render2D.outline(ctx, winX, winY, winW, winH, Ui.RADIUS, 1f, rimColor(accent, accent2, phase), rimColor(accent, accent2, phase - 0.25f),
			rimColor(accent, accent2, phase - 0.5f), rimColor(accent, accent2, phase - 0.75f));
	}

	/** A corner of the rim: brightest when phase comes round to a whole turn, in a mix of both accents that turns with it. */
	private static int rimColor(int accent, int accent2, float phase) {
		double angle = phase * Math.PI * 2.0;
		float light = 0.5f + 0.5f * (float) Math.cos(angle);
		int color = ColorUtil.lerp(accent, accent2, 0.5f + 0.5f * (float) Math.sin(angle));
		return ColorUtil.withAlpha(color, Math.round(12f + 72f * light * light));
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

	/** Content title with its module count on the left; sub-category chips (and Edit layout on the Hud tab) on the right. */
	private void renderHeader(DrawContext ctx, double mx, double my, boolean mouseFree) {
		float mid = contentY + HEADER / 2f;
		SdfFont bold = Fonts.bold();
		String title = searching() ? "Search" : category().title();
		Render2D.textMiddle(ctx, bold, title, contentX, mid, 10f, Theme.text());
		float right = contentX + contentW;
		if (category() == Category.SETTINGS && !searching()) {
			drawCount(ctx, contentX + titleWidth.width(bold, title, 10f) + 8f, mid, -1);
			return;
		}
		if (category() == Category.KNIVES && !searching()) {
			knivesPage.renderHeader(ctx, contentX + titleWidth.width(bold, title, 10f) + 8f, right, mid, mouseFree ? mx : -1000, mouseFree ? my : -1000);
			return;
		}
		if (category() == Category.COSMETICS && !searching()) {
			cosmeticsPage.renderHeader(ctx, contentX + titleWidth.width(bold, title, 10f) + 8f, right, mid, mouseFree ? mx : -1000, mouseFree ? my : -1000);
			return;
		}
		if (category() == Category.PACKS) {
			packsPage.renderHeader(ctx, contentX + titleWidth.width(bold, title, 10f) + 8f, right, mid, mouseFree ? mx : -1000, mouseFree ? my : -1000);
			return;
		}
		if (library() != null && !searching()) {
			library().renderHeader(ctx, contentX + titleWidth.width(bold, title, 10f) + 8f, right, mid, mouseFree ? mx : -1000, mouseFree ? my : -1000);
			return;
		}
		ModuleGrid grid = searching() ? searchGrid : grids[tab];
		drawCount(ctx, contentX + titleWidth.width(bold, title, 10f) + 8f, mid, grid.count());
		if (searching()) return;
		double hx = mouseFree ? mx : -1000;
		double hy = mouseFree ? my : -1000;
		if (category() == Category.HUD) {
			// Edit layout: opens the HUD editor.
			SdfFont font = Fonts.semibold();
			editW = editWidth.width(font, "Edit layout", Ui.SMALL) + 28f;
			editX = right - editW;
			float hv = editButtonHover.target(Ui.inside(hx, hy, editX, mid - 10f, editW, 20f) ? 1f : 0f).get();
			Render2D.matte(ctx, editX, mid - 10f, editW, 20f, Ui.CELL_RADIUS + 2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(12 + 10 * hv)), Ui.LIT);
			Render2D.rim(ctx, editX, mid - 10f, editW, 20f, Ui.CELL_RADIUS + 2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(22 + 16 * hv)), Ui.LIT);
			Render2D.icon(ctx, Icons.MOVE, editX + 11f, mid, 7f, Theme.text());
			Render2D.textMiddle(ctx, font, "Edit layout", editX + 20f, mid, Ui.SMALL, Theme.text());
			right = editX - 8f;
		}
		grid.renderChips(ctx, right, mid, hx, hy);
	}

	/** "n modules" next to the title (n < 0 draws the Settings subtitle). */
	private void drawCount(DrawContext ctx, float x, float mid, int n) {
		if (n != countFor) {
			countFor = n;
			countText = n < 0 ? "Theme, interface and animations" : n == 1 ? "1 module" : n + " modules";
		}
		Render2D.textMiddle(ctx, Fonts.medium(), countText, x, mid + 1f, Ui.TINY, Theme.textFaint());
	}

	// ------------------------------------------------------------------ HUD editor

	private void renderHudEditor(DrawContext ctx, int mouseX, int mouseY) {
		SdfFont font = Fonts.semibold();
		for (Module module : ModuleManager.all()) {
			if (!(module instanceof HudModule hud)) continue;
			float x = hud.x(width);
			float y = hud.y(height);
			boolean hover = Ui.inside(mouseX, mouseY, x - 2, y - 2, hud.width() + 4, hud.height() + 4) || draggingHud == hud;
			int color = hud.isEnabled() ? Theme.accent() : 0xFF75767C;
			Render2D.round(ctx, x - 2, y - 2, hud.width() + 4, hud.height() + 4, 5f, ColorUtil.withAlpha(color, hover ? 40 : 16));
			Render2D.outline(ctx, x - 2, y - 2, hud.width() + 4, hud.height() + 4, 5f, 1f, ColorUtil.withAlpha(color, hover ? 220 : 110));
			if (hover || !hud.isEnabled()) {
				// Name tag above the element (below it near the top edge), with an "off" mark when disabled.
				float nw = font.width(hud.name(), 6.5f);
				float lw = nw + 8f + (hud.isEnabled() ? 0f : 14f);
				float ly = y - 14f < 40f ? y + hud.height() + 4f : y - 14f;
				Render2D.round(ctx, x - 2, ly, lw, 11f, 3.5f, ColorUtil.withAlpha(color, 210));
				Render2D.textMiddle(ctx, font, hud.name(), x + 2, ly + 5.5f, 6.5f, 0xFFFFFFFF);
				if (!hud.isEnabled()) Render2D.textMiddle(ctx, font, "off", x + 2 + nw + 3f, ly + 5.5f, 6.5f, 0x99FFFFFF);
			}
		}
		HudDrag.renderEditor(ctx, mouseX, mouseY, width, height);
		renderToolbar(ctx, mouseX, mouseY);
	}

	/** Floating bar low on the screen: what the editor does, and a Done button back to the window. */
	private void renderToolbar(DrawContext ctx, int mouseX, int mouseY) {
		SdfFont font = Fonts.semibold();
		String hint = "Drag to move  ·  Right click to toggle";
		float hw = toolbarWidth.width(Fonts.regular(), hint, Ui.TINY);
		float h = 22f;
		doneW = 40f;
		float w = 12f + 10f + 6f + toolbarTitleWidth.width(font, "HUD layout", 7f) + 10f + hw + 10f + doneW + 4f;
		float x = width / 2f - w / 2f;
		// Low in the screen, above the hotbar: the top centre usually holds the compass.
		float y = height - 66f;
		float mid = y + h / 2f;
		Render2D.panelShadow(ctx, x, y + 2f, w, h, Ui.PANEL_RADIUS, 12f, Theme.shadow(), x, y, w, h);
		Render2D.panel(ctx, x, y, w, h, Ui.PANEL_RADIUS);
		Render2D.icon(ctx, Icons.MOVE, x + 15f, mid, 7f, Theme.textDim());
		float tx = Render2D.textMiddle(ctx, font, "HUD layout", x + 25f, mid, 7f, Theme.text()) + x + 25f + 10f;
		Render2D.textMiddle(ctx, Fonts.regular(), hint, tx, mid, Ui.TINY, Theme.textDim());
		doneX = x + w - 4f - doneW;
		doneY = y + 3f;
		// The one primary action here, so it carries the accent.
		float hv = doneHover.target(Ui.inside(mouseX, mouseY, doneX, doneY, doneW, h - 6f) ? 1f : 0f).get();
		int accent = Theme.accent();
		Render2D.round(ctx, doneX, doneY, doneW, h - 6f, Ui.CELL_RADIUS + 1f, ColorUtil.withAlpha(accent, Math.round(56 + 30 * hv)));
		Render2D.outline(ctx, doneX, doneY, doneW, h - 6f, Ui.CELL_RADIUS + 1f, 1f, ColorUtil.withAlpha(accent, 170));
		Render2D.textCentered(ctx, font, "Done", doneX + doneW / 2f, Render2D.middle(font, mid, 7f), 7f, 0xFFFFFFFF);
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
		double mx = toSpaceX(click.x());
		double my = toSpaceY(click.y());
		if (sidebar.menuClicked(mx, my, button)) return true;
		searchFocused = false;
		if (!Ui.inside(mx, my, winX, winY, winW, winH)) {
			drawer.close();
			return false;
		}
		if (topBar.overSearch(mx, my)) {
			searchFocused = true;
			return true;
		}
		if (topBar.overHudButton(mx, my)) {
			topBar.pressHud(true);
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
		float mid = contentY + HEADER / 2f;
		if (!searching()) {
			if (category() == Category.HUD && Ui.inside(mx, my, editX, mid - 10f, editW, 20f)) {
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
		for (Module module : ModuleManager.all()) {
			if (!(module instanceof HudModule hud)) continue;
			float x = hud.x(width);
			float y = hud.y(height);
			if (Ui.inside(mx, my, x - 2, y - 2, hud.width() + 4, hud.height() + 4)) {
				// Buttons inside an element (Spotify controls) work here too.
				if (hud.isEnabled() && hud.mouseClicked(mx, my, button)) return true;
				if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) hud.toggle();
				else {
					draggingHud = hud;
					hudDragX = mx - x;
					hudDragY = my - y;
					HudDrag.begin(hud, mx, my, width, height);
				}
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		if (draggingHud != null) {
			// It follows the pointer, snapping to the screen's lines and the other elements (HudDrag).
			HudDrag.follow(click.x(), click.y(), width, height);
			return true;
		}
		double mx = toSpaceX(click.x());
		double my = toSpaceY(click.y());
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
		double mx = toSpaceX(click.x());
		double my = toSpaceY(click.y());
		topBar.pressHud(false);
		if (!hudEditor && topBar.overHudButton(mx, my) && click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			drawer.close();
			hudEditor = true;
		}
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
		double mx = toSpaceX(mouseX);
		double my = toSpaceY(mouseY);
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
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		if (key == GLFW.GLFW_KEY_ESCAPE || gui != null && key == gui.key() && !searchFocused) {
			close();
			return true;
		}
		return super.keyPressed(input);
	}

	@Override
	public boolean charTyped(CharInput input) {
		if (!input.isValidChar() || hudEditor) return false;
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
		if (json.has("subs")) {
			JsonObject subs = json.getAsJsonObject("subs");
			for (Category category : TABS) {
				if (subs.has(category.name())) SUBS.put(category, subs.get(category.name()).getAsString());
			}
		}
	}
}
