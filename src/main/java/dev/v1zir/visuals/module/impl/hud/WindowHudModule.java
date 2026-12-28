package dev.v1zir.visuals.module.impl.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.v1zir.visuals.gui.hud.Notifications;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.window.WindowCapture;
import dev.v1zir.visuals.render.window.WindowFeed;
import dev.v1zir.visuals.render.window.WindowLookup;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Window HUD: an app open on Windows (Spotify, Discord, a browser...) live on the HUD, as Window Screen hangs one in the
 * world. With the chat open a click on it brings it up large in the middle of the screen, over the chat, where it
 * works under the mouse: a click, a drag and the wheel go to the app where you point, and after a click on it the keys
 * too (KeyboardMixin: characters as typed, Enter, Backspace, the arrows..., Ctrl+V pastes) until Escape, a click beside
 * it or the chat closing. The button on its bar, a click beside it or closing the chat puts it back in its place,
 * where its bar moves it. With Click to enlarge off it works in its place instead. Windows only.
 */
public final class WindowHudModule extends HudModule {
	private static final float BAR = 13f;
	private static final float PAD = 3f;
	/** Room kept between the window and the edges of the game's window. */
	private static final float MARGIN = 6f;
	/** Room kept under the window up large, for the chat's line. */
	private static final float CHAT_LINE = 20f;
	/** The app's shape until its first picture comes (16:10). */
	private static final float ASPECT = 0.625f;
	/** The button on the bar of the window up large that puts it back. */
	private static final float BUTTON = 9f;

	/** The app, by its file name, from the apps with a window open. */
	public final AppSetting app = add(new AppSetting());
	/** The window's width as a share of the game window's; its height follows the app's window. */
	public final NumberSetting size = add(new NumberSetting("Width", 30, 12, 70, 1).suffix("%"));
	/** A click brings the window up large, and the app takes the mouse there (off: it takes it in its place). */
	public final BoolSetting enlarge = add(new BoolSetting("Click to enlarge", true));
	/** The window's width up large, as a share of the game window's (less if its height does not fit). */
	public final NumberSetting enlargedSize = add(new NumberSetting("Enlarged width", 75, 40, 95, 1).suffix("%"));
	public final NumberSetting fps = add(new NumberSetting("Capture FPS", 20.0, 1.0, 60.0, 1.0));
	public final NumberSetting opacity = add(new NumberSetting("Opacity", 1.0, 0.4, 1.0, 0.05));

	private final WindowFeed feed = new WindowFeed("Window HUD", app::get, fps::get);
	/** On with a preview's picture and no app (WindowHudModule.preview). */
	private boolean previewing;
	/** Up large over the chat, and how far it has grown there (0 in its place, 1 up large). */
	private boolean enlarged;
	private final Anim grow = new Anim(0f, 13f);
	/** The hint on the picture in its place, and the button of the window up large lit under the mouse. */
	private final Anim hint = new Anim(0f, 18f);
	private final Anim buttonLit = new Anim(0f, 22f);
	/** Where the window, its picture and its button were drawn last (HUD coordinates). */
	private float panelX;
	private float panelY;
	private float panelW;
	private float panelH;
	private float viewX;
	private float viewY;
	private float viewW;
	private float viewH;
	private float buttonX;
	private float buttonY;
	/** The app's pixel the mouse went to last, and the buttons held down in the app since a click on it. */
	private int movedX = -1;
	private int movedY = -1;
	private boolean leftHeld;
	private boolean rightHeld;
	/** The app takes the game's keys (after a click on it), and the hint saying so shown. */
	private boolean typing;
	private final Anim typingShown = new Anim(0f, 14f);

	public WindowHudModule() {
		super("Window HUD", "An app of your PC (Spotify, Discord...) live on the HUD; with the chat open, click it to use it", 0.005f, 0.3f);
		setSubCategory("Media");
		ClientTickEvents.END_CLIENT_TICK.register(app::tick);
	}

