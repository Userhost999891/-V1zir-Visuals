package dev.v1zir.visuals.gui;

/**
 * What the game draws into a texture first and then puts on the GUI in one piece: an item, an entity's picture. The game
 * always puts it there whole; carrying how far it has faded, it goes out and comes in with the GUI it is on
 * (GuiRendererMixin, SpecialGuiElementRendererMixin).
 */
public interface FadedPicture {
	/** How much of it is gone: 0 it is whole, 1 nothing is left. */
	float v1zir$faded();

	void v1zir$setFaded(float faded);

	/** The colour its quad is drawn in, instead of white: the pictures are premultiplied, so all four parts take the opacity. */
	static int color(Object picture, int white) {
		if (!(picture instanceof FadedPicture it) || it.v1zir$faded() <= 0f) return white;
		int v = Math.round(255f * Math.max(0f, 1f - it.v1zir$faded()));
		return v << 24 | v << 16 | v << 8 | v;
	}
}
