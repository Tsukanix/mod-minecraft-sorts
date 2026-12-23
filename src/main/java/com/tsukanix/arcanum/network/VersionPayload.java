package com.tsukanix.arcanum.network;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Serveur → client, pendant la connexion : la version d'Arcanum de l'hôte. Deux jars différents ne peuvent pas jouer
 * ensemble (sorts et paquets différents) : on le dit clairement au lieu de laisser le jeu planter plus tard.
 * Les textes sont écrits en clair, en deux langues : l'autre joueur n'a peut-être pas nos traductions.
 */
public record VersionPayload(String version) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<VersionPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("version"));
	public static final StreamCodec<FriendlyByteBuf, VersionPayload> CODEC = ByteBufCodecs.STRING_UTF8
		.map(VersionPayload::new, VersionPayload::version).cast();

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/** La version de ce jar. */
	public static String mine() {
		return FabricLoader.getInstance().getModContainer(Arcanum.MOD_ID).orElseThrow().getMetadata().getVersion().getFriendlyString();
	}

	/** Message bilingue montré à un joueur dont la version n'est pas celle de l'hôte. */
	public static Component mismatch(String host, String guest) {
		return Component.literal("Arcanum: the host has version " + host + ", you have " + guest + ".\nUse the same Arcanum jar as the host."
			+ "\n\nArcanum : l'hôte a la version " + host + ", vous avez " + guest + ".\nPrenez le même jar Arcanum que l'hôte.");
	}

	/** Branche la vérification de version pendant la connexion, avant l'entrée en jeu. */
	public static void init() {
		PayloadTypeRegistry.clientboundConfiguration().register(TYPE, CODEC);
		// Avant la comparaison des registres de Fabric, dont le message ne dit pas quel jar changer.
		Identifier first = Arcanum.id("version_check");
		ServerConfigurationConnectionEvents.BEFORE_CONFIGURE.addPhaseOrdering(first, Event.DEFAULT_PHASE);
		ServerConfigurationConnectionEvents.BEFORE_CONFIGURE.register(first, (listener, server) -> {
			if (ServerConfigurationNetworking.canSend(listener, TYPE)) {
				ServerConfigurationNetworking.send(listener, new VersionPayload(mine()));
			} else {
				listener.disconnect(mismatch(mine(), "an older one, or none / une plus ancienne, ou aucune"));
			}
		});
	}
}
