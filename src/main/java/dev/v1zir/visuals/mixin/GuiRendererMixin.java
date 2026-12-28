package dev.v1zir.visuals.mixin;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.v1zir.visuals.gui.FadedPicture;
import dev.v1zir.visuals.gui.PicturePool;
import dev.v1zir.visuals.optimize.GpuTimer;
import dev.v1zir.visuals.optimize.HitchMonitor;
import dev.v1zir.visuals.optimize.HudLayer;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.gui.clickgui.WindowTransition;
import dev.v1zir.visuals.render.FrameUniforms;
import dev.v1zir.visuals.render.GuiCapture;
import dev.v1zir.visuals.render.V1zirPipelines;
import dev.v1zir.visuals.render.WorldPlane;
import dev.v1zir.visuals.render.wallpaper.WallpaperRenderer;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.render.VertexConsumerProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
	@Shadow
	@Final
	private GuiRenderState state;
	@Shadow
	@Final
	private VertexConsumerProvider.Immediate vertexConsumers;
	@Shadow
	@Final
	private List<GuiRenderer.Draw> draws;

	/** When this frame's GUI began to be drawn (HitchMonitor). */
	@Unique
	private long v1zir$begun;
	/** This renderer's entity pictures, each with a renderer that keeps a texture of its size (PicturePool). */
	@Unique
	private PicturePool v1zir$pictures;

	@Inject(method = "prepareSpecialElements", at = @At("HEAD"))
	private void v1zir$picturesBegin(CallbackInfo ci) {
		if (v1zir$pictures == null) v1zir$pictures = new PicturePool(vertexConsumers);
		v1zir$pictures.beginFrame();
	}

	@Inject(method = "prepareSpecialElements", at = @At("RETURN"))
	private void v1zir$picturesEnd(CallbackInfo ci) {
		if (v1zir$pictures != null) v1zir$pictures.endFrame();
	}

	/** Entity pictures are drawn by the pool's renderers instead of those the game gives out in turn. */
	@Inject(method = "prepareSpecialElement", at = @At("HEAD"), cancellable = true)
	private void v1zir$picture(SpecialGuiElementRenderState element, int scale, CallbackInfo ci) {
		if (!(element instanceof EntityGuiElementRenderState picture) || v1zir$pictures == null) return;
		v1zir$pictures.render(picture, state, scale);
		ci.cancel();
	}

	/** An item goes out and comes in with the GUI it is on. */
	@ModifyConstant(method = "prepareItem", constant = @Constant(intValue = -1))
	private int v1zir$itemColor(int white, ItemGuiElementRenderState item) {
		return FadedPicture.color(item, white);
	}

	@Inject(method = "close", at = @At("RETURN"))
	private void v1zir$picturesClose(CallbackInfo ci) {
		if (v1zir$pictures != null) v1zir$pictures.close();
		v1zir$pictures = null;
	}

	/** Whether it does not draw the frame's own GUI: a picture of one (GuiCapture, HudLayer), or one hung in the world. */
	@Unique
	private boolean v1zir$apart() {
		return GuiCapture.isCapturing(this) || HudLayer.drawing(this) || WorldPlane.drawing(this) != null;
	}

	/** Runs before any GUI pass is opened: uniform buffers can be mapped and the blur can render. */
	@Inject(method = "render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", at = @At("HEAD"))
	private void v1zir$beforeGui(GpuBufferSlice fogBuffer, CallbackInfo ci) {
		if (v1zir$apart()) return;
		v1zir$begun = HitchMonitor.begin();
		FrameUniforms.gui();
		// The title screen wallpapers first: outside a world they are what glass panels blur.
		WallpaperRenderer.renderPending();
		if (WindowTransition.wantsBlur()) BackdropBlur.request();
		GpuTimer.begin(GpuTimer.BLUR);
		// What clear glass shows through: the frame as it is before the GUI.
		BackdropBlur.copySharpIfRequested();
		BackdropBlur.runIfRequested();
		GpuTimer.end(GpuTimer.BLUR);
		GpuTimer.begin(GpuTimer.GUI);
	}

	/** The click GUI's open and close animations composite over the finished GUI. */
	@Inject(method = "render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", at = @At("RETURN"))
	private void v1zir$afterGui(GpuBufferSlice fogBuffer, CallbackInfo ci) {
		if (v1zir$apart()) return;
		GpuTimer.end(GpuTimer.GUI);
		WindowTransition.afterGui(fogBuffer);
		HitchMonitor.end(HitchMonitor.DRAW, v1zir$begun);
	}

	/** GuiCapture's and HudLayer's own renderers draw into their pictures instead of the frame. */
	@ModifyVariable(
		method = "render(Ljava/util/function/Supplier;Lnet/minecraft/client/gl/Framebuffer;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;II)V",
		at = @At("HEAD"), argsOnly = true
	)
	private Framebuffer v1zir$captureTarget(Framebuffer framebuffer) {
		return GuiCapture.isCapturing(this) ? GuiCapture.target() : HudLayer.drawing(this) ? HudLayer.target() : framebuffer;
	}

	/** Binds the extra uniform blocks our GUI pipelines declare. */
	@Inject(
		method = "render(Lnet/minecraft/client/gui/render/GuiRenderer$Draw;Lcom/mojang/blaze3d/systems/RenderPass;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;drawIndexed(IIII)V")
	)
	private void v1zir$bindUniforms(GuiRenderer.Draw draw, RenderPass pass, GpuBuffer indexBuffer, VertexFormat.IndexType indexType, CallbackInfo ci) {
		RenderPipeline pipeline = draw.pipeline();
		WorldPlane plane = WorldPlane.drawing(this);
		if (plane != null) pass.setUniform("V1zirPlane", plane.cut(draw.scissorArea()));
		if (pipeline == V1zirPipelines.SHAPE || pipeline == V1zirPipelines.GLASS || pipeline == V1zirPipelines.REGLASS
			|| pipeline == V1zirPipelines.MENU_BACKGROUND || pipeline == V1zirPipelines.TEXT_LIQUID || pipeline == V1zirPipelines.TEXT_GLASS) {
			pass.setUniform("V1zirGui", plane != null ? plane.gui() : FrameUniforms.gui());
		}
	}

	// A GUI hung in the world (WorldPlane): the same elements under another projection, with pipelines that know the
	// world's depth, cut along the pane's own axes.

	@Inject(method = "renderPreparedDraws", at = @At("HEAD"))
	private void v1zir$planeCuts(GpuBufferSlice fogBuffer, CallbackInfo ci) {
		WorldPlane plane = WorldPlane.drawing(this);
		if (plane != null) plane.writeCuts(draws);
	}

	@ModifyArg(method = "renderPreparedDraws", at = @At(value = "INVOKE",
		target = "Lcom/mojang/blaze3d/systems/RenderSystem;setProjectionMatrix(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/systems/ProjectionType;)V"),
		index = 0)
	private GpuBufferSlice v1zir$planeProjection(GpuBufferSlice projection) {
		WorldPlane plane = WorldPlane.drawing(this);
		return plane != null ? plane.projection() : projection;
	}

	@ModifyArg(
		method = "render(Lnet/minecraft/client/gui/render/GuiRenderer$Draw;Lcom/mojang/blaze3d/systems/RenderPass;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V")
	)
	private RenderPipeline v1zir$planePipeline(RenderPipeline pipeline) {
		return WorldPlane.drawing(this) != null ? V1zirPipelines.inWorld(pipeline) : pipeline;
	}

	@Inject(method = "enableScissor", at = @At("HEAD"), cancellable = true)
	private void v1zir$planeScissor(ScreenRect area, RenderPass pass, CallbackInfo ci) {
		WorldPlane plane = WorldPlane.drawing(this);
		if (plane == null) return;
		plane.scissor(area, pass);
		ci.cancel();
	}
}
