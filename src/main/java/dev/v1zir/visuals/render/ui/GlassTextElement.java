package dev.v1zir.visuals.render.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

/**
 * A run of SDF glyph quads cast in liquid glass (V1zirPipelines.TEXT_GLASS, core/gui_sdf_glass): the world behind them,
 * bent in along the strokes' edges, under a tint. quads: x0, y0, x1, y1, u0, v0, u1, v1 per glyph. tint carries the
 * text's opacity in its alpha; how strong it lies over the glass (strength) travels beside the weight, and the height of
 * each corner over the baseline, in cap heights (unit), in UV1.
 */
public record GlassTextElement(
	RenderPipeline pipeline,
	TextureSetup textureSetup,
	Matrix3x2f pose,
	@Nullable ScreenRect scissorArea,
	@Nullable ScreenRect bounds,
	float[] quads,
	int count,
	int tint,
	int weight,
	int strength,
	float baseline,
	float unit
) implements SimpleGuiElementRenderState {
	@Override
	public void setupVertices(VertexConsumer vertices) {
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
			int top = Math.round((baseline - y0) / unit * 256f);
			int bottom = Math.round((baseline - y1) / unit * 256f);
			corner(vertices, x0, y0, u0, v0, top);
			corner(vertices, x0, y1, u0, v1, bottom);
			corner(vertices, x1, y1, u1, v1, bottom);
			corner(vertices, x1, y0, u1, v0, top);
		}
	}

	private void corner(VertexConsumer vertices, float x, float y, float u, float v, int height) {
		vertices.vertex(pose, x, y).color(tint).texture(u, v).overlay(height, 0).light(weight, strength).normal(0f, 0f, 1f);
	}
}
