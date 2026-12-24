package com.tsukanix.arcanum.mana;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.gear.MageArmor;
import com.tsukanix.arcanum.progress.Adventure;
import com.tsukanix.arcanum.progress.Relics;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.Raids;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Point d'accès unique à la mana (docs/DESIGN-SORTS.md §3).
 * Max 100, régénération 4 / s après 1 s sans dépense. Côté serveur uniquement.
 * En créatif (vague 6) : la mana reste à 100 % et les sorts ne coûtent rien.
 */
public final class Mana {
	/** Ticks sans dépense avant que la régénération reprenne. */
	public static final int REGEN_DELAY_TICKS = 20;
	/** La régénération est appliquée par paquets : +1 toutes les 5 ticks = 4 / s, et 4 synchros / s au plus. */
	private static final int REGEN_INTERVAL_TICKS = 5;
	private static final float REGEN_PER_INTERVAL = 1f;

	public static final AttachmentType<ManaData> DATA = AttachmentRegistry.create(Arcanum.id("mana"), builder -> builder
		.persistent(ManaData.CODEC)
		.copyOnDeath()
		.initializer(() -> ManaData.DEFAULT)
		.syncWith(ManaData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** Ticks restants avant la régénération, par joueur. Pas sauvegardé (inutile). */
	private static final Map<UUID, Integer> REGEN_DELAY = new HashMap<>();
	private static int tickCounter;

	private Mana() {
	}

	/** Branche la régénération et oublie les délais des joueurs qui partent. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Mana::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> REGEN_DELAY.remove(handler.player.getUUID()));
	}

	/** Mana de ce joueur (créée pleine à la première demande). */
	public static ManaData get(ServerPlayer player) {
		return player.getAttachedOrCreate(DATA);
	}

	/** A-t-il au moins {@code amount} de mana ? Toujours vrai en créatif ou en mana infinie. */
	public static boolean has(ServerPlayer player, float amount) {
		ManaData data = get(player);
		return data.infinite() || creative(player) || data.current() >= amount;
	}

	/** Dépense {@code amount} si possible. Retourne false (et ne dépense rien) sinon. */
	public static boolean trySpend(ServerPlayer player, float amount) {
		if (amount <= 0) {
			return true;
		}
		ManaData data = get(player);
		if (data.infinite() || creative(player)) {
			return true;
		}
		if (data.current() < amount) {
			return false;
		}
		player.setAttached(DATA, data.withCurrent(data.current() - amount));
		REGEN_DELAY.put(player.getUUID(), REGEN_DELAY_TICKS);
		return true;
	}

	/** Rend de la mana, sans dépasser le maximum. Ne remet pas à zéro le délai de régénération. */
	public static void refund(ServerPlayer player, float amount) {
		if (amount > 0) {
			ManaData data = get(player);
			player.setAttached(DATA, data.withCurrent(data.current() + amount));
		}
	}

	/** Fixe la mana, bornée entre 0 et le maximum. */
	public static void set(ServerPlayer player, float amount) {
		player.setAttached(DATA, get(player).withCurrent(amount));
	}

	/** Mana infinie ou non (commande {@code /arcanum mana infinite}). */
	public static void setInfinite(ServerPlayer player, boolean infinite) {
		ManaData data = get(player);
		player.setAttached(DATA, (infinite ? data.withCurrent(data.max()) : data).withInfinite(infinite));
	}

	/** Pouvoirs du créatif (construction instantanée) : vrai en mode créatif. */
	public static boolean creative(ServerPlayer player) {
		return player.getAbilities().instabuild;
	}

	/** Remet la mana maximale à ce que ce joueur doit avoir ici et maintenant. */
	public static void refreshMax(ServerPlayer player) {
		float max = Adventure.maxMana(player);
		if (get(player).max() != max) {
			player.setAttached(DATA, get(player).withMax(max));
		}
	}

	private static void tick(MinecraftServer server) {
		REGEN_DELAY.replaceAll((uuid, ticks) -> ticks - 1);
		REGEN_DELAY.values().removeIf(ticks -> ticks <= 0);

		if (++tickCounter % REGEN_INTERVAL_TICKS != 0) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			refreshMax(player);
			Relics.breathe(player);
			Relics.watched(player);
			Relics.unchain(player);
			Relics.reread(player);
			Relics.layDown(player);
			if (creative(player)) {
				ManaData data = get(player);
				if (data.current() < data.max()) {
					player.setAttached(DATA, data.withCurrent(data.max())); // créatif : toujours 100 %
				}
				continue;
			}
			if (REGEN_DELAY.containsKey(player.getUUID()) || !player.isAlive()) {
				continue;
			}
			ManaData data = get(player);
			if (data.current() < data.max()) {
				player.setAttached(DATA, data.withCurrent(data.current() + REGEN_PER_INTERVAL * MageArmor.regen(player)
					* (Raids.of(player) != null ? Raid.MANA : 1)));
			}
		}
	}
}
