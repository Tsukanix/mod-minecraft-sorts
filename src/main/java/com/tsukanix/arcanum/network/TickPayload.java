package com.tsukanix.arcanum.network;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket.RandomizationType;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Serveur → joueur : toutes les particules d'un tick et tous les changements de forme des modèles (entités d'affichage) en un seul envoi. À huit
 * joueurs, le jeu en envoyait 2 000 par seconde et par joueur, un par un, trop petits pour être comprimés : presque tout le réseau d'une
 * bataille. Ici les positions des particules sont arrondies au 1/256 de bloc, et tout se comprime ensemble. À l'arrivée, chacun suit exactement
 * le chemin habituel du jeu. Un joueur sans cet envoi (faux joueurs des essais) reçoit les paquets normaux.
 */
public record TickPayload(List<ClientboundSetEntityDataPacket> shapes, List<ClientboundLevelParticlesPacket> particles) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<TickPayload> TYPE = new CustomPacketPayload.Type<>(Arcanum.id("tick"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TickPayload> CODEC = StreamCodec.of(TickPayload::write, TickPayload::read);
	/** Un envoi ne dépasse jamais la taille permise par le jeu (1 Mio). */
	private static final int MOST = 3000;
	private static final double GRID = 256;
	/** Au-delà, l'arrondi ne tient plus dans un entier : paquet normal. */
	private static final double FAR = 8_000_000;

	private static final int ALWAYS = 1;
	private static final int OVERRIDE = 2;
	private static final int SPREAD = 4;
	private static final int SPEED = 8;
	private static final int SPEEDS = 16;
	private static final int KIND_SHIFT = 5;
	private static final RandomizationType[] KINDS = RandomizationType.values();

	private static final Map<ServerPlayer, Waiting> WAITING = new IdentityHashMap<>();

	private record Waiting(ServerLevel level, List<ClientboundSetEntityDataPacket> shapes, List<ClientboundLevelParticlesPacket> list) {
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/** Déclare le paquet et son envoi à la fin de chaque tick. */
	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> flush());
	}

	/** Garde cette particule pour la fin du tick. Faux : à envoyer normalement. */
	public static boolean keep(ServerPlayer player, ServerLevel level, ClientboundLevelParticlesPacket p) {
		if (Math.abs(p.x()) > FAR || Math.abs(p.y()) > FAR || Math.abs(p.z()) > FAR || !able(player, level)) {
			return false;
		}
		waiting(player, level).list.add(p);
		return true;
	}

	/** Garde ce changement de forme pour la fin du tick, dans l'ordre. Faux : à envoyer normalement. */
	public static boolean keep(ServerPlayer player, ServerLevel level, ClientboundSetEntityDataPacket p) {
		if (!able(player, level)) {
			return false;
		}
		waiting(player, level).shapes.add(p);
		return true;
	}

	private static boolean able(ServerPlayer player, ServerLevel level) {
		return level.getServer().isSameThread() && ServerPlayNetworking.canSend(player, TYPE);
	}

	private static Waiting waiting(ServerPlayer player, ServerLevel level) {
		Waiting w = WAITING.get(player);
		if (w == null || w.level != level) { // changé de monde : les anciennes ne se verraient plus
			w = new Waiting(level, new ArrayList<>(), new ArrayList<>());
			WAITING.put(player, w);
		}
		return w;
	}

	private static void flush() {
		if (WAITING.isEmpty()) {
			return;
		}
		WAITING.forEach((player, w) -> {
			if (player.level() != w.level || player.hasDisconnected()) {
				return;
			}
			for (int from = 0; from < Math.max(w.shapes.size(), w.list.size()); from += MOST) {
				ServerPlayNetworking.send(player, new TickPayload(part(w.shapes, from), part(w.list, from)));
			}
		});
		WAITING.clear();
	}

	private static <T> List<T> part(List<T> all, int from) {
		return all.subList(Math.min(all.size(), from), Math.min(all.size(), from + MOST));
	}

	private static void write(RegistryFriendlyByteBuf buf, TickPayload payload) {
		buf.writeVarInt(payload.shapes.size());
		for (ClientboundSetEntityDataPacket p : payload.shapes) {
			ClientboundSetEntityDataPacket.STREAM_CODEC.encode(buf, p);
		}
		buf.writeVarInt(payload.particles.size());
		for (ClientboundLevelParticlesPacket p : payload.particles) {
			boolean spread = p.xDist() != 0 || p.yDist() != 0 || p.zDist() != 0;
			boolean one = p.xMaxSpeed() == p.yMaxSpeed() && p.yMaxSpeed() == p.zMaxSpeed();
			boolean speed = !one || p.xMaxSpeed() != 0;
			buf.writeByte((p.alwaysShow() ? ALWAYS : 0) | (p.overrideLimiter() ? OVERRIDE : 0) | (spread ? SPREAD : 0) | (speed ? SPEED : 0) | (one ? 0 : SPEEDS)
				| p.randomizationType().ordinal() << KIND_SHIFT);
			buf.writeInt((int) Math.round(p.x() * GRID)).writeInt((int) Math.round(p.y() * GRID)).writeInt((int) Math.round(p.z() * GRID));
			if (spread) {
				buf.writeFloat(p.xDist()).writeFloat(p.yDist()).writeFloat(p.zDist());
			}
			if (speed) {
				buf.writeFloat(p.xMaxSpeed());
			}
			if (!one) {
				buf.writeFloat(p.yMaxSpeed()).writeFloat(p.zMaxSpeed());
			}
			buf.writeVarInt(p.count());
			ParticleTypes.STREAM_CODEC.encode(buf, p.particle());
		}
	}

	private static TickPayload read(RegistryFriendlyByteBuf buf) {
		int m = buf.readVarInt();
		List<ClientboundSetEntityDataPacket> shapes = new ArrayList<>(Math.min(m, MOST));
		for (int i = 0; i < m; i++) {
			shapes.add(ClientboundSetEntityDataPacket.STREAM_CODEC.decode(buf));
		}
		int n = buf.readVarInt();
		List<ClientboundLevelParticlesPacket> list = new ArrayList<>(Math.min(n, MOST));
		for (int i = 0; i < n; i++) {
			int flags = buf.readByte();
			double x = buf.readInt() / GRID;
			double y = buf.readInt() / GRID;
			double z = buf.readInt() / GRID;
			boolean spread = (flags & SPREAD) != 0;
			float dx = spread ? buf.readFloat() : 0;
			float dy = spread ? buf.readFloat() : 0;
			float dz = spread ? buf.readFloat() : 0;
			float sx = (flags & SPEED) != 0 ? buf.readFloat() : 0;
			boolean three = (flags & SPEEDS) != 0;
			float sy = three ? buf.readFloat() : sx;
			float sz = three ? buf.readFloat() : sx;
			int count = buf.readVarInt();
			ParticleOptions particle = ParticleTypes.STREAM_CODEC.decode(buf);
			list.add(new ClientboundLevelParticlesPacket(particle, (flags & OVERRIDE) != 0, (flags & ALWAYS) != 0, x, y, z, dx, dy, dz, sx, sy, sz, count,
				KINDS[flags >> KIND_SHIFT & 3]));
		}
		return new TickPayload(shapes, list);
	}
}
