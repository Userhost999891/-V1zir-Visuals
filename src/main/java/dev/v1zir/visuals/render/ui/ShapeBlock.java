package dev.v1zir.visuals.render.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.v1zir.visuals.render.V1zirPipelines;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.BufferAllocator;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Plain shapes put together into one GUI element (Render2D.gather) that keeps their vertices: drawn again in later
 * frames (Render2D.draw) it costs a copy of them and nothing else. For what is made of hundreds of shapes and changes
 * seldom, or no faster than the screen can show. All of its shapes share one scissor. Render thread only.
 */
public final class ShapeBlock implements SimpleGuiElementRenderState {
	/** Something the vertices can be copied into as they are (BufferBuilderMixin). */
	public interface Sink {
		/** Appends count finished vertices of the shapes' format; false (and nothing done) if it holds another. */
		boolean v1zir$append(long address, int count, RenderPipeline pipeline);
	}

	@Nullable
	private static BufferAllocator scratch;
	private final List<ShapeElement> shapes = new ArrayList<>();
	@Nullable
	private ByteBuffer vertices;
	private int count;
	@Nullable
	private ScreenRect scissor;
	@Nullable
	private ScreenRect bounds;

	void clear() {
		shapes.clear();
		count = 0;
		scissor = null;
		bounds = null;
	}

	void add(ShapeElement shape) {
		shapes.add(shape);
	}

	/** Writes the gathered shapes' vertices down and measures the box around them. */
	void pack() {
		if (shapes.isEmpty()) return;
		int left = Integer.MAX_VALUE;
		int top = Integer.MAX_VALUE;
		int right = Integer.MIN_VALUE;
		int bottom = Integer.MIN_VALUE;
		if (scratch == null) scratch = new BufferAllocator(1 << 16);
		BufferBuilder builder = new BufferBuilder(scratch, V1zirPipelines.SHAPE.getVertexFormatMode(), V1zirPipelines.SHAPE.getVertexFormat());
		for (ShapeElement shape : shapes) {
			shape.setupVertices(builder);
			ScreenRect box = shape.bounds();
			left = Math.min(left, box.getLeft());
			top = Math.min(top, box.getTop());
			right = Math.max(right, box.getRight());
			bottom = Math.max(bottom, box.getBottom());
		}
		scissor = shapes.getFirst().scissorArea();
		bounds = new ScreenRect(left, top, right - left, bottom - top);
		try (BuiltBuffer built = builder.end()) {
			ByteBuffer data = built.getBuffer();
			if (vertices == null || vertices.capacity() < data.remaining()) vertices = BufferUtils.createByteBuffer(data.remaining() + data.remaining() / 4);
			MemoryUtil.memCopy(MemoryUtil.memAddress(data), MemoryUtil.memAddress0(vertices), data.remaining());
			count = built.getDrawParameters().vertexCount();
		}
	}

	@Override
	public void setupVertices(VertexConsumer consumer) {
		if (count == 0) return;
		if (vertices != null && consumer instanceof Sink sink && sink.v1zir$append(MemoryUtil.memAddress0(vertices), count, V1zirPipelines.SHAPE)) return;
		for (ShapeElement shape : shapes) shape.setupVertices(consumer);
	}

	@Override
	public RenderPipeline pipeline() {
		return V1zirPipelines.SHAPE;
	}

	@Override
	public TextureSetup textureSetup() {
		return TextureSetup.empty();
	}

	@Override
	@Nullable
	public ScreenRect scissorArea() {
		return scissor;
	}

	/** Null while there is nothing in it. */
	@Override
	@Nullable
	public ScreenRect bounds() {
		return bounds;
	}
}
