package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.render.world.ChunkAnimation;
import net.minecraft.client.render.chunk.ChunkBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Chunk Animator on the game's renderer: when a section first showed (the time the game keeps for its chunk fade, set
 * at its first upload and cleared when the section is moved or unloaded), and whether it is still coming in.
 */
@Mixin(ChunkBuilder.BuiltChunk.class)
public abstract class BuiltChunkMixin implements ChunkAnimation.Section {
	/** The game's: when the section first showed since it was cleared (Util.getMeasuringTimeMs), 0 before that. */
	@Shadow(remap = false)
	private long field_64231;
	@Unique
	private long v1zir$decidedFor;
	@Unique
	private boolean v1zir$moves;

	@Override
	public long v1zir$shownAt() {
		return field_64231;
	}

	@Override
	public long v1zir$decidedFor() {
		return v1zir$decidedFor;
	}

	@Override
	public void v1zir$decide(long shownAt, boolean moves) {
		v1zir$decidedFor = shownAt;
		v1zir$moves = moves;
	}

	@Override
	public boolean v1zir$moves() {
		return v1zir$moves;
	}
}
