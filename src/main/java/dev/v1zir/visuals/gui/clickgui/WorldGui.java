package dev.v1zir.visuals.gui.clickgui;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.gui.hud.Notifications;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.optimize.HitchMonitor;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.WorldPlane;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.Spring;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.util.Window;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * The click GUI as a thing in the world, as Window Screen is: its window hangs in the air where the player looked as it
 * was opened, the dock under it on a hinge, and the player walks, looks and plays on around it. The crosshair is its
 * pointer: with it on the GUI, the mouse buttons and the wheel are the GUI's, beside it the game's. Its header drags it
 * around the player (the wheel then brings it nearer or farther), it turns to a player who has walked round it and rides
 * along with one who rides or glides, and its key or Escape folds it away (or the key brings it back before the player,
 * if they have turned away from it).
 * <p>
 * It is a {@link ClickGuiScreen} that is never the game's screen, drawn on two panes ({@link WorldPlane}).
 */
public final class WorldGui {
	/** How far ahead it opens, in blocks, and the nearest it goes where there is less room. */
	private static final float AHEAD = 2.2f;
	private static final float NEAREST = 0.4f;
	/** It closes by itself once it is this far away. */
	private static final double LOST = 16.0;
	/** Seen from further off its front than this, it turns to the player; and how long it takes to. */
	private static final float TURN_FROM = 35f;
	private static final float TURN_SECONDS = 0.6f;
	/** The dock's rest: its lower edge towards the player, as a console's, in degrees; where it unfolds from. */
	private static final float DOCK_TILT = -16f;
	private static final float DOCK_FOLDED = 96f;
	/**
	 * The screen it is laid out for is this high at least, whatever the game's GUI scale, as long as two of the monitor's
	 * pixels come to one of its: so it leaves as much of the world free at every scale.
	 */
	private static final int LAYOUT_HEIGHT = 360;
	private static final float DEG = (float) (Math.PI / 180.0);

	@Nullable
	private static WorldGui current;
	/** The hands go down while the crosshair is on it, so that they do not cover it. */
	private static final Anim HANDS = new Anim(0f, 11f);
	private static final float HAND_DROP = 0.75f;

	private final MinecraftClient mc = V1zir.mc();
	private final ClientWorld world = mc.world;
	private final ClickGuiScreen gui = new ClickGuiScreen(true);
	private final WorldPlane window = new WorldPlane("GUI window");
	private final WorldPlane dock = new WorldPlane("GUI dock");
	/** The screen it is laid out for, in GUI pixels. */
	private int width;
	private int height;

	// Its place: the middle of the window and the dock, which way the player looks at it (degrees, as the game's), and the
	// size of a GUI pixel in blocks. The springs hold how far behind that place it still is.
	private Vec3d middle = Vec3d.ZERO;
	private float yaw;
	private float pitch;
	private float unit;
	/** How far from the player it was hung up. */
	private float hung;
	private final Spring lagX = new Spring(4.2f, 0.72f, 0f);
	private final Spring lagY = new Spring(4.2f, 0.72f, 0f);
	private final Spring lagZ = new Spring(4.2f, 0.72f, 0f);
	private final Spring lagYaw = new Spring(4.2f, 0.72f, 0f);
	private final Spring lagPitch = new Spring(4.2f, 0.72f, 0f);
	private boolean placed;
	/** Turning to the player: since when (seconds of it done, negative while it does not) and from where. */
	private float turned = -1f;
	private float turnYaw;
	private float turnPitch;

	/** 0 folded away, 1 open. */
	private final Spring open = new Spring(1.9f, 0.74f, 1f);
	private final Spring hinge = new Spring(2.1f, 0.6f, 0f);
	/** A press gives where it lands: turns about the pane's axes (degrees), and away from the player (blocks). */
	private final Spring giveX = new Spring(3.4f, 0.42f, 0f);
	private final Spring giveY = new Spring(3.4f, 0.42f, 0f);
	private final Spring giveZ = new Spring(3.4f, 0.5f, 0f);
	private final Anim pointerIn = new Anim(0f, 22f);
	private final Anim pointerDown = new Anim(0f, 26f);
	private boolean leaving;
	private long last = System.nanoTime();