	@Override
	public String suffix() {
		String name = app.get();
		return name.toLowerCase().endsWith(".exe") ? name.substring(0, name.length() - 4) : name;
	}

	/**
	 * Turns the module on showing this picture as if the app had sent it, without looking for the app (which only works
	 * on Windows): previews and the game tests, on any system. Render thread.
	 */
	public void preview(WindowCapture.Frame picture) {
		previewing = true;
		setEnabled(true, false);
		feed.show(picture);
	}

	@Override
	protected void onEnable() {
		if (previewing) return;
		if (!WindowLookup.supported()) {
			Notifications.push(Icons.APP_WINDOW, "Window HUD", "Works on Windows only", false);
			setEnabled(false, false);
			return;
		}
		movedX = -1;
		movedY = -1;
		feed.start();
	}

	@Override
	protected void onDisable() {
		stopTyping();
		if (leftHeld) release(true);
		if (rightHeld) release(false);
		enlarged = false;
		previewing = false;
		grow.snap(0f);
		feed.close();
	}

	@Override
	public void onTick() {
		feed.tick();
		// The keys go back to the game with the chat closed, or the game left (Alt+Tab).
		if (typing && (!(mc.currentScreen instanceof ChatScreen) || !mc.isWindowFocused())) stopTyping();
	}

	@Override
	protected void render(DrawContext ctx, float tickDelta, float x, float y) {
		feed.upload();
		feed.shown();
		boolean chat = mc.currentScreen instanceof ChatScreen;
		// The chat closed: the window goes back to its place.
		if (enlarged && !chat) shrink();
		layout();
		float t = grow.target(enlarged ? 1f : 0f).get();
		// Over the open chat it is drawn after the chat, above everything (renderOver).
		if (chat && t > 0.001f) return;
		draw(ctx, x, y, t);
	}

	@Override
	public boolean renderOver(DrawContext ctx, int screenWidth, int screenHeight) {
		if (mc.options.hudHidden) {
			shrink();
			return false;
		}
		float t = grow.target(enlarged ? 1f : 0f).get();
		if (t <= 0.001f) return false;
		draw(ctx, x(screenWidth), y(screenHeight), t);
		return true;
	}

	/** Up large, it takes every click and the wheel. */
	@Override
	public boolean modal() {
		return enlarged && mc.currentScreen instanceof ChatScreen;
	}

	/** The window's size in its place: a share of the game window's width, the app's own shape, never more than there is room for. */
	private void layout() {
		float screenW = mc.getWindow().getScaledWidth();
		float screenH = mc.getWindow().getScaledHeight();
		float aspect = aspect();
		float picW = Math.min(Math.max(80f, screenW * size.f() / 100f), screenW - MARGIN * 2f - PAD * 2f);
		float picH = picW * aspect;
		float roomH = screenH - MARGIN * 2f - BAR - PAD;
		if (picH > roomH) {
			picH = Math.max(40f, roomH);
			picW = picH / aspect;
		}
		width = picW + PAD * 2f;
		height = picH + BAR + PAD;
	}

	/** The app's window's height to its width. */
	private float aspect() {
		int pw = feed.width(), ph = feed.height();
		return pw > 0 && ph > 0 ? (float) ph / pw : ASPECT;
	}

