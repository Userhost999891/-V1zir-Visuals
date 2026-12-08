package dev.v1zir.visuals.render.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

/**
 * A run of SDF glyph quads in a liquid gradient (V1zirPipelines.TEXT_LIQUID, core/gui_sdf_liquid): its colours from
 * and to, and a light tint of them, flow through the letters, worked out for each pixel by the shader.
 * quads: x0, y0, x1, y1, u0, v0, u1, v1 per glyph. Each vertex carries its place on the text in cap heights (unit):
 * across from left in its z, up from baseline (halved, as a normal holds -1 to 1) in its normal's x; the second colour
 * in UV1.
 */
public record LiquidTextElement(
	RenderPipeline pipeline,
	TextureSetup textureSetup,
	Matrix3x2f pose,
	@Nullable ScreenRect scissorArea,
	@Nullable ScreenRect bounds,
	float[] quads,
	int count,
	int from,
	int to,
	int weight,
	int softness,
	float left,
	float baseline,
	float unit
) implements SimpleGuiElementRenderState {
	/** Vertices are set up on the render thread only. */
	private static final Vector2f AT = new Vector2f();

	@Override
	public void setupVertices(VertexConsumer vertices) {
		// The second colour as two shorts: red and green, blue and alpha.
		int rg = (to >>> 8) & 0xFFFF;
		int ba = (to & 0xFF) << 8 | to >>> 24;
		for (int i = 0; i < count; i++) {
			int q = i * 8;
			float x0 = quads[q];
			float y0 = quads[q + 1];
			float x1 = quads[q + 2];
			float y1 = quads[q + 3];
			float u0 = quads[q + 4];
			float v0 = quads[q + 5];
			float u1 = quads[q + 6];
			float v1 = quads[q + 7];
			corner(vertices, x0, y0, u0, v0, rg, ba);
			corner(vertices, x0, y1, u0, v1, rg, ba);
			corner(vertices, x1, y1, u1, v1, rg, ba);
			corner(vertices, x1, y0, u1, v0, rg, ba);
		}
	}

	private void corner(VertexConsumer vertices, float x, float y, float u, float v, int rg, int ba) {
		pose.transformPosition(x, y, AT);
		float across = (x - left) / unit;
		float up = (baseline - y) / unit * 0.5f;
		vertices.vertex(AT.x, AT.y, across).color(from).texture(u, v).overlay(rg, ba).light(weight, softness).normal(up, 0f, 0f);
	}
}
