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
 * A run of SDF glyph quads that shines (V1zirPipelines.TEXT_SHINE, core/gui_sdf_shine): its colours from and to flow
 * along the text, and a band of light sweeps across it now and then, worked out for each pixel by the shader.
 * quads: x0, y0, x1, y1, u0, v0, u1, v1 per glyph. The place along the text, 0 at its left on the baseline and 1 at its
 * right at cap height, leaning by lean (x per y), travels in each vertex's z; the second colour in UV1.
 */
public record ShineTextElement(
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
	float lean,
	float span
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
		float along = (x - left + (baseline - y) * lean) / span;
		vertices.vertex(AT.x, AT.y, along).color(from).texture(u, v).overlay(rg, ba).light(weight, softness).normal(0f, 0f, 1f);
	}
}