	/**
	 * The window in its place at (dockX, dockY) (t 0), up large in the middle of the screen, the game dimmed behind it
	 * (t 1), or on its way between, its picture on whole screen pixels so it is never blurred between two.
	 */
	private void draw(DrawContext ctx, float dockX, float dockY, float t) {
		float screenW = mc.getWindow().getScaledWidth();
		float screenH = mc.getWindow().getScaledHeight();
		float x = dockX, y = dockY, w = width, h = height;
		if (t > 0f) {
			float aspect = aspect();
			float picW = Math.min(Math.max(80f, screenW * enlargedSize.f() / 100f), screenW - MARGIN * 2f - PAD * 2f);
			float picH = picW * aspect;
			float roomH = screenH - MARGIN - CHAT_LINE - BAR - PAD;
			if (picH > roomH) {
				picH = Math.max(40f, roomH);
				picW = picH / aspect;
			}
			float bigW = picW + PAD * 2f;
			float bigH = picH + BAR + PAD;
			x = MathHelper.lerp(t, dockX, (screenW - bigW) / 2f);
			y = MathHelper.lerp(t, dockY, MARGIN + (screenH - MARGIN - CHAT_LINE - bigH) / 2f);
			w = MathHelper.lerp(t, width, bigW);
			h = MathHelper.lerp(t, height, bigH);
			Render2D.rect(ctx, 0f, 0f, screenW, screenH, ColorUtil.withAlpha(0xFF000000, Math.round(110f * t)));
		}
		panelX = x;
		panelY = y;
		panelW = w;
		panelH = h;
		Render2D.setAlpha(MathHelper.lerp(t, opacity.f(), 1f));
		panel(ctx, x, y, w, h, 7f);
		// The bar: the app, then its window's title; up large, the button that puts it back.
		float barY = y + BAR / 2f + 0.5f;
		float titleEnd = x + w - 6f;
		if (t > 0f) {
			buttonX = x + w - 3f - BUTTON;
			buttonY = barY - BUTTON / 2f;
			boolean over = enlarged && mc.currentScreen instanceof ChatScreen && onButton(mouseX(), mouseY());
			float lit = buttonLit.target(over ? 1f : 0f).get();
			Render2D.round(ctx, buttonX, buttonY, BUTTON, BUTTON, 3f, ColorUtil.withAlpha(0xFFFFFFFF, Math.round((34f + 46f * lit) * t)));
			Render2D.outline(ctx, buttonX, buttonY, BUTTON, BUTTON, 3f, 0.8f, ColorUtil.withAlpha(0xFFFFFFFF, Math.round((40f + 60f * lit) * t)));
			Render2D.icon(ctx, Icons.MINUS, buttonX + BUTTON / 2f, barY, 6.5f, ColorUtil.withAlpha(Theme.text(), Math.round(255f * t)));
			titleEnd = buttonX - 4f;
		}
		String name = suffix();
		Render2D.icon(ctx, Icons.APP_WINDOW, x + 8f, barY, 6.5f, Theme.accent());
		Render2D.textMiddle(ctx, Fonts.semibold(), name, x + 14f, barY, 5.5f, Theme.text());
		String title = feed.title();
		float titleW = titleEnd - (x + 14f + Fonts.semibold().width(name, 5.5f) + 8f);
		if (!title.isBlank() && titleW > 20f) {
			String shown = Fonts.medium().trim(title, 5f, titleW);
			Render2D.textMiddle(ctx, Fonts.medium(), shown, titleEnd - Fonts.medium().width(shown, 5f), barY, 5f, Theme.textFaint());
		}
		double scale = mc.getWindow().getScaleFactor();
		int pixelX = (int) Math.round((x + PAD) * scale);
		int pixelY = (int) Math.round((y + BAR) * scale);
		int pixelW = (int) Math.round((w - PAD * 2f) * scale);
		int pixelH = (int) Math.round((h - BAR - PAD) * scale);
		viewX = (float) (pixelX / scale);
		viewY = (float) (pixelY / scale);
		viewW = (float) (pixelW / scale);
		viewH = (float) (pixelH / scale);
		GpuTextureView view = feed.view();
		if (view != null) {
			Render2D.image(ctx, TextureSetup.of(view, RenderSystem.getSamplerCache().get(FilterMode.LINEAR)), viewX, viewY, viewW, viewH, 4f, 0xFFFFFFFF);
			pointer(ctx, t);
		} else {
			placeholder(ctx);
		}
		Render2D.setAlpha(1f);
	}

