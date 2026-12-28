package dev.v1zir.visuals.mixin;

import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The items of a recipe toast (RecipeToast.DisplayItems, a record the game keeps to its own package). */
@Mixin(targets = "net.minecraft.client.toast.RecipeToast$DisplayItems")
public interface RecipeToastItemsAccessor {
	@Accessor("categoryItem")
	ItemStack v1zir$category();

	@Accessor("unlockedItem")
	ItemStack v1zir$unlocked();
}
