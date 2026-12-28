package dev.v1zir.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.render.EntityGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.render.VertexConsumerProvider;

import java.util.ArrayList;
import java.util.List;

/**
 * The renderers of one GUI renderer's entity pictures: the click GUI's pets, characters, cosmetics and emotes, the
 * emote wheel, the inventory's player. A picture is drawn into a texture of its renderer's, which is made again
 * whenever the renderer gets a picture of another size. The game gives its renderers out in the order the pictures
 * come each frame (Fabric API's pool), so a card scrolled into or out of view, or a hovered card's picture going up a
 * layer, hands the textures to pictures of other sizes, and they are made again frame after frame while the cards move.
 * Here a picture gets a renderer that last drew a picture of its size, and a renderer left unused is kept a few
 * seconds (its picture may come back) before it and its textures are let go. GuiRendererMixin hands it the pictures.
 */
public final class PicturePool implements AutoCloseable {
	/** How long a renderer left unused is kept: a card scrolled out of view, a tab left for a moment. */
	private static final long KEEP_NANOS = 5_000_000_000L;
	/** Past this many, a picture of a new size takes the renderer unused the longest instead of one of its own. */
	private static final int MAX = 48;

	private final VertexConsumerProvider.Immediate vertexConsumers;
	private final List<Slot> slots = new ArrayList<>();
	private int frame;
	private long now;

	public PicturePool(VertexConsumerProvider.Immediate vertexConsumers) {
		this.vertexConsumers = vertexConsumers;
	}

	/** Before a frame's pictures are drawn. */
	public void beginFrame() {
		frame++;
		now = System.nanoTime();
	}

	/**
	 * Draws the picture with a renderer not used yet this frame (it is blitted from its renderer's texture after all the
	 * pictures are drawn), one that last drew a picture of its size if there is one.
	 */
	public void render(EntityGuiElementRenderState picture, GuiRenderState state, int scale) {
		// As the game sizes the texture.
		int width = (picture.x2() - picture.x1()) * scale;
		int height = (picture.y2() - picture.y1()) * scale;
		Slot chosen = null;
		Slot idlest = null;
		for (Slot slot : slots) {
			if (slot.frame == frame) continue;
			if (slot.width == width && slot.height == height) {
				chosen = slot;
				break;
			}
			if (idlest == null || slot.used < idlest.used) idlest = slot;
		}
		if (chosen == null) {
			// A renderer of its own: the others keep their textures for the pictures of their sizes.
			if (slots.size() < MAX || idlest == null) {
				chosen = new Slot(new EntityGuiElementRenderer(vertexConsumers, MinecraftClient.getInstance().getEntityRenderDispatcher()));
				slots.add(chosen);
			} else {
				chosen = idlest;
			}
		}
		chosen.frame = frame;
		chosen.used = now;
		chosen.width = width;
		chosen.height = height;
		chosen.renderer.render(picture, state, scale);
	}

	/** After a frame's pictures: the renderers left unused for a while are let go, with their textures. */
	public void endFrame() {
		slots.removeIf(slot -> {
			if (now - slot.used <= KEEP_NANOS) return false;
			slot.renderer.close();
			return true;
		});
	}

	@Override
	public void close() {
		for (Slot slot : slots) slot.renderer.close();
		slots.clear();
	}

	private static final class Slot {
		final EntityGuiElementRenderer renderer;
		int frame = -1;
		long used;
		/** The size of its texture: of the picture it drew last. */
		int width = -1;
		int height = -1;

		Slot(EntityGuiElementRenderer renderer) {
			this.renderer = renderer;
		}
	}
}
