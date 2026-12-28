package com.tsukanix.arcanum.weapon;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Le mouvement d'arme à montrer. Client → serveur : celui de mon clic ({@code entity} est ignoré, c'est toujours l'expéditeur).
 * Serveur → client : celui de ce joueur. {@code off} : c'est l'autre main qui frappe, avec deux dagues.
 */
public record StrokePayload(int entity, Stroke stroke, boolean off) implements CustomPacketPayload {
	private static final Stroke[] ALL = Stroke.values();
	public static final CustomPacketPayload.Type<StrokePayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("stroke"));
	/** Un numéro inconnu devient un geste vide : jamais une erreur chez l'autre. */
	public static final StreamCodec<RegistryFriendlyByteBuf, StrokePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, StrokePayload::entity,
		ByteBufCodecs.VAR_INT.map(i -> i >= 0 && i < ALL.length ? ALL[i] : Stroke.REST, Stroke::ordinal), StrokePayload::stroke, ByteBufCodecs.BOOL, StrokePayload::off, StrokePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
