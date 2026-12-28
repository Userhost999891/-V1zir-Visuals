package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.Notifications;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.KeySetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.window.WindowFeed;
import dev.v1zir.visuals.render.window.WindowLookup;
import dev.v1zir.visuals.render.world.Draw3D;
import dev.v1zir.visuals.render.world.WorldEffect;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.render.world.WorldImages;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Window Screen: an app open on Windows (Spotify, Discord, a browser...) hung in the world as a window you can click,
 * live. Its window is drawn by the app into a bitmap on a thread of its own (render/window), a few dozen times a
 * second while you look at it and slowly when you do not, and shown on a panel in front of where you stood when you
 * placed it, in a dark glass frame with the theme's rim. Aim at it and click: the click goes to the app where you aim
 * (and, with Move cursor, the app follows your aim as a mouse would). Windows only. Adapted from bkclient's Window
 * Screen.
 */
public final class WindowScreenModule extends Module implements WorldEffect {
	private static final int WM_MOUSEMOVE = WindowFeed.WM_MOUSEMOVE;
	private static final int WM_LBUTTONDOWN = WindowFeed.WM_LBUTTONDOWN;
	private static final int WM_LBUTTONUP = WindowFeed.WM_LBUTTONUP;
	private static final int WM_RBUTTONDOWN = WindowFeed.WM_RBUTTONDOWN;
	private static final int WM_RBUTTONUP = WindowFeed.WM_RBUTTONUP;
	private static final int MK_LBUTTON = WindowFeed.MK_LBUTTON;
	private static final int MK_RBUTTON = WindowFeed.MK_RBUTTON;

	/** The app, by its file name, from the apps with a window open. */
	public final AppSetting app = add(new AppSetting());
	public final KeySetting place = add(new KeySetting("Place", GLFW.GLFW_KEY_UNKNOWN));
	public final NumberSetting width = add(new NumberSetting("Width", 4.0, 1.0, 12.0, 0.5));
	public final NumberSetting distance = add(new NumberSetting("Distance", 3.0, 1.0, 10.0, 0.5));
	public final NumberSetting reach = add(new NumberSetting("Click reach", 12.0, 2.0, 30.0, 1.0));
	public final NumberSetting fps = add(new NumberSetting("Capture FPS", 20.0, 1.0, 60.0, 1.0));
	public final BoolSetting cursor = add(new BoolSetting("Move cursor", true));
	public final BoolSetting frame = add(new BoolSetting("Frame", true));

	private final WindowFeed feed = new WindowFeed("Window Screen", app::get, fps::get);
	// Where the panel hangs: its middle, the way it faces (towards where you stood) and its right.
	private Vec3d anchor;
	private Vec3d normal;
	private Vec3d right;
	/** The app's pixel you aim at this frame, or null. */
	private int[] hover;
	private int movedX = -1;
	private int movedY = -1;
	private int[] leftDown;
	private int[] rightDown;

