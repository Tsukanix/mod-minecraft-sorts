package com.tsukanix.arcanum.map;

import java.util.List;
import java.util.Optional;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → client : les quêtes suivies, et où elles mènent. */
public record GoalsPayload(List<Goal> goals) implements CustomPacketPayload {
	/**
	 * Une quête suivie.
	 *
	 * @param title le but de l'étape en cours
	 * @param at son lieu, s'il en a un dans ce monde
	 * @param radius 0 : le lieu exact ; sinon la taille de la zone
	 */
	public record Goal(Component title, Optional<BlockPos> at, int radius) {
		static final StreamCodec<RegistryFriendlyByteBuf, Goal> CODEC = StreamCodec.composite(
			ComponentSerialization.STREAM_CODEC, Goal::title, ByteBufCodecs.optional(BlockPos.STREAM_CODEC).cast(), Goal::at, ByteBufCodecs.VAR_INT.cast(), Goal::radius, Goal::new);
	}

	public static final CustomPacketPayload.Type<GoalsPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("goals"));
	public static final StreamCodec<RegistryFriendlyByteBuf, GoalsPayload> CODEC = StreamCodec.composite(Goal.CODEC.apply(ByteBufCodecs.list()), GoalsPayload::goals, GoalsPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
