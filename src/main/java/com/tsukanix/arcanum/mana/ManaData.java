package com.tsukanix.arcanum.mana;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Mana d'un joueur, attachée au joueur (Fabric Data Attachment) : sauvegardée, copiée à la réapparition,
 * synchronisée vers son client (pour le HUD, #5).
 *
 * @param infinite mode test (/arcanum mana infinite) : les sorts ne coûtent rien.
 */
public record ManaData(float current, float max, boolean infinite) {
	public static final float DEFAULT_MAX = 100f;
	public static final ManaData DEFAULT = new ManaData(DEFAULT_MAX, DEFAULT_MAX, false);

	public static final Codec<ManaData> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.FLOAT.fieldOf("current").forGetter(ManaData::current),
		Codec.FLOAT.fieldOf("max").forGetter(ManaData::max),
		Codec.BOOL.optionalFieldOf("infinite", false).forGetter(ManaData::infinite)
	).apply(i, ManaData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, ManaData> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.FLOAT, ManaData::current,
		ByteBufCodecs.FLOAT, ManaData::max,
		ByteBufCodecs.BOOL, ManaData::infinite,
		ManaData::new);

	/** Copie avec cette mana, bornée entre 0 et le maximum. */
	public ManaData withCurrent(float value) {
		return new ManaData(Math.max(0f, Math.min(max, value)), max, infinite);
	}

	/** Copie avec ce maximum ; la mana en trop est perdue. */
	public ManaData withMax(float value) {
		return new ManaData(Math.min(current, value), value, infinite);
	}

	/** Copie avec la mana infinie, ou non. */
	public ManaData withInfinite(boolean value) {
		return new ManaData(current, max, value);
	}
}
