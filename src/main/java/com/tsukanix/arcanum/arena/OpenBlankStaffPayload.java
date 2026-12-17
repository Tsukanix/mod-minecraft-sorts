package com.tsukanix.arcanum.arena;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → client : ouvrir l'écran de choix d'un bâton vierge de ce tier. */
public record OpenBlankStaffPayload(int tier) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<OpenBlankStaffPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("open_blank_staff"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OpenBlankStaffPayload> CODEC = ByteBufCodecs.VAR_INT
		.map(OpenBlankStaffPayload::new, OpenBlankStaffPayload::tier).cast();

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
