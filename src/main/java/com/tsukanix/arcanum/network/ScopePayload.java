package com.tsukanix.arcanum.network;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → tireur : lunette de Perce-soleil. {@code bullets} : balles qui restent, ou -1 pour fermer. {@code shot} : recul. */
public record ScopePayload(int bullets, boolean shot) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ScopePayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("scope"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ScopePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, ScopePayload::bullets,
		ByteBufCodecs.BOOL, ScopePayload::shot,
		ScopePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
