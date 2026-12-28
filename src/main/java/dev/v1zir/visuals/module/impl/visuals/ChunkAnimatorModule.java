package dev.v1zir.visuals.module.impl.visuals;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;

/**
 * Chunk Animator: chunk sections come in as they load (rising from below, dropping from above or sliding in from
 * further away) instead of popping into place. On the game's renderer and on Sodium's (render/world/ChunkAnimation).
 * Sections close by when they load stay still, so the ground under the player never moves.
 */
public final class ChunkAnimatorModule extends Module {
	public final ModeSetting style = add(new ModeSetting("Style", "Rise", "Rise", "Drop", "Slide"));
	public final NumberSetting duration = add(new NumberSetting("Duration", 0.8, 0.2, 2.0, 0.05).suffix("s"));
	/** How far away a section starts, in blocks. */
	public final NumberSetting distance = add(new NumberSetting("Distance", 12.0, 2.0, 48.0, 1.0));
	public final ModeSetting easing = add(new ModeSetting("Easing", "Smooth", "Smooth", "Bounce", "Back"));

	public ChunkAnimatorModule() {
		super("Chunk Animator", "Chunks rise, drop or slide in as they load", Category.VISUALS);
		setSubCategory("World");
	}

	@Override
	public String suffix() {
		return style.get();
	}
}
