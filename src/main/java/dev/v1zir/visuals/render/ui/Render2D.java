package dev.v1zir.visuals.render.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.V1zirPipelines;
import dev.v1zir.visuals.render.font.AtlasTexture;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.GlyphAtlas;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

import java.util.Arrays;

/**
 * Immediate-style 2D drawing API on top of vanilla's GUI render state.
 * Everything is resolution independent: shapes are signed distance fields and text uses SDF fonts.
 */
public final class Render2D {
	public static final int CORNER_TL = 1;
	public static final int CORNER_TR = 2;
	public static final int CORNER_BR = 4;
	public static final int CORNER_BL = 8;
	public static final int CORNERS_TOP = CORNER_TL | CORNER_TR;
	public static final int CORNERS_BOTTOM = CORNER_BL | CORNER_BR;
	public static final int CORNERS_LEFT = CORNER_TL | CORNER_BL;
	public static final int CORNERS_RIGHT = CORNER_TR | CORNER_BR;

	/** Thickness value that gui_glass.fsh reads as full opacity (see glass()). */
	private static final float GLASS_FADE = 16f;
	/** Scratch styles for the plain-colour overloads, so drawing text allocates no style per call. */
	private static final TextStyle PLAIN = new TextStyle();
	private static final TextStyle ICON = new TextStyle().weight(0f);
	private static final TextStyle SHADOW = new TextStyle();

	/** Global alpha multiplier, used for fade in/out animations of whole screens. */
	private static float own = 1f;
	/** Another over it, for what is drawn as a whole while it sets its own: a HUD element making way (HudModule.shown). */
	private static float outer = 1f;
	/** What the two come to. */
	private static float alpha = 1f;
	private static Matrix3x2f lastPose = new Matrix3x2f();
	/** Scratch glyph runs of the text being laid out (one per atlas page), reused for every string. */
	private static Run[] runs = {new Run()};
	private static int runCount;
	private static long submitted;
	/** Where shapes go instead of the GUI while a block of them is put together (gather). */
	@Nullable
	private static ShapeBlock gathering;

	private Render2D() {
	}

	public static void setAlpha(float value) {
		own = Math.max(0f, Math.min(1f, value));
		alpha = own * outer;
	}

	public static float alpha() {
		return own;
	}

	/** Over all that is drawn until it is 1 again, whatever setAlpha says. */
	public static void setOuterAlpha(float value) {
		outer = Math.max(0f, Math.min(1f, value));
		alpha = own * outer;
	}

	/** How much of what is drawn now shows, for what the game draws itself. */
	public static float opacity() {
		return alpha;
	}

	private static int a(int color) {
		return alpha >= 1f ? color : ColorUtil.fade(color, alpha);
	}

	// ------------------------------------------------------------------ helpers

	/**
	 * The current transform as an immutable copy for the render state. Consecutive elements mostly share
	 * one transform, so the copy is reused until the matrix changes (elements never modify it).
	 */
	private static Matrix3x2f pose(DrawContext ctx) {
		Matrix3x2f m = ctx.getMatrices();
		Matrix3x2f last = lastPose;
		if (m.m00 != last.m00 || m.m01 != last.m01 || m.m10 != last.m10 || m.m11 != last.m11 || m.m20 != last.m20 || m.m21 != last.m21) {
			lastPose = last = new Matrix3x2f(m);
		}
		return last;
	}

	/** Hands an element to the game's GUI render state and counts it. */
	private static void submit(DrawContext ctx, SimpleGuiElementRenderState element) {
		if (gathering != null && element instanceof ShapeElement shape && shape.pipeline() == V1zirPipelines.SHAPE) {
			gathering.add(shape);
			return;
		}
		submitted++;
		ctx.state.addSimpleElement(element);
	}

	/**
	 * Puts the plain shapes that the code draws into the block, in their order, instead of on the GUI: draw then shows
	 * them as one element, in this frame and in later ones, for as long as they would come out the same.
	 */
	public static void gather(ShapeBlock block, Runnable shapes) {
		block.clear();
		gathering = block;
		try {
			shapes.run();
		} finally {
			gathering = null;
		}
		block.pack();
	}

	/** Draws the shapes of the block where they were gathered. */
	public static void draw(DrawContext ctx, ShapeBlock block) {
		if (block.bounds() != null) submit(ctx, block);
	}

	/** Elements handed to the game's GUI so far, all frames together (the game test measures a frame's with it). */
	public static long submitted() {
		return submitted;
	}

	@Nullable
	private static ScreenRect scissor(DrawContext ctx) {
		return ctx.scissorStack.peekLast();
	}

