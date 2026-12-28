package com.tsukanix.arcanum.lantern;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : accrocher la lanterne à la ceinture, ou la reprendre. Le serveur regarde lui-même ce que tient le joueur. */
public record BeltPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<BeltPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("lantern_belt"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BeltPayload> CODEC = StreamCodec.unit(new BeltPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
