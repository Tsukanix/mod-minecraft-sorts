package com.tsukanix.arcanum.network;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client → serveur : choisir un sort parmi ceux équipés (accroupi + molette, ou écran R). */
public record SelectSpellPayload(Identifier spellId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SelectSpellPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("select_spell"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SelectSpellPayload> CODEC = Identifier.STREAM_CODEC
		.map(SelectSpellPayload::new, SelectSpellPayload::spellId).cast();

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
