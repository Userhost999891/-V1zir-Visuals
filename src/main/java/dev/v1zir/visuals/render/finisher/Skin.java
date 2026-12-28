package dev.v1zir.visuals.render.finisher;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A piece of a body's surface on one render layer: textured quads with their colours and normals, kept so that they
 * can be drawn wherever the piece goes, turned into another space and cut in two by a plane. What it holds never
 * changes once it is made.
 */
public final class Skin {
	/** Floats per vertex: position, texture coordinate, normal. */
	static final int STRIDE = 8;
	private static final float EPS = 1.0e-5f;

	public final RenderLayer layer;
	/** The queue's batch it is drawn in: the glint of enchanted armour has to follow the armour. */
	final int batch;
	/** The light it is always drawn with (glowing eyes), or -1 for the light where it is. */
	final int light;
	final float[] v;
	final int[] colors;
	final int quads;

	Skin(RenderLayer layer, int batch, int light, float[] v, int[] colors, int quads) {
		this.layer = layer;
		this.batch = batch;
		this.light = light;
		this.v = v;
		this.colors = colors;
		this.quads = quads;
	}

	/** The same surface in another space: every point through m. */
	Skin through(Matrix4f m) {
		float[] out = new float[quads * 4 * STRIDE];
		Matrix3f normals = m.normal(new Matrix3f());
		Vector3f p = new Vector3f();
		for (int i = 0; i < quads * 4; i++) {
			int o = i * STRIDE;
			m.transformPosition(v[o], v[o + 1], v[o + 2], p);
			out[o] = p.x;
			out[o + 1] = p.y;
			out[o + 2] = p.z;
			out[o + 3] = v[o + 3];
			out[o + 4] = v[o + 4];
			normals.transform(v[o + 5], v[o + 6], v[o + 7], p);
			float length = p.length();
			if (length > 1e-6f) p.div(length);
			out[o + 5] = p.x;
			out[o + 6] = p.y;
			out[o + 7] = p.z;
		}
		return new Skin(layer, batch, light, out, colors, quads);
	}

	/** One of the vertices' numbers (k) at a point inside the quad at q, a and b (0 to 1) along its sides. */
	float mid(int q, int k, float a, float b) {
		float near = v[q + k] + (v[q + STRIDE + k] - v[q + k]) * a, far = v[q + 3 * STRIDE + k] + (v[q + 2 * STRIDE + k] - v[q + 3 * STRIDE + k]) * a;
		return near + (far - near) * b;
	}

	/** Widens box (min x, y, z, max x, y, z) to hold the surface as m places it. */
	void bounds(float[] box, Matrix4f m) {
		Vector3f p = new Vector3f();
		for (int i = 0; i < quads * 4; i++) {
			int o = i * STRIDE;
			if (m != null) m.transformPosition(v[o], v[o + 1], v[o + 2], p);
			else p.set(v[o], v[o + 1], v[o + 2]);
			box[0] = Math.min(box[0], p.x);
			box[1] = Math.min(box[1], p.y);
			box[2] = Math.min(box[2], p.z);
			box[3] = Math.max(box[3], p.x);
			box[4] = Math.max(box[4], p.y);
			box[5] = Math.max(box[5], p.z);
		}
	}

