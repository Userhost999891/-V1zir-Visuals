package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.v1zir.visuals.module.impl.client.AntiCrashModule;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.OverlayMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerListHeaderS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Anti Crash at the door: the packets a server can freeze or crash the client with are checked before the game
 * applies them (AntiCrashModule). The checks are on the values alone, so they hold on the network thread and again on
 * the main thread, where the game applies the packet.
 */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class AntiCrashMixin {
	@Inject(method = "onParticle", at = @At("HEAD"), cancellable = true)
	private void v1zir$particle(ParticleS2CPacket packet, CallbackInfo ci) {
		if (AntiCrashModule.badParticle(packet)) ci.cancel();
	}

	@ModifyExpressionValue(method = "onParticle", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/packet/s2c/play/ParticleS2CPacket;getCount()I"))
	private int v1zir$particleCount(int count) {
		return AntiCrashModule.particleCount(count);
	}

	@Inject(method = "onExplosion", at = @At("HEAD"), cancellable = true)
	private void v1zir$explosion(ExplosionS2CPacket packet, CallbackInfo ci) {
		if (AntiCrashModule.badExplosion(packet)) ci.cancel();
	}

	@Inject(method = "onEntityVelocityUpdate", at = @At("HEAD"), cancellable = true)
	private void v1zir$velocity(EntityVelocityUpdateS2CPacket packet, CallbackInfo ci) {
		if (AntiCrashModule.badVelocity(packet.getVelocity())) ci.cancel();
	}

	@Inject(method = "onPlayerPositionLook", at = @At("HEAD"))
	private void v1zir$beforeTeleport(PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
		AntiCrashModule.beforeTeleport();
	}

	@Inject(method = "onPlayerPositionLook", at = @At("RETURN"))
	private void v1zir$afterTeleport(PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
		AntiCrashModule.afterTeleport();
	}

	@Inject(method = "onPlaySound", at = @At("HEAD"), cancellable = true)
	private void v1zir$sound(PlaySoundS2CPacket packet, CallbackInfo ci) {
		if (AntiCrashModule.soundFlood()) ci.cancel();
	}

	@Inject(method = "onPlaySoundFromEntity", at = @At("HEAD"), cancellable = true)
	private void v1zir$entitySound(PlaySoundFromEntityS2CPacket packet, CallbackInfo ci) {
		if (AntiCrashModule.soundFlood()) ci.cancel();
	}

	@Inject(method = "onGameMessage", at = @At("HEAD"), cancellable = true)
	private void v1zir$message(GameMessageS2CPacket packet, CallbackInfo ci) {
		if (AntiCrashModule.hugeText(packet.content())) ci.cancel();
	}

	@Inject(method = "onTitle", at = @At("HEAD"), cancellable = true)
	private void v1zir$title(TitleS2CPacket packet, CallbackInfo ci) {
		if (AntiCrashModule.hugeText(packet.text())) ci.cancel();
	}

	@Inject(method = "onSubtitle", at = @At("HEAD"), cancellable = true)
	private void v1zir$subtitle(SubtitleS2CPacket packet, CallbackInfo ci) {
		if (AntiCrashModule.hugeText(packet.text())) ci.cancel();
	}

	@Inject(method = "onOverlayMessage", at = @At("HEAD"), cancellable = true)
	private void v1zir$overlay(OverlayMessageS2CPacket packet, CallbackInfo ci) {
		if (AntiCrashModule.hugeText(packet.text())) ci.cancel();
	}

	@Inject(method = "onPlayerListHeader", at = @At("HEAD"), cancellable = true)
	private void v1zir$playerList(PlayerListHeaderS2CPacket packet, CallbackInfo ci) {
		if (AntiCrashModule.hugeText(packet.header(), packet.footer())) ci.cancel();
	}
}
