package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.V1zir;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/**
 * One finishing scene: somebody has died, the game's own body is taken off the stage and a {@link Puppet} of it is
 * finished off. The scene runs on its own clock, which slows down for a moment as a heavy blow lands.
 */
public abstract class Finisher {
	/** What the player's settings ask for, and the light a blow may throw over the screen. */
	public interface Stage {
		int main();

		int second();

		/** How large it plays, and how fast (1 is as made). */
		float size();

		float pace();

		/** 0 to 1; 0 is silent. */
		float volume();

		boolean shakes();

		void flash(double x, double y, double z, float strength, int color);
	}

	/** How slow the scene runs while a blow lands. */
	private static final float HELD = 0.06f;
	/** The longest step the scene takes at once, in seconds. */
	private static final float STEP = 0.02f;

	protected final MinecraftClient mc = V1zir.mc();
	protected final Stage stage;
	public final LivingEntity victim;
	/** Where the victim stood, and the ground under it. */
	protected final double x, y, z;
	protected final double ground;
	/** The victim's size against a player's, and the player's own size setting on top: all distances go by it. */
	protected final float unit;
	@Nullable
	protected Puppet body;
	protected final Fx fx = new Fx();
	/** Seconds into the scene; and a frame earlier. */
	protected float time;
	private float last = -1f;
	/** When a loose part was last heard coming down. */
	private float heard = -1f;
	private float held;
	private boolean begun;
	/** Seconds since the death, on the real clock. */
	private float real;

	protected Finisher(LivingEntity victim, Stage stage) {
		this.victim = victim;
		this.stage = stage;
		x = victim.getX();
		y = victim.getY();
		z = victim.getZ();
		ground = Ground.below(x, y + 0.1, z, 6, y);
		unit = MathHelper.clamp(victim.getHeight() / 1.8f, 0.45f, 2.2f) * stage.size();
	}

	/** The scene is set: the body has been taken. Without one (nothing to see of it) only lights can play. */
	protected abstract void begin();

	/** What happens in the dt seconds up to {@link #time}. */
	protected abstract void act(float dt);

	/** Queues the models with the world's entities; (cx, cy, cz) is the camera. */
	protected void models(MatrixStack matrices, OrderedRenderCommandQueue queue, double cx, double cy, double cz) {
		if (body != null) body.submit(matrices, queue, cx, cy, cz);
	}

	/** Draws lights of its own (those of {@link #fx} are drawn already). */
	protected void lights() {
	}

	/** How long the scene lasts, in seconds of its own clock. */
	protected abstract float length();

	// ------------------------------------------------------------------ the clock

	final void prepare(float tickDelta) {
		if (begun) return;
		begun = true;
		body = Puppet.of(victim, tickDelta);
		fx.clock(0f);
		begin();
	}

	final void run(float dt) {
		real += dt;
		float slow = Math.min(held, dt);
		held -= slow;
		dt = (dt - slow + slow * HELD) * stage.pace();
		// In short steps: no moment is missed at a low frame rate, and things fly as they do at a high one.
		int steps = Math.max(1, MathHelper.ceil(dt / STEP));
		for (int i = 0; i < steps; i++) step(dt / steps);
	}

	private void step(float dt) {
		last = time == 0f && last < 0f ? -1f : time;
		time += dt;
		fx.clock(time);
		act(dt);
		if (body != null) body.step(dt);
	}

	final boolean over() {
		return time >= length();
	}

	/**
	 * Whether the game's own body stays off the stage: while the scene plays, unless whoever died is back on their
	 * feet or somewhere else (servers that bring the dead back without taking them away).
	 */
	final boolean hides() {
		if (body == null) return false;
		if (victim.squaredDistanceTo(x, y, z) > 25.0) return false;
		return real < 0.5f || !victim.isAlive() || victim.deathTime > 0;
	}

	/** Whether this frame passed the moment t. */
	protected final boolean at(float t) {
		return last < t && time >= t;
	}

	/** Whether this frame passed the moment t, then again every step seconds until end. */
	protected final boolean every(float t, float step, float end) {
		if (time < t || last >= end) return false;
		return Math.floor((Math.min(time, end) - t) / step) > Math.floor((last - t) / step);
	}

