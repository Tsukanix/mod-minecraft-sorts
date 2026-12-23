package com.tsukanix.arcanum.network;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Serveur → client : effet à l'écran ({@link com.tsukanix.arcanum.fx.ScreenFx}).
 * kind : 0 secousse, 1 flash, 2 bords assombris, 3 voile (vague 7), 4 lignes de vitesse (vague 8). strength déjà atténuée par la distance.
 */
public record ScreenFxPayload(int kind, float strength, int color, int ticks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ScreenFxPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("screen_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ScreenFxPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, ScreenFxPayload::kind,
		ByteBufCodecs.FLOAT, ScreenFxPayload::strength,
		ByteBufCodecs.INT, ScreenFxPayload::color,
		ByteBufCodecs.VAR_INT, ScreenFxPayload::ticks,
		ScreenFxPayload::new);

	public static final int SHAKE = 0;
	public static final int FLASH = 1;
	public static final int VIGNETTE = 2;
	/** Voile de lumière plein écran, tenu tant que le client reconstruit l'affichage des blocs (vague 7). */
	public static final int VEIL = 3;
	/** Lignes de vitesse : traits radiaux depuis les bords de l'écran (vague 8, Foreuse titan, Dragon-Tonnerre). */
	public static final int SPEED = 4;

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
