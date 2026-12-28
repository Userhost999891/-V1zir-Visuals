package dev.v1zir.visuals.optimize;

import net.minecraft.client.gui.render.state.GuiRenderState;

import java.util.List;

/** A GUI's elements as HudLayer handles them (GuiLayersMixin). */
public interface GuiLayers {
	/** The layers that lie over all drawn before them, each with the ones over it. */
	List<GuiRenderState.Layer> v1zir$roots();

	/** Whether the game blurs what was drawn before some of them (its menu blur). */
	boolean v1zir$blurs();

	/** Puts everything in the other GUI over everything in this one, as if it had been drawn into it, and empties the other. */
	void v1zir$take(GuiRenderState other);
}