	/** Holds the scene for a moment (real seconds), as a blow lands. */
	protected final void hold(float seconds) {
		held = seconds;
	}

	/** 0 before t, 1 from t + length on, even in between. */
	protected final float since(float t, float length) {
		return MathHelper.clamp((time - t) / length, 0f, 1f);
	}

	// ------------------------------------------------------------------ help

	protected final int main() {
		return stage.main();
	}

	protected final int second() {
		return stage.second();
	}

	protected final Vec3d camera() {
		return mc.gameRenderer.getCamera().getCameraPos();
	}

	/** Plays a cue at the point. */
	protected final void sound(Cue cue, double px, double py, double pz, float volume, float pitch) {
		for (Cue.Layer layer : cue.layers) sound(layer.sound(), px, py, pz, volume * layer.volume(), pitch * layer.pitch());
	}

	private void sound(SoundEvent event, double px, double py, double pz, float volume, float pitch) {
		float loud = volume * stage.volume();
		if (loud > 0.001f && mc.world != null) mc.getSoundManager().play(new SceneSound(event, px, py, pz, loud, pitch));
	}

	/** Plays a cue that swells, begun early enough to be at its loudest at the moment t, however fast the scene goes. */
	protected final void swell(Cue cue, float t, double px, double py, double pz, float volume) {
		float pitch = MathHelper.clamp(stage.pace(), 0.6f, 1.6f);
		if (at(Math.max(0.001f, t - cue.peak * stage.pace() / pitch))) sound(cue, px, py, pz, volume, pitch);
	}

	/** Begins a cue that goes on: silent until {@link #carry} says how loud it is, over soon after that is last called. */
	protected final SceneSound.Held held(Cue cue, double px, double py, double pz) {
		SceneSound.Held sound = new SceneSound.Held(cue.layers[0], px, py, pz);
		if (stage.volume() > 0.001f) mc.getSoundManager().play(sound);
		return sound;
	}

	/** Every frame: where a held cue is now, how loud and how high. */
	protected final void carry(SceneSound.Held sound, double px, double py, double pz, float volume, float pitch) {
		sound.move(px, py, pz, volume * stage.volume(), pitch);
	}

	/** A foot put down on the ground there, whatever that is made of. */
	protected final void step(double px, double floor, double pz, float volume, float pitch) {
		if (mc.world == null) return;
		BlockState ground = mc.world.getBlockState(BlockPos.ofFloored(px, floor - 0.1, pz));
		if (!ground.isAir()) sound(ground.getSoundGroup().getStepSound(), px, floor, pz, volume * ground.getSoundGroup().getVolume(), pitch * ground.getSoundGroup().getPitch());
	}

	/** The view trembles; power 1 is a heavy blow. */
	protected final void shake(double px, double py, double pz, float power) {
		if (stage.shakes()) Shake.blow(px, py, pz, power);
	}

	private final float[] flat = new float[2];

	/** A flat way in the world as the body has it: its x and z in body space. */
	protected final float[] toBody(double dx, double dz) {
		float turned = body == null ? 0f : (float) Math.toRadians(180f - body.yaw), c = MathHelper.cos(turned), s = MathHelper.sin(turned);
		flat[0] = (float) (dx * c - dz * s);
		flat[1] = (float) (dx * s + dz * c);
		return flat;
	}

	/** The shadow of something on the ground at this height. */
	protected final void shadow(double px, double floor, double pz, float radius) {
		Fx.shadow(px, floor, pz, radius, 0.42f);
	}

	/** The way to the right of the view, flat on the ground, looking from the camera at the victim. */
	protected final Vec3d across() {
		Vec3d camera = camera();
		double dx = x - camera.x, dz = z - camera.z;
		double length = Math.sqrt(dx * dx + dz * dz);
		if (length < 0.3) {
			// Right overhead or underfoot: by the way the camera is turned.
			double yaw = Math.toRadians(mc.gameRenderer.getCamera().getYaw());
			return new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
		}
		return new Vec3d(-dz / length, 0, dx / length);
	}

	/** Where {@link #beside} looks: to the right of the view and to the back of it. */
	private static final double[][] WAYS = {{-0.8, 0.6}, {0.8, 0.6}, {-0.95, -0.3}, {0.95, -0.3}, {-0.7, -0.7}, {0.7, -0.7}, {0, 1}};

