package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.model.BedrockModel;
import dev.v1zir.visuals.render.model.Characters;
import dev.v1zir.visuals.render.model.ModelDraw;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.BlockModelRenderer;
import net.minecraft.client.render.block.MovingBlockRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The body of an entity exactly as the game draws it (its model, armour, held items, cape and cosmetics, in their own
 * textures), taken in the pose it died in and from then on a puppet: it can be moved, tilted and squashed, its limbs
 * turned about their joints, and any limb can come loose, fly off, tumble, bounce and come to rest on the ground.
 * <p>
 * Everything is kept in the body's own space: its feet at the origin, x to its right, y up and z behind it.
 */
public final class Puppet {
	private static final float RAD = (float) (Math.PI / 180.0);
	/** Blocks a second squared; the pieces' own, a little lighter than the game's so that they hang in the air. */
	private static final float GRAVITY = 19f;

	/** A limb (or the item in a hand), with the turn it is given about its joint. */
	public static final class Part {
		public final String name;
		@Nullable
		final Part parent;
		List<Skin> skins;
		/** The joint, the middle of its box and half the box's edges, all in body space. */
		final Vector3f joint = new Vector3f();
		public final Vector3f middle = new Vector3f();
		public final Vector3f half = new Vector3f();
		/** Its turn about the joint and its size, on top of the pose it was taken in. */
		public final Quaternionf turn = new Quaternionf();
		public float scale = 1f;
		/** Moved this far off its place, in body space. */
		public final Vector3f shift = new Vector3f();
		/** Loose: drawn out this many times along a way in the world (a unit vector), thinner for it. */
		public float stretch = 1f;
		public final Vector3f along = new Vector3f(0f, 1f, 0f);
		/** Its own colour over the body's (ARGB, multiplied), and how white it is by itself (0 to 1). */
		public int tint = -1;
		public float white;
		/** The faces a cut opened (polygons, x, y, z per corner, in body space). */
		public final List<float[]> cuts = new ArrayList<>();
		public boolean gone;

		/** Loose: on its own, its middle at (x, y, z), turned by rotation. */
		public boolean loose;
		public double x, y, z;
		public double vx, vy, vz;
		public final Quaternionf rotation = new Quaternionf();
		/** Radians a second about each axis of the world. */
		public final Vector3f spin = new Vector3f();
		public boolean resting;
		/** Seconds since it came loose. */
		public float age;
		/** How hard it hit the ground this frame (blocks a second), for dust and sounds; 0 when it did not. */
		public float landed;
		private float baseScale = 1f;
		/** Where it was when its trail was last drawn. */
		double tx, ty, tz;

		Part(String name, @Nullable Part parent) {
			this.name = name;
			this.parent = parent;
		}

		/** Whether one of the words of its name is this ("arm" for "right_arm" and "arms"). */
		public boolean is(String word) {
			for (String own : name.split("_")) {
				if (own.equals(word) || own.length() == word.length() + 1 && own.startsWith(word) && own.endsWith("s")) return true;
			}
			return false;
		}

		public boolean right() {
			return name.startsWith("right");
		}

		public boolean left() {
			return name.startsWith("left");
		}

		/** About how large it is, in blocks. */
		public float size() {
			return half.length();
		}
	}

	public final List<Part> parts = new ArrayList<>();
	/** Where its feet are, and how it faces (degrees). */
	public double x, y, z;
	public float yaw;
	/** Moves the whole body in its own space, about its feet: leaning, squashing, spinning. */
	public final Matrix4f pose = new Matrix4f();
	/** Bends everything over the legs, about the hips. */
	public final Quaternionf bend = new Quaternionf();
	/** Height and width of the box around the body; how high its legs are joined on (0 without legs). */
	public float height;
	public float width;
	public float hips;
	/** 0 to 1: how white it flashes; and whether it shows the game's red of a hit. */
	public float white;
	public boolean hurt;
	/** Multiplies the colours (ARGB). */
	public int tint = -1;
	/** Lit at least this much by itself (0 to 15). */
	public int glow;
	private final BlockPos.Mutable at = new BlockPos.Mutable();

	private Puppet() {
	}

	/** The body of an entity as it stands now, or null if there is nothing of it to see. */
	@Nullable
	@SuppressWarnings("unchecked")
	public static Puppet of(LivingEntity entity, float tickDelta) {
		try {
			MinecraftClient mc = V1zir.mc();
			EntityRenderer<? super LivingEntity, ?> renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
			if (!(renderer instanceof LivingEntityRenderer<?, ?, ?>)) return null;
			LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?> living = (LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>) (Object) renderer;
			LivingEntityRenderState state = living.getAndUpdateRenderState(entity, tickDelta);
			state.deathTime = 0f;
			state.hurt = false;
			state.displayName = null;
			state.outlineColor = 0;
			state.leashDatas = null;
			Puppet puppet = new Puppet();
			puppet.x = state.x;
			puppet.y = state.y;
			puppet.z = state.z;
			puppet.yaw = state.bodyYaw;
			Matrix4f toBody = new Matrix4f().rotationY((180f - state.bodyYaw) * RAD).invert();
			Collector collector = new Collector(state.light, toBody);
			living.render(state, new MatrixStack(), collector.queue(0), new CameraRenderState());
			collector.build(puppet);
			if (puppet.parts.isEmpty()) return null;
			puppet.measure();
			return puppet;
		} catch (RuntimeException | LinkageError e) {
			V1zir.LOGGER.warn("Could not take the body of {}", entity.getType(), e);
			return null;
		}
	}