	/** The crosshair's place on the GUI, in the pixels of the screen it was laid out for, and which pane it is on. */
	private float pointerX = -1000f;
	private float pointerY = -1000f;
	private boolean onDock;
	private boolean aimed;
	/** The mouse button that was pressed on the GUI and is still down, or -1. */
	private int held = -1;
	private MouseInput heldInput = new MouseInput(0, 0);
	/** Being dragged by its header: how far off its middle hangs, and where from its middle it was taken (blocks). */
	private boolean grabbed;
	private double grabDistance;
	private double grabX;
	private double grabY;
	/** Where the player looked from in the last frame, what they rode and which way that was turned. */
	private Vec3d lastEye;
	@Nullable
	private Entity lastRide;
	private float lastRideYaw;

	private final Matrix4f stand = new Matrix4f();
	private final Matrix4f pane = new Matrix4f();
	private final Vector2f hit = new Vector2f();
	private final Vector3f point = new Vector3f();
	private final int[] boxA = new int[4];
	private final int[] boxB = new int[4];
	/** Where the window and the dock are seen, in the HUD's pixels: left, top, right, bottom; empty if they are not. */
	private final float[] seenWindow = new float[4];
	private final float[] seenDock = new float[4];
	/** How much of it is there yet (0 to 1), and how far off it is. */
	private float there;
	private double away;

	private WorldGui() {
		open.value = 0f;
		measure();
		HitchMonitor.sessionStart("Click GUI in the world");
		Notifications.menu(true, false);
	}

	// ------------------------------------------------------------------ opening and closing

	/** Whether the GUI opens in the world (the Click GUI module's Window setting). */
	public static boolean chosen() {
		ClickGuiModule module = ModuleManager.get(ClickGuiModule.class);
		return module != null && module.window.is(ClickGuiModule.IN_WORLD);
	}

	/** Open, and not on its way out. */
	public static boolean isOpen() {
		return current != null && !current.leaving;
	}

	/** Hangs it up in front of the player, where they look. */
	public static void open() {
		MinecraftClient mc = V1zir.mc();
		if (mc.world == null || mc.player == null || isOpen()) return;
		if (current != null) current.end();
		current = new WorldGui();
	}

	/** Folds it away, its settings saved. */
	public static void close() {
		WorldGui it = current;
		if (it == null || it.leaving) return;
		it.leaving = true;
		it.release();
		it.open.rest = 0f;
		it.hinge.rest = 0f;
		it.gui.keep();
		Notifications.menu(false, false);
		if (!animated()) it.end();
	}

	/** Puts it in front of the player again, from wherever it is (a double click on its header). */
	static void recall() {
		if (current != null) current.placeHere(true);
	}

	/** Its "Edit layout": it folds away for the HUD editor and hangs itself up again after it. */
	static void editLayout() {
		close();
		V1zir.mc().setScreen(ClickGuiScreen.hudEditor(true));
	}

	/** Opens anew where the player looks now. */
	private void again() {
		placeHere(false);
		for (Spring lag : new Spring[]{lagX, lagY, lagZ, lagYaw, lagPitch}) lag.value = lag.speed = 0f;
		open.value = open.speed = 0f;
		hinge.value = hinge.speed = hinge.rest = 0f;
	}

	private void end() {
		if (current == this) current = null;
		HitchMonitor.sessionEnd();
		window.close();
		dock.close();
	}

	private static boolean animated() {
		ClickGuiModule module = ModuleManager.get(ClickGuiModule.class);
		return module == null || module.animations.on();
	}

	private static float speed() {
		ClickGuiModule module = ModuleManager.get(ClickGuiModule.class);
		return module == null ? 1f : module.speed();
	}

	// ------------------------------------------------------------------ input

	/** Whether the crosshair is on the GUI: the mouse is the GUI's then. */
	public static boolean aimed() {
		WorldGui it = current;
		return it != null && !it.leaving && (it.aimed || it.held >= 0) && it.mc.currentScreen == null;
	}

	/** How far the hands have gone down out of its way, in view-space units. */
	public static float handDrop() {
		if (current == null && HANDS.settled() && HANDS.target() == 0f) return 0f;
		return HANDS.target(aimed() ? 1f : 0f).get() * HAND_DROP;
	}

