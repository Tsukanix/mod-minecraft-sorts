package com.tsukanix.arcanum.map;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.quest.QuestStep;
import com.tsukanix.arcanum.quest.Quests;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** La carte côté serveur : le numéro du monde, les repères, et où mènent les quêtes suivies. Le terrain, lui, se dessine chez le client. */
public final class Maps {
	private static final int EVERY = 20;
	/** Un repère ne se pose pas au-delà du monde. */
	private static final int EDGE = 30_000_000;

	private static final AttachmentType<UUID> WORLD = AttachmentRegistry.create(Arcanum.id("map_world"), b -> b.persistent(UUIDUtil.CODEC));

	private Maps() {
	}

	/** Branche les paquets et l'envoi des buts. */
	public static void init() {
		Markers.init();
		Followed.init();
		PayloadTypeRegistry.clientboundPlay().register(WorldPayload.TYPE, WorldPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(GoalsPayload.TYPE, GoalsPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MapActionPayload.TYPE, MapActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(MapActionPayload.TYPE, (payload, context) -> act(context.player(), payload));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (ServerPlayNetworking.canSend(handler.player, WorldPayload.TYPE)) {
				ServerPlayNetworking.send(handler.player, new WorldPayload(server.overworld().getAttachedOrCreate(WORLD, UUID::randomUUID)));
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> QuestPlaces.forget(handler.player));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
				if ((server.getTickCount() + p.getId()) % EVERY == 0) {
					Markers.second(p);
					goals(p);
				}
			}
		});
	}

	private static void act(ServerPlayer p, MapActionPayload a) {
		BlockPos pos = new BlockPos(Math.clamp(a.pos().getX(), -EDGE, EDGE), Math.clamp(a.pos().getY(), p.level().getMinY(), p.level().getMaxY()), Math.clamp(a.pos().getZ(), -EDGE, EDGE));
		switch (a.action()) {
			case MapActionPayload.JOURNAL -> {
				if (Adventure.on(p.level().getServer()) && !ArenaMaps.is(p.level())) {
					Quests.open(p);
				} else {
					p.sendOverlayMessage(Component.translatable("message.arcanum.map.no_quests"));
				}
			}
			case MapActionPayload.POINT -> Markers.add(p, Markers.Kind.POINT, Component.translatable("marker.arcanum.point"), pos);
			case MapActionPayload.LASTING -> Markers.add(p, Markers.Kind.LASTING, Markers.named(a.text()), pos);
			case MapActionPayload.REMOVE -> Markers.remove(p, a.marker());
			case MapActionPayload.SHARE -> Markers.share(p, a.marker());
			default -> {
			}
		}
	}

	/** Dit au client où mènent les quêtes qu'il suit. Rien dans une arène : la barre n'y montre jamais rien. */
	static void goals(ServerPlayer p) {
		if (!ServerPlayNetworking.canSend(p, GoalsPayload.TYPE)) {
			return;
		}
		List<GoalsPayload.Goal> goals = new ArrayList<>();
		if (Adventure.on(p.level().getServer()) && !ArenaMaps.is(p.level())) {
			for (QuestStep.Line line : QuestStep.Line.values()) {
				QuestStep step = Followed.is(p, line) && Quests.started(p, line) ? Quests.current(p, line) : null;
				if (step != null) {
					QuestPlaces.Place at = QuestPlaces.of(p, step);
					goals.add(new GoalsPayload.Goal(step.title(), Optional.ofNullable(at).map(QuestPlaces.Place::pos), at == null ? 0 : at.radius()));
				}
			}
		}
		ServerPlayNetworking.send(p, new GoalsPayload(goals));
	}
}