	private void measure() {
		float[] box = Skin.emptyBox();
		for (Part part : parts) {
			if (part.name.startsWith("item")) continue;
			for (Skin skin : part.skins) skin.bounds(box, null);
		}
		for (Part part : parts) if (part.is("leg")) hips = Math.max(hips, part.joint.y);
		height = Math.max(0.2f, box[4]);
		width = Math.max(0.2f, Math.max(box[3] - box[0], box[5] - box[2]));
	}

	/** The first part with this word in its name that is still on the body, or null. */
	@Nullable
	public Part find(String word) {
		for (Part part : parts) if (!part.loose && !part.gone && part.is(word)) return part;
		return null;
	}

	/** The body: the part the others hang on. */
	public Part trunk() {
		Part body = find("body");
		if (body != null) return body;
		Part best = parts.getFirst();
		for (Part part : parts) {
			if (!part.name.startsWith("item") && part.size() > best.size()) best = part;
		}
		return best;
	}

	/** How many parts are still on the body. */
	public int attached() {
		int n = 0;
		for (Part part : parts) if (!part.loose && !part.gone && !part.name.startsWith("item")) n++;
		return n;
	}

	// ------------------------------------------------------------------ where the parts are

	/** The part's place relative to the point (cx, cy, cz), from body space. */
	Matrix4f place(Part part, double cx, double cy, double cz) {
		Matrix4f m = new Matrix4f();
		if (part.loose) {
			m.translation((float) (part.x - cx), (float) (part.y - cy), (float) (part.z - cz));
			if (part.stretch != 1f) {
				float thin = 1f / (float) Math.sqrt(part.stretch), more = part.stretch - thin, dx = part.along.x, dy = part.along.y, dz = part.along.z;
				m.mul(new Matrix4f(thin + more * dx * dx, more * dx * dy, more * dx * dz, 0f, more * dx * dy, thin + more * dy * dy, more * dy * dz, 0f,
					more * dx * dz, more * dy * dz, thin + more * dz * dz, 0f, 0f, 0f, 0f, 1f));
			}
			return m.rotate(part.rotation).scale(part.scale * part.baseScale).translate(-part.middle.x, -part.middle.y, -part.middle.z);
		}
		if (part.parent != null) {
			m.set(place(part.parent, cx, cy, cz));
		} else {
			m.translation((float) (x - cx), (float) (y - cy), (float) (z - cz)).rotateY((180f - yaw) * RAD).mul(pose);
			if (!part.is("leg")) m.translate(0f, hips, 0f).rotate(bend).translate(0f, -hips, 0f);
		}
		return m.translate(part.shift).translate(part.joint).rotate(part.turn).scale(part.scale).translate(-part.joint.x, -part.joint.y, -part.joint.z);
	}

	/** A point of the body space in the world, as the whole body is placed. */
	public Vec3d point(float px, float py, float pz) {
		Vector3f p = new Matrix4f().rotationY((180f - yaw) * RAD).mul(pose).transformPosition(px, py, pz, new Vector3f());
		return new Vec3d(x + p.x, y + p.y, z + p.z);
	}

	/** Where the middle of a part is. */
	public Vec3d middle(Part part) {
		if (part.loose) return new Vec3d(part.x, part.y, part.z);
		Vector3f p = place(part, x, y, z).transformPosition(part.middle, new Vector3f());
		return new Vec3d(x + p.x, y + p.y, z + p.z);
	}

	/** Takes a part off where it is, with a speed (blocks a second) and a spin (radians a second). */
	public void release(Part part, double vx, double vy, double vz, float sx, float sy, float sz) {
		if (part.loose || part.gone) return;
		// What hangs on it stays on it.
		Matrix4f m = place(part, x, y, z);
		Vector3f p = m.transformPosition(part.middle, new Vector3f());
		m.getUnnormalizedRotation(part.rotation);
		part.rotation.normalize();
		Vector3f size = m.getScale(new Vector3f());
		part.baseScale = part.scale > 1e-4f ? (float) Math.cbrt(Math.max(1e-6f, size.x * size.y * size.z)) / part.scale : 1f;
		part.x = x + p.x;
		part.y = y + p.y;
		part.z = z + p.z;
		part.vx = vx;
		part.vy = vy;
		part.vz = vz;
		part.spin.set(sx, sy, sz);
		part.tx = part.x;
		part.ty = part.y;
		part.tz = part.z;
		part.loose = true;
		part.resting = false;
		part.age = 0f;
	}

	/**
	 * Some of a part's own pixels, picked at random: puts where each is in the world now into where (x, y, z) and its
	 * colour into colors, and returns how many it found, at most count.
	 */
	public int pixels(Part part, int count, double[] where, int[] colors) {
		if (part.gone) return 0;
		Matrix4f m = place(part, x, y, z);
		Vector3f p = new Vector3f();
		ThreadLocalRandom random = ThreadLocalRandom.current();
		int found = 0;
		for (int tries = count * 4; tries > 0 && found < count; tries--) {
			Skin skin = part.skins.get(random.nextInt(part.skins.size()));
			Texels texels = Texels.of(skin.layer);
			if (texels == null) continue;
			int q = random.nextInt(skin.quads) * 4 * Skin.STRIDE;
			float a = random.nextFloat(), b = random.nextFloat(), u = skin.mid(q, 3, a, b), v = skin.mid(q, 4, a, b);
			int color = texels.at(u, v);
			// See-through: nothing there (the unused parts of a skin's outer layer).
			if ((color >>> 24) < 40) continue;
			m.transformPosition(skin.mid(q, 0, a, b), skin.mid(q, 1, a, b), skin.mid(q, 2, a, b), p);
			where[found * 3] = x + p.x;
			where[found * 3 + 1] = y + p.y;
			where[found * 3 + 2] = z + p.z;
			colors[found++] = Skin.multiply(color | 0xFF000000, skin.colors[q / (4 * Skin.STRIDE)] | 0xFF000000);
		}
		return found;
	}