	/**
	 * The screen area of a box (GUI coordinates) through the pose, clipped to the scissor; null when none of it is inside.
	 * What ScreenRect.transformEachVertex and intersection give (whole pixels, never smaller), without their temporaries:
	 * every element of every frame asks this.
	 */
	@Nullable
	static ScreenRect bounds(float x, float y, float w, float h, Matrix3x2f pose, @Nullable ScreenRect scissor) {
		int left = (int) Math.floor(x);
		int top = (int) Math.floor(y);
		int right = Math.max(left + 1, (int) Math.ceil(x + w));
		int bottom = Math.max(top + 1, (int) Math.ceil(y + h));
		float x0;
		float y0;
		float x1;
		float y1;
		if (pose.m01 == 0f && pose.m10 == 0f) {
			// Moved and scaled only, as nearly everything is.
			float ax = pose.m00 * left + pose.m20;
			float bx = pose.m00 * right + pose.m20;
			float ay = pose.m11 * top + pose.m21;
			float by = pose.m11 * bottom + pose.m21;
			x0 = Math.min(ax, bx);
			x1 = Math.max(ax, bx);
			y0 = Math.min(ay, by);
			y1 = Math.max(ay, by);
		} else {
			// Turned: the box around its four corners.
			float ax = pose.m00 * left + pose.m10 * top + pose.m20;
			float ay = pose.m01 * left + pose.m11 * top + pose.m21;
			float bx = pose.m00 * right + pose.m10 * top + pose.m20;
			float by = pose.m01 * right + pose.m11 * top + pose.m21;
			float cx = pose.m00 * left + pose.m10 * bottom + pose.m20;
			float cy = pose.m01 * left + pose.m11 * bottom + pose.m21;
			float dx = pose.m00 * right + pose.m10 * bottom + pose.m20;
			float dy = pose.m01 * right + pose.m11 * bottom + pose.m21;
			x0 = Math.min(Math.min(ax, bx), Math.min(cx, dx));
			x1 = Math.max(Math.max(ax, bx), Math.max(cx, dx));
			y0 = Math.min(Math.min(ay, by), Math.min(cy, dy));
			y1 = Math.max(Math.max(ay, by), Math.max(cy, dy));
		}
		int l = (int) Math.floor(x0);
		int t = (int) Math.floor(y0);
		int r = Math.max(l + 1, (int) Math.ceil(x1));
		int b = Math.max(t + 1, (int) Math.ceil(y1));
		if (scissor != null) {
			l = Math.max(l, scissor.getLeft());
			t = Math.max(t, scissor.getTop());
			r = Math.min(r, scissor.getRight());
			b = Math.min(b, scissor.getBottom());
			if (l >= r || t >= b) return null;
		}
		return new ScreenRect(l, t, r - l, b - t);
	}

	// ------------------------------------------------------------------ shapes

	public static void shape(DrawContext ctx, RenderPipeline pipeline, TextureSetup texture, float x, float y, float w, float h,
							 float radius, float softness, float thickness, int mode, int cornerMask,
							 int tl, int tr, int br, int bl) {
		shape(ctx, pipeline, texture, x, y, w, h, radius, softness, thickness, mode, cornerMask, tl, tr, br, bl, 0f, 0f, 0f, 0f);
	}

	private static void shape(DrawContext ctx, RenderPipeline pipeline, TextureSetup texture, float x, float y, float w, float h,
							  float radius, float softness, float thickness, int mode, int cornerMask,
							  int tl, int tr, int br, int bl, float hx0, float hy0, float hx1, float hy1) {
		if (w <= 0 || h <= 0) return;
		tl = a(tl);
		tr = a(tr);
		br = a(br);
		bl = a(bl);
		if (pipeline != V1zirPipelines.GLASS && (tl >>> 24) == 0 && (tr >>> 24) == 0 && (br >>> 24) == 0 && (bl >>> 24) == 0) return;
		Matrix3x2f pose = pose(ctx);
		ScreenRect scissor = scissor(ctx);
		float pad = ShapeElement.padding(mode, softness);
		ScreenRect bounds = bounds(x - pad, y - pad, w + pad * 2, h + pad * 2, pose, scissor);
		if (bounds == null) return;
		submit(ctx, new ShapeElement(pipeline, texture, pose, scissor, bounds,
			x, y, w, h, radius, softness, thickness, mode, cornerMask, tl, tr, br, bl, hx0, hy0, hx1, hy1));
	}

	public static void rect(DrawContext ctx, float x, float y, float w, float h, int color) {
		round(ctx, x, y, w, h, 0, color);
	}

