package dev.v1zir.visuals.gui.clickgui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * The click GUI's window as a pane of glass floating in the world in front of you (the 3D window of ClickGuiModule).
 * This class holds where the pane is and how it is turned, and the motion of it:
 * <ul>
 *   <li>It flies in from further off, rising from below as it turns to face you, and settles on springs.</li>
 *   <li>It hovers, bobbing and swaying a little, and leans slightly towards the pointer.</li>
 *   <li>It swings with the motion as its bar drags it, lifted towards you.</li>
 *   <li>It keeps its place in the world while you move or turn, then catches up with you.</li>
 *   <li>It tips back and flies off as the GUI closes.</li>
 * </ul>
 * The shader draws the pane with the same projection (gui_transition.fsh). Here it is also run backwards for the
 * pointer: the place on the window under the pointer is found wherever the pane is and however it is turned, so
 * every part of the window can be clicked while it moves.
 * <p>
 * View space: the eye at the origin, x right, y down, z ahead, in framebuffer pixels. At rest the pane stands
 * straight ahead at the focal distance of the game's field of view, exactly where the GUI draws the window, one of
 * its pixels on one pixel of the screen.
 */
final class FloatingWindow {
	/** How far away the pane seems to stand, in blocks: how much it moves on the screen as you move. */
	private static final double DISTANCE = 1.6;
	private static final double TAU = Math.PI * 2.0;
	/** Seconds of one fade in as it comes. */
	private static final double FADE_IN = 0.18;

	// Offset from the rest place and its velocity (view space, pixels).
	private double x;
	private double y;
	private double z;
	private double vx;
	private double vy;
	private double vz;
	// Turn in radians: yaw about the vertical axis (positive brings the right edge nearer), pitch about the horizontal
	// one (positive takes the bottom edge away), roll in the screen's plane (positive turns it clockwise); and how fast.
	private double yaw;
	private double pitch;
	private double roll;
	private double vyaw;
	private double vpitch;
	private double vroll;
	/** How fast the pane goes across the screen (pixels a second), smoothed: what it leans with. */
	private double moveX;
	private double moveY;
	/** How far it is lifted towards you while it is held (0 to 1, on a spring): it comes nearer, its shadow grows. */
	private double lift;
	private double liftV;
	/** Opacity of the pane while it comes and goes. */
	float opacity = 1f;
	/** The window's own opacity over that (the HUD editor fading the window out). */
	float alpha = 1f;
	private double time;
	private long last;
	private boolean launching;
	private boolean placed;
	/** Centre of the rest place of the last frame (framebuffer pixels). */
	private double restX;
	private double restY;
	// Where the camera was the frame before, and how it was turned.
	private boolean cameraKnown;
	private double cameraX;
	private double cameraY;
	private double cameraZ;
	private float cameraYaw;
	private float cameraPitch;
	// The pose it flies off from.
	private double awayX;
	private double awayY;
	private double awayZ;
	private double awayYaw;
	private double awayPitch;
	private double awayRoll;

	// The pose of this frame, for the shader and the pointer.
	double focal = 1000.0;
	double width = 1.0;
	double height = 1.0;
	/** The rest place (framebuffer pixels): where the GUI draws the window. */
	double rectX;
	double rectY;
	double rectW;
	double rectH;
	double thickness;
	final double[] center = new double[3];
	final double[] across = {1.0, 0.0, 0.0};
	final double[] down = {0.0, 1.0, 0.0};

	/** The next frame starts it flying in from afar. */
	void launch() {
		launching = true;
	}

	/** Goes on from where another pane is (one still flying off as the GUI opens again), so it comes back from there. */
	void continueFrom(FloatingWindow other) {
		x = other.x;
		y = other.y;
		z = other.z;
		vx = other.vx;
		vy = other.vy;
		vz = other.vz;
		yaw = other.yaw;
		pitch = other.pitch;
		roll = other.roll;
		vyaw = 0.0;
		vpitch = 0.0;
		vroll = 0.0;
		opacity = other.opacity;
		restX = other.restX;
		restY = other.restY;
		placed = other.placed;
		launching = false;
	}

	double lift() {
		return Math.max(0.0, lift);
	}

	/** Whether it has had a frame (a place and a pose) since it was made. */
	boolean placed() {
		return placed;
	}