	/** The point everything on the body turns about when it is thrown: its trunk's middle. */
	public Vec3d heart() {
		return middle(trunk());
	}

	// ------------------------------------------------------------------ cutting

	/**
	 * Cuts every part the plane goes through in two (n·p = d in body space); what is cut keeps its place. The faces the
	 * cut opens are kept with the parts. Returns the parts on the side n points to.
	 */
	public List<Part> cut(float nx, float ny, float nz, float d) {
		List<Part> over = new ArrayList<>();
		for (Part part : new ArrayList<>(parts)) {
			if (part.loose || part.gone) continue;
			Part half = slice(part, nx, ny, nz, d);
			if (half != null) over.add(half);
		}
		return over;
	}

	/** Cuts one part along the plane: what lies over it, a part of its own now; the part itself if all of it does, null if none does. */
	@Nullable
	private Part slice(Part part, float nx, float ny, float nz, float d) {
		float reach = Math.abs(nx) * part.half.x + Math.abs(ny) * part.half.y + Math.abs(nz) * part.half.z;
		float side = part.middle.x * nx + part.middle.y * ny + part.middle.z * nz - d;
		if (side >= reach) return part;
		if (side <= -reach) return null;
		List<Skin> above = new ArrayList<>(), below = new ArrayList<>();
		List<float[]> edges = new ArrayList<>();
		for (Skin skin : part.skins) {
			Skin[] both = skin.cut(nx, ny, nz, d, skin.batch == 0 && !part.name.startsWith("item") ? edges : null);
			if (both[0].quads > 0) above.add(both[0]);
			if (both[1].quads > 0) below.add(both[1]);
		}
		if (above.isEmpty()) return null;
		if (below.isEmpty()) return part;
		Part half = new Part(part.name, part.parent);
		half.skins = above;
		half.joint.set(part.joint);
		half.turn.set(part.turn);
		half.shift.set(part.shift);
		half.scale = part.scale;
		half.tint = part.tint;
		half.white = part.white;
		half.cuts.addAll(split(part.cuts, nx, ny, nz, d, true));
		List<float[]> kept = split(part.cuts, nx, ny, nz, d, false);
		part.cuts.clear();
		part.cuts.addAll(kept);
		part.skins = below;
		for (float[] cap : Skin.caps(edges)) {
			half.cuts.add(cap);
			part.cuts.add(cap);
		}
		box(part);
		box(half);
		parts.add(half);
		return half;
	}

	/**
	 * Cuts the whole body into little blocks about this large, larger ones if there would be more than about most of
	 * them. They keep their places, and the names and joints of the limbs they come from, so that those still turn as
	 * one; what is held stays whole.
	 */
	public void dice(float size, int most) {
		float area = 0f;
		for (Part part : parts) {
			// Only the blocks on the outside have anything to show.
			if (!part.loose && !part.gone && !part.name.startsWith("item")) area += 8f * (part.half.x * part.half.y + part.half.y * part.half.z + part.half.z * part.half.x);
		}
		size = Math.max(size, (float) Math.sqrt(area / most));
		for (Part part : new ArrayList<>(parts)) {
			if (part.loose || part.gone || part.name.startsWith("item")) continue;
			float[] from = {part.middle.x - part.half.x, part.middle.y - part.half.y, part.middle.z - part.half.z};
			float[] edge = {part.half.x * 2f, part.half.y * 2f, part.half.z * 2f};
			List<Part> pieces = new ArrayList<>(List.of(part));
			for (int axis = 0; axis < 3; axis++) {
				int n = Math.max(1, Math.round(edge[axis] / size));
				for (int i = 1; i < n; i++) {
					for (Part piece : new ArrayList<>(pieces)) {
						Part half = slice(piece, axis == 0 ? 1f : 0f, axis == 1 ? 1f : 0f, axis == 2 ? 1f : 0f, from[axis] + edge[axis] * i / n);
						if (half != null && half != piece) pieces.add(half);
					}
				}
			}
		}
	}

	/** The parts of the earlier cuts' faces on one side of a new cut. */
	private static List<float[]> split(List<float[]> faces, float nx, float ny, float nz, float d, boolean above) {
		List<float[]> out = new ArrayList<>();
		float sign = above ? 1f : -1f;
		for (float[] face : faces) {
			int n = face.length / 3;
			float[] cut = new float[(n + 2) * 3];
			int count = 0;
			for (int i = 0; i < n; i++) {
				int a = i * 3, b = (i + 1) % n * 3;
				float da = (face[a] * nx + face[a + 1] * ny + face[a + 2] * nz - d) * sign;
				float db = (face[b] * nx + face[b + 1] * ny + face[b + 2] * nz - d) * sign;
				if (da >= 0f && count < n + 2) System.arraycopy(face, a, cut, count++ * 3, 3);
				if ((da > 0f && db < 0f || da < 0f && db > 0f) && count < n + 2) {
					float t = da / (da - db);
					for (int k = 0; k < 3; k++) cut[count * 3 + k] = face[a + k] + (face[b + k] - face[a + k]) * t;
					count++;
				}
			}
			if (count >= 3) out.add(java.util.Arrays.copyOf(cut, count * 3));
		}
		return out;
	}

