package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

/**
 * Smooth vertical scrolling of one area: it glides, gives a little where it ends and springs back, and shows a slim bar
 * while it moves or is hovered.
 */
final class Scroller {
	private static final float STEP = 28f;
	private final Anim offset = new Anim(0f, 13f);
	/** How far past its end the content is pulled, springing back. */
	private final Anim pull = new Anim(0f, 10f);
	private final Anim bar = new Anim(0f, 10f);
	private float target;
	private float max;

	void scroll(double amount) {
		float wanted = target - (float) amount * STEP;
		target = Math.max(0f, Math.min(max, wanted));
		float over = wanted - target;
		if (over != 0f) {
			pull.fling(Math.max(-220f, Math.min(220f, over * 9f)));
			pull.target(0f);
		}
	}

	void reset() {
		target = 0f;
		offset.snap(0f);
		pull.snap(0f);
	}

	/** Back to the top, gliding there. */
	void toTop() {
		target = 0f;
	}

	/** Scrolls just far enough that the content from top to bottom shows in a viewport this high (its top, if it is taller). */
	void reveal(float top, float bottom, float viewport) {
		if (bottom > target + viewport) target = bottom - viewport;
		if (top < target) target = top;
		target = Math.max(0f, target);
	}

	/** Sets the content and viewport heights of this frame; returns the smoothed offset. */
	float update(float content, float viewport) {
		max = Math.max(0f, content - viewport);
		target = Math.max(0f, Math.min(max, target));
		return offset.target(target).get() + pull.get();
	}

	/** Thin thumb along the right edge; only drawn when there is something to scroll. */
	void drawBar(DrawContext ctx, float x, float y, float viewport, float content, boolean hovered) {
		float moving = Math.abs(offset.value() - target) > 0.5f ? 1f : 0f;
		float show = bar.target(max > 0f ? Math.max(moving, hovered ? 0.5f : 0f) : 0f).get();
		if (show < 0.01f) return;
		float track = viewport - 8f;
		float thumb = Math.max(16f, track * viewport / Math.max(viewport, content));
		float ty = y + 4f + (track - thumb) * Anim.clamp01(offset.value() / Math.max(1f, max));
		Render2D.round(ctx, x, ty, 2f, thumb, 1f, ColorUtil.withAlpha(0xFFFFFF, Math.round(80 * show)));
	}
}
