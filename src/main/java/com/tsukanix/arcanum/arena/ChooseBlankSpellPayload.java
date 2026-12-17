package com.tsukanix.arcanum.arena;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client → serveur : le sort choisi pour le bâton vierge tenu en main. */
public record ChooseBlankSpellPayload(Identifier spellId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ChooseBlankSpellPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("choose_blank_spell"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ChooseBlankSpellPayload> CODEC = Identifier.STREAM_CODEC
		.map(ChooseBlankSpellPayload::new, ChooseBlankSpellPayload::spellId).cast();

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