	private static void box(Part part) {
		float[] box = Skin.emptyBox();
		for (Skin skin : part.skins) if (skin.batch == 0) skin.bounds(box, null);
		if (box[0] > box[3]) for (Skin skin : part.skins) skin.bounds(box, null);
		part.middle.set((box[0] + box[3]) * 0.5f, (box[1] + box[4]) * 0.5f, (box[2] + box[5]) * 0.5f);
		part.half.set(Math.max(0.01f, (box[3] - box[0]) * 0.5f), Math.max(0.01f, (box[4] - box[1]) * 0.5f), Math.max(0.01f, (box[5] - box[2]) * 0.5f));
	}

	// ------------------------------------------------------------------ loose parts

	/** Moves the loose parts on by dt seconds. */
	public void step(float dt) {
		ClientWorld world = V1zir.mc().world;
		if (world == null || dt <= 0f) return;
		int steps = Math.max(1, (int) Math.ceil(dt * 90f));
		float h = dt / steps;
		for (Part part : parts) {
			part.landed = 0f;
			if (!part.loose || part.gone) continue;
			part.age += dt;
			for (int i = 0; i < steps && !part.resting; i++) step(world, part, h);
		}
	}

	private final Vector3f axis = new Vector3f();
	private final Quaternionf by = new Quaternionf();

	private void step(ClientWorld world, Part p, float h) {
		p.vy -= GRAVITY * h;
		double drag = Math.exp(-0.35 * h);
		p.vx *= drag;
		p.vy *= drag;
		p.vz *= drag;
		float speed = p.spin.length();
		if (speed > 1e-3f) p.rotation.premul(by.rotationAxis(speed * h, p.spin.x / speed, p.spin.y / speed, p.spin.z / speed)).normalize();
		float size = p.scale * p.baseScale;
		double nx = p.x + p.vx * h, ny = p.y + p.vy * h, nz = p.z + p.vz * h;
		float side = Math.min(0.2f, Math.min(p.half.x, Math.min(p.half.y, p.half.z)) * size);
		if (Math.abs(p.vx) > 1e-3 && !Double.isNaN(top(world, nx + Math.copySign(side, p.vx), p.y, p.z))) {
			p.vx *= -0.35;
			p.spin.mul(0.7f);
			nx = p.x;
		}
		if (Math.abs(p.vz) > 1e-3 && !Double.isNaN(top(world, nx, p.y, nz + Math.copySign(side, p.vz)))) {
			p.vz *= -0.35;
			p.spin.mul(0.7f);
			nz = p.z;
		}
		// How far down its box reaches as it is turned now.
		float reach = reach(p) * size;
		if (p.vy <= 0.0) {
			double ground = top(world, nx, ny - reach, nz);
			if (Double.isNaN(ground)) ground = top(world, nx, ny - reach * 0.5, nz);
			if (!Double.isNaN(ground)) {
				ny = ground + reach;
				p.landed = Math.max(p.landed, (float) -p.vy);
				if (p.vy < -1.6) {
					p.vy *= -0.34;
					p.vx *= 0.72;
					p.vz *= 0.72;
					// Rolling the way it goes.
					p.spin.mul(0.55f).add((float) p.vz * 0.9f, 0f, (float) -p.vx * 0.9f);
				} else {
					p.vy = 0.0;
					double friction = Math.exp(-7.0 * h);
					p.vx *= friction;
					p.vz *= friction;
					p.spin.mul((float) Math.exp(-9.0 * h));
					boolean flat = settle(p, h);
					ny = ground + reach(p) * size;
					if (flat && p.vx * p.vx + p.vz * p.vz < 0.0025) p.resting = true;
				}
			}
		} else if (!Double.isNaN(top(world, nx, ny + side, nz))) {
			p.vy *= -0.2;
			ny = p.y;
		}
		p.x = nx;
		p.y = ny;
		p.z = nz;
	}

	/** How far below its middle a part reaches as it is turned. */
	private static float reach(Part p) {
		Quaternionf r = p.rotation;
		// The world's up in the part's axes: how much each edge of its box points up.
		float upX = 2f * (r.x * r.y + r.w * r.z);
		float upY = 1f - 2f * (r.x * r.x + r.z * r.z);
		float upZ = 2f * (r.y * r.z - r.w * r.x);
		return Math.abs(upX) * p.half.x + Math.abs(upY) * p.half.y + Math.abs(upZ) * p.half.z;
	}

