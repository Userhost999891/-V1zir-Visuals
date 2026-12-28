package dev.v1zir.visuals.mixin.optimize;

import dev.v1zir.visuals.optimize.GuiGrid;
import dev.v1zir.visuals.optimize.GuiLayer;
import dev.v1zir.visuals.optimize.GuiLayers;
import dev.v1zir.visuals.optimize.Optimizations;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.TexturedQuadGuiElementRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Fast GUI layers: the game puts each element of a frame's GUI into the lowest layer over everything it overlaps, and
 * looks for that layer from the top down, testing the element against every element before it: a HUD or a menu of
 * hundreds of them costs hundreds of thousands of tests a frame. Here a coarse grid over the screen (GuiGrid) remembers
 * the highest layer with something in each of its cells, so the search begins at the first layer the element can
 * overlap at all, and a layer is only looked through where its elements' box reaches the element. Every element ends
 * up in the very layer it did before.
 */
@Mixin(GuiRenderState.class)
public abstract class GuiLayersMixin implements GuiLayers {
	@Shadow
	@Final
	private List<GuiRenderState.Layer> rootLayers;
	@Shadow
	@Final
	private Set<Object> itemModelKeys;
	@Shadow
	private int blurLayer;
	@Shadow
	private GuiRenderState.Layer currentLayer;

	@Shadow
	public abstract void createNewRootLayer();

	@Shadow
	public abstract void goUpLayer();

	@Shadow
	protected abstract boolean anyIntersect(ScreenRect bounds, List<? extends GuiElementRenderState> elements);

	/** The layers over the current root one, by their height; empty while the game's own search is kept. */
	@Unique
	private List<GuiRenderState.Layer> v1zir$layers;
	@Unique
	private GuiGrid v1zir$grid;

	@Inject(method = "createNewRootLayer", at = @At("RETURN"))
	private void v1zir$root(CallbackInfo ci) {
		if (v1zir$layers == null) {
			v1zir$layers = new ArrayList<>();
			v1zir$grid = new GuiGrid();
		}
		v1zir$layers.clear();
		if (!Optimizations.layers()) return;
		v1zir$grid.clear();
		v1zir$layers.add(currentLayer);
	}

	/** Whether the layer is one of the current root's, which the grid knows. */
	@Unique
	private boolean v1zir$known(GuiRenderState.Layer layer) {
		int height = ((GuiLayer) (Object) layer).v1zir$height();
		if (height == v1zir$layers.size() && height > 0 && layer.parent == v1zir$layers.get(height - 1)) v1zir$layers.add(layer);
		return height < v1zir$layers.size() && v1zir$layers.get(height) == layer;
	}

	@Inject(method = "findAndGoToLayerIntersecting", at = @At("HEAD"), cancellable = true)
	private void v1zir$find(ScreenRect bounds, CallbackInfo ci) {
		if (v1zir$layers == null || v1zir$layers.isEmpty()) return;
		ci.cancel();
		for (int height = v1zir$grid.highest(bounds); height >= 0; height--) {
			GuiRenderState.Layer layer = v1zir$layers.get(height);
			if (!((GuiLayer) (Object) layer).v1zir$near(bounds)) continue;
			if (anyIntersect(bounds, layer.simpleElementRenderStates) || anyIntersect(bounds, layer.itemElementRenderStates)
				|| anyIntersect(bounds, layer.textElementRenderStates) || anyIntersect(bounds, layer.specialElementRenderStates)) {
				currentLayer = layer;
				goUpLayer();
				return;
			}
		}
		currentLayer = v1zir$layers.getFirst();
	}

	/** The element is about to be put into the current layer. */
	@Inject(method = "findAndGoToLayerToAdd", at = @At("RETURN"))
	private void v1zir$added(GuiElementRenderState element, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ()) v1zir$mark(element.bounds());
	}

	@Inject(method = "addSimpleElementToCurrentLayer", at = @At("HEAD"))
	private void v1zir$addedHere(TexturedQuadGuiElementRenderState element, CallbackInfo ci) {
		if (element.bounds() != null) v1zir$mark(element.bounds());
	}

	@Unique
	private void v1zir$mark(ScreenRect bounds) {
		if (v1zir$layers == null || v1zir$layers.isEmpty() || !v1zir$known(currentLayer)) return;
		GuiLayer layer = (GuiLayer) (Object) currentLayer;
		layer.v1zir$include(bounds);
		v1zir$grid.mark(bounds, layer.v1zir$height());
	}

	// HUD at screen rate (HudLayer).

	@Override
	public List<GuiRenderState.Layer> v1zir$roots() {
		return rootLayers;
	}

	@Override
	public boolean v1zir$blurs() {
		return blurLayer != Integer.MAX_VALUE;
	}

	@Override
	public void v1zir$take(GuiRenderState other) {
		GuiLayersMixin from = (GuiLayersMixin) (Object) other;
		if (from.blurLayer != Integer.MAX_VALUE) blurLayer = rootLayers.size() + from.blurLayer;
		rootLayers.addAll(from.rootLayers);
		itemModelKeys.addAll(from.itemModelKeys);
		// What is drawn from here on lies over all of it.
		createNewRootLayer();
		other.clear();
	}
}