	/** A mouse button in the world (MouseMixin); true if it was the GUI's and the game should not see it. */
	public static boolean click(MouseInput input, int action) {
		WorldGui it = current;
		if (it == null) return false;
		if (action == GLFW.GLFW_RELEASE) {
			if (it.held != input.button()) return false;
			it.release();
			return true;
		}
		if (action != GLFW.GLFW_PRESS || it.mc.currentScreen != null || it.leaving) return false;
		if (!it.aimed) {
			// A click into the world takes the keys back from the search.
			it.gui.unfocus();
			return false;
		}
		// A second button with one still down is nobody's.
		if (it.held >= 0) return true;
		it.held = input.button();
		it.heldInput = input;
		it.give();
		it.gui.mouseClicked(new Click(it.pointerX, it.pointerY, input), false);
		return true;
	}

	/** The mouse wheel in the world; true if it was the GUI's. */
	public static boolean scroll(double amount) {
		if (!aimed()) return false;
		WorldGui it = current;
		if (it.grabbed) it.grabDistance = MathHelper.clamp(it.grabDistance * Math.pow(1.1, amount), 0.8, 8.0);
		else it.gui.mouseScrolled(it.pointerX, it.pointerY, 0.0, amount);
		return true;
	}

	/**
	 * A key in the world (KeyboardMixin), before the game's own keys. The GUI takes them only while something in it is
	 * being typed or waits for a key to bind, so the player walks on otherwise; and Escape with the crosshair on it.
	 */
	public static boolean key(KeyInput input, int action) {
		WorldGui it = current;
		if (it == null || it.leaving || it.mc.currentScreen != null) return false;
		if (action == GLFW.GLFW_RELEASE) {
			// What was held down before goes on to the game as it is let go.
			it.gui.keyReleased(input);
			return false;
		}
		if (it.gui.takesKeys()) {
			it.gui.keyPressed(input);
			return true;
		}
		if (action != GLFW.GLFW_PRESS) return false;
		ClickGuiModule module = ModuleManager.get(ClickGuiModule.class);
		if (module != null && input.key() == module.key()) {
			float[] r = it.gui.windowPart();
			if (it.window.seen(r[0], r[1], r[0] + r[2], r[1] + r[3])) close();
			else it.again();
			return true;
		}
		if (input.key() == GLFW.GLFW_KEY_ESCAPE && it.aimed) {
			it.gui.keyPressed(input);
			return true;
		}
		return false;
	}

	/** A character typed in the world; true if it went into the GUI. */
	public static boolean chars(CharInput input) {
		WorldGui it = current;
		if (it == null || it.leaving || it.mc.currentScreen != null || !it.gui.takesKeys()) return false;
		it.gui.charTyped(input);
		return true;
	}

	/** The header was pressed: from now on it follows the view, until the button is let go. */
	static void grab() {
		WorldGui it = current;
		if (it == null) return;
		it.grabDistance = it.middle.distanceTo(it.mc.gameRenderer.getCamera().getCameraPos());
		it.grabX = (it.pointerX - it.width / 2f) * it.unit;
		it.grabY = (it.height / 2f - it.pointerY) * it.unit;
		it.grabbed = true;
		it.turned = -1f;
	}

	private void release() {
		if (held >= 0) gui.mouseReleased(new Click(pointerX, pointerY, heldInput));
		held = -1;
		grabbed = false;
	}

	/** The pane gives a little under a press, the way a thing hanging in the air does, and swings back. */
	private void give() {
		if (!animated()) return;
		giveX.knock((pointerY / height - 0.5f) * 46f);
		giveY.knock((pointerX / width - 0.5f) * 46f);
		giveZ.knock(-0.16f * unit * height / 3f);
	}

	// ------------------------------------------------------------------ a frame

	/**
	 * Draws it into the world, right after the world itself (GameRendererMixin); what is on it stands in the light a screen
	 * has, without the world's fog.
	 */
	public static void render(GpuBufferSlice noFog) {
		WorldGui it = current;
		if (it == null) return;
		DiffuseLighting light = it.mc.gameRenderer.getDiffuseLighting();
		GpuBufferSlice fog = RenderSystem.getShaderFog();
		RenderSystem.setShaderFog(noFog);
		light.setShaderLights(DiffuseLighting.Type.ITEMS_3D);
		try {
			it.frame();
		} catch (RuntimeException e) {
			V1zir.LOGGER.error("The click GUI in the world failed and was closed", e);
			if (current == it) it.end();
		} finally {
			light.setShaderLights(DiffuseLighting.Type.LEVEL);
			RenderSystem.setShaderFog(fog);
		}
	}