	/** Tips a part lying on the ground over onto its nearest face; true once it lies flat. */
	private boolean settle(Part p, float h) {
		Quaternionf r = p.rotation;
		float upX = 2f * (r.x * r.y + r.w * r.z);
		float upY = 1f - 2f * (r.x * r.x + r.z * r.z);
		float upZ = 2f * (r.y * r.z - r.w * r.x);
		// A long part does not stay standing on its end: how flat it would lie counts too.
		float wx = Math.abs(upX) / (0.05f + p.half.x), wy = Math.abs(upY) / (0.05f + p.half.y), wz = Math.abs(upZ) / (0.05f + p.half.z);
		if (wx >= wy && wx >= wz) axis.set(Math.signum(upX), 0f, 0f);
		else if (wy >= wz) axis.set(0f, Math.signum(upY), 0f);
		else axis.set(0f, 0f, Math.signum(upZ));
		if (axis.lengthSquared() < 0.5f) axis.set(0f, 1f, 0f);
		r.transform(axis);
		// Turn that axis onto the world's up.
		float angle = (float) Math.acos(Math.clamp(axis.y, -1f, 1f));
		if (angle < 0.02f) return true;
		float ax = -axis.z, az = axis.x;
		float length = (float) Math.sqrt(ax * ax + az * az);
		if (length < 1e-4f) return true;
		float turn = Math.min(angle, h * (4f + 10f * angle));
		r.premul(by.rotationAxis(turn, ax / length, 0f, az / length)).normalize();
		return false;
	}

	/** The top of the block's collision box at the point, or NaN where there is none. */
	private double top(ClientWorld world, double px, double py, double pz) {
		return Ground.top(world, at, px, py, pz);
	}

	// ------------------------------------------------------------------ drawing

	/** Queues the body with the world's entities; (cx, cy, cz) is the camera. */
	public void submit(MatrixStack matrices, OrderedRenderCommandQueue queue, double cx, double cy, double cz) {
		for (Part part : parts) {
			if (part.gone || part.scale <= 0.002f) continue;
			Matrix4f m = place(part, cx, cy, cz);
			Vector3f p = m.transformPosition(part.middle, new Vector3f());
			if (part.loose) {
				// A piece that comes flying at the viewer shrinks away instead of filling the screen.
				float near = Math.clamp((p.length() - 0.55f) / 0.9f, 0f, 1f);
				if (near <= 0.01f) continue;
				if (near < 1f) m.translate(part.middle).scale(near * (2f - near)).translate(-part.middle.x, -part.middle.y, -part.middle.z);
			}
			int light = Ground.light(cx + p.x, cy + p.y + 0.1, cz + p.z, glow);
			int overlay = OverlayTexture.packUv(OverlayTexture.getU(Math.clamp(Math.max(white, part.white), 0f, 1f)), OverlayTexture.getV(hurt));
			int color = part.tint == -1 ? tint : tint == -1 ? part.tint : Skin.multiply(tint, part.tint);
			for (Skin skin : part.skins) skin.submit(matrices, queue, m, light, overlay, color);
		}
	}

	/** The faces the cuts opened, alight (heat from 1, white hot, to 0, gone out); drawn with the effects of the world. */
	void embers(float heat, int color, int second) {
		if (heat <= 0.01f) return;
		int rim = ColorUtil.lerp(color, 0xFFFFFFFF, 0.25f * heat), core = ColorUtil.lerp(second, 0xFFFFFFFF, 0.35f + 0.6f * heat);
		int dark = ColorUtil.darken(color, 0.72f * (1f - heat));
		Vector3f p = new Vector3f(), q = new Vector3f(), c = new Vector3f();
		for (Part part : parts) {
			if (part.gone || part.scale <= 0.01f || part.cuts.isEmpty()) continue;
			Matrix4f m = place(part, x, y, z);
			for (float[] face : part.cuts) {
				int n = face.length / 3;
				c.set(0f);
				for (int i = 0; i < n; i++) c.add(face[i * 3], face[i * 3 + 1], face[i * 3 + 2]);
				m.transformPosition(c.div(n));
				for (int i = 0; i < n; i++) {
					int a = i * 3, b = (i + 1) % n * 3;
					m.transformPosition(p.set(face[a], face[a + 1], face[a + 2]));
					m.transformPosition(q.set(face[b], face[b + 1], face[b + 2]));
					ember(WorldEffectRenderer.translucent(), c, p, q, ColorUtil.lerp(dark, core, heat), ColorUtil.lerp(dark, rim, heat));
					ember(WorldEffectRenderer.glow(), c, p, q, ColorUtil.fade(core, 0.6f * heat), ColorUtil.fade(rim, 0.8f * heat));
				}
			}
		}
	}

	private void ember(WorldEffectRenderer.Mesh mesh, Vector3f c, Vector3f p, Vector3f q, int core, int rim) {
		mesh.vertex(x + c.x, y + c.y, z + c.z, 3f, 0f, core);
		mesh.vertex(x + p.x, y + p.y, z + p.z, 3f, 0f, rim);
		mesh.vertex(x + q.x, y + q.y, z + q.z, 3f, 0f, rim);
		mesh.vertex(x + c.x, y + c.y, z + c.z, 3f, 0f, core);
	}

	// ------------------------------------------------------------------ taking the body

	private static boolean limb(String name) {
		for (String word : name.split("_")) {
			switch (word) {
				case "head", "arm", "arms", "leg", "legs", "wing", "wings", "tail" -> {
					return true;
				}
				default -> {
				}
			}
		}
		return false;
	}

	private static final class Group {
		final String name;
		@Nullable
		final Group parent;
		final Vector3f joint = new Vector3f();
		final Map<Key, Skin.Builder> skins = new LinkedHashMap<>();
		/** Around its model's own boxes, without what is worn or held. */
		final float[] box = Skin.emptyBox();

		Group(String name, @Nullable Group parent) {
			this.name = name;
			this.parent = parent;
		}
	}

	private record Key(RenderLayer layer, int batch, int light) {
	}

