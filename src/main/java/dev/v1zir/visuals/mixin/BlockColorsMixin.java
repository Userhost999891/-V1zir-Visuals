package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.module.impl.visuals.WinterModule;
import net.minecraft.block.Block;
import net.minecraft.block.LeavesBlock;
import net.minecraft.client.color.block.BlockColorProvider;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.registry.Registries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Winter's snowy leaves: every leaves block with a colour of its own (oak, spruce, birch, jungle, acacia, dark oak,
 * mangrove...) gets its colour through a wrapper that, while Winter frosts them, turns it most of the way to a cold
 * white. Vanilla's renderer and Sodium both take the block's colour from these providers when they build a chunk.
 */
@Mixin(BlockColors.class)
public abstract class BlockColorsMixin {
	@Inject(method = "create", at = @At("RETURN"))
	private static void v1zir$snowyLeaves(CallbackInfoReturnable<BlockColors> cir) {
		BlockColors colors = cir.getReturnValue();
		for (Block block : Registries.BLOCK) {
			if (!(block instanceof LeavesBlock)) continue;
			BlockColorProvider vanilla = ((BlockColorsAccessor) colors).v1zir$providers().get(Registries.BLOCK.getRawId(block));
			if (vanilla == null) continue;
			colors.registerColorProvider((state, world, pos, tintIndex) -> {
				int color = vanilla.getColor(state, world, pos, tintIndex);
				return WinterModule.frostsLeaves() && color != -1 ? frost(color) : color;
			}, block);
		}
	}

	/** Most of the way to a faintly blue white, keeping a hint of the leaf's own colour. */
	private static int frost(int rgb) {
		int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
		r = Math.round(r + (0xE6 - r) * 0.84f);
		g = Math.round(g + (0xEE - g) * 0.84f);
		b = Math.round(b + (0xF4 - b) * 0.84f);
		return rgb & 0xFF000000 | r << 16 | g << 8 | b;
	}
}
