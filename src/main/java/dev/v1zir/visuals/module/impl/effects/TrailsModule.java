package dev.v1zir.visuals.module.impl.effects;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.world.Draw3D;
import dev.v1zir.visuals.render.world.WorldEffect;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.util.math.Vec3d;

/**
 * A glowing ribbon that follows you, smoothed into a curve and fading out along its length. Each point fades by its
 * age, so the ribbon dims and its end draws in continuously, frame by frame, instead of a step every tick.
 */
public final class TrailsModule extends Module implements WorldEffect {
	/** Room for the longest trail (a point a tick) plus the one past its end and the one ahead of the head. */
	private static final int CAPACITY = 72;
	private static final double BASE = 0.05;
	/** A jump further than this (a teleport, a respawn) starts the trail over instead of drawing a streak. */
	private static final double JUMP = 8.0 * 8.0;

	public final NumberSetting length = add(new NumberSetting("Length", 24, 6, 60, 1));
	public final NumberSetting ribbonHeight = add(new NumberSetting("Height", 0.45, 0.1, 1.5, 0.01));

	// Recorded positions and the tick of each, newest first, in a ring buffer (no objects per tick).
	private final double[] px = new double[CAPACITY];
	private final double[] py = new double[CAPACITY];
	private final double[] pz = new double[CAPACITY];
	private final int[] pt = new int[CAPACITY];
	private int newest;
	private int count;
	private int tick;
	// Polyline of the frame: the interpolated head followed by the recorded points, with the age of each in ticks.
	private final double[] lx = new double[CAPACITY + 1];
	private final double[] ly = new double[CAPACITY + 1];
	private final double[] lz = new double[CAPACITY + 1];
	private final float[] la = new float[CAPACITY + 1];

	public TrailsModule() {
		super("Trails", "Glowing ribbon behind you", Category.VISUALS);
		setSubCategory("Render");
	}

	@Override
	protected void onDisable() {
		count = 0;
	}

	@Override
	public void onTick() {
		if (mc.player == null) return;
		tick++;
		double x = mc.player.getX();
		double y = mc.player.getY();
		double z = mc.player.getZ();
		if (count > 0 && squaredDistance(newest, x, y, z) > JUMP) count = 0;
		// Standing still records nothing: the points there age, and the tail draws in to you.
		if (count == 0 || squaredDistance(newest, x, y, z) > 0.0004) {
			newest = (newest + CAPACITY - 1) % CAPACITY;
			px[newest] = x;
			py[newest] = y;
			pz[newest] = z;
			pt[newest] = tick;
			count = Math.min(count + 1, CAPACITY);
		}
	}

	private double squaredDistance(int i, double x, double y, double z) {
		double dx = px[i] - x;
		double dy = py[i] - y;
		double dz = pz[i] - z;
		return dx * dx + dy * dy + dz * dz;
	}

	@Override
	public void render3D(float tickDelta) {
		if (mc.player == null || count == 0) return;
		float life = length.f();
		Vec3d head = mc.player.getLerpedPos(tickDelta);
		lx[0] = head.x;
		ly[0] = head.y;
		lz[0] = head.z;
		la[0] = 0f;
		int n = 1;
		for (int k = 0; k < count; k++) {
			int i = (newest + k) % CAPACITY;
			// The head is where you were a tick ago, moved on by the tick's progress: a point's age counts from there.
			float age = tick - 1 + tickDelta - pt[i];
			// The newest point is still ahead of the interpolated head.
			if (age <= 0f) continue;
			if (age >= life) {
				// Cut where the ribbon is exactly as old as it is long, so its end glides in instead of stepping.
				float prev = la[n - 1];
				float t = (life - prev) / (age - prev);
				lx[n] = lx[n - 1] + (px[i] - lx[n - 1]) * t;
				ly[n] = ly[n - 1] + (py[i] - ly[n - 1]) * t;
				lz[n] = lz[n - 1] + (pz[i] - lz[n - 1]) * t;
				la[n++] = life;
				break;
			}
			lx[n] = px[i];
			ly[n] = py[i];
			lz[n] = pz[i];
			la[n++] = age;
		}
		if (n < 2) return;

		WorldEffectRenderer.Mesh mesh = WorldEffectRenderer.glow();
		double h = ribbonHeight.f();
		int a1 = Theme.accent();
		int a2 = Theme.accent2();
		// In first person the newest part of the ribbon runs right past the eyes: segments near the
		// camera fade out so they never cover the screen (and cost nothing there).
		boolean firstPerson = mc.options.getPerspective().isFirstPerson();
		double x0 = lx[0];
		double y0 = ly[0];
		double z0 = lz[0];
		int c0 = color(x0, y0, z0, 0f, firstPerson, a1, a2);
		for (int i = 0; i < n - 1; i++) {
			// Each segment is split at its Catmull-Rom midpoint so turns read as curves, not corners.
			int i0 = Math.max(i - 1, 0);
			int i3 = Math.min(i + 2, n - 1);
			double mx = (9 * (lx[i] + lx[i + 1]) - lx[i0] - lx[i3]) / 16;
			double my = (9 * (ly[i] + ly[i + 1]) - ly[i0] - ly[i3]) / 16;
			double mz = (9 * (lz[i] + lz[i + 1]) - lz[i0] - lz[i3]) / 16;
			int cm = color(mx, my, mz, (la[i] + la[i + 1]) * 0.5f / life, firstPerson, a1, a2);
			int c1 = color(lx[i + 1], ly[i + 1], lz[i + 1], la[i + 1] / life, firstPerson, a1, a2);
			quad(mesh, x0, y0, z0, c0, mx, my, mz, cm, h);
			quad(mesh, mx, my, mz, cm, lx[i + 1], ly[i + 1], lz[i + 1], c1, h);
			x0 = lx[i + 1];
			y0 = ly[i + 1];
			z0 = lz[i + 1];
			c0 = c1;
		}
	}

	/** Colour at a point f (0 at you, 1 at the end) along the ribbon: accent to accent 2, fading out. */
	private static int color(double x, double y, double z, float f, boolean firstPerson, int a1, int a2) {
		float near = firstPerson ? Draw3D.cameraFade(x, y, z, 1.5f, 3f) : 1f;
		float k = 1f - f;
		return ColorUtil.withAlpha(ColorUtil.lerp(a1, a2, f), Math.round(210 * k * k * (3f - 2f * k) * near));
	}

	private static void quad(WorldEffectRenderer.Mesh mesh, double x0, double y0, double z0, int c0, double x1, double y1, double z1, int c1, double h) {
		if ((c0 >>> 24) == 0 && (c1 >>> 24) == 0) return;
		mesh.vertex(x0, y0 + BASE, z0, -1f, 0f, c0);
		mesh.vertex(x0, y0 + BASE + h, z0, 1f, 0f, c0);
		mesh.vertex(x1, y1 + BASE + h, z1, 1f, 1f, c1);
		mesh.vertex(x1, y1 + BASE, z1, -1f, 1f, c1);
	}
}
