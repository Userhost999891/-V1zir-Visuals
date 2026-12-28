package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.effects.KillEffectsModule;
import dev.v1zir.visuals.module.impl.hud.ServerInfoModule;
import dev.v1zir.visuals.module.impl.visuals.AmbienceModule;
import dev.v1zir.visuals.render.world.Effects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server packets, client side only: Server Info measures the tick rate from world time updates,
 * Ambience keeps its custom time, and the combat effects hear about totem pops, deaths and bodies taken away (Kill
 * Effects replaces their puff of smoke).
 */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
	@Inject(method = "onWorldTimeUpdate", at = @At("HEAD"), cancellable = true)
	private void v1zir$onWorldTimeUpdate(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
		// Before Ambience may cancel the packet, so the tick rate is measured either way.
		// Measured with Server Info off too: the World HUD element shows the tick rate as well.
		ServerInfoModule info = ModuleManager.get(ServerInfoModule.class);
		if (info != null) info.onWorldTime(packet, packet.time());
		AmbienceModule ambience = ModuleManager.get(AmbienceModule.class);
		if (ambience != null && ambience.isEnabled() && ambience.onServerTime(packet.timeOfDay())) ci.cancel();
	}

	@Inject(method = "onEntityStatus", at = @At("HEAD"), cancellable = true)
	private void v1zir$onEntityStatus(EntityStatusS2CPacket packet, CallbackInfo ci) {
		byte status = packet.getStatus();
		boolean totem = status == EntityStatuses.USE_TOTEM_OF_UNDYING;
		boolean removed = status == EntityStatuses.ADD_DEATH_PARTICLES;
		if (!totem && !removed && status != EntityStatuses.PLAY_DEATH_SOUND_OR_ADD_PROJECTILE_HIT_PARTICLES) return;
		// The handler first runs on the network thread, which hands the packet over to the client thread.
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!mc.isOnThread() || mc.world == null) return;
		Entity entity = packet.getEntity(mc.world);
		if (removed) {
			// The body is taken away: Kill Effects shows it go its own way instead of the puff of smoke.
			if (entity != null && KillEffectsModule.replacesDeathPuff(entity)) ci.cancel();
		} else if (totem) {
			Effects.onTotemPop(entity);
		} else {
			Effects.onDeath(entity);
		}
	}
}