	/** Geometry whose limb is not known when it is drawn: it goes to the nearest one. */
	private record Stray(Map<Key, Skin.Builder> skins, @Nullable String side, boolean item) {
	}

	/** Stands in for the game's queue while the entity's renderer runs, and keeps what it would draw, limb by limb. */
	private static final class Collector {
		private final Map<String, Group> groups = new LinkedHashMap<>();
		private final List<Stray> strays = new ArrayList<>();
		private final Map<Integer, Queue> queues = new HashMap<>();
		private final int worldLight;
		private final Matrix4f toBody;
		private boolean first = true;

		Collector(int worldLight, Matrix4f toBody) {
			this.worldLight = worldLight;
			this.toBody = toBody;
		}

		Queue queue(int batch) {
			return queues.computeIfAbsent(batch, b -> new Queue(this, b));
		}

		/** Layers of textured quads: the bodies', and the glint over them. */
		static boolean usable(RenderLayer layer) {
			return layer != null && !layer.isOutline() && layer.getDrawMode() == com.mojang.blaze3d.vertex.VertexFormat.DrawMode.QUADS
				&& (layer.getVertexFormat() == net.minecraft.client.render.VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL
				|| layer.getVertexFormat() == net.minecraft.client.render.VertexFormats.POSITION_TEXTURE);
		}

		Skin.Builder builder(Map<Key, Skin.Builder> into, RenderLayer drawn, int batch, int light) {
			RenderLayer layer = Texels.flashing(drawn);
			// Glowing parts (eyes) keep their light; the rest takes the light of where the body is.
			int own = light == worldLight ? -1 : light;
			return into.computeIfAbsent(new Key(layer, batch, own), k -> new Skin.Builder(layer, batch, own));
		}

		Group group(String name, @Nullable Group parent, MatrixStack matrices) {
			return groups.computeIfAbsent(name, n -> {
				Group group = new Group(n, parent);
				matrices.peek().getPositionMatrix().transformPosition(0f, 0f, 0f, group.joint);
				return group;
			});
		}

		<S> void model(Model<? super S> model, S state, MatrixStack matrices, RenderLayer layer, int batch, int light, int tint, @Nullable Sprite sprite) {
			if (!usable(layer)) return;
			model.setAngles(state);
			matrices.push();
			ModelPart at = model.getRootPart();
			String name = "body";
			boolean shown = at.visible;
			at.applyTransform(matrices);
			while (shown && at.cuboids.isEmpty() && at.children.size() == 1) {
				Map.Entry<String, ModelPart> only = at.children.entrySet().iterator().next();
				name = only.getKey();
				at = only.getValue();
				shown = at.visible;
				at.applyTransform(matrices);
			}
			if (shown) {
				boolean body = first;
				first = false;
				if (!at.cuboids.isEmpty() && !at.hidden) cuboids(at, group(name, null, matrices), matrices, layer, batch, light, tint, sprite, body);
				for (Map.Entry<String, ModelPart> child : at.children.entrySet()) {
					limbs(child.getKey(), child.getValue(), null, matrices, layer, batch, light, tint, sprite, body);
				}
			}
			matrices.pop();
		}

		private void limbs(String name, ModelPart part, @Nullable Group parent, MatrixStack matrices, RenderLayer layer, int batch, int light, int tint,
						   @Nullable Sprite sprite, boolean body) {
			if (!part.visible) return;
			matrices.push();
			part.applyTransform(matrices);
			// A limb within another part (a head on a neck) is one of its own, but not a detail of the same limb.
			Group group = parent == null || limb(name) && !limb(parent.name) ? group(name, parent, matrices) : parent;
			if (!part.hidden) cuboids(part, group, matrices, layer, batch, light, tint, sprite, body);
			for (Map.Entry<String, ModelPart> child : part.children.entrySet()) {
				limbs(child.getKey(), child.getValue(), group, matrices, layer, batch, light, tint, sprite, body);
			}
			matrices.pop();
		}

		private void cuboids(ModelPart part, Group group, MatrixStack matrices, RenderLayer layer, int batch, int light, int tint,
							 @Nullable Sprite sprite, boolean body) {
			if (part.cuboids.isEmpty()) return;
			VertexConsumer out = builder(group.skins, layer, batch, light);
			if (sprite != null) out = sprite.getTextureSpecificVertexConsumer(out);
			for (ModelPart.Cuboid cuboid : part.cuboids) {
				cuboid.renderCuboid(matrices.peek(), out, light, OverlayTexture.DEFAULT_UV, tint);
				if (!body) continue;
				Vector3f p = new Vector3f();
				Matrix4f m = matrices.peek().getPositionMatrix();
				for (int c = 0; c < 8; c++) {
					m.transformPosition(((c & 1) == 0 ? cuboid.minX : cuboid.maxX) / 16f, ((c & 2) == 0 ? cuboid.minY : cuboid.maxY) / 16f,
						((c & 4) == 0 ? cuboid.minZ : cuboid.maxZ) / 16f, p);
					widen(group.box, p);
				}
			}
		}

		private static void widen(float[] box, Vector3f p) {
			box[0] = Math.min(box[0], p.x);
			box[1] = Math.min(box[1], p.y);
			box[2] = Math.min(box[2], p.z);
			box[3] = Math.max(box[3], p.x);
			box[4] = Math.max(box[4], p.y);
			box[5] = Math.max(box[5], p.z);
		}