	public static void round(DrawContext ctx, float x, float y, float w, float h, float radius, int color) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, 0, ShapeElement.FILL, 0, color, color, color, color);
	}

	public static void round(DrawContext ctx, float x, float y, float w, float h, float radius, int corners, int color) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, 0, ShapeElement.FILL, corners, color, color, color, color);
	}

	/** Four corner gradient: top-left, top-right, bottom-right, bottom-left. */
	public static void round(DrawContext ctx, float x, float y, float w, float h, float radius, int tl, int tr, int br, int bl) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, 0, ShapeElement.FILL, 0, tl, tr, br, bl);
	}

	/** Four corner gradient with only the given corners rounded. */
	public static void round(DrawContext ctx, float x, float y, float w, float h, float radius, int corners, int tl, int tr, int br, int bl) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, 0, ShapeElement.FILL, corners, tl, tr, br, bl);
	}

	public static void gradientH(DrawContext ctx, float x, float y, float w, float h, float radius, int left, int right) {
		round(ctx, x, y, w, h, radius, left, right, right, left);
	}

	public static void gradientV(DrawContext ctx, float x, float y, float w, float h, float radius, int top, int bottom) {
		round(ctx, x, y, w, h, radius, top, top, bottom, bottom);
	}

	public static void outline(DrawContext ctx, float x, float y, float w, float h, float radius, float thickness, int color) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, thickness, ShapeElement.OUTLINE, 0, color, color, color, color);
	}

	public static void outline(DrawContext ctx, float x, float y, float w, float h, float radius, float thickness, int tl, int tr, int br, int bl) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, thickness, ShapeElement.OUTLINE, 0, tl, tr, br, bl);
	}

	/** Soft drop shadow or glow around a rounded rectangle. */
	public static void shadow(DrawContext ctx, float x, float y, float w, float h, float radius, float softness, int color) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, softness, 0, ShapeElement.SHADOW, 0, color, color, color, color);
	}

	/**
	 * Drop shadow of a panel(...) at (px, py, pw, ph) drawn on top of it with the same radius. While that panel is
	 * opaque (no fade, Blur style or full opacity) the shadow's quads leave out the middle the panel hides.
	 */
	public static void panelShadow(DrawContext ctx, float x, float y, float w, float h, float radius, float softness, int color,
								   float px, float py, float pw, float ph) {
		Matrix3x2f m = ctx.getMatrices();
		boolean opaque = alpha >= 1f && m.m01 == 0f && m.m10 == 0f
			&& (Theme.style() == Theme.Style.GLASS ? BackdropBlur.available() : Theme.panelOpacity() >= 1f);
		// Inside this inset a rounded rectangle of that radius covers every pixel, past its anti-aliased rim.
		float inset = radius * 0.3f + 1f;
		if (!opaque || pw <= inset * 2f || ph <= inset * 2f) {
			shadow(ctx, x, y, w, h, radius, softness, color);
			return;
		}
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, softness, 0, ShapeElement.SHADOW, 0,
			color, color, color, color, px + inset, py + inset, px + pw - inset, py + ph - inset);
	}

	public static void glow(DrawContext ctx, float x, float y, float w, float h, float radius, float softness, int c1, int c2) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, softness, 0, ShapeElement.SHADOW, 0, c1, c2, c2, c1);
	}

	/**
	 * A soft glow around a panel or card at (x, y, w, h) with its radius, c1 on the left fading into c2 on the right.
	 * Its middle is left out, so behind a see-through panel it lights what is around the panel, not the panel itself.
	 */
	public static void glowAround(DrawContext ctx, float x, float y, float w, float h, float radius, float softness, int c1, int c2) {
		// Inside this inset a rounded rectangle of that radius covers every pixel (as in panelShadow).
		float inset = radius * 0.3f + 1f;
		if (w <= inset * 2f || h <= inset * 2f) {
			glow(ctx, x, y, w, h, radius, softness, c1, c2);
			return;
		}
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, softness, 0, ShapeElement.SHADOW, 0,
			c1, c2, c2, c1, x + inset, y + inset, x + w - inset, y + h - inset);
	}

	public static void circle(DrawContext ctx, float cx, float cy, float radius, int color) {
		round(ctx, cx - radius, cy - radius, radius * 2, radius * 2, radius, color);
	}

	public static void ring(DrawContext ctx, float cx, float cy, float radius, float thickness, int color) {
		outline(ctx, cx - radius, cy - radius, radius * 2, radius * 2, radius, thickness, color);
	}

	/**
	 * Frosted glass panel: the blurred world behind the GUI, tinted. Falls back to a plain
	 * translucent panel when blur is off or nothing is rendered behind the GUI.
	 */
	public static void glass(DrawContext ctx, float x, float y, float w, float h, float radius, int tint) {
		glass(ctx, x, y, w, h, radius, 0, ShapeElement.FILL, tint);
	}

	/**
	 * flags: ShapeElement.MATTE and/or LIT on top of a fill; in the Glass style a MATTE glass is clear glass
	 * (ShapeElement.CLEAR: the frame behind it, sharp, bent at its edges). ShapeElement.FROSTED asks for frosted glass
	 * with the same edge (the Glass style's panels).
	 */
	public static void glass(DrawContext ctx, float x, float y, float w, float h, float radius, int corners, int flags, int tint) {
		if (BackdropBlur.available()) {
			if ((flags & (ShapeElement.MATTE | ShapeElement.FROSTED | ShapeElement.LIQUID)) == ShapeElement.MATTE
				&& Theme.style() == Theme.Style.GLASS) {
				flags |= ShapeElement.CLEAR;
			}
			Matrix3x2f pose = pose(ctx);
			ScreenRect scissor = scissor(ctx);
			ScreenRect bounds = bounds(x - 2, y - 2, w + 4, h + 4, pose, scissor);
			if (bounds == null || alpha <= 0.01f) return;
			TextureSetup backdrop;
			// Frosted glass samples the blurred world; clear and liquid glass the frame, sharp.
			if ((flags & ShapeElement.FROSTED) == 0 && (flags & (ShapeElement.LIQUID | ShapeElement.CLEAR)) != 0) {
				BackdropBlur.requestSharp();
				backdrop = BackdropBlur.sharpSetup();
			} else {
				BackdropBlur.request(bounds);
				backdrop = BackdropBlur.textureSetup();
			}
			// Vertex alpha is the tint strength, so the global fade travels in the (unused for fills)
			// thickness channel: the blur itself fades in instead of popping in at the end of a fade.
			submit(ctx, new ShapeElement(V1zirPipelines.GLASS, backdrop, pose, scissor, bounds,
				x, y, w, h, radius, 0f, GLASS_FADE * alpha, flags, corners, tint, tint, tint, tint, 0f, 0f, 0f, 0f));
		} else {
			int fill = ColorUtil.withAlpha(tint, Math.max(ColorUtil.alpha(tint), 225));
			shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0f, 0, flags, corners, fill, fill, fill, fill);
		}
	}

	/**
	 * Liquid glass (ShapeElement.LIQUID): a thick clear lens over what is behind, tinted by tint (its alpha the tint's
	 * strength); without a backdrop blur, a fill of the tint.
	 */
	public static void liquid(DrawContext ctx, float x, float y, float w, float h, float radius, int tint) {
		glass(ctx, x, y, w, h, radius, 0, ShapeElement.MATTE | ShapeElement.LIQUID, tint);
	}

	/**
	 * Liquid glass of one widget as LiquidGlassMC (ReGlass) draws it, the Glass style's buttons, sliders, fields and
	 * inventories: the world behind, only softened, bent in along a rounded edge with its colours split there, its rim
	 * catching the light. hover (0 to 1) lights it up, most along the rim, and grows it a little, as focus does; tint
	 * lies over it as ReGlass's does (its alpha the strength); corners (CORNER_*) rounds only those (0: all). False
	 * without the world behind it to show (the Normal style, a menu without a wallpaper): nothing is drawn then, the
	 * caller draws a surface of its own.
	 */
	public static boolean reglass(DrawContext ctx, float x, float y, float w, float h, float radius, int corners, int tint, float hover,
								  float focus) {
		return reglass(ctx, x, y, w, h, radius, corners, tint, hover, focus, 0f);
	}

	/** As frost of reglass(): frosted right up to the rim, for glass on something frosted already. */
	public static final float FULL_FROST = 2f;
	/** REGLASS's modes for that: past the hundredths that carry focus, which goes on in twentieths. */
	private static final int FROSTED_RIM = 104;

	/**
	 * reglass() for a pane with text on it: frost (0 to 1) blurs the world behind its middle, keeps its colours rich and
	 * its brightness where light text reads; towards the rim the glass stays clear and bends the world as before
	 * (FULL_FROST: frosted there too).
	 */
	public static boolean reglass(DrawContext ctx, float x, float y, float w, float h, float radius, int corners, int tint, float hover,
								  float focus, float frost) {
		// Hover travels in the softness channel and focus in the mode byte, both in hundredths.
		focus = Math.max(0f, Math.min(1f, focus));
		int mode = frost > 1f ? FROSTED_RIM + Math.round(20f * focus) : Math.round(100f * focus);
		return reglassShape(ctx, x, y, w, h, radius, 100f * Math.max(0f, Math.min(1f, hover)), mode,
			corners & 15 | Math.round(7f * Math.max(0f, Math.min(1f, frost))) << 4, tint);
	}

	/**
	 * A large pane of frosted glass under the tint, frosted right up to its rim, in any style (the pane the main menu's
	 * places open in, nearly black in the dark one); false without a world or a wallpaper behind it.
	 */
	public static boolean frosted(DrawContext ctx, float x, float y, float w, float h, float radius, int tint) {
		return BackdropBlur.behind() && reglassQuad(ctx, x, y, w, h, radius, 0f, FROSTED_RIM, 7 << 4, tint);
	}

	/** A REGLASS shape with its channels as given (see gui_reglass.fsh); false without the world behind it. */
	private static boolean reglassShape(DrawContext ctx, float x, float y, float w, float h, float radius, float softness, int mode, int bits,
										int tint) {
		return BackdropBlur.available() && reglassQuad(ctx, x, y, w, h, radius, softness, mode, bits, tint);
	}

	private static boolean reglassQuad(DrawContext ctx, float x, float y, float w, float h, float radius, float softness, int mode, int bits,
									   int tint) {
		if (w <= 0 || h <= 0 || alpha <= 0.01f) return true;
		Matrix3x2f pose = pose(ctx);
		ScreenRect scissor = scissor(ctx);
		float pad = ShapeElement.REGLASS_PAD;
		ScreenRect bounds = bounds(x - pad, y - pad, w + pad * 2, h + pad * 2, pose, scissor);
		if (bounds == null) return true;
		// The edge bends in the world from up to 9 % of the screen's height further in (past a small widget's far side,
		// with the dispersion), so the blur must be ready that far around it.
		float reach = pad + 0.09f * V1zir.mc().getWindow().getScaledHeight();
		ScreenRect sampled = bounds(x - reach, y - reach, w + reach * 2, h + reach * 2, pose, null);
		BackdropBlur.request(sampled != null ? sampled : bounds);
		// The fade of the whole screen travels in the thickness channel, as glass() sends it.
		submit(ctx, new ShapeElement(V1zirPipelines.REGLASS, BackdropBlur.glassSetup(), pose, scissor, bounds,
			x, y, w, h, radius, softness, GLASS_FADE * alpha, mode, bits, tint, tint, tint, tint, 0f, 0f, 0f, 0f));
		return true;
	}

	// ------------------------------------------------------------------ melted shapes

	/**
	 * A melted shape (mask from ShapeElement.tabMask or bubbleMask; extra is the tab's or the pill's width) filled with
	 * one colour.
	 */
	public static void melted(DrawContext ctx, float x, float y, float w, float h, float radius, int mask, float extra, int color) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, extra, 0, ShapeElement.FILL, mask, color, color, color, color);
	}

	/**
	 * A melted shape of frosted liquid glass (as panel() draws in the Glass style) under the tint; false without the world
	 * behind it: nothing is drawn then.
	 */
	public static boolean meltedGlass(DrawContext ctx, float x, float y, float w, float h, float radius, int mask, float extra, int tint) {
		return reglassShape(ctx, x, y, w, h, radius, extra, 128 + 7, mask, tint);
	}

	/** A UI panel (fill and rim, no shadow) drawn in the Theme style: Normal (solid black) or Glass (frosted liquid glass). */
	public static void panel(DrawContext ctx, float x, float y, float w, float h, float radius) {
		panel(ctx, x, y, w, h, radius, 0, 0);
	}

	public static void panel(DrawContext ctx, float x, float y, float w, float h, float radius, int corners) {
		panel(ctx, x, y, w, h, radius, corners, 0);
	}

	/** flags: ShapeElement.LIT lets the surface and its rim catch the cursor light. */
	public static void panel(DrawContext ctx, float x, float y, float w, float h, float radius, int corners, int flags) {
		int surface = ShapeElement.FILL | ShapeElement.MATTE | flags;
		if (Theme.style() == Theme.Style.GLASS) {
			// The glass draws its own rim, lit where it faces the light; without the world behind it a plain fill whose fine
			// outline keeps its edge, lit from the top left and fading towards the bottom right.
			if (reglass(ctx, x, y, w, h, radius, corners, Theme.smoke(), 0f, 0f, 1f)) return;
			int smoke = ColorUtil.withAlpha(Theme.frostTint(), 225);
			shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, 0, surface, corners, smoke, smoke, smoke, smoke);
			int lit = ColorUtil.withAlpha(0xFFFFFF, 84);
			int side = ColorUtil.withAlpha(0xFFFFFF, 44);
			int shade = ColorUtil.withAlpha(0xFFFFFF, 16);
			shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, 1f, ShapeElement.OUTLINE | flags, corners,
				lit, side, shade, side);
			return;
		}
		// One flat black: no gradient, no gloss.
		int fill = Theme.solidPanel();
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, 0, surface, corners, fill, fill, fill, fill);
		// Thin, even rim: a soft edge all around instead of a glossy highlight on top.
		int rim = Theme.outline();
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, 1f, ShapeElement.OUTLINE | flags, corners,
			rim, rim, rim, rim);
	}

	/** A matte sub-surface (card, sidebar, well) of one even colour; flags as for panel(). */
	public static void matte(DrawContext ctx, float x, float y, float w, float h, float radius, int color, int flags) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, 0, ShapeElement.FILL | ShapeElement.MATTE | flags, 0,
			color, color, color, color);
	}

	/** One pixel rim around a rounded rectangle, even all round; with ShapeElement.LIT it brightens where the cursor is. */
	public static void rim(DrawContext ctx, float x, float y, float w, float h, float radius, int color, int flags) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), x, y, w, h, radius, 0, 1f, ShapeElement.OUTLINE | flags, 0,
			color, color, color, color);
	}

	/** A texture (album art) filling a rounded rectangle; color tints it and carries its opacity (white = unchanged). */
	public static void image(DrawContext ctx, TextureSetup texture, float x, float y, float w, float h, float radius, int color) {
		image(ctx, texture, x, y, w, h, radius, color, 0f, 0f, 1f, 1f, 0);
	}

	/** The texture region (u0, v0)-(u1, v1) (0 to 1) filling a rounded rectangle; flags: corner mask (0 = all) | ImageElement.PIXEL_ART. */
	public static void image(DrawContext ctx, TextureSetup texture, float x, float y, float w, float h, float radius, int color,
							 float u0, float v0, float u1, float v1, int flags) {
		if (w <= 0 || h <= 0) return;
		color = a(color);
		if ((color >>> 24) == 0) return;
		Matrix3x2f pose = pose(ctx);
		ScreenRect scissor = scissor(ctx);
		float pad = ImageElement.PAD;
		ScreenRect bounds = bounds(x - pad, y - pad, w + pad * 2, h + pad * 2, pose, scissor);
		if (bounds == null) return;
		submit(ctx, new ImageElement(V1zirPipelines.IMAGE, texture, pose, scissor, bounds,
			x, y, w, h, radius, color, u0, v0, u1, v1, flags));
	}

	/**
	 * A title screen wallpaper (a WallpaperTarget's texture) filling a rounded rectangle with the menu's cinematic finish;
	 * color dims it (white = unchanged) and carries its opacity. corners as for round() (0 = all).
	 */
	public static void wallpaper(DrawContext ctx, TextureSetup texture, float x, float y, float w, float h, float radius, int corners, int color) {
		color = a(color);
		if (w <= 0 || h <= 0 || texture == null || (color >>> 24) == 0) return;
		Matrix3x2f pose = pose(ctx);
		ScreenRect scissor = scissor(ctx);
		ScreenRect bounds = bounds(x - 1, y - 1, w + 2, h + 2, pose, scissor);
		if (bounds == null) return;
		submit(ctx, new MenuBackgroundElement(texture, pose, scissor, bounds, x, y, w, h, radius, corners, color));
	}

	/** Arc of a ring (progress indicators): thickness inside the radius, swept clockwise from twelve o'clock, round caps. */
	public static void arc(DrawContext ctx, float cx, float cy, float radius, float thickness, float sweep, int color) {
		if (sweep <= 0f) return;
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), cx - radius, cy - radius, radius * 2, radius * 2, radius,
			Math.min(sweep, 1f) * 360f, thickness, ShapeElement.ARC, 0, color, color, color, color);
	}

	/**
	 * A piece of a ring as a tile bent along it: thickness inside the radius, clockwise from twelve o'clock over degrees,
	 * its corners rounded by corner.
	 */
	public static void arcTile(DrawContext ctx, float cx, float cy, float radius, float thickness, float degrees, float corner, int color) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), cx - radius, cy - radius, radius * 2, radius * 2, radius,
			degrees, thickness, ShapeElement.ARC, halves(corner), color, color, color, color);
	}

	/** arcTile() of liquid glass under the tint, frost (0 to 1) as for reglass(); false without the world behind it. */
	public static boolean arcGlass(DrawContext ctx, float cx, float cy, float radius, float thickness, float degrees, float corner, int tint, float frost) {
		return reglassShape(ctx, cx - radius, cy - radius, radius * 2, radius * 2, thickness, degrees, 144 + Math.round(7f * frost), halves(corner), tint);
	}

	private static int halves(float corner) {
		return Math.max(1, Math.min(126, Math.round(corner * 2f)));
	}

	/**
	 * The emote wheel's surface: a ring (its outer radius, its width) round a disc, one colour; with a line width only
	 * its outline. They melt into one where they come near each other, and with drop (0 to 1) the disc reaches out
	 * towards twelve o'clock, at 1 up to the ring.
	 */
	public static void wheel(DrawContext ctx, float cx, float cy, float radius, float width, float disc, float drop, float line, int color) {
		shape(ctx, V1zirPipelines.SHAPE, TextureSetup.empty(), cx - radius, cy - radius, radius * 2, radius * 2, width, disc, line,
			ShapeElement.WHEEL, Math.round(100f * Math.max(0f, Math.min(1f, drop))), color, color, color, color);
	}

	/** wheel() of frosted liquid glass under the tint; false without the world behind it. */
	public static boolean wheelGlass(DrawContext ctx, float cx, float cy, float radius, float width, float disc, float drop, int tint) {
		return reglassShape(ctx, cx - radius, cy - radius, radius * 2, radius * 2, width, disc, 160 + 7,
			Math.round(100f * Math.max(0f, Math.min(1f, drop))), tint);
	}

	// ------------------------------------------------------------------ text

	public static final class TextStyle {
		public int color = 0xFFFFFFFF;
		public int colorEnd = 0;
		public float weight = 0.02f;
		public float softness = 0f;
		public float letterSpacing = 0f;
		public boolean shadow;
		public int shadowColor = 0x90000000;
		/** Colour the glyphs take left of sweepX, blending over sweepSoftness pixels (karaoke fill); 0 turns it off. */
		public int sweepColor;
		public float sweepX;
		public float sweepSoftness = 6f;
		/** Glyphs fade out over fadeWidth pixels towards fadeLeft and fadeRight (marquee edges); 0 turns it off. */
		public float fadeLeft;
		public float fadeRight;
		public float fadeWidth;
		/**
		 * A liquid gradient (core/gui_sdf_liquid): its colours, color and colorEnd (or color alone), and a soft light
		 * tint of them flow through the letters like a liquid, slowly and without an edge. Without the sweep fill and
		 * the edge fade.
		 */
		public boolean liquid;
		/**
		 * Letters cast in liquid glass (core/gui_sdf_glass), for big ones: the world behind them, bent in along their
		 * strokes, under color at this strength (0 to 1); 0 turns it off, and without a world behind them to show they are
		 * plain color. Without the sweep fill and the edge fade.
		 */
		public float glass;

		public static TextStyle of(int color) {
			TextStyle style = new TextStyle();
			style.color = color;
			return style;
		}

		public TextStyle gradient(int end) {
			this.colorEnd = end;
			return this;
		}

		public TextStyle weight(float weight) {
			this.weight = weight;
			return this;
		}

		public TextStyle soft(float softness) {
			this.softness = softness;
			return this;
		}

		public TextStyle spacing(float spacing) {
			this.letterSpacing = spacing;
			return this;
		}

		public TextStyle shadow() {
			this.shadow = true;
			return this;
		}

		public TextStyle shadow(int color) {
			this.shadow = true;
			this.shadowColor = color;
			return this;
		}

		public TextStyle liquid() {
			this.liquid = true;
			return this;
		}

		public TextStyle glass(float strength) {
			this.glass = strength;
			return this;
		}

		public TextStyle sweep(int color, float x, float softness) {
			this.sweepColor = color;
			this.sweepX = x;
			this.sweepSoftness = Math.max(0.5f, softness);
			return this;
		}

		public TextStyle fadeEdges(float left, float right, float width) {
			this.fadeLeft = left;
			this.fadeRight = right;
			this.fadeWidth = width;
			return this;
		}
	}

	/** Draws text with its top-left at (x, y). Returns the text width. */
	public static float text(DrawContext ctx, SdfFont font, String text, float x, float y, float size, int color) {
		PLAIN.color = color;
		return text(ctx, font, text, x, y, size, PLAIN);
	}

	public static float text(DrawContext ctx, SdfFont font, String text, float x, float y, float size, TextStyle style) {
		if (text == null || text.isEmpty()) return 0;
		if (style.shadow) {
			SHADOW.color = style.shadowColor;
			SHADOW.weight = style.weight + 0.04f;
			SHADOW.softness = 0.12f + style.softness;
			SHADOW.letterSpacing = style.letterSpacing;
			SHADOW.fadeEdges(style.fadeLeft, style.fadeRight, style.fadeWidth);
			float off = Math.max(0.5f, size * 0.06f);
			emitText(ctx, font, text, x + off * 0.4f, y + off, size, SHADOW);
		}
		return emitText(ctx, font, text, x, y, size, style);
	}

	public static float textCentered(DrawContext ctx, SdfFont font, String text, float centerX, float y, float size, int color) {
		float w = font.width(text, size);
		text(ctx, font, text, centerX - w / 2f, y, size, color);
		return w;
	}

	public static float textCentered(DrawContext ctx, SdfFont font, String text, float centerX, float y, float size, TextStyle style) {
		float w = font.width(text, size, style.letterSpacing);
		text(ctx, font, text, centerX - w / 2f, y, size, style);
		return w;
	}

	/** Top coordinate that optically centres capital letters around centerY. */
	public static float middle(SdfFont font, float centerY, float size) {
		return centerY + font.capHeight(size) / 2f - font.ascent(size);
	}

	/** Text vertically centred (by cap height) on centerY. */
	public static float textMiddle(DrawContext ctx, SdfFont font, String text, float x, float centerY, float size, int color) {
		return text(ctx, font, text, x, middle(font, centerY, size), size, color);
	}

	public static float textMiddle(DrawContext ctx, SdfFont font, String text, float x, float centerY, float size, TextStyle style) {
		return text(ctx, font, text, x, middle(font, centerY, size), size, style);
	}

	/**
	 * How much bolder than Lucide's own strokes the icons drawn in one colour are (SDF weight, 0 for as drawn). A screen
	 * sets it while it draws and puts it back to 0 after.
	 */
	public static void setIconWeight(float weight) {
		ICON.weight = weight;
	}

	/** Draws an icon glyph centred at (cx, cy). */
	public static void icon(DrawContext ctx, int codepoint, float cx, float cy, float size, int color) {
		ICON.color = color;
		icon(ctx, codepoint, cx, cy, size, ICON);
	}

	public static void icon(DrawContext ctx, int codepoint, float cx, float cy, float size, TextStyle style) {
		SdfFont font = Fonts.icons();
		SdfFont.Glyph glyph = font.glyph(codepoint);
		float k = font.k(size);
		// Centre the visible bitmap (minus the SDF padding) instead of the advance box.
		float gx = (glyph.x0() + glyph.x1()) * 0.5f * k;
		float gy = (glyph.y0() + glyph.y1()) * 0.5f * k;
		emitText(ctx, font, Icons.str(codepoint), cx - gx, cy - gy - font.ascent(size), size, style);
	}

	/**
	 * Draws one piece of an icon made of pieces (the Icons PIECE glyphs): those keep the 24-unit grid of Lucide's SVGs
	 * instead of being centred on their own, so the pieces of an icon drawn for the same (cx, cy) and size line up, the
	 * grid's middle (12, 12) on (cx, cy).
	 */
	public static void iconPiece(DrawContext ctx, int codepoint, float cx, float cy, float size, TextStyle style) {
		SdfFont font = Fonts.icons();
		float unit = size / 24f;
		// The glyph's origin is the grid's bottom-left corner (0, 24): 12 units left of and 12 units below the middle.
		emitText(ctx, font, Icons.str(codepoint), cx - 12f * unit, cy + 12f * unit - font.ascent(size), size, style);
	}

	private static float emitText(DrawContext ctx, SdfFont font, String text, float x, float y, float size, TextStyle style) {
		float k = font.k(size);
		float baseline = y + font.ascent(size);
		float totalWidth = style.colorEnd != 0 ? Math.max(font.width(text, size, style.letterSpacing), 1f) : 1f;
		Matrix3x2f pose = pose(ctx);
		ScreenRect scissor = scissor(ctx);

		runCount = 0;
		Run current = null;
		float penX = x;
		SdfFont.Glyph prev = null;
		for (int i = 0; i < text.length(); ) {
			int cp = text.codePointAt(i);
			i += Character.charCount(cp);
			SdfFont.Glyph g = font.glyph(cp);
			if (prev != null) penX += prev.font().kerning(prev, g) * k + style.letterSpacing;
			if (g.visible()) {
				float gk = g.font() == font ? k : g.font().k(size);
				float x0 = penX + g.x0() * gk;
				float x1 = penX + g.x1() * gk;
				float y0 = baseline + g.y0() * gk;
				float y1 = baseline + g.y1() * gk;
				int left = style.color;
				int right = style.color;
				if (style.colorEnd != 0) {
					left = ColorUtil.lerp(style.color, style.colorEnd, (x0 - x) / totalWidth);
					right = ColorUtil.lerp(style.color, style.colorEnd, (x1 - x) / totalWidth);
				}
				if (style.sweepColor != 0 || style.fadeWidth > 0f) {
					left = shade(style, left, x0);
					right = shade(style, right, x1);
				}
				if (current == null || current.page != g.page()) current = run(g.page());
				current.add(x0, y0, x1, y1, g.u0(), g.v0(), g.u1(), g.v1(), a(left), a(right));
			}
			penX += g.advance() * (g.font() == font ? k : g.font().k(size));
			prev = g;
		}
		int weight = Math.round(style.weight * 256f);
		int softness = Math.round(style.softness * 256f);
		boolean glass = style.glass > 0f && BackdropBlur.available();
		for (int r = 0; r < runCount; r++) {
			Run run = runs[r];
			ScreenRect bounds = bounds(run.minX, run.minY, run.maxX - run.minX, run.maxY - run.minY, pose, scissor);
			if (bounds == null) continue;
			TextureSetup setup = AtlasTexture.prepare(run.page);
			if (style.liquid) {
				submit(ctx, new LiquidTextElement(V1zirPipelines.TEXT_LIQUID, setup, pose, scissor, bounds,
					Arrays.copyOf(run.quads, run.count * 8), run.count, a(style.color), a(style.colorEnd != 0 ? style.colorEnd : style.color),
					weight, softness, x, baseline, Math.max(font.capHeight(size), 0.5f)));
				continue;
			}
			if (glass) {
				// The strokes bend in the world from a little further in, so the blur must reach past the letters.
				float reach = 0.05f * V1zir.mc().getWindow().getScaledHeight();
				ScreenRect sampled = bounds(run.minX - reach, run.minY - reach, run.maxX - run.minX + 2f * reach,
					run.maxY - run.minY + 2f * reach, pose, null);
				BackdropBlur.request(sampled != null ? sampled : bounds);
				TextureSetup world = BackdropBlur.glassSetup();
				submit(ctx, new GlassTextElement(V1zirPipelines.TEXT_GLASS,
					new TextureSetup(setup.texure0(), world.texure0(), world.texure1(), setup.sampler0(), world.sampler0(), world.sampler1()),
					pose, scissor, bounds, Arrays.copyOf(run.quads, run.count * 8), run.count, a(style.color), weight,
					Math.round(style.glass * 256f), baseline, Math.max(font.capHeight(size), 0.5f)));
				continue;
			}
			// The element keeps exact-size copies; the scratch run is reused by the next string.
			submit(ctx, new TextElement(V1zirPipelines.TEXT, setup, pose, scissor, bounds,
				Arrays.copyOf(run.quads, run.count * 8), Arrays.copyOf(run.colors, run.count * 2), run.count, weight, softness));
		}
		return penX - x;
	}

	/** The scratch run of this string for the atlas page, started on first use. */
	private static Run run(GlyphAtlas page) {
		for (int r = 0; r < runCount; r++) if (runs[r].page == page) return runs[r];
		if (runCount == runs.length) {
			runs = Arrays.copyOf(runs, runs.length * 2);
			for (int r = runCount; r < runs.length; r++) runs[r] = new Run();
		}
		Run run = runs[runCount++];
		run.start(page);
		return run;
	}

	/** Applies the style's sweep and edge fade to a glyph edge colour at x. */
	private static int shade(TextStyle style, int color, float x) {
		if (style.sweepColor != 0) {
			color = ColorUtil.lerp(color, style.sweepColor, Math.max(0f, Math.min(1f, (style.sweepX - x) / style.sweepSoftness + 0.5f)));
		}
		if (style.fadeWidth > 0f) {
			color = ColorUtil.fade(color, Math.min(x - style.fadeLeft, style.fadeRight - x) / style.fadeWidth);
		}
		return color;
	}

	private static final class Run {
		GlyphAtlas page;
		float[] quads = new float[256];
		int[] colors = new int[64];
		int count;
		float minX;
		float minY;
		float maxX;
		float maxY;

		void start(GlyphAtlas page) {
			this.page = page;
			count = 0;
			minX = Float.MAX_VALUE;
			minY = Float.MAX_VALUE;
			maxX = -Float.MAX_VALUE;
			maxY = -Float.MAX_VALUE;
		}

		void add(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int left, int right) {
			if ((count + 1) * 8 > quads.length) {
				quads = Arrays.copyOf(quads, quads.length * 2);
				colors = Arrays.copyOf(colors, colors.length * 2);
			}
			int q = count * 8;
			quads[q] = x0;
			quads[q + 1] = y0;
			quads[q + 2] = x1;
			quads[q + 3] = y1;
			quads[q + 4] = u0;
			quads[q + 5] = v0;
			quads[q + 6] = u1;
			quads[q + 7] = v1;
			colors[count * 2] = left;
			colors[count * 2 + 1] = right;
			count++;
			minX = Math.min(minX, x0);
			minY = Math.min(minY, y0);
			maxX = Math.max(maxX, x1);
			maxY = Math.max(maxY, y1);
		}
	}
}