	private void frame() {
		if (mc.world != world || mc.player == null) {
			end();
			return;
		}
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1.0e9f);
		last = now;
		// The game's window has another size now: it is laid out anew, as large as it would be hung up now.
		if (measure() && placed) unit = perPixel() * hung;
		gui.layout();
		if (!placed) {
			placed = true;
			placeHere(false);
		}
		move(dt);
		if (leaving && open.value < 0.02f) {
			end();
			return;
		}

		// Where the crosshair is on it, on the panes as they hang, not as a press makes them swing.
		stand(false);
		window.place(pane(false));
		dock.place(pane(true));
		aim();
		if (held >= 0 && !grabbed) drag();

		ThemeModule theme = ModuleManager.get(ThemeModule.class);
		if (theme != null) theme.apply();
		float shown = leaving ? Anim.easeInOutSine((open.value - 0.04f) / 0.6f) : Anim.easeInOutSine(open.value / 0.45f);
		float dockShown = shown * Anim.clamp01(hinge.value * 2.4f);
		there = shown;
		away = middle.distanceTo(mc.gameRenderer.getCamera().getCameraPos());
		BackdropBlur.collectWorld(true);
		try {
			gui.pointerMoved((int) pointerX, (int) pointerY);
			DrawContext ctx = window.begin();
			gui.drawWindow(ctx, pointerX, pointerY, shown);
			if (!onDock) pointer(ctx, shown);
			ctx = dock.begin();
			gui.drawDock(ctx, pointerX, pointerY, dockShown);
			if (onDock) pointer(ctx, shown);
		} finally {
			BackdropBlur.collectWorld(false);
			Render2D.setAlpha(1f);
		}