		/** A character of the mod's in the player's place: its bones by limb. */
		void character(Characters.Draw draw, MatrixStack matrices, RenderLayer layer, int batch) {
			BedrockModel model = draw.model();
			Map<String, BedrockModel.Bone> bones = new HashMap<>();
			for (BedrockModel.Bone bone : model.bones) bones.put(bone.name(), bone);
			Matrix4f transform = new Matrix4f(matrices.peek().getPositionMatrix()).mul(draw.place());
			for (int i = 0; i < model.bones.size(); i++) {
				BedrockModel.Bone bone = model.bones.get(i);
				if (bone.cubes().isEmpty()) continue;
				BedrockModel.Bone at = bone;
				while (at != null && !limb(at.name())) at = bones.get(at.parent());
				String name = at == null ? "body" : at.name();
				BedrockModel.Bone hinge = at == null ? bone : at;
				Group group = groups.computeIfAbsent(name, n -> {
					Group g = new Group(n, null);
					float[] pivot = hinge.pivot();
					new Matrix4f(transform).mul(draw.pose()[model.bones.indexOf(hinge)]).transformPosition(-pivot[0] / 16f, pivot[1] / 16f, pivot[2] / 16f, g.joint);
					return g;
				});
				Skin.Builder out = builder(group.skins, layer, batch, draw.light());
				ModelDraw.emit(model, draw.pose(), transform, out, draw.light(), OverlayTexture.DEFAULT_UV, draw.color(), b -> b == bone, 0, 1);
			}
			first = false;
		}

		void stray(Stray stray) {
			strays.add(stray);
		}

		void build(Puppet puppet) {
			Map<Group, Part> made = new HashMap<>();
			for (Group group : groups.values()) part(group, puppet, made);
			for (Stray stray : strays) {
				List<Skin> skins = new ArrayList<>();
				float[] box = Skin.emptyBox();
				for (Skin.Builder builder : stray.skins.values()) {
					if (builder.isEmpty()) continue;
					Skin skin = builder.build().through(toBody);
					skins.add(skin);
					skin.bounds(box, null);
				}
				if (skins.isEmpty() || puppet.parts.isEmpty()) continue;
				Vector3f middle = new Vector3f((box[0] + box[3]) * 0.5f, (box[1] + box[4]) * 0.5f, (box[2] + box[5]) * 0.5f);
				Part nearest = nearest(puppet, middle, stray.side);
				if (stray.item) {
					// In a hand it hangs on the arm, and can fall out of it.
					Part item = new Part("item_" + nearest.name, nearest);
					item.skins = skins;
					item.joint.set(nearest.joint);
					item.middle.set(middle);
					item.half.set((box[3] - box[0]) * 0.5f, (box[4] - box[1]) * 0.5f, (box[5] - box[2]) * 0.5f).max(new Vector3f(0.02f));
					puppet.parts.add(item);
				} else {
					nearest.skins.addAll(skins);
				}
			}
		}

		@Nullable
		private Part part(@Nullable Group group, Puppet puppet, Map<Group, Part> made) {
			if (group == null) return null;
			if (made.containsKey(group)) return made.get(group);
			Part parent = part(group.parent, puppet, made);
			List<Skin> skins = new ArrayList<>();
			for (Skin.Builder builder : group.skins.values()) if (!builder.isEmpty()) skins.add(builder.build().through(toBody));
			if (skins.isEmpty()) {
				made.put(group, parent);
				return parent;
			}
			Part part = new Part(group.name, parent);
			part.skins = skins;
			toBody.transformPosition(group.joint, part.joint);
			if (group.box[0] <= group.box[3]) {
				float[] box = Skin.emptyBox();
				Vector3f p = new Vector3f();
				for (int c = 0; c < 8; c++) {
					toBody.transformPosition((c & 1) == 0 ? group.box[0] : group.box[3], (c & 2) == 0 ? group.box[1] : group.box[4],
						(c & 4) == 0 ? group.box[2] : group.box[5], p);
					widen(box, p);
				}
				// The box in the world's axes is loose around a body that faces between them; its skins' is not.
				float[] tight = Skin.emptyBox();
				skins.getFirst().bounds(tight, null);
				for (int i = 0; i < 6; i++) box[i] = i < 3 ? Math.max(box[i], tight[i]) : Math.min(box[i], tight[i]);
				part.middle.set((box[0] + box[3]) * 0.5f, (box[1] + box[4]) * 0.5f, (box[2] + box[5]) * 0.5f);
				part.half.set((box[3] - box[0]) * 0.5f, (box[4] - box[1]) * 0.5f, (box[5] - box[2]) * 0.5f).max(new Vector3f(0.02f));
			} else {
				box(part);
			}
			made.put(group, part);
			puppet.parts.add(part);
			return part;
		}

		private static Part nearest(Puppet puppet, Vector3f p, @Nullable String side) {
			Part best = null;
			float least = Float.MAX_VALUE;
			for (Part part : puppet.parts) {
				if (part.name.startsWith("item")) continue;
				if (side != null && part.name.equals(side)) return part;
				float dx = Math.max(0f, Math.abs(p.x - part.middle.x) - part.half.x);
				float dy = Math.max(0f, Math.abs(p.y - part.middle.y) - part.half.y);
				float dz = Math.max(0f, Math.abs(p.z - part.middle.z) - part.half.z);
				float d = dx * dx + dy * dy + dz * dz;
				if (d < least) {
					least = d;
					best = part;
				}
			}
			return best;
		}
	}

