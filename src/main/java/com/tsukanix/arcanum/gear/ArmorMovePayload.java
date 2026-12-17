package com.tsukanix.arcanum.gear;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : mouvement de l'armure d'archimage (0 = saut ; 1 à 4 = esquive avant, arrière, gauche, droite). */
public record ArmorMovePayload(int move) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ArmorMovePayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("armor_move"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ArmorMovePayload> CODEC = ByteBufCodecs.VAR_INT
		.map(ArmorMovePayload::new, ArmorMovePayload::move).cast();

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
