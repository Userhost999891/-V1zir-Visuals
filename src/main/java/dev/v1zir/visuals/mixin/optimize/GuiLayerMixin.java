package dev.v1zir.visuals.mixin.optimize;

import dev.v1zir.visuals.optimize.GuiLayer;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fast GUI layers ({@link GuiLayersMixin}): what each layer remembers for it. */
@Mixin(GuiRenderState.Layer.class)
public abstract class GuiLayerMixin implements GuiLayer {
	@Unique
	private int v1zir$height;
	@Unique
	private int v1zir$left = Integer.MAX_VALUE;
	@Unique
	private int v1zir$top = Integer.MAX_VALUE;
	@Unique
	private int v1zir$right = Integer.MIN_VALUE;
	@Unique
	private int v1zir$bottom = Integer.MIN_VALUE;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void v1zir$placed(GuiRenderState.Layer parent, CallbackInfo ci) {
		v1zir$height = parent == null ? 0 : ((GuiLayer) parent).v1zir$height() + 1;
	}

	@Override
	public int v1zir$height() {
		return v1zir$height;
	}

	@Override
	public void v1zir$include(ScreenRect bounds) {
		v1zir$left = Math.min(v1zir$left, bounds.getLeft());
		v1zir$top = Math.min(v1zir$top, bounds.getTop());
		v1zir$right = Math.max(v1zir$right, bounds.getRight());
		v1zir$bottom = Math.max(v1zir$bottom, bounds.getBottom());
	}

	@Override
	public boolean v1zir$near(ScreenRect bounds) {
		return bounds.getLeft() < v1zir$right && bounds.getRight() > v1zir$left && bounds.getTop() < v1zir$bottom && bounds.getBottom() > v1zir$top;
	}
}
