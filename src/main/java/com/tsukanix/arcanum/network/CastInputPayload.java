package com.tsukanix.arcanum.network;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : une entrée du bâton (docs/DESIGN-SORTS.md §2.2). Le serveur décide de tout le reste. */
public record CastInputPayload(Action action) implements CustomPacketPayload {
	/** SWITCH = écran des sorts ouvert sans relâcher : un sort canalisé à combos continue seul. ABILITY = touche Q (jeter) avec le bâton, quand le serveur l'a demandée (SpellControls). Toujours à la fin (ordinal). */
	public enum Action { PRESS, RELEASE, CANCEL, SECONDARY, SECONDARY_RELEASE, ABILITY, SWITCH }

	public static final CustomPacketPayload.Type<CastInputPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("cast_input"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CastInputPayload> CODEC = ByteBufCodecs.VAR_INT.map(
		i -> new CastInputPayload(Action.values()[Math.floorMod(i, Action.values().length)]),
		p -> p.action().ordinal()).cast();

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
