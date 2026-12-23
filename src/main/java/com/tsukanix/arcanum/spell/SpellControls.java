package com.tsukanix.arcanum.spell;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.tsukanix.arcanum.network.SpellControlsPayload;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Commandes du bâton prises par les sorts (vague 8b) :
 * <ul>
 * <li>un sort à contrôles en cours ({@link SpellContext#useControls()}) prend le clic gauche, le clic droit et Q ;</li>
 * <li>un <b>pouvoir</b> (ex. Pas lunaire de la Lune volée) prend Q tant qu'il est actif.</li>
 * </ul>
 * Le client n'avale ces touches que si le serveur le lui dit (sinon le bâton frappe, casse et se jette normalement) :
 * l'état est recalculé à chaque tick et envoyé seulement quand il change.
 */
public final class SpellControls {
	/** Clics gauche et droit pris par le sort en cours. */
	public static final int SUSTAIN = 1;
	/** Touche Q prise (sort en cours ou pouvoir actif). */
	public static final int ABILITY = 2;

	/** Un pouvoir lié à la touche Q : disponible tant que {@code active} est vrai. */
	public record Ability(Predicate<ServerPlayer> active, Consumer<ServerPlayer> use) {
	}

	private static final List<Ability> ABILITIES = new ArrayList<>();
	private static final Map<UUID, Integer> SENT = new HashMap<>();

	private SpellControls() {
	}

	/** Branche l'envoi au client des contrôles utiles (clic droit tenu, touche Q). */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(SpellControls::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SENT.remove(handler.player.getUUID()));
	}

	/** Donne un sens à la touche Q tant que {@code active} est vrai, même sans sort aux commandes. */
	public static void register(Predicate<ServerPlayer> active, Consumer<ServerPlayer> use) {
		ABILITIES.add(new Ability(active, use));
	}

	/** Contrôles que ce joueur a en ce moment ({@link #SUSTAIN}, {@link #ABILITY}). */
	public static int flags(ServerPlayer player) {
		int flags = 0;
		SpellContext ctx = SpellCaster.active(player);
		if (ctx != null && ctx.controls) {
			flags |= SUSTAIN | ABILITY;
		} else {
			SpellContext beside = SpellCaster.clicked(player);
			if (beside != null && beside.controls) {
				flags |= SUSTAIN; // un sort qui continue à côté attend encore un clic gauche
			}
		}
		if ((flags & ABILITY) == 0) {
			for (Ability a : ABILITIES) {
				if (a.active().test(player)) {
					flags |= ABILITY;
					break;
				}
			}
		}
		return flags;
	}

	/** Q sans sort à contrôles en cours : le premier pouvoir actif. */
	static void useAbility(ServerPlayer player) {
		for (Ability a : ABILITIES) {
			if (a.active().test(player)) {
				a.use().accept(player);
				return;
			}
		}
	}

	private static void tick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			int flags = flags(player);
			Integer sent = SENT.get(player.getUUID());
			if ((sent == null ? 0 : sent) != flags && ServerPlayNetworking.canSend(player, SpellControlsPayload.TYPE)) {
				ServerPlayNetworking.send(player, new SpellControlsPayload(flags));
				SENT.put(player.getUUID(), flags);
			}
		}
	}
}