	/**
	 * A free spot on the ground at a distance from the victim: to the left of the view (deep, -1 to 1, says how far
	 * to the back of it), else to the right, else wherever there is room, closer if need be, though never in the
	 * viewer's face or in front of the victim; tall says how much height it needs.
	 */
	protected final Vec3d beside(float distance, float tall, float deep) {
		Vec3d right = across(), away = new Vec3d(right.z, 0, -right.x);
		double side = Math.sqrt(1.0 - deep * deep);
		for (float near = distance; near > distance * 0.5f; near *= 0.72f) {
			for (int i = -2; i < WAYS.length; i++) {
				double r = i < 0 ? (i == -2 ? -side : side) : WAYS[i][0], a = i < 0 ? deep : WAYS[i][1];
				double px = x + (right.x * r + away.x * a) * near, pz = z + (right.z * r + away.z * a) * near;
				double floor = Ground.below(px, ground + 1.2, pz, 3, Double.NaN);
				if (Double.isNaN(floor) || Math.abs(floor - ground) > 1.1) continue;
				if (Ground.solid(px, floor + tall * 0.35, pz) || Ground.solid(px, floor + tall * 0.9, pz)) continue;
				// Nothing in between.
				if (Ground.solid((px + x) * 0.5, Math.max(floor, ground) + tall * 0.6, (pz + z) * 0.5)) continue;
				if (inTheWay(px, pz)) continue;
				return new Vec3d(px, floor, pz);
			}
		}
		// Walls all around: behind the victim, half in one.
		return new Vec3d(x + away.x * distance * 0.6, ground, z + away.z * distance * 0.6);
	}

	/** Whether somebody standing there would be right before the viewer, or hide the victim from them. */
	private boolean inTheWay(double px, double pz) {
		Vec3d camera = camera();
		double cx = px - camera.x, cz = pz - camera.z, vx = x - camera.x, vz = z - camera.z, far = vx * vx + vz * vz;
		if (cx * cx + cz * cz < 1.7 * Math.max(1f, stage.size() * stage.size())) return true;
		double along = far < 0.01 ? 1.0 : (cx * vx + cz * vz) / far;
		if (along <= 0.0 || along >= 1.0) return false;
		double off = Math.abs(cx * vz - cz * vx) / Math.sqrt(far);
		return off < 0.55 * unit * along;
	}

	/** The body hangs in the air without strength: head back, arms and legs dangling (weight 0 to 1), leaning back by lean. */
	protected final void limp(float weight, float lean) {
		if (body == null) return;
		for (Puppet.Part part : body.parts) {
			if (part.loose || part.parent != null) continue;
			float own = Fx.hash(part.joint.x * 7f + part.joint.y * 3f) * 6.28f;
			float slow = (float) Math.sin(time * 2.3f + own), quick = (float) Math.sin(time * 3.7f + own * 1.7f);
			if (part.is("arm")) {
				float side = part.right() ? 1f : part.left() ? -1f : 0f;
				part.turn.identity().rotateZ(side * (0.32f + 0.1f * slow) * weight).rotateX((-lean - 0.18f + 0.09f * quick) * weight);
			} else if (part.is("leg")) {
				float side = part.right() ? 1f : part.left() ? -1f : 0f;
				part.turn.identity().rotateZ(side * 0.07f * weight).rotateX((-lean * 0.8f - 0.06f + 0.16f * slow) * weight);
			} else if (part.is("head")) {
				part.turn.identity().rotateX((0.42f + 0.07f * slow) * weight).rotateY(0.16f * quick * weight);
			} else if (part.is("tail") || part.is("wing")) {
				part.turn.identity().rotateX(0.2f * slow * weight);
			}
		}
	}

	/** How high the body can be lifted, at most this much, before its head touches something. */
	protected final double headroom(double most) {
		double top = y + (body == null ? victim.getHeight() : body.height);
		for (double up = 0.0; up <= most; up += 0.25) if (Ground.solid(x, top + up + 0.1, z)) return Math.max(0.0, up - 0.25);
		return most;
	}

