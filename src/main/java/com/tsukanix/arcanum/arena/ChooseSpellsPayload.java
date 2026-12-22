package com.tsukanix.arcanum.arena;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client → serveur : les sorts cochés, à chaque changement (rien n'est perdu si le temps finit). {@code ready} : bouton
 * « Prêt » ; un joueur arrivé en cours de partie entre alors tout de suite.
 */
public record ChooseSpellsPayload(List<Identifier> chosen, boolean ready) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ChooseSpellsPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("choose_spells"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ChooseSpellsPayload> CODEC = StreamCodec.composite(
		Identifier.STREAM_CODEC.apply(ByteBufCodecs.list(64)).cast(), ChooseSpellsPayload::chosen,
		ByteBufCodecs.BOOL.cast(), ChooseSpellsPayload::ready,
		ChooseSpellsPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
