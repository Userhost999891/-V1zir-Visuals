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
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Capes that are a picture: bkclient's, and your own (CustomCapes: pictures and GIFs in config/v1zir/capes). A cape
 * texture in the game's layout (64 by 32, or any size twice as wide as tall), worn on the same simulated cloth as
 * this mod's other capes (CapeCloth): its outside on the outer face, its inside on the inner one, half a pixel thick
 * with its edges. A cape of a GIF has a texture per frame and shows the one due.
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

	/** How far the outer and the inner face lie from the cloth, pixels. */
	private static final float OUT = 0.25f;
	private static final float IN = 0.25f;
	private static final Quaternionf FLIP = new Quaternionf().rotationZ((float) Math.PI);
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
	 * Submits the cape lying on its cloth, the matrices in the wearer's body space (as CosmeticRenderer.submit takes
	 * them for this mod's own capes).
	 */
	public static void submit(MatrixStack matrices, OrderedRenderCommandQueue queue, TextureCape cape, int light, CapeCloth cloth) {
		// The cloth as it is now: the queue draws later, after other wearers may have moved theirs.
		float[] frames = new float[CapeCloth.COUNT * 12];
		cloth.frames(frames);
		matrices.push();
		matrices.multiply(FLIP);
		matrices.scale(1f / 16f, 1f / 16f, 1f / 16f);
		queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(cape.texture()), new Draw(frames, light));
		matrices.pop();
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

	/** One cape this frame: writes its faces from the cloth's frames when the queue reaches it. */
	private record Draw(float[] frames, int light) implements OrderedRenderCommandQueue.Custom {
		@Override
		public void render(MatrixStack.Entry entry, VertexConsumer consumer) {
			Matrix4f m = entry.getPositionMatrix();
			Matrix3f nm = entry.getNormalMatrix();
			Vector3f p = new Vector3f();
			Vector3f n = new Vector3f();
			int cols = CapeCloth.COLS;
			int rows = CapeCloth.ROWS;
			for (int r = 0; r < rows - 1; r++) {
				for (int c = 0; c < cols - 1; c++) {
					int a = r * cols + c;
					int b = a + 1;
					int d = a + cols;
					int e = d + 1;
					float u0 = (1 + c) / 64f;
					float u1 = (2 + c) / 64f;
					float v0 = (1 + r) / 32f;
					float v1 = (2 + r) / 32f;
					// The outside, seen from behind the wearer as the picture is drawn; the inside mirrored.
					sheet(consumer, m, nm, p, n, a, d, e, b, OUT, 9, 1f, u0, v0, u0, v1, u1, v1, u1, v0);
					float w0 = (22 - c) / 64f;
					float w1 = (21 - c) / 64f;
					sheet(consumer, m, nm, p, n, b, e, d, a, -IN, 9, -1f, w1, v0, w1, v1, w0, v1, w0, v0);
				}
			}
			// The edges: down the left and right sides, along the bottom and the top.
			for (int r = 0; r < rows - 1; r++) {
				int top = r * cols;
				int below = top + cols;
				edge(consumer, m, nm, p, n, top, below, 3, -1f, 0f, (1 + r) / 32f, 1f / 64f, (2 + r) / 32f);
				edge(consumer, m, nm, p, n, below + cols - 1, top + cols - 1, 3, 1f, 11f / 64f, (2 + r) / 32f, 12f / 64f, (1 + r) / 32f);
			}
			for (int c = 0; c < cols - 1; c++) {
				int bottom = (rows - 1) * cols + c;
				edge(consumer, m, nm, p, n, bottom + 1, bottom, 6, -1f, (12 + c) / 64f, 0f, (11 + c) / 64f, 1f / 32f);
				edge(consumer, m, nm, p, n, c, c + 1, 6, 1f, (1 + c) / 64f, 0f, (2 + c) / 64f, 1f / 32f);
			}
		}

		/** A cell of a face: four points (by index) moved off the cloth along its normal, with their texture corners. */
		private void sheet(VertexConsumer consumer, Matrix4f m, Matrix3f nm, Vector3f p, Vector3f n, int i0, int i1, int i2, int i3,
						   float offset, int normal, float sign, float u0, float v0, float u1, float v1, float u2, float v2, float u3, float v3) {
			vertex(consumer, m, nm, p, n, i0, offset, normal, sign, u0, v0);
			vertex(consumer, m, nm, p, n, i1, offset, normal, sign, u1, v1);
			vertex(consumer, m, nm, p, n, i2, offset, normal, sign, u2, v2);
			vertex(consumer, m, nm, p, n, i3, offset, normal, sign, u3, v3);
		}

		/** A strip of an edge between two neighbouring points of the rim, from the outer face to the inner one. */
		private void edge(VertexConsumer consumer, Matrix4f m, Matrix3f nm, Vector3f p, Vector3f n, int i0, int i1, int axis, float sign,
						  float u0, float v0, float u1, float v1) {
			vertex(consumer, m, nm, p, n, i0, OUT, axis, sign, u0, v0);
			vertex(consumer, m, nm, p, n, i1, OUT, axis, sign, u0, v1);
			vertex(consumer, m, nm, p, n, i1, -IN, axis, sign, u1, v1);
			vertex(consumer, m, nm, p, n, i0, -IN, axis, sign, u1, v0);
		}

		/**
		 * One corner: point i of the cloth, offset pixels along its normal, lit as facing sign times its frame's axis
		 * (3 across, 6 up, 9 the normal).
		 */
		private void vertex(VertexConsumer consumer, Matrix4f m, Matrix3f nm, Vector3f p, Vector3f n, int i, float offset, int axis, float sign,
							float u, float v) {
			int o = i * 12;
			p.set(frames[o] + frames[o + 9] * offset, frames[o + 1] + frames[o + 10] * offset, frames[o + 2] + frames[o + 11] * offset);
			m.transformPosition(p);
			nm.transform(n.set(frames[o + axis] * sign, frames[o + axis + 1] * sign, frames[o + axis + 2] * sign)).normalize();
			consumer.vertex(p.x, p.y, p.z, 0xFFFFFFFF, u, v, OverlayTexture.DEFAULT_UV, light, n.x, n.y, n.z);
		}
	}
}
