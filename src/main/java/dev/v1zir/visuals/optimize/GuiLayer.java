package dev.v1zir.visuals.optimize;

import net.minecraft.client.gui.ScreenRect;

/** A layer of the game's GUI state that knows its height over the root one and the box around all its elements (GuiLayerMixin). */
public interface GuiLayer {
	int v1zir$height();

	/** Takes an element's bounds into the layer's box. */
	void v1zir$include(ScreenRect bounds);

	/** Whether the bounds reach into the box: if not, they overlap none of the layer's elements. */
	boolean v1zir$near(ScreenRect bounds);
}
