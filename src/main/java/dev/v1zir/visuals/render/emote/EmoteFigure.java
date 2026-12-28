package dev.v1zir.visuals.render.emote;

import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;
import org.joml.Vector3f;

/**
 * A little figure doing an emote, drawn flat with round strokes: a head, a body and four limbs, posed by the emote's
 * own keyframes as the player's model is. The emote wheel's symbols, so each shows what it does, and can do it.
 * Render thread only.
 */
public final class EmoteFigure {
	private static final float DEG = (float) (Math.PI / 180.0);
	/** Lengths in the model's pixels (y down from the shoulders): from the top of the head to the feet, and its middle. */
	private static final float TALL = 32f;
	private static final float MIDDLE = 8f;
	/** The hips, which the whole figure leans and turns about. */
	private static final float HIPS = 12.1f;
	/** Pixels of the model to a block (it is drawn at 15/16 of its size). */
	private static final float BLOCK = 17.07f;
	private static final float HEAD = 3.75f;
	private static final float ARM = 3.2f;
	private static final float LEG = 3.4f;

	private final EmotePose pose = new EmotePose();
	private final Vector3f a = new Vector3f();
	private final Vector3f b = new Vector3f();
	/** Where the trunk and the head show, as they were drawn last. */
	private float trunkX;
	private float trunkY;
	private float trunkHalf;
	private float headX;
	private float headY;

	/**
	 * Draws it with its middle at (cx, cy), height high, seconds into the emote and turned turn degrees to its left. The
	 * strokes overlap, so the colour should be opaque; edge is the line that parts an arm from the body behind it.
	 */
	public void draw(DrawContext ctx, Emote emote, float seconds, float cx, float cy, float height, float turn, int color, int edge) {
		pose.show(emote, emote.wrap(seconds));
		float s = height / TALL;
		float view = turn * DEG;
		// The body: a rounded slab as wide as it shows from here.
		place(Emote.BODY, 0f, 0f, 0f, 0f, 3.2f, view, a);
		place(Emote.BODY, 0f, 0f, 0f, 0f, 8.4f, view, b);
		float ax = a.x;
		float ay = a.y;
		float bx = b.x;
		float by = b.y;
		place(Emote.BODY, 0f, 0f, 0f, 1f, 3.2f, view, b);
		float wide = Math.max(4.4f, Math.abs(b.x - ax) * 7.4f + Math.abs(b.z - a.z) * 4.4f);
		slab(ctx, cx + ax * s, cy + (ay - MIDDLE) * s, cx + bx * s, cy + (by - MIDDLE) * s, wide * s, 2.6f * s, 3.2f * s, color);
		trunkX = (ax + bx) / 2f;
		trunkY = (ay + by) / 2f;
		trunkHalf = wide / 2f;
		limb(ctx, Emote.RIGHT_LEG, -1.9f, 12f, -0.15f, 0.8f, 10.3f, LEG, cx, cy, s, view, color, 0);
		limb(ctx, Emote.LEFT_LEG, 1.9f, 12f, 0.15f, 0.8f, 10.3f, LEG, cx, cy, s, view, color, 0);
		place(Emote.HEAD, 0f, 0f, 0f, 0f, -4.7f, view, a);
		Render2D.circle(ctx, cx + a.x * s, cy + (a.y - MIDDLE) * s, HEAD * s, color);
		headX = a.x;
		headY = a.y;
		limb(ctx, Emote.RIGHT_ARM, -5f, 2f, -1f, -0.4f, 8.4f, ARM, cx, cy, s, view, color, edge);
		limb(ctx, Emote.LEFT_ARM, 5f, 2f, 1f, -0.4f, 8.4f, ARM, cx, cy, s, view, color, edge);
	}

	private void limb(DrawContext ctx, int bone, float px, float py, float x, float from, float to, float width, float cx, float cy, float s,
					  float view, int color, int edge) {
		place(bone, px, py, 0f, x, from, view, a);
		place(bone, px, py, 0f, x, to, view, b);
		float ax = cx + a.x * s;
		float ay = cy + (a.y - MIDDLE) * s;
		float bx = cx + b.x * s;
		float by = cy + (b.y - MIDDLE) * s;
		float w = width * s;
		if (edge >>> 24 != 0) {
			// Reaching in front of the body or the head: a fine line round it, or it would be lost on them.
			float front = Math.min(1f, (a.z - b.z) / 4f) * Math.max(covers(b.x, b.y), covers((a.x + b.x) / 2f, (a.y + b.y) / 2f));
			if (front > 0.05f) slab(ctx, ax, ay, bx, by, w + 2.2f * s, w / 2f + 1.1f * s, w / 2f + 1.1f * s, ColorUtil.fade(edge, front));
		}
		slab(ctx, ax, ay, bx, by, w, w / 2f, w / 2f, color);
	}

	/** How much a point of an arm lies on the trunk or the head: 1 on them, 0 from a little beside them. */
	private float covers(float x, float y) {
		float trunk = Math.max(Math.abs(x - trunkX) - trunkHalf, Math.abs(y - trunkY) - 5.8f);
		float head = (float) Math.sqrt((x - headX) * (x - headX) + (y - headY) * (y - headY)) - HEAD;
		return 1f - Math.max(0f, Math.min(1f, (Math.min(trunk, head) - 0.4f) / 1.4f));
	}

	/** A stroke from a to b, reaching past both by past, its corners rounded. */
	private static void slab(DrawContext ctx, float ax, float ay, float bx, float by, float width, float radius, float past, int color) {
		float dx = bx - ax;
		float dy = by - ay;
		float length = (float) Math.sqrt(dx * dx + dy * dy);
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(ax, ay);
		if (length > 1e-3f) m.rotate((float) Math.atan2(dy, dx));
		Render2D.round(ctx, -past, -width / 2f, length + 2f * past, width, radius, color);
		m.popMatrix();
	}

	/**
	 * Where a point of a part (x beside its middle line, along it by down) is, the part's joint at (px, py, pz): turned by
	 * the emote's angles, then with the whole figure, then as it is looked at. Out: x to the right, y down, z away.
	 */
	private void place(int bone, float px, float py, float pz, float x, float down, float view, Vector3f out) {
		out.set(x, down, 0f);
		int o = bone * 3;
		if (pose.rotated[bone]) {
			out.rotateX(pose.rotation[o] * DEG).rotateY(pose.rotation[o + 1] * DEG).rotateZ(pose.rotation[o + 2] * DEG);
		}
		out.add(px, py, pz);
		if (pose.shifted[bone]) out.add(pose.shift[o], -pose.shift[o + 1], pose.shift[o + 2]);
		o = Emote.ROOT * 3;
		out.y -= HIPS;
		if (pose.rotated[Emote.ROOT]) {
			out.rotateX(pose.rotation[o] * DEG).rotateZ(pose.rotation[o + 2] * DEG).rotateY(-pose.rotation[o + 1] * DEG);
		}
		out.y += HIPS;
		if (pose.shifted[Emote.ROOT]) out.add(-pose.shift[o] * BLOCK, -pose.shift[o + 1] * BLOCK, pose.shift[o + 2] * BLOCK);
		out.rotateY(view);
	}
}
