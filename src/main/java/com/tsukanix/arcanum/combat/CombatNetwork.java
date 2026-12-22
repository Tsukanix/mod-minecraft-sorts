package com.tsukanix.arcanum.combat;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Paquets du combat. */
final class CombatNetwork {
	private CombatNetwork() {
	}

	static void init() {
		PayloadTypeRegistry.serverboundPlay().register(CombatInputPayload.TYPE, CombatInputPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CombatHitPayload.TYPE, CombatHitPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CombatStatePayload.TYPE, CombatStatePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DangerPayload.TYPE, DangerPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(CombatInputPayload.TYPE, (payload, context) -> {
			switch (payload.action()) {
				case CombatInputPayload.GUARD_DOWN -> Defense.raise(context.player());
				case CombatInputPayload.GUARD_UP -> Defense.lower(context.player());
				case CombatInputPayload.DODGE -> Defense.dodge(context.player());
				default -> {
				}
			}
		});
	}
}