	/**
	 * Moves the pane on by the time since the last frame. The rect is the window's rest place in framebuffer pixels
	 * (where the GUI draws it), pointer the pointer in framebuffer pixels; floating keeps it hovering in the world
	 * (bobbing, leaning to the pointer, keeping its place as you move), held while its bar drags it.
	 */
	void update(float rectX, float rectY, float rectW, float rectH, double pointerX, double pointerY, boolean floating, boolean held,
				float speed) {
		MinecraftClient mc = MinecraftClient.getInstance();
		width = Math.max(1, mc.getWindow().getFramebufferWidth());
		height = Math.max(1, mc.getWindow().getFramebufferHeight());
		focal = focal(height);
		long now = System.nanoTime();
		double dt = last == 0L ? 0.0 : Math.min(0.05, (now - last) / 1.0e9);
		last = now;
		time += dt;
		this.rectX = rectX;
		this.rectY = rectY;
		this.rectW = rectW;
		this.rectH = rectH;
		thickness = Math.max(3.0, rectH * 0.014);
		double cx = rectX + rectW / 2.0;
		double cy = rectY + rectH / 2.0;
		if (launching) {
			// Far off, low and to the left, lying back: it rises and turns to face you as it comes.
			launching = false;
			x = -0.14 * width;
			y = 0.24 * height;
			z = 2.4 * focal;
			yaw = 0.55;
			pitch = -0.9;
			roll = 0.08;
			vx = vy = vz = vyaw = vpitch = vroll = 0.0;
			opacity = 0f;
		} else if (placed) {
			// The rest place moved (its bar dragged it, the screen changed): the pane stays where it is and catches up.
			x -= cx - restX;
			y -= cy - restY;
		}
		placed = true;
		restX = cx;
		restY = cy;
		if (floating) follow(mc);
		else cameraKnown = false;

		double s2 = speed * speed;
		double k = (held ? 620.0 : 115.0) * s2;
		double c = 2.0 * Math.sqrt(k) * (held ? 0.95 : 0.8);
		double kr = 150.0 * s2;
		double cr = 2.0 * Math.sqrt(kr) * 0.48;
		double kl = 260.0 * s2;
		double cl = 2.0 * Math.sqrt(kl) * 0.9;
		// It leans with its motion as it goes, the leading edge going back a little, the bottom trailing.
		double blend = 1.0 - Math.exp(-dt * 16.0);
		moveX += (vx - moveX) * blend;
		moveY += (vy - moveY) * blend;
		double mx = moveX / height;
		double my = moveY / height;
		double yawTarget = MathHelper.clamp(-mx * 0.25, -0.28, 0.28);
		double pitchTarget = MathHelper.clamp(my * 0.25, -0.24, 0.24);
		double rollTarget = MathHelper.clamp(mx * 0.05, -0.05, 0.05);
		if (floating && !held && rectW > 0.0 && rectH > 0.0) {
			// Leaning a touch to where the pointer is on it.
			double px = MathHelper.clamp((pointerX - (cx + x)) / (rectW / 2.0), -1.0, 1.0);
			double py = MathHelper.clamp((pointerY - (cy + y)) / (rectH / 2.0), -1.0, 1.0);
			yawTarget -= px * 0.010;
			pitchTarget += py * 0.008;
		}
		double liftTarget = held ? 1.0 : 0.0;
		int steps = Math.max(1, (int) Math.ceil(dt / 0.006));
		double h = dt / steps;
		for (int i = 0; i < steps; i++) {
			vx += (-k * x - c * vx) * h;
			x += vx * h;
			vy += (-k * y - c * vy) * h;
			y += vy * h;
			vz += (-k * z - c * vz) * h;
			z += vz * h;
			vyaw += (-kr * (yaw - yawTarget) - cr * vyaw) * h;
			yaw += vyaw * h;
			vpitch += (-kr * (pitch - pitchTarget) - cr * vpitch) * h;
			pitch += vpitch * h;
			vroll += (-kr * (roll - rollTarget) - cr * vroll) * h;
			roll += vroll * h;
			liftV += (-kl * (lift - liftTarget) - cl * liftV) * h;
			lift += liftV * h;
		}
		if (opacity < 1f) opacity = (float) Math.min(1.0, opacity + dt * speed / FADE_IN);

		double bob = 0.0;
		double swayYaw = 0.0;
		double swayPitch = 0.0;
		if (floating) {
			// Hovering: a slow bob and sway, stilled while it is held.
			double calm = 1.0 - MathHelper.clamp(lift, 0.0, 1.0);
			bob = height * 0.0016 * Math.sin(time * TAU / 4.4) * calm;
			swayYaw = 0.0055 * Math.sin(time * TAU / 6.3 + 0.8) * calm;
			swayPitch = 0.0045 * Math.sin(time * TAU / 5.1 + 2.1) * calm;
		}
		pose(cx + x, cy + y + bob, focal + z - lift() * focal * 0.035, yaw + swayYaw, pitch + swayPitch, roll);
	}

