package com.tsukanix.arcanum.map;

import java.util.Locale;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * Un repère sur la carte d'un joueur.
 *
 * @param id numéro, propre à son joueur
 * @param kind ce qu'il est ({@link Markers.Kind}), par son nom : un nom inconnu se montre comme un repère ordinaire
 * @param world la dimension où il se trouve
 */
public record Marker(int id, String kind, Component name, Identifier world, BlockPos pos) {
	static final Codec<Marker> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.INT.fieldOf("id").forGetter(Marker::id), Codec.STRING.fieldOf("kind").forGetter(Marker::kind), ComponentSerialization.CODEC.fieldOf("name").forGetter(Marker::name),
		Identifier.CODEC.fieldOf("world").forGetter(Marker::world), BlockPos.CODEC.fieldOf("pos").forGetter(Marker::pos)).apply(i, Marker::new));
	static final StreamCodec<RegistryFriendlyByteBuf, Marker> STREAM = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, Marker::id, ByteBufCodecs.STRING_UTF8, Marker::kind, ComponentSerialization.STREAM_CODEC, Marker::name,
		Identifier.STREAM_CODEC, Marker::world, BlockPos.STREAM_CODEC, Marker::pos, Marker::new);

	/** Ce qu'il est. */
	public Markers.Kind type() {
		for (Markers.Kind k : Markers.Kind.values()) {
			if (k.name().toLowerCase(Locale.ROOT).equals(kind)) {
				return k;
			}
		}
		return Markers.Kind.LASTING;
	}
}