	/**
	 * With the chat open, the mouse over the picture: where the app takes the mouse (up large, or in its place with
	 * Click to enlarge off) it moves in the app (and drags, with a button held since a click on it) and a rim shows it;
	 * in its place, a hint says a click brings it up large.
	 */
	private void pointer(DrawContext ctx, float t) {
		if (!(mc.currentScreen instanceof ChatScreen)) {
			hint.target(0f).get();
			return;
		}
		double mx = mouseX();
		double my = mouseY();
		boolean held = leftHeld || rightHeld;
		if (!enlarged && enlarge.on()) {
			boolean over = t <= 0.001f && inside(mx, my);
			float shown = hint.target(over ? 1f : 0f).get();
			if (shown > 0.01f) hint(ctx, shown);
			return;
		}
		hint.target(0f).get();
		float keys = typingShown.target(typing ? 1f : 0f).get();
		if (keys > 0.01f) typingHint(ctx, keys);
		if (!held && !inside(mx, my)) {
			if (typing) Render2D.outline(ctx, viewX, viewY, viewW, viewH, 4f, 1.2f, ColorUtil.withAlpha(Theme.accent(), 200));
			return;
		}
		int[] at = pixel(mx, my);
		if (at != null && (at[0] != movedX || at[1] != movedY)) {
			movedX = at[0];
			movedY = at[1];
			feed.post(WindowFeed.WM_MOUSEMOVE, buttons(), at[0], at[1]);
		}
		Render2D.outline(ctx, viewX, viewY, viewW, viewH, 4f, 1.2f, ColorUtil.withAlpha(Theme.accent(), held || typing ? 230 : 160));
	}

	/** While the app takes the keys: a pill at the picture's foot saying so, and how to give them back. */
	private void typingHint(DrawContext ctx, float shown) {
		float size = 5f;
		String label = Fonts.medium().trim("Typing in " + suffix() + " · Esc to stop", size, viewW - 30f);
		if (label.isBlank() || viewH < 30f) return;
		float labelW = Fonts.medium().width(label, size) + 20f;
		float labelH = 11f;
		float cx = viewX + viewW / 2f;
		float top = viewY + viewH - labelH - 5f + (1f - shown) * 3f;
		Render2D.round(ctx, cx - labelW / 2f, top, labelW, labelH, labelH / 2f, ColorUtil.withAlpha(0xFF000000, Math.round(190f * shown)));
		Render2D.icon(ctx, Icons.KEYBOARD, cx - labelW / 2f + 8f, top + labelH / 2f, 6f, ColorUtil.withAlpha(Theme.accent(), Math.round(255f * shown)));
		Render2D.text(ctx, Fonts.medium(), label, cx - labelW / 2f + 14f, Render2D.middle(Fonts.medium(), top + labelH / 2f, size), size,
			ColorUtil.withAlpha(0xFFFFFFFF, Math.round(235f * shown)));
	}

	/** The picture in its place under the mouse: lit round its edge, and a label in its middle saying a click enlarges it. */
	private void hint(DrawContext ctx, float shown) {
		Render2D.outline(ctx, viewX, viewY, viewW, viewH, 4f, 1.2f, ColorUtil.withAlpha(Theme.accent(), Math.round(170f * shown)));
		float size = 5f;
		String label = Fonts.medium().trim("Click to enlarge", size, viewW - 18f);
		if (label.isBlank() || viewH < 24f) return;
		float labelW = Fonts.medium().width(label, size) + 10f;
		float labelH = 10f;
		float cx = viewX + viewW / 2f;
		// In the middle: the chat's lines often cover the foot of a window in its place.
		float top = viewY + (viewH - labelH) / 2f + (1f - shown) * 3f;
		Render2D.round(ctx, cx - labelW / 2f, top, labelW, labelH, 5f, ColorUtil.withAlpha(0xFF000000, Math.round(170f * shown)));
		Render2D.textCentered(ctx, Fonts.medium(), label, cx, Render2D.middle(Fonts.medium(), top + labelH / 2f, size), size,
			ColorUtil.withAlpha(0xFFFFFFFF, Math.round(235f * shown)));
	}

