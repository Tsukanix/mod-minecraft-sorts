package com.tsukanix.arcanum.network;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Serveur → client : quelles commandes du bâton vont au sort (vague 8b, voir SpellControls). {@code flags} :
 * {@link com.tsukanix.arcanum.spell.SpellControls#SUSTAIN} (clics gauche et droit pris par le sort en cours),
 * {@link com.tsukanix.arcanum.spell.SpellControls#ABILITY} (touche Q prise). 0 = commandes normales.
 */
public record SpellControlsPayload(int flags) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SpellControlsPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("spell_controls"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SpellControlsPayload> CODEC = ByteBufCodecs.VAR_INT
		.map(SpellControlsPayload::new, SpellControlsPayload::flags).cast();

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
