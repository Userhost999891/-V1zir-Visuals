package dev.v1zir.visuals.module.impl.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.v1zir.visuals.gui.hud.Notifications;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.window.WindowFeed;
import dev.v1zir.visuals.render.window.WindowLookup;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Window HUD: an app open on Windows (Spotify, Discord, a browser...) live on the HUD, as Window Screen hangs one in the
 * world. With the chat open it works under the mouse: a click, a drag and the wheel go to the app where you point, and
 * the bar above it moves it. Windows only.
 */
public final class WindowHudModule extends HudModule {
	private static final float BAR = 13f;
	private static final float PAD = 3f;
	/** Room kept between the window and the edges of the game's window. */
	private static final float MARGIN = 6f;
	/** The app's shape until its first picture comes (16:10). */
	private static final float ASPECT = 0.625f;

	/** The app, by its file name, from the apps with a window open. */
	public final AppSetting app = add(new AppSetting());
	/** The window's width as a share of the game window's; its height follows the app's window. */
	public final NumberSetting size = add(new NumberSetting("Width", 30, 12, 70, 1).suffix("%"));
	public final NumberSetting fps = add(new NumberSetting("Capture FPS", 20.0, 1.0, 60.0, 1.0));
	public final NumberSetting opacity = add(new NumberSetting("Opacity", 1.0, 0.4, 1.0, 0.05));

	private final WindowFeed feed = new WindowFeed("Window HUD", app::get, fps::get);
	/** Where the app's picture was drawn last (HUD coordinates). */
	private float viewX;
	private float viewY;
	private float viewW;
	private float viewH;
	/** The app's pixel the mouse went to last, and the buttons held down in the app since a click on it. */
	private int movedX = -1;
	private int movedY = -1;
	private boolean leftHeld;
	private boolean rightHeld;

	public WindowHudModule() {
		super("Window HUD", "An app of your PC (Spotify, Discord...) live on the HUD; use it with the chat open", 0.005f, 0.3f);
		setSubCategory("Media");
		ClientTickEvents.END_CLIENT_TICK.register(app::tick);
	}

	@Override
	public String suffix() {
		String name = app.get();
		return name.toLowerCase().endsWith(".exe") ? name.substring(0, name.length() - 4) : name;
	}

	@Override
	protected void onEnable() {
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
		if (leftHeld) release(true);
		if (rightHeld) release(false);
		feed.close();
	}

	@Override
	public void onTick() {
		feed.tick();
	}

	@Override
	protected void render(DrawContext ctx, float tickDelta, float x, float y) {
		feed.upload();
		feed.shown();
		// Sized to the game window: a share of its width, the app's own shape, never more than there is room for.
		float screenW = mc.getWindow().getScaledWidth();
		float screenH = mc.getWindow().getScaledHeight();
		int pw = feed.width(), ph = feed.height();
		float aspect = pw > 0 && ph > 0 ? (float) ph / pw : ASPECT;
		float picW = Math.min(Math.max(80f, screenW * size.f() / 100f), screenW - MARGIN * 2f - PAD * 2f);
		float picH = picW * aspect;
		float roomH = screenH - MARGIN * 2f - BAR - PAD;
		if (picH > roomH) {
			picH = Math.max(40f, roomH);
			picW = picH / aspect;
		}
		width = picW + PAD * 2f;
		height = picH + BAR + PAD;
		Render2D.setAlpha(opacity.f());
		panel(ctx, x, y, width, height, 7f);
		// The bar: the app, then its window's title.
		float barY = y + BAR / 2f + 0.5f;
		String name = suffix();
		Render2D.icon(ctx, Icons.APP_WINDOW, x + 8f, barY, 6.5f, Theme.accent());
		Render2D.textMiddle(ctx, Fonts.semibold(), name, x + 14f, barY, 5.5f, Theme.text());
		String title = feed.title();
		float titleW = width - 6f - 14f - Fonts.semibold().width(name, 5.5f) - 8f;
		if (!title.isBlank() && titleW > 20f) {
			String shown = Fonts.medium().trim(title, 5f, titleW);
			Render2D.textMiddle(ctx, Fonts.medium(), shown, x + width - 6f - Fonts.medium().width(shown, 5f), barY, 5f, Theme.textFaint());
		}
		// The picture on whole screen pixels, so it is never blurred between two.
		double scale = mc.getWindow().getScaleFactor();
		int pixelX = (int) Math.round((x + PAD) * scale);
		int pixelY = (int) Math.round((y + BAR) * scale);
		int pixelW = (int) Math.round(picW * scale);
		int pixelH = (int) Math.round(picH * scale);
		viewX = (float) (pixelX / scale);
		viewY = (float) (pixelY / scale);
		viewW = (float) (pixelW / scale);
		viewH = (float) (pixelH / scale);
		GpuTextureView view = feed.view();
		if (view != null) {
			Render2D.image(ctx, TextureSetup.of(view, RenderSystem.getSamplerCache().get(FilterMode.LINEAR)), viewX, viewY, viewW, viewH, 4f, 0xFFFFFFFF);
			pointer(ctx);
		} else {
			placeholder(ctx);
		}
		Render2D.setAlpha(1f);
	}

	/**
	 * With the chat open, the mouse over the picture moves in the app (and drags, with a button held since a click on
	 * it), and a rim shows the app takes the mouse there.
	 */
	private void pointer(DrawContext ctx) {
		if (!(mc.currentScreen instanceof ChatScreen)) return;
		double mx = mc.mouse.getScaledX(mc.getWindow());
		double my = mc.mouse.getScaledY(mc.getWindow());
		boolean held = leftHeld || rightHeld;
		if (!held && !inside(mx, my)) return;
		int[] at = pixel(mx, my);
		if (at != null && (at[0] != movedX || at[1] != movedY)) {
			movedX = at[0];
			movedY = at[1];
			feed.post(WindowFeed.WM_MOUSEMOVE, buttons(), at[0], at[1]);
		}
		Render2D.outline(ctx, viewX, viewY, viewW, viewH, 4f, 1.2f, ColorUtil.withAlpha(Theme.accent(), held ? 230 : 160));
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

	private boolean inside(double mx, double my) {
		return viewW > 0f && mx >= viewX && mx < viewX + viewW && my >= viewY && my < viewY + viewH;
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

	/** A click with the chat open: on the picture, it goes to the app there. */
	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button > GLFW.GLFW_MOUSE_BUTTON_RIGHT || feed.view() == null || !inside(mx, my)) return false;
		int[] at = pixel(mx, my);
		if (at == null) return false;
		boolean left = button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
		movedX = at[0];
		movedY = at[1];
		feed.post(WindowFeed.WM_MOUSEMOVE, buttons(), at[0], at[1]);
		if (left) leftHeld = true;
		else rightHeld = true;
		feed.post(left ? WindowFeed.WM_LBUTTONDOWN : WindowFeed.WM_RBUTTONDOWN, buttons(), at[0], at[1]);
		return true;
	}

	/** The wheel with the chat open: over the picture, it turns in the app there. */
	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		if (feed.view() == null || !inside(mx, my)) return false;
		int[] at = pixel(mx, my);
		if (at == null) return false;
		feed.wheel(amount, at[0], at[1]);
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
			int[] at = pixel(mc.mouse.getScaledX(mc.getWindow()), mc.mouse.getScaledY(mc.getWindow()));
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
