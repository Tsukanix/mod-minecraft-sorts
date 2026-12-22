package com.tsukanix.arcanum.arena;

import java.util.List;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * Le menu en jeu, côté serveur : dit au client quoi montrer, et exécute ses boutons. Chaque bouton passe par la commande
 * correspondante : mêmes droits, mêmes messages, une seule façon de lancer une partie.
 */
public final class ArcanumMenu {
	private ArcanumMenu() {
	}

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(MenuPayload.TYPE, MenuPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MenuActionPayload.TYPE, MenuActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(MenuActionPayload.TYPE, (payload, context) -> act(context.player(), payload));
	}

	static MenuPayload state(ServerPlayer p) {
		boolean host = PvpCommands.HOST.test(p.createCommandSourceStack());
		return new MenuPayload(host, Colosseum.busy(), Colosseum.fights(p), ArenaMaps.pvp().stream().map(m -> m.id).toList(), List.of());
	}

	static void act(ServerPlayer p, MenuActionPayload a) {
		String command = switch (a.action()) {
			case MenuActionPayload.PVP_STOP -> "arcanum pvp stop";
			case MenuActionPayload.PVP_JOIN -> "arcanum pvp join";
			case MenuActionPayload.PVP_LEAVE -> "arcanum pvp leave";
			case MenuActionPayload.TRAINING -> "arcanum training";
			default -> null;
		};
		if (command != null) {
			p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), command);
		} else if (a.action().equals(MenuActionPayload.PVP_START)) {
			if (PvpCommands.HOST.test(p.createCommandSourceStack())) {
				PvpCommands.start(p.createCommandSourceStack(), new PvpOptions(PvpMode.byId(a.variant()), a.map(), a.goal(), a.lives(), a.friendlyFire()));
			}
		} else if (a.action().equals(MenuActionPayload.OPEN) && ServerPlayNetworking.canSend(p, MenuPayload.TYPE)) {
			ServerPlayNetworking.send(p, state(p));
		}
	}
}
