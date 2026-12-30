package com.tsukanix.arcanum.progress;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.gear.ArchmageArmor;
import com.tsukanix.arcanum.item.ModItems;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/** Les succès du mod (onglet « Arcanum »), donnés par le code. Leurs fichiers sont écrits par tools/raid/succes.py. */
public final class Feats {
	private static final int EVERY = 40;

	private Feats() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % EVERY == 0) {
				server.getPlayerList().getPlayers().forEach(Feats::look);
			}
		});
	}

	/** Ce qu'il porte. Jamais dans une arène : le bâton y est prêté. */
	private static void look(ServerPlayer p) {
		if (ArenaMaps.is(p.level())) {
			return;
		}
		int armor = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.isEmpty()) {
				continue;
			}
			if (s.getItem() instanceof SpellStaffItem staff) {
				grant(p, "tier_" + SpellTiers.of(staff.spell()));
			} else if (s.is(ModItems.MEMORY_STAFF)) {
				grant(p, "master_staff");
			} else if (s.is(GuardianCompass.ITEM)) {
				grant(p, "compass");
			} else if (ArchmageArmor.items().contains(s.getItem())) {
				armor++;
			}
		}
		if (armor >= 4) {
			grant(p, "archmage");
		}
	}

	/** Un raid gagné. */
	public static void raid(ServerPlayer p, String raid, String difficulty) {
		grant(p, "raid_" + raid);
		if (!difficulty.equals("normal")) {
			grant(p, difficulty);
		}
		if (Progress.of(p).raids().containsAll(Raids.ids()) && Raids.ids().size() >= 11) {
			grant(p, "all_guardians");
		}
	}

	/** Donne un succès (sans effet s'il l'a déjà ou s'il n'existe pas). */
	public static void grant(ServerPlayer p, String id) {
		give(p, "root");
		give(p, id);
	}

	private static void give(ServerPlayer p, String id) {
		AdvancementHolder a = p.level().getServer().getAdvancements().get(Arcanum.id(id));
		if (a != null && !p.getAdvancements().getOrStartProgress(a).isDone()) {
			p.getAdvancements().award(a, "done");
		}
	}

	/** Donne tous les succès du mod, ou les reprend tous (commande d'essai). Ceux de Minecraft ne changent pas. */
	static void all(ServerPlayer p, boolean have) {
		GameRules rules = p.level().getGameRules();
		boolean loud = rules.get(GameRules.SHOW_ADVANCEMENT_MESSAGES);
		rules.set(GameRules.SHOW_ADVANCEMENT_MESSAGES, false, null); // pas trente annonces d'affilée
		try {
			each(p, have);
		} finally {
			rules.set(GameRules.SHOW_ADVANCEMENT_MESSAGES, loud, null);
		}
	}

	private static void each(ServerPlayer p, boolean have) {
		for (AdvancementHolder a : p.level().getServer().getAdvancements().getAllAdvancements()) {
			if (a.id().getNamespace().equals(Arcanum.MOD_ID)) {
				for (String criterion : a.value().criteria().keySet()) {
					if (have) {
						p.getAdvancements().award(a, criterion);
					} else {
						p.getAdvancements().revoke(a, criterion);
					}
				}
			}
		}
	}

	/** Ce joueur a-t-il déjà ce succès ({@code arcanum:<id>}) ? */
	public static boolean has(ServerPlayer p, String id) {
		AdvancementHolder a = p.level().getServer().getAdvancements().get(Arcanum.id(id));
		return a != null && p.getAdvancements().getOrStartProgress(a).isDone();
	}
}
