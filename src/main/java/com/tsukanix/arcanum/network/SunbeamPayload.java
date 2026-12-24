package com.tsukanix.arcanum.network;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Serveur → client : un tir de Perce-soleil, d'un bout à l'autre. Le client dessine le rayon et ses particules. */
public record SunbeamPayload(Vec3 from, Vec3 to) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SunbeamPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("sunbeam"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SunbeamPayload> CODEC = StreamCodec.composite(
		Vec3.STREAM_CODEC, SunbeamPayload::from,
		Vec3.STREAM_CODEC, SunbeamPayload::to,
		SunbeamPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
