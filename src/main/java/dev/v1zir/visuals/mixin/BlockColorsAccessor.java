package dev.v1zir.visuals.mixin;

import net.minecraft.client.color.block.BlockColorProvider;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.util.collection.IdList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Winter's snowy leaves: the colour providers vanilla gave the leaves, to wrap (BlockColorsMixin). */
@Mixin(BlockColors.class)
public interface BlockColorsAccessor {
	@Accessor("providers")
	IdList<BlockColorProvider> v1zir$providers();
}
