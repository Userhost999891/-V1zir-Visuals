package dev.v1zir.visuals.gui;

import dev.v1zir.visuals.render.ui.Render2D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.state.EntityRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * A live 3D picture of an entity in the GUI (the game's entity renderer, as the inventory draws your player), drawn
 * into a canvas of a steady size. The game renders such a picture into a texture the size of its rectangle and makes
 * that texture again whenever the size changes; with the rectangle taken as it was (its corners rounded outwards),
 * the size changed with every part of a pixel the picture moved, so cards scrolling, sliding in with a tab, growing
 * in or a window opening made textures every frame, and with them work for the graphics driver. Here the canvas is
 * the rectangle rounded up to whole steps and centred on it, the entity placed in it exactly where the rectangle is,
 * and the picture clipped to the rectangle as before. It fades with whatever it is drawn among (Render2D's opacity).
 * Render thread only.
 */
public final class EntityPicture {
	/** The canvas grows and shrinks in steps of this many GUI pixels. */
	private static final int STEP = 16;
	/** False only in the game test, to compare with the rectangle taken as it was (each corner rounded outwards). */
	public static boolean steady = true;
	private static final Vector2f CORNER_A = new Vector2f();
	private static final Vector2f CORNER_B = new Vector2f();

	private EntityPicture() {
	}

	/**
	 * Adds the picture of state in (x, y, w, h) of the GUI's current transform, perBlock pixels of that space to a
	 * block. translation, rotation and camera are as the game's addEntity takes them; translation is not changed.
	 */
	public static void add(DrawContext ctx, EntityRenderState state, float x, float y, float w, float h, float perBlock, Vector3f translation,
						   Quaternionf rotation, @Nullable Quaternionf camera) {
		float opacity = Render2D.opacity();
		if (opacity < 0.004f) return;
		((FadedPicture) state).v1zir$setFaded(1f - opacity);
		Matrix3x2fStack m = ctx.getMatrices();
		// Entity pictures are placed in screen space: the rectangle through the GUI's own transform.
		m.transformPosition(x, y, CORNER_A);
		m.transformPosition(x + w, y + h, CORNER_B);
		float scale = (float) Math.sqrt(m.m00 * m.m00 + m.m01 * m.m01);
		float size = perBlock * scale;
		if (size <= 0f) return;
		if (!steady) {
			ctx.addEntity(state, size, translation, rotation, camera, (int) CORNER_A.x, (int) CORNER_A.y, (int) Math.ceil(CORNER_B.x),
				(int) Math.ceil(CORNER_B.y));
			return;
		}
		float left = Math.min(CORNER_A.x, CORNER_B.x);
		float top = Math.min(CORNER_A.y, CORNER_B.y);
		float right = Math.max(CORNER_A.x, CORNER_B.x);
		float bottom = Math.max(CORNER_A.y, CORNER_B.y);
		int canvasW = steps(right - left);
		int canvasH = steps(bottom - top);
		float centreX = (left + right) * 0.5f;
		float centreY = (top + bottom) * 0.5f;
		int x1 = Math.round(centreX - canvasW * 0.5f);
		int y1 = Math.round(centreY - canvasH * 0.5f);
		// The game puts the entity in the canvas's middle: moved from there to the rectangle's (a block is size pixels).
		Vector3f placed = new Vector3f(translation).add((centreX - (x1 + canvasW * 0.5f)) / size, (centreY - (y1 + canvasH * 0.5f)) / size, 0f);
		m.pushMatrix();
		m.identity();
		ctx.enableScissor((int) Math.floor(left), (int) Math.floor(top), (int) Math.ceil(right), (int) Math.ceil(bottom));
		ctx.addEntity(state, size, placed, rotation, camera, x1, y1, x1 + canvasW, y1 + canvasH);
		ctx.disableScissor();
		m.popMatrix();
	}

	/** A span and a pixel to spare (the canvas starts on a whole pixel), in whole steps, rounded up. */
	private static int steps(float span) {
		return Math.max(STEP, (int) Math.ceil((span + 1f) / STEP) * STEP);
	}
}