	/** Whether it stands at rest, straight, in its place and fully shown (it can then be drawn as it is). */
	boolean still() {
		return Math.abs(x) < 0.05 && Math.abs(y) < 0.05 && Math.abs(z) < 0.05 && Math.abs(vx) + Math.abs(vy) + Math.abs(vz) < 0.5
			&& Math.abs(yaw) + Math.abs(pitch) + Math.abs(roll) < 2.0e-4 && Math.abs(vyaw) + Math.abs(vpitch) + Math.abs(vroll) < 2.0e-3
			&& opacity >= 1f && lift < 0.002 && !launching;
	}

	/** Holds the pose it has now as the one it flies off from (the GUI closing). */
	void beginAway() {
		awayX = x;
		awayY = y;
		awayZ = z;
		awayYaw = yaw;
		awayPitch = pitch;
		awayRoll = roll;
		vx = vy = vz = vyaw = vpitch = vroll = 0.0;
	}

	/** Flying off, p from 0 to 1: it tips back and goes up and away into the world, fading. */
	void away(float p) {
		double e = 1.0 - (1.0 - p) * (1.0 - p);
		x = awayX + e * 0.03 * width;
		y = awayY - e * 0.1 * height;
		z = awayZ + e * 2.2 * focal;
		yaw = awayYaw - e * 0.18;
		pitch = awayPitch - e * 0.75;
		roll = awayRoll + e * 0.05;
		opacity = (float) (1.0 - Math.pow(p, 1.35));
		pose(restX + x, restY + y, focal + z, yaw, pitch, roll);
	}

	/**
	 * The place on the window (framebuffer pixels, as the GUI draws it) under the screen's pixel (px, py), into out;
	 * false if the pane is not there to be met (turned edge on, or behind the eye).
	 */
	boolean unproject(double px, double py, double[] out) {
		double dx = px - width / 2.0;
		double dy = py - height / 2.0;
		double dz = focal;
		double nx = across[1] * down[2] - across[2] * down[1];
		double ny = across[2] * down[0] - across[0] * down[2];
		double nz = across[0] * down[1] - across[1] * down[0];
		double th = thickness / 2.0;
		// The face towards the eye, half the thickness before the middle.
		double fx = center[0] - nx * th;
		double fy = center[1] - ny * th;
		double fz = center[2] - nz * th;
		double facing = nx * dx + ny * dy + nz * dz;
		if (Math.abs(facing) < 1.0e-9) return false;
		double t = (nx * fx + ny * fy + nz * fz) / facing;
		if (t <= 0.0) return false;
		double hx = dx * t - center[0];
		double hy = dy * t - center[1];
		double hz = dz * t - center[2];
		out[0] = rectX + rectW / 2.0 + hx * across[0] + hy * across[1] + hz * across[2];
		out[1] = rectY + rectH / 2.0 + hx * down[0] + hy * down[1] + hz * down[2];
		return true;
	}

	/** Where the window's point (gx, gy) (framebuffer pixels, as the GUI draws it) is on the screen, into out; false if behind the eye. */
	boolean project(double gx, double gy, double[] out) {
		double u = gx - (rectX + rectW / 2.0);
		double v = gy - (rectY + rectH / 2.0);
		double nx = across[1] * down[2] - across[2] * down[1];
		double ny = across[2] * down[0] - across[0] * down[2];
		double nz = across[0] * down[1] - across[1] * down[0];
		double th = thickness / 2.0;
		double px = center[0] + across[0] * u + down[0] * v - nx * th;
		double py = center[1] + across[1] * u + down[1] * v - ny * th;
		double pz = center[2] + across[2] * u + down[2] * v - nz * th;
		if (pz <= 1.0e-6) return false;
		out[0] = width / 2.0 + px * focal / pz;
		out[1] = height / 2.0 + py * focal / pz;
		return true;
	}

