package dev.v1zir.visuals.mixin;

import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/** The cooldowns running and the manager's tick, for the Cooldowns HUD element (its entries are ItemCooldownEntryAccessor). */
@Mixin(ItemCooldownManager.class)
public interface ItemCooldownManagerAccessor {
	@Accessor("entries")
	Map<Identifier, ?> v1zir$entries();

	@Accessor("tick")
	int v1zir$tick();
}
