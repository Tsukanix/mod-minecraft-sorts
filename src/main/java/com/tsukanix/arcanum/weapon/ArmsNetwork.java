package com.tsukanix.arcanum.weapon;

import com.tsukanix.arcanum.job.Jobs;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Paquets des armes. La même touche sert aux pouvoirs des outils : le métier répond d'abord si le joueur vise un bloc de son métier. */
final class ArmsNetwork {
	private ArmsNetwork() {
	}

	static void init() {
		PayloadTypeRegistry.serverboundPlay().register(ArmsInputPayload.TYPE, ArmsInputPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ArmsPayload.TYPE, ArmsPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(StrokePayload.TYPE, StrokePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(StrokePayload.TYPE, StrokePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(StrokePayload.TYPE, (payload, context) -> Strokes.click(context.player(), payload.stroke(), payload.off()));
		ServerPlayNetworking.registerGlobalReceiver(ArmsInputPayload.TYPE, (payload, context) -> {
			ServerPlayer p = context.player();
			switch (payload.action()) {
				case ArmsInputPayload.SPECIAL_DOWN -> {
					if (!Jobs.power(p)) {
						Specials.down(p);
					}
				}
				case ArmsInputPayload.SPECIAL_UP -> Specials.up(p);
				case ArmsInputPayload.SHOOT -> Specials.shoot(p);
				case ArmsInputPayload.BASH -> Specials.bash(p);
				default -> {
				}
			}
		});
	}
}
