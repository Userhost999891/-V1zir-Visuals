package dev.v1zir.visuals.render.cosmetic;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.ui.ImageElement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Capes that are a picture: bkclient's, and your own (CustomCapes: pictures and GIFs in config/v1zir/capes). A cape
 * texture in the game's layout (64 by 32, or any size twice as wide as tall), worn waving on its chain (CapeChain) as
 * bkclient's capes wave: sixteen bands down its height, its outside on the outer face, its inside on the inner one, a
 * pixel thick with its edges. A cape of a GIF has a texture per frame and shows the one due.
 * <p>
 * The pictures of the built-in capes are bkclient's (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md).
 */
public final class TextureCape {
	/** The capes in the mod (bkclient's). */
	public static final List<TextureCape> BUILT_IN = List.of(
		cape("alpha", "Alpha"),
		cape("azure", "Azure"),
		cape("blue_flame", "Blue Flame"),
		cape("brown_feather", "Brown Feather"),
		cape("bugged", "Bugged"),
		cape("dark_gold", "Dark Gold"),
		cape("galaxy", "Galaxy"),
		cape("genderfluid", "Genderfluid"),
		cape("gray", "Gray"),
		cape("halloween", "Halloween"),
		cape("ice", "Ice"),
		cape("java", "Java"),
		cape("light_blue_java", "Light Blue Java"),
		cape("matrix", "Matrix"),
		cape("omega_1", "Omega I"),
		cape("omega_2", "Omega II"),
		cape("omega_3", "Omega III"),
		cape("orange", "Orange"),
		cape("purple", "Purple"),
		cape("rain", "Rain"),
		cape("rose", "Rose"),
		cape("smooth_blue", "Smooth Blue"),
		cape("speedsilver", "Speedsilver"),
		cape("veteran", "Veteran"),
		cape("winter", "Winter"),
		cape("ibrrpatapim", "Ibrrpatapim"),
		cape("icycrow", "Icycrow"),
		cape("novadvorga", "Novadvorga"),
		cape("padej", "Padej"),
		cape("winvi", "Winvi"));

	private final String id;
	private final String title;
	private final Identifier[] frames;
	/** When each frame ends, ms into the loop (one frame: none). */
	private final int[] ends;
	private final boolean custom;

	private TextureCape(String id, String title, Identifier[] frames, int[] delays, boolean custom) {
		this.id = id;
		this.title = title;
		this.frames = frames;
		this.custom = custom;
		ends = new int[frames.length];
		int at = 0;
		for (int i = 0; i < frames.length; i++) {
			at += Math.max(10, delays.length > i ? delays[i] : 100);
			ends[i] = at;
		}
	}

	private static TextureCape cape(String id, String title) {
		return new TextureCape(id, title, new Identifier[]{V1zir.id("textures/capes/" + id + ".png")}, new int[]{0}, false);
	}

	/** A cape of your own: its frames' textures and how long each shows (ms). */
	static TextureCape custom(String id, String title, Identifier[] frames, int[] delays) {
		return new TextureCape(id, title, frames, delays, true);
	}

	public String id() {
		return id;
	}

	public String title() {
		return title;
	}

	/** Whether it is one of your own (from the capes folder). */
	public boolean custom() {
		return custom;
	}

	/** The texture to draw now: of a GIF, the frame due. */
	public Identifier texture() {
		if (frames.length == 1) return frames[0];
		long at = Util.getMeasuringTimeMs() % ends[ends.length - 1];
		for (int i = 0; i < ends.length; i++) {
			if (at < ends[i]) return frames[i];
		}
		return frames[frames.length - 1];
	}

	/** bkclient's capes, then your own. */
	public static List<TextureCape> all() {
		List<TextureCape> own = CustomCapes.loaded();
		if (own.isEmpty()) return BUILT_IN;
		List<TextureCape> out = new ArrayList<>(BUILT_IN);
		out.addAll(own);
		return out;
	}

	private static final Map<Identifier, Image> IMAGES = new HashMap<>();

	/** Their titles, for the Cape setting. */
	public static List<String> titles() {
		List<String> out = new ArrayList<>();
		for (TextureCape cape : all()) out.add(cape.title);
		return out;
	}

	/** The cape with this title, or null. */
	@Nullable
	public static TextureCape byTitle(String title) {
		for (TextureCape cape : all()) {
			if (cape.title.equals(title)) return cape;
		}
		return null;
	}

