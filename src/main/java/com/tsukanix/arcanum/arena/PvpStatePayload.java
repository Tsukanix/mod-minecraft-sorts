package com.tsukanix.arcanum.arena;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → client, une fois par seconde : où en est la partie, pour le tableau des scores. {@link #NONE} : plus de partie. */
public record PvpStatePayload(int phase, int ticksLeft, int goal, List<Row> rows) implements CustomPacketPayload {
	public static final int NONE = 0;
	/** Ce joueur choisit ses sorts dans la loge. */
	public static final int CHOOSING = 1;
	public static final int FIGHT = 2;
	public static final int VICTORY = 3;

	/** Un joueur, du premier au dernier du classement. */
	public record Row(String name, int kills, int deaths) {
		static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8.cast(), Row::name,
			ByteBufCodecs.VAR_INT.cast(), Row::kills,
			ByteBufCodecs.VAR_INT.cast(), Row::deaths,
			Row::new);
	}

	public static final CustomPacketPayload.Type<PvpStatePayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("pvp_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PvpStatePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT.cast(), PvpStatePayload::phase,
		ByteBufCodecs.VAR_INT.cast(), PvpStatePayload::ticksLeft,
		ByteBufCodecs.VAR_INT.cast(), PvpStatePayload::goal,
		Row.CODEC.apply(ByteBufCodecs.list()), PvpStatePayload::rows,
		PvpStatePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