		stand(true);
		window.place(pane(false));
		dock.place(pane(true));
		seen(window, gui.windowPart(), seenWindow);
		seen(dock, gui.dockPart(), seenDock);
		blur();
		boolean lit = aimed && held < 0;
		window.render(lit && !onDock);
		dock.render(lit && onDock);
	}

	private void seen(WorldPlane pane, float[] part, float[] out) {
		out[0] = out[1] = out[2] = out[3] = 0f;
		if (!pane.box(part[0], part[1], part[0] + part[2], part[1] + part[3], boxA)) return;
		float s = mc.getWindow().getScaleFactor();
		int h = mc.getWindow().getFramebufferHeight();
		out[0] = boxA[0] / s;
		out[1] = (h - boxA[3]) / s;
		out[2] = boxA[2] / s;
		out[3] = (h - boxA[1]) / s;
	}

	/** Whether this part of the screen (in the HUD's pixels) lies over the GUI. */
	public static boolean behind(float x, float y, float w, float h) {
		WorldGui it = current;
		return it != null && (over(it.seenWindow, x, y, w, h) || over(it.seenDock, x, y, w, h));
	}

	private static boolean over(float[] seen, float x, float y, float w, float h) {
		return x < seen[2] && x + w > seen[0] && y < seen[3] && y + h > seen[1];
	}

	/**
	 * How much of something in the world this far away, which is drawn on the HUD over this part of the screen, is behind
	 * the GUI: 0 nothing of it, 1 all. Names and marks over players fade by it.
	 */
	public static float hides(float x, float y, float w, float h, double distance) {
		WorldGui it = current;
		if (it == null || distance < it.away || w <= 0f || h <= 0f) return 0f;
		float shared = shared(it.seenWindow, x, y, w, h) + shared(it.seenDock, x, y, w, h);
		return it.there * Math.min(1f, 1.3f * shared / (w * h));
	}

	private static float shared(float[] seen, float x, float y, float w, float h) {
		return Math.max(0f, Math.min(seen[2], x + w) - Math.max(seen[0], x)) * Math.max(0f, Math.min(seen[3], y + h) - Math.max(seen[1], y));
	}

	/** The world behind both panes, blurred as their glass needs it. */
	private void blur() {
		float[] r = gui.windowPart();
		float reach = 0.1f * height;
		boolean a = window.box(r[0] - reach, r[1] - reach, r[0] + r[2] + reach, r[1] + r[3] + reach, boxA);
		r = gui.dockPart();
		boolean b = dock.box(r[0] - reach, r[1] - reach, r[0] + r[2] + reach, r[1] + r[3] + reach, boxB);
		if (!a && !b) return;
		if (!a) System.arraycopy(boxB, 0, boxA, 0, 4);
		if (a && b) {
			boxA[0] = Math.min(boxA[0], boxB[0]);
			boxA[1] = Math.min(boxA[1], boxB[1]);
			boxA[2] = Math.max(boxA[2], boxB[2]);
			boxA[3] = Math.max(boxA[3], boxB[3]);
		}
		BackdropBlur.runWorld(boxA[0], boxA[1], boxA[2], boxA[3]);
	}

	/** The crosshair on the GUI: a small light dot, drawn in while a button is down. */
	private void pointer(DrawContext ctx, float shown) {
		float in = pointerIn.target(aimed() ? 1f : 0f).get();
		float down = pointerDown.target(held >= 0 ? 1f : 0f).get();
		if (in < 0.01f) return;
		float r = 2.3f - 0.6f * down;
		Render2D.setAlpha(in * shown);
		Render2D.shadow(ctx, pointerX - r, pointerY - r + 0.4f, 2f * r, 2f * r, r, 2.6f, 0x90000000);
		Render2D.circle(ctx, pointerX, pointerY, r, 0xFFFFFFFF);
		Render2D.setAlpha(1f);
	}

	// ------------------------------------------------------------------ where it is

	/** Lays it out for the game's window as it is now; true if that has changed. */
	private boolean measure() {
		Window of = mc.getWindow();
		int across = Math.max(1, of.getFramebufferWidth());
		int down = Math.max(1, of.getFramebufferHeight());
		int h = Math.max(1, Math.max(of.getScaledHeight(), Math.min(LAYOUT_HEIGHT, down / 2)));
		int w = Math.round((float) h * across / down);
		if (w == width && h == height) return false;
		gui.width = width = w;
		gui.height = height = h;
		return true;
	}

	/** A block from the camera, one of its pixels as large as on the screen it is laid out for, in blocks. */
	private float perPixel() {
		return 2f / Math.max(0.1f, Math.abs(WorldEffectRenderer.projection().m11())) / height;
	}

	/** Puts it in front of the camera, as large as on the screen, nearer (and so much smaller) where something is in the way. */
	private void placeHere(boolean glide) {
		Camera camera = mc.gameRenderer.getCamera();
		Vec3d eye = camera.getCameraPos();
		Vec3d wasMiddle = middle;
		float wasYaw = yaw;
		float wasPitch = pitch;
		yaw = camera.getYaw();
		pitch = camera.getPitch();
		turned = -1f;
		float perPixel = perPixel();
		Vec3d ahead = forward(yaw, pitch);
		Vec3d right = right(yaw);
		Vec3d up = right.crossProduct(ahead);
		float[] r = gui.windowPart();
		float[] d = gui.dockPart();
		float left = r[0] - width / 2f;
		float top = height / 2f - r[1];
		float bottom = height / 2f - (d[1] + d[3]);
		double room = AHEAD;
		for (int i = 0; i < 9; i++) {
			double x = (left + r[2] * (i % 3) / 2f) * perPixel;
			double y = (top + (bottom - top) * (i / 3) / 2f) * perPixel;
			Vec3d ray = ahead.add(right.multiply(x)).add(up.multiply(y));
			HitResult found = mc.world.raycast(new RaycastContext(eye, eye.add(ray.multiply(AHEAD)), RaycastContext.ShapeType.OUTLINE,
				RaycastContext.FluidHandling.NONE, mc.player));
			if (found.getType() == HitResult.Type.MISS) continue;
			room = Math.min(room, found.getPos().distanceTo(eye) / ray.length() * 0.95 - 0.04);
		}
		double distance = Math.max(NEAREST, room);
		hung = (float) distance;
		unit = perPixel * hung;
		middle = eye.add(ahead.multiply(distance));
		if (!glide) return;
		lag(wasMiddle.subtract(middle), MathHelper.wrapDegrees(wasYaw - yaw), wasPitch - pitch);
	}

	/** Its place has moved by this much: it stays where it was and comes after. */
	private void lag(Vec3d behind, float yawBehind, float pitchBehind) {
		if (!animated()) return;
		lagX.value += (float) behind.x;
		lagY.value += (float) behind.y;
		lagZ.value += (float) behind.z;
		lagYaw.value += yawBehind;
		lagPitch.value += pitchBehind;
	}

	private void move(float dt) {
		Camera camera = mc.gameRenderer.getCamera();
		Vec3d eye = camera.getCameraPos();
		ride(eye, camera.getLastTickProgress());
		if (grabbed) follow(camera, eye);
		Vec3d to = middle.subtract(eye);
		if (!leaving && to.length() > LOST) close();
		if (!grabbed && !leaving) turn(to, dt);

		float step = dt * speed();
		if (animated()) {
			open.step(step);
			// The dock swings up as the window has nearly come to rest.
			if (!leaving && open.value > 0.5f) hinge.rest = 1f;
			hinge.step(leaving ? step * 1.5f : step);
			lagX.step(dt);
			lagY.step(dt);
			lagZ.step(dt);
			lagYaw.step(dt);
			lagPitch.step(dt);
			giveX.step(dt);
			giveY.step(dt);
			giveZ.step(dt);
		} else {
			open.value = open.rest;
			hinge.value = hinge.rest = open.rest;
		}
	}

	/**
	 * On a boat, a horse or an elytra it would be gone at once: it comes along (but not through a teleport), and turns with
	 * a boat, which turns its riders.
	 */
	private void ride(Vec3d eye, float tickProgress) {
		Entity ride = mc.player.getVehicle();
		float rideYaw = ride == null ? 0f : ride.getYaw(tickProgress);
		if (lastEye != null && (ride != null || mc.player.isGliding()) && eye.squaredDistanceTo(lastEye) < 64.0) {
			Vec3d from = middle.subtract(lastEye);
			if (ride instanceof AbstractBoatEntity && ride == lastRide) {
				float turn = MathHelper.wrapDegrees(rideYaw - lastRideYaw);
				from = from.rotateY(-turn * DEG);
				yaw += turn;
				turnYaw += turn;
			}
			middle = eye.add(from);
		}
		lastEye = eye;
		lastRide = ride;
		lastRideYaw = rideYaw;
	}

	/**
	 * Carried by its header: it hangs so that the place it was taken at is under the crosshair and its front is to the
	 * player, whichever way they turn or go.
	 */
	private void follow(Camera camera, Vec3d eye) {
		Vec3d wasMiddle = middle;
		float wasYaw = yaw;
		float wasPitch = pitch;
		// How high its middle stands over the player's eyes, then how far to the side, seen from where it was taken.
		double taken = Math.sqrt(grabDistance * grabDistance + grabX * grabX + grabY * grabY);
		double height = MathHelper.clamp(-Math.sin(camera.getPitch() * DEG) * taken / Math.hypot(grabDistance, grabY), -1.0, 1.0);
		double rise = Math.asin(height) - Math.atan2(grabY, grabDistance);
		pitch = (float) (-rise / DEG);
		yaw = camera.getYaw() - (float) (Math.atan2(grabX, grabDistance * Math.cos(rise) - grabY * Math.sin(rise)) / DEG);
		middle = eye.add(forward(yaw, pitch).multiply(grabDistance));
		lag(wasMiddle.subtract(middle), MathHelper.wrapDegrees(wasYaw - yaw), wasPitch - pitch);
	}

	/** A player who has gone round it sees it turn to them; looked at from about its front it hangs still. */
	private void turn(Vec3d to, float dt) {
		double distance = to.length();
		if (distance < 0.3) return;
		float wantYaw = (float) (Math.atan2(-to.x, to.z) / DEG);
		float wantPitch = (float) (-Math.asin(MathHelper.clamp(to.y / distance, -1.0, 1.0)) / DEG);
		if (turned < 0f) {
			double off = Math.acos(MathHelper.clamp(to.multiply(1.0 / distance).dotProduct(forward(yaw, pitch)), -1.0, 1.0)) / DEG;
			if (off < TURN_FROM) return;
			turned = 0f;
			turnYaw = yaw;
			turnPitch = pitch;
		}
		turned += dt;
		float t = animated() ? Anim.easeInOutCubic(turned / TURN_SECONDS) : 1f;
		yaw = turnYaw + MathHelper.wrapDegrees(wantYaw - turnYaw) * t;
		pitch = turnPitch + (wantPitch - turnPitch) * t;
		if (t >= 1f) turned = -1f;
	}

	/** Where its middle stands from the camera, turned as it is turned: x to the right on it, y up, z to the player, in blocks. */
	private void stand(boolean giving) {
		Vec3d eye = mc.gameRenderer.getCamera().getCameraPos();
		float yaw = this.yaw + lagYaw.value;
		float pitch = this.pitch + lagPitch.value;
		Vec3d ahead = forward(yaw, pitch);
		Vec3d right = right(yaw);
		Vec3d up = right.crossProduct(ahead);
		Vec3d at = middle.subtract(eye).add(lagX.value, lagY.value, lagZ.value);
		stand.set((float) right.x, (float) right.y, (float) right.z, 0f,
			(float) up.x, (float) up.y, (float) up.z, 0f,
			(float) -ahead.x, (float) -ahead.y, (float) -ahead.z, 0f,
			(float) at.x, (float) at.y, (float) at.z, 1f);
		// Folded away it lies back, lower, farther and smaller.
		float away = 1f - open.value;
		float size = unit * height;
		stand.translate(0f, -0.16f * size * away, -0.34f * size * away)
			.rotateX(-46f * DEG * away)
			.scale(1f - 0.2f * away);
		// What it drags behind it tilts it, as a board drawn through the air.
		stand.rotateX((float) MathHelper.clamp(-up.dotProduct(new Vec3d(lagX.value, lagY.value, lagZ.value)) * 26.0, -14.0, 14.0) * DEG)
			.rotateY((float) MathHelper.clamp(right.dotProduct(new Vec3d(lagX.value, lagY.value, lagZ.value)) * 26.0, -14.0, 14.0) * DEG);
		if (giving) stand.translate(0f, 0f, giveZ.value).rotateX(giveX.value * DEG).rotateY(giveY.value * DEG);
	}

	/** From the GUI's pixels to blocks from the camera: the window's pane, or the dock's, which hangs on a hinge between them. */
	private Matrix4f pane(boolean dock) {
		pane.set(stand);
		if (dock) {
			float edge = (height / 2f - (gui.dockPart()[1] - ClickGuiScreen.DOCK_GAP * 0.6f)) * unit;
			float tilt = DOCK_FOLDED + (DOCK_TILT - DOCK_FOLDED) * hinge.value;
			pane.translate(0f, edge, 0f).rotateX(tilt * DEG).translate(0f, -edge, 0f);
		}
		// Its third column is nothing (WorldPlane): what is on it is flat.
		return pane.scale(unit, -unit, 0f).translate(-width / 2f, -height / 2f, 0f);
	}

	/** A point of the window's pane, in blocks from the camera. */
	private void point(float x, float y, Vector3f out) {
		pane(onDock).transformPosition(x, y, 0f, out);
	}

	/** Finds what the crosshair is on. */
	private void aim() {
		aimed = false;
		boolean free = !leaving && mc.currentScreen == null;
		if (held >= 0) {
			// A button is down: the pointer stays on the pane it was pressed on, also past its edges.
			if ((onDock ? dock : window).pointed(hit)) {
				pointerX = hit.x;
				pointerY = hit.y;
			}
			aimed = free;
			return;
		}
		boolean over = false;
		if (free && dock.pointed(hit) && gui.overDock(hit.x, hit.y)) {
			over = true;
			onDock = true;
		} else if (free && window.pointed(hit) && (gui.overWindow(hit.x, hit.y) || gui.between(hit.x, hit.y))) {
			over = true;
			onDock = false;
		}
		if (over) {
			point(hit.x, hit.y, point);
			Vec3d eye = mc.gameRenderer.getCamera().getCameraPos();
			HitResult between = mc.world.raycast(new RaycastContext(eye, eye.add(point.x, point.y, point.z), RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, mc.player));
			over = between.getType() == HitResult.Type.MISS;
		}
		if (over) {
			pointerX = hit.x;
			pointerY = hit.y;
			aimed = true;
		} else if (pointerIn.value() < 0.02f) {
			// The dot fades out where it left; then nothing on the GUI is pointed at.
			pointerX = pointerY = -1000f;
		}
	}

	/** The view has moved with a button down. */
	private void drag() {
		gui.mouseDragged(new Click(pointerX, pointerY, heldInput), 0.0, 0.0);
	}

	/** Which way a view with this yaw and pitch looks. */
	private static Vec3d forward(float yaw, float pitch) {
		double y = yaw * DEG;
		double p = pitch * DEG;
		return new Vec3d(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
	}

	private static Vec3d right(float yaw) {
		double y = yaw * DEG;
		return new Vec3d(-Math.cos(y), 0.0, -Math.sin(y));
	}
}
