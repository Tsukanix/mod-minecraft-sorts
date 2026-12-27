package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.network.TickPayload;
import com.tsukanix.arcanum.spell.SpellViewGuard;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Vague 9 : vue dégagée pendant la charge. Chaque envoi de particules à un joueur passe par cette méthode : on y tait,
 * pour le lanceur qui maintient un sort, celles qui naîtraient juste devant ses yeux (voir {@link SpellViewGuard}).
 * Les autres partent ensemble à la fin du tick ({@link TickPayload}).
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Inject(method = "tickChunk", at = @At("HEAD"), cancellable = true)
	private void arcanum$stillCity(LevelChunk chunk, int speed, CallbackInfo ci) {
		if (Hautaccord.still((ServerLevel) (Object) this, chunk.getPos().x(), chunk.getPos().z())) {
			ci.cancel();
		}
	}

	@Inject(method = "sendParticles(Lnet/minecraft/server/level/ServerPlayer;ZDDDLnet/minecraft/network/protocol/Packet;)Z",
		at = @At("HEAD"), cancellable = true)
	private void arcanum$clearAim(ServerPlayer player, boolean overrideLimiter, double x, double y, double z, Packet<?> packet,
			CallbackInfoReturnable<Boolean> cir) {
		if (packet instanceof ClientboundLevelParticlesPacket particles && SpellViewGuard.hides(player, particles)) {
			cir.setReturnValue(false);
		}
	}

	@WrapOperation(method = "sendParticles(Lnet/minecraft/server/level/ServerPlayer;ZDDDLnet/minecraft/network/protocol/Packet;)Z",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private void arcanum$together(ServerGamePacketListenerImpl line, Packet<?> packet, Operation<Void> send) {
		if (!(packet instanceof ClientboundLevelParticlesPacket p && TickPayload.keep(line.player, (ServerLevel) (Object) this, p))) {
			send.call(line, packet);
		}
	}
}