	/** The picture's place while the app shows none: why, on the app's dark. */
	private void placeholder(DrawContext ctx) {
		Render2D.round(ctx, viewX, viewY, viewW, viewH, 4f, 0xFF0B0B0D);
		float cx = viewX + viewW / 2f;
		float cy = viewY + viewH / 2f;
		String line = !WindowLookup.supported() ? "Works on Windows only"
			: feed.found() ? "Waiting for " + suffix() + "'s picture" : "Open " + suffix() + " to see it here";
		Render2D.icon(ctx, Icons.APP_WINDOW, cx, cy - 6f, 12f, Theme.textDim());
		float size = 5.5f;
		Render2D.textCentered(ctx, Fonts.medium(), Fonts.medium().trim(line, size, viewW - 12f), cx, Render2D.middle(Fonts.medium(), cy + 8f, size), size,
			Theme.textDim());
	}

	private double mouseX() {
		return mc.mouse.getScaledX(mc.getWindow());
	}

	private double mouseY() {
		return mc.mouse.getScaledY(mc.getWindow());
	}

	private boolean inside(double mx, double my) {
		return viewW > 0f && mx >= viewX && mx < viewX + viewW && my >= viewY && my < viewY + viewH;
	}

	private boolean onPanel(double mx, double my) {
		return panelW > 0f && mx >= panelX && mx < panelX + panelW && my >= panelY && my < panelY + panelH;
	}

	private boolean onButton(double mx, double my) {
		return mx >= buttonX - 1f && mx < buttonX + BUTTON + 1f && my >= buttonY - 1f && my < buttonY + BUTTON + 1f;
	}

	/** The app's pixel at a point of the HUD, the nearest one on the picture's edge for a point off it. */
	@Nullable
	private int[] pixel(double mx, double my) {
		int pw = feed.width(), ph = feed.height();
		if (pw <= 0 || ph <= 0 || viewW <= 0f || viewH <= 0f) return null;
		double u = Math.clamp((mx - viewX) / viewW, 0.0, 1.0);
		double v = Math.clamp((my - viewY) / viewH, 0.0, 1.0);
		return new int[]{Math.min(pw - 1, (int) (u * pw)), Math.min(ph - 1, (int) (v * ph))};
	}

	/** The buttons held down in the app, as a mouse message says them. */
	private int buttons() {
		return (leftHeld ? WindowFeed.MK_LBUTTON : 0) | (rightHeld ? WindowFeed.MK_RBUTTON : 0);
	}

	/** Back to its place, a button held in the app let go there (and the keys back to the game). */
	private void shrink() {
		if (!enlarged) return;
		stopTyping();
		if (leftHeld) release(true);
		if (rightHeld) release(false);
		enlarged = false;
	}

