package com.tsukanix.arcanum.combat;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → client : garde qui reste (0 à 1), garde levée, et ticks avant la prochaine parade, la prochaine esquive et la garde réparée. */
public record CombatStatePayload(float guard, boolean guarding, int parryIn, int dodgeIn, int brokenFor) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CombatStatePayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("combat_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CombatStatePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.FLOAT, CombatStatePayload::guard,
		ByteBufCodecs.BOOL, CombatStatePayload::guarding,
		ByteBufCodecs.VAR_INT, CombatStatePayload::parryIn,
		ByteBufCodecs.VAR_INT, CombatStatePayload::dodgeIn,
		ByteBufCodecs.VAR_INT, CombatStatePayload::brokenFor,
		CombatStatePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
