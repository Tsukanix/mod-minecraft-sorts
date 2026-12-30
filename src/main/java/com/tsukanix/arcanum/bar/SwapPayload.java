package com.tsukanix.arcanum.bar;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : échanger les deux barres. Le serveur vérifie et déplace lui-même les objets. */
public record SwapPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SwapPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("second_bar"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SwapPayload> CODEC = StreamCodec.unit(new SwapPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
