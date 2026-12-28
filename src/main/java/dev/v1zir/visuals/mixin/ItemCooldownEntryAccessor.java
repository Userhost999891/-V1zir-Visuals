package dev.v1zir.visuals.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** When a cooldown started and ends, in the manager's ticks (the Cooldowns HUD element). */
@Mixin(targets = "net.minecraft.entity.player.ItemCooldownManager$Entry")
public interface ItemCooldownEntryAccessor {
	@Accessor("startTick")
	int v1zir$startTick();

	@Accessor("endTick")
	int v1zir$endTick();
}
