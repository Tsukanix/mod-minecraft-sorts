package com.tsukanix.arcanum.map;

import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → client : le numéro de cette partie, pour ranger sa carte à part de celles des autres mondes. */
public record WorldPayload(UUID id) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<WorldPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("map_world"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WorldPayload> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC.cast(), WorldPayload::id, WorldPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