	/** Sets this frame's pose: the pane's centre (screen pixels and depth) and its axes turned by yaw, pitch and roll. */
	private void pose(double cx, double cy, double cz, double yaw, double pitch, double roll) {
		center[0] = cx - width / 2.0;
		center[1] = cy - height / 2.0;
		center[2] = cz;
		double cr = Math.cos(roll);
		double sr = Math.sin(roll);
		double cp = Math.cos(pitch);
		double sp = Math.sin(pitch);
		double cw = Math.cos(yaw);
		double sw = Math.sin(yaw);
		// Roll in the screen's plane, then pitch about x, then yaw about y.
		double ay = sr * cp;
		double az = sr * sp;
		double by = cr * cp;
		double bz = cr * sp;
		across[0] = cr * cw + az * sw;
		across[1] = ay;
		across[2] = -cr * sw + az * cw;
		down[0] = -sr * cw + bz * sw;
		down[1] = by;
		down[2] = sr * sw + bz * cw;
	}

	/**
	 * The pane keeps its place in the world while the camera moves or turns (falling, pushed, riding): it shifts on
	 * the screen against the camera, and its springs bring it back in front of you.
	 */
	private void follow(MinecraftClient mc) {
		Camera camera = mc.gameRenderer.getCamera();
		if (mc.world == null || camera == null || !camera.isReady()) {
			cameraKnown = false;
			return;
		}
		Vec3d pos = camera.getCameraPos();
		float yawDeg = camera.getYaw();
		float pitchDeg = camera.getPitch();
		if (cameraKnown) {
			double dx = pos.x - cameraX;
			double dy = pos.y - cameraY;
			double dz = pos.z - cameraZ;
			// A jump of more than a few blocks is a teleport: nothing to follow.
			if (dx * dx + dy * dy + dz * dz < 16.0) {
				double yr = Math.toRadians(yawDeg);
				double pr = Math.toRadians(pitchDeg);
				double rx = -Math.cos(yr);
				double rz = -Math.sin(yr);
				double fx = -Math.sin(yr) * Math.cos(pr);
				double fy = -Math.sin(pr);
				double fz = Math.cos(yr) * Math.cos(pr);
				double ux = -rz * fy;
				double uy = rz * fx - rx * fz;
				double uz = rx * fy;
				double unit = focal / DISTANCE;
				x -= (dx * rx + dz * rz) * unit;
				y += (dx * ux + dy * uy + dz * uz) * unit;
				z -= (dx * fx + dy * fy + dz * fz) * unit;
			}
			double turn = MathHelper.wrapDegrees(yawDeg - cameraYaw);
			double tilt = pitchDeg - cameraPitch;
			if (Math.abs(turn) < 45.0 && Math.abs(tilt) < 45.0) {
				x -= Math.tan(Math.toRadians(turn)) * focal;
				y -= Math.tan(Math.toRadians(tilt)) * focal;
			}
			// Never further off than half the screen, whatever the camera does.
			x = MathHelper.clamp(x, -0.35 * width, 0.35 * width);
			y = MathHelper.clamp(y, -0.35 * height, 0.35 * height);
			z = MathHelper.clamp(z, -0.3 * focal, 3.0 * focal);
		}
		cameraX = pos.x;
		cameraY = pos.y;
		cameraZ = pos.z;
		cameraYaw = yawDeg;
		cameraPitch = pitchDeg;
		cameraKnown = true;
	}

	/** Focal length of the game camera's field of view (kept between 50 and 90 degrees), for a screen height pixels high. */
	private static double focal(double height) {
		int fov = MinecraftClient.getInstance().options.getFov().getValue();
		double angle = Math.toRadians(MathHelper.clamp(fov, 50, 90));
		return height / 2.0 / Math.tan(angle / 2.0);
	}
}