	/**
	 * A click with the chat open (in the HUD editor a click moves it instead). In its place, a left click on the picture
	 * brings it up large (or, with Click to enlarge off, goes to the app there). Up large it takes every click: on the
	 * picture it goes to the app, on its button or beside it the window goes back.
	 */
	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (!(mc.currentScreen instanceof ChatScreen)) return false;
		if (enlarged) {
			if (onButton(mx, my) || !onPanel(mx, my)) shrink();
			else press(mx, my, button);
			return true;
		}
		if (button > GLFW.GLFW_MOUSE_BUTTON_RIGHT || feed.view() == null || !inside(mx, my)) {
			// A click elsewhere with the chat open: the keys go back to the chat.
			stopTyping();
			return false;
		}
		if (!enlarge.on()) return press(mx, my, button);
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
		enlarged = true;
		movedX = -1;
		movedY = -1;
		return true;
	}

	/** A press on the picture goes to the app there; true if it did. */
	private boolean press(double mx, double my, int button) {
		if (button > GLFW.GLFW_MOUSE_BUTTON_RIGHT || feed.view() == null || !inside(mx, my)) return false;
		int[] at = pixel(mx, my);
		if (at == null) return false;
		boolean left = button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
		// Clicked into the app: it takes the keys from now on, still behind the game.
		typing = true;
		feed.focus(true);
		movedX = at[0];
		movedY = at[1];
		feed.post(WindowFeed.WM_MOUSEMOVE, buttons(), at[0], at[1]);
		if (left) leftHeld = true;
		else rightHeld = true;
		feed.post(left ? WindowFeed.WM_LBUTTONDOWN : WindowFeed.WM_RBUTTONDOWN, buttons(), at[0], at[1]);
		return true;
	}

	/** The wheel with the chat open: over the picture, it turns in the app there; up large, the window keeps it from what is under it. */
	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		if (!(mc.currentScreen instanceof ChatScreen)) return false;
		if (feed.view() == null || !inside(mx, my)) return enlarged;
		int[] at = pixel(mx, my);
		if (at != null) feed.wheel(amount, at[0], at[1]);
		return true;
	}

	/** The keys back to the game (the app told it is left). */
	private void stopTyping() {
		typing = false;
		feed.focus(false);
	}

	/** The Window HUD whose app takes the game's keys now (with the chat open), or null. */
	@Nullable
	private static WindowHudModule typingOne() {
		WindowHudModule module = ModuleManager.get(WindowHudModule.class);
		return module != null && module.isEnabled() && module.typing && mc.currentScreen instanceof ChatScreen ? module : null;
	}

	/**
	 * A key of the game (KeyboardMixin, before the game and the chat see it): while the app takes the keys, the keys
	 * that type nothing go to it as keys and Ctrl+V pastes there (WindowFeed.keyEvent); Escape gives the keys back to
	 * the chat. F1 to F12 stay the game's. True when it was the app's (the game does not see it then).
	 */
	public static boolean key(int key, int scancode, int modifiers, int action) {
		WindowHudModule module = typingOne();
		if (module == null) return false;
		if (key == GLFW.GLFW_KEY_ESCAPE) {
			if (action == GLFW.GLFW_PRESS) module.stopTyping();
			return true;
		}
		return module.feed.keyEvent(key, scancode, modifiers, action);
	}

	/** Characters typed (KeyboardMixin): to the app while it takes the keys; true when they went there. */
	public static boolean chars(String typed) {
		WindowHudModule module = typingOne();
		if (module == null) return false;
		module.feed.type(typed);
		return true;
	}

	/**
	 * A mouse button let go anywhere (MouseMixin): a press that went to the app gets its release there, where the mouse
	 * is by then (on the picture's edge if it left it), or where it was last with the chat closed. An app left with a
	 * button held down takes no more clicks.
	 */
	public static void button(int button, int action) {
		if (action != GLFW.GLFW_RELEASE || button > GLFW.GLFW_MOUSE_BUTTON_RIGHT) return;
		WindowHudModule module = ModuleManager.get(WindowHudModule.class);
		if (module != null) module.release(button == GLFW.GLFW_MOUSE_BUTTON_LEFT);
	}

	private void release(boolean left) {
		if (left ? !leftHeld : !rightHeld) return;
		if (mc.currentScreen instanceof ChatScreen) {
			int[] at = pixel(mouseX(), mouseY());
			if (at != null) {
				movedX = at[0];
				movedY = at[1];
			}
		}
		if (movedX >= 0 && movedY >= 0) feed.post(WindowFeed.WM_MOUSEMOVE, buttons(), movedX, movedY);
		if (left) leftHeld = false;
		else rightHeld = false;
		if (movedX >= 0 && movedY >= 0) feed.post(left ? WindowFeed.WM_LBUTTONUP : WindowFeed.WM_RBUTTONUP, buttons(), movedX, movedY);
	}
}
