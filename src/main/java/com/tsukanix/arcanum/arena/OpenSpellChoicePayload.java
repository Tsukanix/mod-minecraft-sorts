package com.tsukanix.arcanum.arena;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Serveur → client : ouvrir l'écran de choix des sorts de la partie, avec le choix actuel. */
public record OpenSpellChoicePayload(List<Identifier> chosen) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<OpenSpellChoicePayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("open_spell_choice"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OpenSpellChoicePayload> CODEC = Identifier.STREAM_CODEC
		.apply(ByteBufCodecs.list()).map(OpenSpellChoicePayload::new, OpenSpellChoicePayload::chosen).cast();

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