	static float[] emptyBox() {
		return new float[]{Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
	}

	/** Queues the surface with the game's entities: m places it relative to the camera; light and overlay as the game packs them. */
	void submit(MatrixStack matrices, OrderedRenderCommandQueue queue, Matrix4f m, int light, int overlay, int tint) {
		if (quads == 0) return;
		queue.getBatchingQueue(batch).submitCustom(matrices, layer, new Draw(this, new Matrix4f(m), this.light >= 0 ? this.light : light, overlay, tint));
	}

	private record Draw(Skin skin, Matrix4f place, int light, int overlay, int tint) implements OrderedRenderCommandQueue.Custom {
		@Override
		public void render(MatrixStack.Entry entry, VertexConsumer out) {
			Matrix4f m = new Matrix4f(entry.getPositionMatrix()).mul(place);
			if (Math.abs(m.determinant()) < 1.0e-14f) return;
			Matrix3f normals = m.normal(new Matrix3f());
			Vector3f p = new Vector3f();
			Vector3f n = new Vector3f();
			float[] v = skin.v;
			int i = 0;
			for (int q = 0; q < skin.quads; q++) {
				int color = tint == -1 ? skin.colors[q] : multiply(skin.colors[q], tint);
				for (int c = 0; c < 4; c++, i += STRIDE) {
					m.transformPosition(v[i], v[i + 1], v[i + 2], p);
					normals.transform(v[i + 5], v[i + 6], v[i + 7], n);
					float length = n.length();
					if (length > 1e-6f) n.div(length);
					out.vertex(p.x, p.y, p.z, color, v[i + 3], v[i + 4], overlay, light, n.x, n.y, n.z);
				}
			}
		}
	}

	static int multiply(int a, int b) {
		int alpha = (a >>> 24) * (b >>> 24) / 255;
		int r = (a >> 16 & 0xFF) * (b >> 16 & 0xFF) / 255;
		int g = (a >> 8 & 0xFF) * (b >> 8 & 0xFF) / 255;
		int bl = (a & 0xFF) * (b & 0xFF) / 255;
		return alpha << 24 | r << 16 | g << 8 | bl;
	}

	/**
	 * Cuts the surface along the plane n·p = d: what lies on the side n points to, and the rest. The edges the cut
	 * leaves (two points each, x, y, z) are added to edges, unless it is null.
	 */
	Skin[] cut(float nx, float ny, float nz, float d, List<float[]> edges) {
		Builder above = new Builder(layer, batch, light);
		Builder below = new Builder(layer, batch, light);
		float[] poly = new float[6 * STRIDE];
		float[] side = new float[4];
		for (int q = 0; q < quads; q++) {
			int o = q * 4 * STRIDE;
			boolean over = false, under = false;
			for (int c = 0; c < 4; c++) {
				int p = o + c * STRIDE;
				side[c] = v[p] * nx + v[p + 1] * ny + v[p + 2] * nz - d;
				over |= side[c] > EPS;
				under |= side[c] < -EPS;
			}
			if (!under) {
				above.polygon(v, o, 4, colors[q]);
				continue;
			}
			if (!over) {
				below.polygon(v, o, 4, colors[q]);
				continue;
			}
			above.polygon(poly, 0, clip(o, side, 1f, poly), colors[q]);
			int n = clip(o, side, -1f, poly);
			below.polygon(poly, 0, n, colors[q]);
			if (edges != null) {
				// The points on the plane: the edge the cut opened in this quad.
				float[] edge = new float[6];
				int found = 0;
				for (int c = 0; c < n && found < 2; c++) {
					int p = c * STRIDE;
					if (Math.abs(poly[p] * nx + poly[p + 1] * ny + poly[p + 2] * nz - d) > 1.0e-4f) continue;
					System.arraycopy(poly, p, edge, found * 3, 3);
					found++;
				}
				if (found == 2) edges.add(edge);
			}
		}
		return new Skin[]{above.build(), below.build()};
	}

	/** The part of the quad at o on one side of the plane (sign 1 over it, -1 under), written to out; its corners. */
	private int clip(int o, float[] side, float sign, float[] out) {
		int n = 0;
		for (int c = 0; c < 4; c++) {
			int next = (c + 1) % 4;
			float a = side[c] * sign, b = side[next] * sign;
			if (a >= 0f) System.arraycopy(v, o + c * STRIDE, out, n++ * STRIDE, STRIDE);
			if (a > 0f && b < 0f || a < 0f && b > 0f) {
				float t = a / (a - b);
				int p = o + c * STRIDE, r = o + next * STRIDE, w = n++ * STRIDE;
				for (int k = 0; k < STRIDE; k++) out[w + k] = v[p + k] + (v[r + k] - v[p + k]) * t;
			}
		}
		return n;
	}

	/** Collects quads: as a vertex consumer from what draws a body, or whole polygons from a cut. */
	static final class Builder implements VertexConsumer {
		private final RenderLayer layer;
		private final int batch;
		private final int light;
		private float[] v = new float[4 * STRIDE * 32];
		private int[] colors = new int[32];
		private int vertices;
		private int color = -1;

		Builder(RenderLayer layer, int batch, int light) {
			this.layer = layer;
			this.batch = batch;
			this.light = light;
		}

		boolean isEmpty() {
			return vertices < 4;
		}

		Skin build() {
			int quads = vertices / 4;
			return new Skin(layer, batch, light, Arrays.copyOf(v, quads * 4 * STRIDE), Arrays.copyOf(colors, quads), quads);
		}

		/** A flat polygon of n corners as quads, the last corner repeated where one is left with three. */
		void polygon(float[] from, int o, int n, int argb) {
			for (int first = 1; first + 1 < n; first += 2) {
				corner(from, o, argb);
				corner(from, o + first * STRIDE, argb);
				corner(from, o + (first + 1) * STRIDE, argb);
				corner(from, o + Math.min(first + 2, n - 1) * STRIDE, argb);
			}
		}

		private void corner(float[] from, int o, int argb) {
			room();
			System.arraycopy(from, o, v, vertices * STRIDE, STRIDE);
			colors[vertices / 4] = argb;
			vertices++;
		}

		private void room() {
			if ((vertices + 1) * STRIDE <= v.length) return;
			v = Arrays.copyOf(v, v.length * 2);
			colors = Arrays.copyOf(colors, colors.length * 2);
		}

		@Override
		public void vertex(float x, float y, float z, int argb, float u, float w, int overlay, int light, float nx, float ny, float nz) {
			room();
			int o = vertices * STRIDE;
			v[o] = x;
			v[o + 1] = y;
			v[o + 2] = z;
			v[o + 3] = u;
			v[o + 4] = w;
			v[o + 5] = nx;
			v[o + 6] = ny;
			v[o + 7] = nz;
			colors[vertices / 4] = argb;
			vertices++;
		}

		@Override
		public VertexConsumer vertex(float x, float y, float z) {
			room();
			int o = vertices * STRIDE;
			v[o] = x;
			v[o + 1] = y;
			v[o + 2] = z;
			v[o + 3] = v[o + 4] = v[o + 5] = v[o + 7] = 0f;
			v[o + 6] = 1f;
			colors[vertices / 4] = color;
			vertices++;
			return this;
		}

		@Override
		public VertexConsumer texture(float u, float w) {
			if (vertices > 0) {
				v[(vertices - 1) * STRIDE + 3] = u;
				v[(vertices - 1) * STRIDE + 4] = w;
			}
			return this;
		}

		@Override
		public VertexConsumer normal(float x, float y, float z) {
			if (vertices > 0) {
				int o = (vertices - 1) * STRIDE;
				v[o + 5] = x;
				v[o + 6] = y;
				v[o + 7] = z;
			}
			return this;
		}

		@Override
		public VertexConsumer color(int red, int green, int blue, int alpha) {
			return color(alpha << 24 | red << 16 | green << 8 | blue);
		}

		@Override
		public VertexConsumer color(int argb) {
			color = argb;
			if (vertices > 0) colors[(vertices - 1) / 4] = argb;
			return this;
		}

		@Override
		public VertexConsumer overlay(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer light(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer lineWidth(float width) {
			return this;
		}
	}

	/**
	 * The faces a cut opens: the edges it left in the surface of closed boxes joined into flat polygons (x, y, z per
	 * corner). Of a box within another (the outer layer of a player's skin) only the inner one gets a face.
	 */
	static List<float[]> caps(List<float[]> edges) {
		List<float[]> left = new ArrayList<>(edges);
		List<float[]> loops = new ArrayList<>();
		while (!left.isEmpty()) {
			float[] first = left.removeLast();
			List<float[]> points = new ArrayList<>();
			points.add(new float[]{first[0], first[1], first[2]});
			float ex = first[3], ey = first[4], ez = first[5];
			boolean closed = false;
			while (!closed) {
				if (near(points.getFirst(), 0, ex, ey, ez)) {
					closed = true;
					break;
				}
				points.add(new float[]{ex, ey, ez});
				boolean found = false;
				for (int i = left.size() - 1; i >= 0; i--) {
					float[] e = left.get(i);
					int other = near(e, 0, ex, ey, ez) ? 3 : near(e, 3, ex, ey, ez) ? 0 : -1;
					if (other < 0) continue;
					left.remove(i);
					ex = e[other];
					ey = e[other + 1];
					ez = e[other + 2];
					found = true;
					break;
				}
				if (!found) break;
			}
			if (!closed || points.size() < 3) continue;
			float[] loop = new float[points.size() * 3];
			for (int i = 0; i < points.size(); i++) System.arraycopy(points.get(i), 0, loop, i * 3, 3);
			loops.add(loop);
		}
		List<float[]> out = new ArrayList<>();
		for (float[] loop : loops) {
			boolean outer = false;
			for (float[] other : loops) outer |= other != loop && holds(loop, other);
			if (!outer) out.add(loop);
		}
		return out;
	}

	/** Whether the polygon a holds b: the same middle, and larger. */
	private static boolean holds(float[] a, float[] b) {
		float[] ma = middle(a), mb = middle(b);
		float dx = ma[0] - mb[0], dy = ma[1] - mb[1], dz = ma[2] - mb[2];
		return dx * dx + dy * dy + dz * dz < 0.0016f && ma[3] > mb[3] * 1.01f;
	}

	/** A polygon's middle and how far its corners are from it. */
	private static float[] middle(float[] loop) {
		int n = loop.length / 3;
		float x = 0f, y = 0f, z = 0f, reach = 0f;
		for (int i = 0; i < n; i++) {
			x += loop[i * 3] / n;
			y += loop[i * 3 + 1] / n;
			z += loop[i * 3 + 2] / n;
		}
		for (int i = 0; i < n; i++) {
			float dx = loop[i * 3] - x, dy = loop[i * 3 + 1] - y, dz = loop[i * 3 + 2] - z;
			reach += (float) Math.sqrt(dx * dx + dy * dy + dz * dz) / n;
		}
		return new float[]{x, y, z, reach};
	}

	private static boolean near(float[] p, int o, float x, float y, float z) {
		return Math.abs(p[o] - x) < 6.0e-4f && Math.abs(p[o + 1] - y) < 6.0e-4f && Math.abs(p[o + 2] - z) < 6.0e-4f;
	}
}
