package com.tsukanix.arcanum.weapon;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : une touche d'arme. */
public record ArmsInputPayload(int action) implements CustomPacketPayload {
	/** Attaque spéciale (accroupi : sortilège de l'arme), touche appuyée puis relâchée. */
	public static final int SPECIAL_DOWN = 0;
	public static final int SPECIAL_UP = 1;
	/** Clic gauche avec la baguette. */
	public static final int SHOOT = 2;
	/** Clic gauche en bloquant avec le bouclier. */
	public static final int BASH = 3;

	public static final CustomPacketPayload.Type<ArmsInputPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("arms_input"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ArmsInputPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, ArmsInputPayload::action, ArmsInputPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
