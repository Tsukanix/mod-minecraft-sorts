package com.tsukanix.arcanum.skill;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : le joueur veut prendre cette compétence. */
public record SkillPayload(String tree, String node) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SkillPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("skill"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SkillPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.STRING_UTF8, SkillPayload::tree, ByteBufCodecs.STRING_UTF8, SkillPayload::node, SkillPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
