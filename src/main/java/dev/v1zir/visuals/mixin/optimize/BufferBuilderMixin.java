package dev.v1zir.visuals.mixin.optimize;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.v1zir.visuals.render.ui.ShapeBlock;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.util.BufferAllocator;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Vertices that are finished already (ShapeBlock) go into the buffer in one copy instead of one by one. */
@Mixin(BufferBuilder.class)
public abstract class BufferBuilderMixin implements ShapeBlock.Sink {
	@Shadow
	@Final
	private BufferAllocator allocator;
	@Shadow
	@Final
	private VertexFormat vertexFormat;
	@Shadow
	@Final
	private VertexFormat.DrawMode drawMode;
	@Shadow
	private int vertexCount;
	@Shadow
	private long vertexPointer;
	@Shadow
	private int currentMask;
	@Shadow
	private boolean building;

	@Shadow
	protected abstract void endVertex();

	@Override
	public boolean v1zir$append(long address, int count, RenderPipeline pipeline) {
		if (!building || drawMode != pipeline.getVertexFormatMode() || vertexFormat != pipeline.getVertexFormat() || vertexCount + count >= 0xFFFFFF) return false;
		endVertex();
		int size = vertexFormat.getVertexSize();
		long at = allocator.allocate(count * size);
		MemoryUtil.memCopy(address, at, (long) count * size);
		vertexCount += count;
		vertexPointer = at + (long) (count - 1) * size;
		currentMask = 0;
		return true;
	}
}