	public WindowScreenModule() {
		super("Window Screen", "An app of your PC (Spotify, Discord...) live in the world, clickable", Category.VISUALS);
		setSubCategory("World");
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
			Notifications.push(Icons.MONITOR, "Window Screen", "Works on Windows only", false);
			setEnabled(false, false);
			return;
		}
		anchor = null;
		hover = null;
		feed.start();
		if (mc.player != null) placeHere();
		Notifications.push(Icons.MONITOR, "Window Screen", place.isSet() ? "Aim and press the Place key to hang it there" : "Hung in front of you; bind Place to move it",
			true);
	}

	@Override
	protected void onDisable() {
		feed.close();
		anchor = null;
		hover = null;
		leftDown = null;
		rightDown = null;
	}

	@Override
	public void onKeyPressed(int key) {
		if (place.isSet() && key == place.key() && mc.player != null && mc.currentScreen == null) placeHere();
	}

	@Override
	public void onTick() {
		feed.tick();
		// A world left or joined: the panel waits to be placed again.
		if (mc.player == null) anchor = null;
		else if (anchor == null) placeHere();
	}

	// ------------------------------------------------------------------ the panel

	/** Hangs the panel Distance ahead of you at eye height, facing you. */
	private void placeHere() {
		Vec3d look = mc.player.getRotationVec(1f);
		Vec3d flat = new Vec3d(look.x, 0.0, look.z);
		flat = flat.lengthSquared() < 1e-6 ? new Vec3d(0.0, 0.0, 1.0) : flat.normalize();
		anchor = mc.player.getEyePos().add(flat.multiply(distance.get()));
		normal = flat.multiply(-1.0);
		right = new Vec3d(normal.z, 0.0, -normal.x);
		hover = null;
		movedX = -1;
		movedY = -1;
	}

	private float panelHeight() {
		int w = feed.width(), h = feed.height();
		return w > 0 && h > 0 ? width.f() * h / w : width.f() * 0.6f;
	}

	@Override
	public void render3D(float tickDelta) {
		hover = null;
		if (anchor == null || mc.player == null) return;
		feed.upload();
		if (feed.view() == null || !inView()) return;
		feed.shown();
		float w = width.f();
		float h = panelHeight();
		Vec3d across = right.multiply(w * 0.5);
		Vec3d up = new Vec3d(0.0, h * 0.5, 0.0);
		Vec3d topLeft = anchor.subtract(across).add(up);
		Vec3d bottomLeft = anchor.subtract(across).subtract(up);
		Vec3d bottomRight = anchor.add(across).subtract(up);
		Vec3d topRight = anchor.add(across).add(up);
		if (frame.on()) frame(w, h);
		WorldImages.draw(feed.view(), new double[]{
			topLeft.x, topLeft.y, topLeft.z, bottomLeft.x, bottomLeft.y, bottomLeft.z,
			bottomRight.x, bottomRight.y, bottomRight.z, topRight.x, topRight.y, topRight.z}, 1f);
		hover = aim();
		if (hover != null && cursor.on() && (hover[0] != movedX || hover[1] != movedY)) {
			movedX = hover[0];
			movedY = hover[1];
			post(WM_MOUSEMOVE, 0, hover[0], hover[1]);
		}
	}

	/** Dark glass a little larger than the window, just behind it, with the theme's rim round it. */
	private void frame(float w, float h) {
		float pad = Math.max(0.05f, w * 0.025f);
		Vec3d back = normal.multiply(-0.02);
		Vec3d across = right.multiply(w * 0.5 + pad);
		Vec3d up = new Vec3d(0.0, h * 0.5 + pad, 0.0);
		Vec3d middle = anchor.add(back);
		Vec3d a = middle.subtract(across).add(up), b = middle.subtract(across).subtract(up);
		Vec3d c = middle.add(across).subtract(up), d = middle.add(across).add(up);
		int glass = 0xC80E0F16;
		WorldEffectRenderer.Mesh fill = WorldEffectRenderer.translucent();
		fill.vertex(a.x, a.y, a.z, 3f, 0f, glass);
		fill.vertex(b.x, b.y, b.z, 3f, 0f, glass);
		fill.vertex(c.x, c.y, c.z, 3f, 0f, glass);
		fill.vertex(d.x, d.y, d.z, 3f, 0f, glass);
		int rimTop = ColorUtil.withAlpha(Theme.accent(), 210);
		int rimBottom = ColorUtil.withAlpha(Theme.accent2(), 210);
		float line = Math.max(0.015f, w * 0.006f);
		WorldEffectRenderer.Mesh glow = WorldEffectRenderer.glow();
		Draw3D.line(glow, a.x, a.y, a.z, d.x, d.y, d.z, line, rimTop, rimTop);
		Draw3D.line(glow, d.x, d.y, d.z, c.x, c.y, c.z, line, rimTop, rimBottom);
		Draw3D.line(glow, c.x, c.y, c.z, b.x, b.y, b.z, line, rimBottom, rimBottom);
		Draw3D.line(glow, b.x, b.y, b.z, a.x, a.y, a.z, line, rimBottom, rimTop);
	}

	/** Near enough and in front of the camera. */
	private boolean inView() {
		Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
		Vec3d to = anchor.subtract(camera);
		double length = to.length();
		if (length > reach.get() * 3.0) return false;
		return length < 0.01 || to.multiply(1.0 / length).dotProduct(mc.player.getRotationVec(1f)) > 0.1;
	}

	/** The app's pixel under the crosshair, if the crosshair is on the panel within Click reach. */
	private int[] aim() {
		int pw = feed.width(), ph = feed.height();
		if (pw <= 0 || ph <= 0) return null;
		Vec3d origin = mc.gameRenderer.getCamera().getCameraPos();
		Vec3d direction = mc.player.getRotationVec(1f);
		double facing = direction.dotProduct(normal);
		if (Math.abs(facing) < 1e-6) return null;
		double along = anchor.subtract(origin).dotProduct(normal) / facing;
		if (along <= 0.0 || along > reach.get()) return null;
		Vec3d local = origin.add(direction.multiply(along)).subtract(anchor);
		double across = local.dotProduct(right) / width.f() + 0.5;
		double down = 0.5 - local.y / panelHeight();
		if (across < 0.0 || across > 1.0 || down < 0.0 || down > 1.0) return null;
		return new int[]{Math.min(pw - 1, (int) (across * pw)), Math.min(ph - 1, (int) (down * ph))};
	}

	/** A mouse message at a pixel of the picture, to the app. */
	private void post(int message, int buttons, int x, int y) {
		feed.post(message, buttons, x, y);
	}

	/**
	 * A mouse button in the world (MouseMixin): pressed with the crosshair on the panel, it goes to the app there and
	 * not to the game; its release goes to where it was pressed. True if the game should not see it.
	 */
	public static boolean click(int button, int action) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (button > 1) return false;
		WindowScreenModule module = ModuleManager.get(WindowScreenModule.class);
		if (module == null || !module.isEnabled()) return false;
		boolean left = button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
		if (action == GLFW.GLFW_RELEASE) {
			// A press that went to the app always gets its release, wherever the crosshair or a screen is by then: an app
			// left with its button held down takes no more clicks.
			int[] at = left ? module.leftDown : module.rightDown;
			if (at == null) return false;
			if (left) module.leftDown = null;
			else module.rightDown = null;
			module.post(WM_MOUSEMOVE, left ? MK_LBUTTON : MK_RBUTTON, at[0], at[1]);
			module.post(left ? WM_LBUTTONUP : WM_RBUTTONUP, 0, at[0], at[1]);
			return client.currentScreen == null;
		}
		if (client.currentScreen != null || module.anchor == null) return false;
		if (action != GLFW.GLFW_PRESS || module.hover == null) return false;
		int[] at = module.hover;
		if (left) module.leftDown = at;
		else module.rightDown = at;
		int flag = left ? MK_LBUTTON : MK_RBUTTON;
		module.post(WM_MOUSEMOVE, flag, at[0], at[1]);
		module.post(left ? WM_LBUTTONDOWN : WM_RBUTTONDOWN, flag, at[0], at[1]);
		return true;
	}
}