	/** Takes a loose part off the body at this speed, though never straight into the viewer's face. */
	protected final void fling(Puppet.Part part, double vx, double vy, double vz, float sx, float sy, float sz) {
		if (body == null) return;
		Vec3d camera = camera();
		Vec3d p = body.middle(part);
		double dx = camera.x - p.x, dz = camera.z - p.z, d = Math.sqrt(dx * dx + dz * dz);
		if (d > 0.05 && d < 7.0) {
			double at = (vx * dx + vz * dz) / d;
			if (at > 0.0) {
				double less = at * (1.0 - 0.22 * Math.min(1.0, d / 7.0) - 0.08) / d;
				vx -= dx * less;
				vz -= dz * less;
			}
		}
		body.release(part, vx, vy, vz, sx, sy, sz);
	}

	/** Everything left of the body bursts: flung out from the middle at about this speed, up more than down. */
	protected final void burst(Vec3d from, double speed, double up, float spin) {
		if (body == null) return;
		for (Puppet.Part part : body.parts.toArray(new Puppet.Part[0])) {
			if (part.loose || part.gone) continue;
			Vec3d p = body.middle(part);
			double dx = p.x - from.x + 0.12 * Puppet.spread(), dy = p.y - from.y, dz = p.z - from.z + 0.12 * Puppet.spread();
			double d = Math.max(0.05, Math.sqrt(dx * dx + dy * dy + dz * dz)), v = speed * (0.75 + 0.35 * Puppet.spread());
			fling(part, dx / d * v, up * (0.8 + 0.4 * Puppet.spread()) + dy / d * v * 0.5, dz / d * v, spin * Puppet.spread(), spin * Puppet.spread(), spin * Puppet.spread());
		}
	}

	/** The loose parts shrink away one after the other, from t on for length seconds, in a last glint each. */
	protected final void vanish(float t, float length) {
		if (body == null || time < t) return;
		int n = body.parts.size();
		for (int i = 0; i < n; i++) {
			Puppet.Part part = body.parts.get(i);
			if (part.gone) continue;
			float start = t + length * 0.6f * Fx.hash(i * 5.3f + 1f), u = since(start, length * 0.4f);
			if (u <= 0f) continue;
			if (at(start)) {
				Vec3d p = body.middle(part);
				fx.motes(p.x, p.y, p.z, 0.12f + part.size() * 0.5f, 7, 0.7f * unit, 0.035f * unit, 0.8f, main(), second());
			}
			part.scale = 1f - u * u * (3f - 2f * u);
			if (u >= 1f) part.gone = true;
		}
	}

	/** Loose parts draw a trail of light behind them for their first seconds. */
	protected final void trails(float seconds) {
		if (body == null) return;
		for (Puppet.Part part : body.parts) {
			if (!part.loose || part.gone || part.resting || part.age > seconds) continue;
			double dx = part.x - part.tx, dy = part.y - part.ty, dz = part.z - part.tz;
			if (dx * dx + dy * dy + dz * dz < 0.0016) continue;
			float width = Math.min(0.13f * unit, part.size() * 0.35f) * (1f - 0.6f * part.age / seconds);
			fx.trail(part.tx, part.ty, part.tz, part.x, part.y, part.z, width, 0.24f, main(), second());
			part.tx = part.x;
			part.ty = part.y;
			part.tz = part.z;
		}
	}

	/** Dust and a sound where loose parts come down hard; of many at once a few raise dust, and one is heard. */
	protected final void landings(Cue cue, float volume) {
		if (body == null) return;
		int seen = 0;
		for (Puppet.Part part : body.parts) {
			if (part.landed < 2.5f || part.gone) continue;
			if (++seen > 3) return;
			float hard = Math.min(1f, part.landed / 9f);
			fx.dust(part.x, part.y - part.half.y * 0.5, part.z, 5, 0.45f * unit, 0.22f * unit * (0.6f + hard), 0.55f);
			if (time - heard < 0.035f) continue;
			heard = time;
			sound(cue, part.x, part.y, part.z, volume * hard, 0.9f + 0.3f * Fx.hash(part.age * 31f + part.half.x));
		}
	}

	protected final void landings() {
		landings(Cue.THUD, 0.35f);
	}
}