	/** One batch of the stand-in queue. */
	private record Queue(Collector to, int batch) implements OrderedRenderCommandQueue {
		@Override
		public RenderCommandQueue getBatchingQueue(int order) {
			return to.queue(order);
		}

		@Override
		public <S> void submitModel(Model<? super S> model, S state, MatrixStack matrices, RenderLayer layer, int light, int overlay, int tint, Sprite sprite,
									int outline, ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
			to.model(model, state, matrices, layer, batch, light, tint, sprite);
		}

		@Override
		public void submitModelPart(ModelPart part, MatrixStack matrices, RenderLayer layer, int light, int overlay, Sprite sprite, boolean sheeted, boolean glint,
									int tint, ModelCommandRenderer.CrumblingOverlayCommand crumbling, int outline) {
			if (!Collector.usable(layer)) return;
			Map<Key, Skin.Builder> skins = new LinkedHashMap<>();
			VertexConsumer out = to.builder(skins, layer, batch, light);
			part.render(matrices, sprite != null ? sprite.getTextureSpecificVertexConsumer(out) : out, light, OverlayTexture.DEFAULT_UV, tint);
			if (glint) part.render(matrices, to.builder(skins, sheeted ? RenderLayers.glint() : RenderLayers.entityGlint(), batch + 1, light), light, OverlayTexture.DEFAULT_UV, tint);
			to.stray(new Stray(skins, null, false));
		}

		@Override
		public void submitItem(MatrixStack matrices, ItemDisplayContext context, int light, int overlay, int outline, int[] tints, List<BakedQuad> quads,
							   RenderLayer layer, ItemRenderState.Glint glint) {
			if (!Collector.usable(layer)) return;
			Map<Key, Skin.Builder> skins = new LinkedHashMap<>();
			quads(matrices.peek(), to.builder(skins, layer, batch, light), quads, tints, light);
			if (glint != ItemRenderState.Glint.NONE) quads(matrices.peek(), to.builder(skins, RenderLayers.glint(), batch + 1, light), quads, tints, light);
			String side = context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND ? "right_arm" : context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND ? "left_arm"
				: context == ItemDisplayContext.HEAD ? "head" : null;
			to.stray(new Stray(skins, side, context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND));
		}

		private static void quads(MatrixStack.Entry entry, VertexConsumer out, List<BakedQuad> quads, int[] tints, int light) {
			for (BakedQuad quad : quads) {
				int index = quad.tintIndex();
				int c = quad.hasTint() && index >= 0 && index < tints.length ? tints[index] : -1;
				out.quad(entry, quad, (c >> 16 & 0xFF) / 255f, (c >> 8 & 0xFF) / 255f, (c & 0xFF) / 255f, (c >>> 24) / 255f, light, OverlayTexture.DEFAULT_UV);
			}
		}

		@Override
		public void submitCustom(MatrixStack matrices, RenderLayer layer, Custom custom) {
			if (!Collector.usable(layer)) return;
			if (custom instanceof Characters.Draw character) {
				to.character(character, matrices, layer, batch);
				return;
			}
			Map<Key, Skin.Builder> skins = new LinkedHashMap<>();
			custom.render(matrices.peek(), to.builder(skins, layer, batch, to.worldLight));
			to.stray(new Stray(skins, null, false));
		}

		@Override
		public void submitBlock(MatrixStack matrices, BlockState state, int light, int overlay, int outline) {
			Map<Key, Skin.Builder> skins = new LinkedHashMap<>();
			V1zir.mc().getBlockRenderManager().renderBlockAsEntity(state, matrices, layer -> Collector.usable(layer) ? to.builder(skins, layer, batch, light)
				: new Skin.Builder(layer, batch, light), light, OverlayTexture.DEFAULT_UV);
			to.stray(new Stray(skins, null, false));
		}

		@Override
		public void submitBlockStateModel(MatrixStack matrices, RenderLayer layer, BlockStateModel model, float red, float green, float blue, int light, int overlay,
										  int outline) {
			if (!Collector.usable(layer)) return;
			Map<Key, Skin.Builder> skins = new LinkedHashMap<>();
			BlockModelRenderer.render(matrices.peek(), to.builder(skins, layer, batch, light), model, red, green, blue, light, OverlayTexture.DEFAULT_UV);
			to.stray(new Stray(skins, null, false));
		}

		@Override
		public void submitShadowPieces(MatrixStack matrices, float radius, List<EntityRenderState.ShadowPiece> pieces) {
		}

		@Override
		public void submitLabel(MatrixStack matrices, Vec3d pos, int y, Text label, boolean notSneaking, int light, double distance, CameraRenderState camera) {
		}

		@Override
		public void submitText(MatrixStack matrices, float x, float y, OrderedText text, boolean shadow, TextRenderer.TextLayerType type, int light, int color,
							   int background, int outline) {
		}

		@Override
		public void submitFire(MatrixStack matrices, EntityRenderState state, Quaternionf rotation) {
		}

		@Override
		public void submitLeash(MatrixStack matrices, EntityRenderState.LeashData leash) {
		}

		@Override
		public void submitMovingBlock(MatrixStack matrices, MovingBlockRenderState state) {
		}

		@Override
		public void submitCustom(LayeredCustom custom) {
		}
	}

	/** A random number from -1 to 1. */
	static float spread() {
		return ThreadLocalRandom.current().nextFloat() * 2f - 1f;
	}
}
