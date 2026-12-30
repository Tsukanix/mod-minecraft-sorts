package com.tsukanix.arcanum.arena;

import java.util.List;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Serveur → client : ouvre le menu d'Arcanum. {@code host} : ce joueur peut lancer et arrêter. {@code running} : une partie PVP
 * joue ou se prépare. {@code inside} : il est dedans. {@code raids} : les raids du jeu, {@code won} : ceux qu'il peut relancer d'ici ;
 * {@code raidRunning} et {@code raidInside} : pareil pour le raid.
 */
public record MenuPayload(boolean host, boolean running, boolean inside, List<String> maps, List<String> raids, boolean raidRunning, boolean raidInside, List<String> won) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MenuPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("menu"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MenuPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL.cast(), MenuPayload::host,
		ByteBufCodecs.BOOL.cast(), MenuPayload::running,
		ByteBufCodecs.BOOL.cast(), MenuPayload::inside,
		ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).cast(), MenuPayload::maps,
		ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).cast(), MenuPayload::raids,
		ByteBufCodecs.BOOL.cast(), MenuPayload::raidRunning,
		ByteBufCodecs.BOOL.cast(), MenuPayload::raidInside,
		ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).cast(), MenuPayload::won,
		MenuPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
