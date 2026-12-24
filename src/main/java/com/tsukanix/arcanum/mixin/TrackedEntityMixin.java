package com.tsukanix.arcanum.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tsukanix.arcanum.network.TickPayload;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Les changements de forme des modèles (entités d'affichage) partent ensemble à la fin du tick ({@link TickPayload}). */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public abstract class TrackedEntityMixin {
	@Shadow
	@Final
	private Entity entity;

	@WrapOperation(method = "sendToTrackingPlayers", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/network/ServerPlayerConnection;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private void arcanum$together(ServerPlayerConnection line, Packet<?> packet, Operation<Void> send) {
		if (!(entity instanceof Display && packet instanceof ClientboundSetEntityDataPacket p && entity.level() instanceof ServerLevel level
			&& TickPayload.keep(line.getPlayer(), level, p))) {
			send.call(line, packet);
		}
	}
}
