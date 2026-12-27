package com.tsukanix.arcanum.map;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client → serveur : un geste sur la carte, ou le journal.
 *
 * @param marker numéro du repère, quand le geste en vise un
 * @param text nom d'un nouveau repère
 * @param pos sa place
 */
public record MapActionPayload(int action, int marker, String text, BlockPos pos) implements CustomPacketPayload {
	public static final int JOURNAL = 0;
	public static final int POINT = 1;
	public static final int LASTING = 2;
	public static final int REMOVE = 3;
	public static final int SHARE = 4;
	private static final int TEXT = 64;

	public static final CustomPacketPayload.Type<MapActionPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("map_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MapActionPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT.cast(), MapActionPayload::action, ByteBufCodecs.VAR_INT.cast(), MapActionPayload::marker, ByteBufCodecs.stringUtf8(TEXT).cast(), MapActionPayload::text,
		BlockPos.STREAM_CODEC.cast(), MapActionPayload::pos, MapActionPayload::new);

	/** Un geste sur un repère, ou sans rien de plus. */
	public static MapActionPayload on(int action, int marker) {
		return new MapActionPayload(action, marker, "", BlockPos.ZERO);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
