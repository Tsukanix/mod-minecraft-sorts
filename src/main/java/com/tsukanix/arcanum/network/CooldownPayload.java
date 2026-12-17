package com.tsukanix.arcanum.network;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Serveur → client : temps de recharge d'un sort qui démarre (0 = effacé). Pour la barre de mana (HUD). */
public record CooldownPayload(Identifier spellId, int ticks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CooldownPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("cooldown"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CooldownPayload> CODEC = StreamCodec.composite(
		Identifier.STREAM_CODEC, CooldownPayload::spellId,
		ByteBufCodecs.VAR_INT, CooldownPayload::ticks,
		CooldownPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
