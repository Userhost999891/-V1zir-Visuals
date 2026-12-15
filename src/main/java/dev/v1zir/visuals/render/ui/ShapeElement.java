package dev.v1zir.visuals.render.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.render.V1zirPipelines;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

/**
 * One SDF shape (rounded rectangle, circle, outline, shadow or glass panel) submitted to the
 * vanilla GUI render state. Colours are given per corner: top-left, top-right, bottom-right, bottom-left.
 * A hole (GUI coordinates, empty when x1 <= x0) leaves out a middle part an opaque surface covers.
 */
public record ShapeElement(
	RenderPipeline pipeline,
	TextureSetup textureSetup,
	Matrix3x2f pose,
	@Nullable ScreenRect scissorArea,
	@Nullable ScreenRect bounds,
	float x, float y, float width, float height,
	float radius, float softness, float thickness,
	int mode, int cornerMask,
	int colorTL, int colorTR, int colorBR, int colorBL,
	float holeX0, float holeY0, float holeX1, float holeY1
) implements SimpleGuiElementRenderState {
	public static final int FILL = 0;
	public static final int OUTLINE = 1;
	public static final int SHADOW = 2;
	/** A ring swept clockwise from twelve o'clock over softness degrees (Render2D.arc). */
	public static final int ARC = 3;
	/** Flag: fine static grain over the fill (the matte surface of panels and cards). */
	public static final int MATTE = 8;
	/** Flag: the shape catches the soft light that follows the cursor (FrameUniforms.cursor). */
	public static final int LIT = 16;
	/**
	 * Flag for glass (Render2D.glass): clear glass (the Glass style's buttons). The frame behind shows through sharp;
	 * along the edge a rounded bevel bends it like a lens, and the edge catches the light.
	 */
	public static final int CLEAR = 32;
	/**
	 * Flag for glass: frosted glass (the Glass style's panels). The frost turns the world behind into smooth fields of
	 * its own colours, richer than they are, its brightness held where what is on the pane stays readable (the tint's
	 * alpha sets how dark); the edge bends it like a lens and its rim catches the light.
	 */
	public static final int FROSTED = 64;
	/**
	 * Flag for glass: liquid glass (the menus' round buttons and the lock screen's notifications). A thick clear lens:
	 * the frame behind shows through sharp, a little magnified, bent in over a wide edge with its colours split there;
	 * dark worlds behind it are lifted and bright ones held down, and its rim, lit corner and sheen are drawn on it.
	 */
	public static final int LIQUID = 128;
	/**
	 * Glass: the face of a pane of glass (the click GUI's window in the Glass style), frosted as FROSTED glass is; its
	 * edge is drawn over it with PANE_EDGE (Render2D.pane).
	 */
	public static final int PANE = FROSTED | LIQUID;
	/**
	 * Glass: a pane's polished edge, drawn over its face: a bevel about as wide as the corner radius that bends the
	 * world behind it (only softened, BackdropBlur.softSetup) like a lens, its colours split a little at the rim, which
	 * catches the light; it fades into the frosted face inside.
	 */
	public static final int PANE_EDGE = CLEAR | LIQUID;

	/**
	 * Corner mask of a panel under a tab tabHeight tall centred on its top, the two melted into one outline (bkclient's
	 * joined HUD headers); the tab's width travels in softness and the box is the whole of both.
	 */
	public static int tabMask(float tabHeight) {
		return 16 + Math.max(0, Math.min(63, Math.round(tabHeight * 2f)));
	}

	/**
	 * Corner mask of the island's pill with a round bubble at its right end, melted together over merge pixels
	 * (bkclient's Dynamic Dock); the pill's width travels in softness and the box reaches to the bubble's right edge.
	 */
	public static int bubbleMask(float merge) {
		return 80 + Math.max(0, Math.min(46, Math.round(merge * 4f)));
	}

	/**
	 * How far the quad of a REGLASS shape (Render2D.reglass) reaches past it: hover and focus grow the glass by up to four
	 * framebuffer pixels, and its edge is anti-aliased over one more.
	 */
	public static final float REGLASS_PAD = 5f;

	/** How far the quad reaches past the shape: a shadow fades out exactly at its softness, edges need room to anti-alias. */
	public static float padding(int mode, float softness) {
		return (mode & 7) == SHADOW ? Math.max(softness, 0.5f) + 0.25f : 2f;
	}

	@Override
	public void setupVertices(VertexConsumer vertices) {
		// REGLASS carries hover and focus where the other shapes have their softness and mode.
		float pad = pipeline == V1zirPipelines.REGLASS ? REGLASS_PAD : padding(mode, softness);
		float hw = width * 0.5f;
		float hh = height * 0.5f;
		float cx = x + hw;
		float cy = y + hh;
		float lx = hw + pad;
		float ly = hh + pad;
		int halfW = fixed(hw);
		int halfH = fixed(hh);
		int rad = fixed(radius);
		int soft = fixed(softness);
		// Thickness up to 16 in sixteenths (as fine as before); thicker, up to 64, on the negative side in quarters.
		float n1 = thickness <= 16f ? thickness / 16f : -Math.min(thickness / 64f, 1f);
		// A signed byte holds the mode: up to 127 as it is, past it (LIQUID and up) as mode - 255 on the negative side
		// (gui_shape.vsh adds the 255 back). Mode 255 is never used.
		float n2 = mode <= 127 ? (mode + 0.5f) / 127f : -(255 - mode + 0.5f) / 127f;
		float n3 = (cornerMask + 0.5f) / 127f;
		if (holeX1 > holeX0 && holeY1 > holeY0) {
			// A frame of four quads around the hole: the distance field and the blend of the corner colours are the
			// same as over the whole quad, the covered middle is just never shaded.
			float x0 = cx - lx;
			float y0 = cy - ly;
			float x1 = cx + lx;
			float y1 = cy + ly;
			float hx0 = Math.max(x0, holeX0);
			float hy0 = Math.max(y0, holeY0);
			float hx1 = Math.min(x1, holeX1);
			float hy1 = Math.min(y1, holeY1);
			quad(vertices, x0, y0, x1, hy0, cx, cy, lx, ly, halfW, halfH, rad, soft, n1, n2, n3);
			quad(vertices, x0, hy1, x1, y1, cx, cy, lx, ly, halfW, halfH, rad, soft, n1, n2, n3);
			quad(vertices, x0, hy0, hx0, hy1, cx, cy, lx, ly, halfW, halfH, rad, soft, n1, n2, n3);
			quad(vertices, hx1, hy0, x1, hy1, cx, cy, lx, ly, halfW, halfH, rad, soft, n1, n2, n3);
			return;
		}
		vertex(vertices, cx - lx, cy - ly, -lx, -ly, colorTL, halfW, halfH, rad, soft, n1, n2, n3);
		vertex(vertices, cx - lx, cy + ly, -lx, ly, colorBL, halfW, halfH, rad, soft, n1, n2, n3);
		vertex(vertices, cx + lx, cy + ly, lx, ly, colorBR, halfW, halfH, rad, soft, n1, n2, n3);
		vertex(vertices, cx + lx, cy - ly, lx, -ly, colorTR, halfW, halfH, rad, soft, n1, n2, n3);
	}

	private void quad(VertexConsumer vertices, float x0, float y0, float x1, float y1, float cx, float cy, float lx, float ly,
					  int halfW, int halfH, int rad, int soft, float n1, float n2, float n3) {
		vertex(vertices, x0, y0, x0 - cx, y0 - cy, colorAt(x0 - cx, y0 - cy, lx, ly), halfW, halfH, rad, soft, n1, n2, n3);
		vertex(vertices, x0, y1, x0 - cx, y1 - cy, colorAt(x0 - cx, y1 - cy, lx, ly), halfW, halfH, rad, soft, n1, n2, n3);
		vertex(vertices, x1, y1, x1 - cx, y1 - cy, colorAt(x1 - cx, y1 - cy, lx, ly), halfW, halfH, rad, soft, n1, n2, n3);
		vertex(vertices, x1, y0, x1 - cx, y0 - cy, colorAt(x1 - cx, y0 - cy, lx, ly), halfW, halfH, rad, soft, n1, n2, n3);
	}

	/** The corner colours blended at a point of the quad (local coordinates, -l to l), as the whole quad blends them. */
	private int colorAt(float localX, float localY, float lx, float ly) {
		if (colorTL == colorTR && colorTR == colorBR && colorBR == colorBL) return colorTL;
		float u = (localX + lx) / (2f * lx);
		float v = (localY + ly) / (2f * ly);
		return ColorUtil.lerp(ColorUtil.lerp(colorTL, colorTR, u), ColorUtil.lerp(colorBL, colorBR, u), v);
	}

	private void vertex(VertexConsumer vertices, float px, float py, float localX, float localY, int color,
						int halfW, int halfH, int rad, int soft, float n1, float n2, float n3) {
		vertices.vertex(pose, px, py)
			.color(color)
			.texture(localX, localY)
			.overlay(halfW, halfH)
			.light(rad, soft)
			.normal(n1, n2, n3);
	}

	private static int fixed(float value) {
		return Math.max(0, Math.min(32767, Math.round(value * 8f)));
	}
}