	/**
	 * Submits the cape waving on its chain (CapeChain, between its last two ticks by delta), the matrices in the wearer's
	 * body space: sixteen bands down its height, each turned about its top edge to the chain's slope there and moved
	 * with its point, the whole cape leaning back a little with a faint ripple of wind running down it. Each band's top
	 * edge lies on the band above's frame, so the bands join without a gap.
	 */
	public static void submit(MatrixStack matrices, OrderedRenderCommandQueue queue, TextureCape cape, int light, CapeChain chain, float delta) {
		int n = CapeChain.POINTS;
		Matrix4f[] bands = new Matrix4f[n];
		float[] top = new float[3];
		float[] at = new float[3];
		float[] next = new float[3];
		chain.at(0, delta, top);
		// The wind: a ripple of 3 degrees running down the cape, once round in a little over a second.
		float ripple = (System.currentTimeMillis() % 1080L) / 1080f;
		for (int i = 0; i < n; i++) {
			chain.at(i, delta, at);
			// Where the point is against where it would hang: behind the shoulders only, below or above, to the side.
			float back = Math.min(0f, at[0] - top[0]);
			float drop = top[1] - i - at[1];
			float side = top[2] - at[2];
			float slope = slope(chain, i, delta, at, next);
			float wind = 3f * (float) Math.sin(2.0 * Math.PI * ((i + 1) / (float) n - ripple));
			float hinge = 0.03f + i / 16f;
			bands[i] = new Matrix4f()
				.translate(0f, 0f, 2f / 16f)
				.rotateX((float) Math.toRadians(6f + wind))
				.rotateY((float) Math.PI)
				.translate(-side / 16f, drop / 16f, back / 16f)
				.translate(0f, hinge, -0.03f)
				.rotateX((float) Math.toRadians(-slope))
				.translate(0f, -hinge, 0.03f);
		}
		queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(cape.texture()), new Ribbon(bands, light));
	}

	/** The chain's slope at band i, in degrees (0 hanging straight down); the last band takes the one above's. */
	private static float slope(CapeChain chain, int i, float delta, float[] a, float[] b) {
		int k = Math.min(i, CapeChain.POINTS - 2);
		chain.at(k, delta, a);
		chain.at(k + 1, delta, b);
		return (float) Math.toDegrees(Math.atan2(b[0] - a[0], b[1] - a[1])) + 180f;
	}

	/**
	 * The cape's outside as a picture for the GUI ({@link Image#setup} with the flags Render2D.image wants), or null
	 * while its texture is not there.
	 */
	@Nullable
	public Image image() {
		Identifier now = texture();
		AbstractTexture texture = MinecraftClient.getInstance().getTextureManager().getTexture(now);
		GpuTextureView view = texture.getGlTextureView();
		if (view == null) return null;
		Image image = IMAGES.get(now);
		if (image == null || image.view != view) {
			boolean pixelArt = texture.getGlTexture().getWidth(0) <= 128;
			image = new Image(view, TextureSetup.of(view, RenderSystem.getSamplerCache().get(pixelArt ? FilterMode.NEAREST : FilterMode.LINEAR)),
				pixelArt ? ImageElement.PIXEL_ART : 0);
			IMAGES.put(now, image);
		}
		return image;
	}

	/** A cape's texture ready for Render2D.image; its outside is u 1/64..11/64, v 1/32..17/32. */
	public record Image(GpuTextureView view, TextureSetup setup, int flags) {
		public static final float U0 = 1f / 64f;
		public static final float V0 = 1f / 32f;
		public static final float U1 = 11f / 64f;
		public static final float V1 = 17f / 32f;
	}

	/**
	 * One waving cape this frame (its bands' frames taken when it was submitted): the outer and inner faces of each band
	 * shaded smoothly into the next, its edges down both sides, and the top and the bottom.
	 */
	private record Ribbon(Matrix4f[] bands, int light) implements OrderedRenderCommandQueue.Custom {
		/** Half its width (10 pixels), its thickness (1) and the height of a band (1 of 16), blocks. */
		private static final float HALF = 5f / 16f;
		private static final float THICK = 1f / 16f;
		private static final float BAND = 1f / 16f;

		@Override
		public void render(MatrixStack.Entry entry, VertexConsumer consumer) {
			int n = bands.length;
			Matrix4f[] m = new Matrix4f[n];
			for (int i = 0; i < n; i++) m[i] = new Matrix4f(entry.getPositionMatrix()).mul(bands[i]);
			// Each band's outer face turns its own way: the normal at an edge is the two bands' there between them.
			Vector3f[] face = new Vector3f[n];
			for (int i = 0; i < n; i++) {
				Matrix4f up = m[Math.max(0, i - 1)];
				face[i] = normal(at(up, HALF, i * BAND, -THICK), at(up, -HALF, i * BAND, -THICK), at(m[i], HALF, (i + 1) * BAND, -THICK));
			}
			for (int i = 0; i < n; i++) {
				Matrix4f up = m[Math.max(0, i - 1)];
				Matrix4f own = m[i];
				float y0 = i * BAND;
				float y1 = (i + 1) * BAND;
				float v0 = (i + 1) / 32f;
				float v1 = (i + 2) / 32f;
				Vector3f nTop = blend(face[i], face[Math.max(0, i - 1)]);
				Vector3f nBottom = blend(face[i], face[Math.min(n - 1, i + 1)]);
				// The outside (the picture's left half).
				vertex(consumer, up, HALF, y0, -THICK, 11f / 64f, v0, nTop);
				vertex(consumer, up, -HALF, y0, -THICK, 1f / 64f, v0, nTop);
				vertex(consumer, own, -HALF, y1, -THICK, 1f / 64f, v1, nBottom);
				vertex(consumer, own, HALF, y1, -THICK, 11f / 64f, v1, nBottom);
				// The inside, against the back.
				Vector3f iTop = new Vector3f(nTop).negate();
				Vector3f iBottom = new Vector3f(nBottom).negate();
				vertex(consumer, up, -HALF, y0, 0f, 22f / 64f, v0, iTop);
				vertex(consumer, up, HALF, y0, 0f, 12f / 64f, v0, iTop);
				vertex(consumer, own, HALF, y1, 0f, 12f / 64f, v1, iBottom);
				vertex(consumer, own, -HALF, y1, 0f, 22f / 64f, v1, iBottom);
				// The edges down the sides.
				Vector3f left = normal(at(own, -HALF, y1, 0f), at(own, -HALF, y1, -THICK), at(up, -HALF, y0, 0f));
				vertex(consumer, own, -HALF, y1, 0f, 0f, v1, left);
				vertex(consumer, own, -HALF, y1, -THICK, 1f / 64f, v1, left);
				vertex(consumer, up, -HALF, y0, -THICK, 1f / 64f, v0, left);
				vertex(consumer, up, -HALF, y0, 0f, 0f, v0, left);
				Vector3f right = normal(at(own, HALF, y1, -THICK), at(own, HALF, y1, 0f), at(up, HALF, y0, -THICK));
				vertex(consumer, own, HALF, y1, -THICK, 11f / 64f, v1, right);
				vertex(consumer, own, HALF, y1, 0f, 12f / 64f, v1, right);
				vertex(consumer, up, HALF, y0, 0f, 12f / 64f, v0, right);
				vertex(consumer, up, HALF, y0, -THICK, 11f / 64f, v0, right);
				if (i == 0) {
					Vector3f lid = normal(at(own, HALF, 0f, 0f), at(own, -HALF, 0f, 0f), at(own, HALF, 0f, -THICK));
					vertex(consumer, own, HALF, 0f, 0f, 11f / 64f, 1f / 32f, lid);
					vertex(consumer, own, -HALF, 0f, 0f, 1f / 64f, 1f / 32f, lid);
					vertex(consumer, own, -HALF, 0f, -THICK, 1f / 64f, 0f, lid);
					vertex(consumer, own, HALF, 0f, -THICK, 11f / 64f, 0f, lid);
				}
				if (i == n - 1) {
					Vector3f hem = normal(at(own, HALF, y1, -THICK), at(own, -HALF, y1, -THICK), at(own, HALF, y1, 0f));
					vertex(consumer, own, HALF, y1, -THICK, 21f / 64f, 0f, hem);
					vertex(consumer, own, -HALF, y1, -THICK, 11f / 64f, 0f, hem);
					vertex(consumer, own, -HALF, y1, 0f, 11f / 64f, 1f / 32f, hem);
					vertex(consumer, own, HALF, y1, 0f, 21f / 64f, 1f / 32f, hem);
				}
			}
		}

		private static Vector3f at(Matrix4f m, float x, float y, float z) {
			return m.transformPosition(x, y, z, new Vector3f());
		}

		/** The normal of the plane through a, b and c ((b - a) x (c - a)), or up if they are in a line. */
		private static Vector3f normal(Vector3f a, Vector3f b, Vector3f c) {
			Vector3f n = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a));
			return n.lengthSquared() < 1.0e-12f ? new Vector3f(0f, 1f, 0f) : n.normalize();
		}

		private static Vector3f blend(Vector3f a, Vector3f b) {
			Vector3f n = new Vector3f(a).add(b);
			return n.lengthSquared() < 1.0e-12f ? new Vector3f(a) : n.normalize();
		}

		private void vertex(VertexConsumer consumer, Matrix4f m, float x, float y, float z, float u, float v, Vector3f n) {
			Vector3f p = m.transformPosition(x, y, z, new Vector3f());
			consumer.vertex(p.x, p.y, p.z, 0xFFFFFFFF, u, v, OverlayTexture.DEFAULT_UV, light, n.x, n.y, n.z);
		}
	}
}
