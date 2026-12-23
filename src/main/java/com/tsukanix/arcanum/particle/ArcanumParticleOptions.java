package com.tsukanix.arcanum.particle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

/** Paramètres d'une particule maison : couleur (RGB, celle du sort) et taille relative. */
public record ArcanumParticleOptions(ParticleType<ArcanumParticleOptions> type, int color, float scale) implements ParticleOptions {
	/** Lecture et écriture en données (commandes, fichiers JSON). */
	public static MapCodec<ArcanumParticleOptions> codec(ParticleType<ArcanumParticleOptions> type) {
		return RecordCodecBuilder.mapCodec(i -> i.group(
			ExtraCodecs.RGB_COLOR_CODEC.optionalFieldOf("color", 0xFFFFFF).forGetter(ArcanumParticleOptions::color),
			Codec.FLOAT.optionalFieldOf("scale", 1F).forGetter(ArcanumParticleOptions::scale)
		).apply(i, (color, scale) -> new ArcanumParticleOptions(type, color, scale)));
	}

	/** Lecture et écriture sur le réseau. */
	public static StreamCodec<RegistryFriendlyByteBuf, ArcanumParticleOptions> streamCodec(ParticleType<ArcanumParticleOptions> type) {
		return StreamCodec.composite(
			ByteBufCodecs.INT, ArcanumParticleOptions::color,
			ByteBufCodecs.FLOAT, ArcanumParticleOptions::scale,
			(color, scale) -> new ArcanumParticleOptions(type, color, scale));
	}

	@Override
	public ParticleType<ArcanumParticleOptions> getType() {
		return type;
	}
}
