package com.tsukanix.arcanum.arena;

import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Progress;
import com.tsukanix.arcanum.raid.RaidOptions;
import com.tsukanix.arcanum.raid.Raids;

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
		return new MenuPayload(host, Colosseum.busy(), Colosseum.fights(p), ArenaMaps.pvp().stream().map(m -> m.id).toList(), Raids.ids(), Raids.busy(), Raids.of(p) != null,
			Raids.ids().stream().filter(r -> open(p, r)).toList());
	}

	/** Le menu ne relance que les raids que ce joueur a déjà gagnés : le premier combat se trouve dans le monde. Sans l'aventure, tout est ouvert. */
	static boolean open(ServerPlayer p, String raid) {
		return !Adventure.on(p.level().getServer()) || Progress.of(p).raids().contains(raid);
	}

	static void act(ServerPlayer p, MenuActionPayload a) {
		String command = switch (a.action()) {
			case MenuActionPayload.PVP_STOP -> "arcanum pvp stop";
			case MenuActionPayload.PVP_JOIN -> "arcanum pvp join";
			case MenuActionPayload.PVP_LEAVE -> "arcanum pvp leave";
			case MenuActionPayload.RAID_STOP -> "arcanum raid stop";
			case MenuActionPayload.RAID_JOIN -> "arcanum raid join";
			case MenuActionPayload.RAID_LEAVE -> "arcanum raid leave";
			case MenuActionPayload.RAID_START -> Raids.def(a.map()) == null || !open(p, a.map()) ? null
				: "arcanum raid start " + a.map() + " " + RaidOptions.Variant.byId(a.variant()).id() + " " + RaidOptions.Difficulty.values()[Math.clamp(a.goal(), 0, 2)].id();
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
