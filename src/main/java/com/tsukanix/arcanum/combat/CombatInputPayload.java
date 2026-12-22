package com.tsukanix.arcanum.combat;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : touches de défense. */
public record CombatInputPayload(int action) implements CustomPacketPayload {
	public static final int GUARD_DOWN = 0;
	public static final int GUARD_UP = 1;
	public static final int DODGE = 2;

	public static final CustomPacketPayload.Type<CombatInputPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("combat_input"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CombatInputPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, CombatInputPayload::action, CombatInputPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
