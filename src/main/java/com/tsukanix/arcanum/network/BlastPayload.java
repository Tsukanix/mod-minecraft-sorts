package com.tsukanix.arcanum.network;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Serveur → client : une explosion du Soleil volé ({@link com.tsukanix.arcanum.fx.BlastCloud}). Un seul paquet par
 * explosion et par joueur : le client calcule tout (champignon, plus tard onde de choc) à partir de la graine et du
 * moment de l'impact, donc tous les joueurs voient la même chose.
 *
 * @param start temps de jeu du monde ({@code getGameTime}) à l'impact
 * @param height hauteur totale du champignon, en blocs
 */
public record BlastPayload(int id, double x, double y, double z, long seed, long start, float height) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<BlastPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("blast"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BlastPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, BlastPayload::id,
		ByteBufCodecs.DOUBLE, BlastPayload::x,
		ByteBufCodecs.DOUBLE, BlastPayload::y,
		ByteBufCodecs.DOUBLE, BlastPayload::z,
		ByteBufCodecs.LONG, BlastPayload::seed,
		ByteBufCodecs.LONG, BlastPayload::start,
		ByteBufCodecs.FLOAT, BlastPayload::height,
		BlastPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
