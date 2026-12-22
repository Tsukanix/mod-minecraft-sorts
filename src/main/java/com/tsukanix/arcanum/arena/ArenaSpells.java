package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.tsukanix.arcanum.spell.Loadout;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

/**
 * Les sorts d'un combattant pour toute la partie : son choix (tant par tier, {@link ArenaRules#STAFFS}) et leurs temps de
 * recharge ({@link ArenaRules#COOLDOWNS}). Tout ce qui décide du choix et des recharges est ici. Le temps est celui de la
 * partie, en ticks ; il continue pendant que le joueur est mort ou parti, donc partir ne recharge rien.
 */
public final class ArenaSpells {
	private List<Identifier> chosen = List.of();
	private final Map<Identifier, Integer> readyAt = new HashMap<>();
	/** Sort à rafale commencé (Tir écarlate) : sa recharge démarre à la fin de la rafale. */
	private Identifier burst;
	private int burstUntil;

	List<Identifier> chosen() {
		return chosen;
	}

	/** Garde ce qui est permis : sorts classés, chacun une fois, pas plus que le nombre de son tier. Rangés par tier. */
	static List<Identifier> allowed(Collection<Identifier> wanted) {
		List<Identifier> list = new ArrayList<>();
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			for (Spell spell : SpellTiers.spells(tier)) {
				if (wanted.contains(spell.id()) && count(list, tier) < ArenaRules.STAFFS[tier]) {
					list.add(spell.id());
				}
			}
		}
		return List.copyOf(list);
	}

	/** Complète au hasard un choix (vide : tout au hasard). Sert aussi au bouton de l'écran. */
	public static List<Identifier> fill(Collection<Identifier> wanted, RandomSource random) {
		List<Identifier> list = new ArrayList<>(allowed(wanted));
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			List<Spell> left = new ArrayList<>(SpellTiers.spells(tier));
			left.removeIf(s -> list.contains(s.id()));
			while (count(list, tier) < ArenaRules.STAFFS[tier] && !left.isEmpty()) {
				list.add(left.remove(random.nextInt(left.size())).id());
			}
		}
		return allowed(list);
	}

	private static long count(List<Identifier> list, int tier) {
		return list.stream().filter(id -> SpellTiers.of(SpellRegistry.get(id)) == tier).count();
	}

	void choose(Collection<Identifier> wanted) {
		chosen = allowed(wanted);
	}

	void complete(RandomSource random) {
		chosen = fill(chosen, random);
	}

	Loadout loadout(int selected) {
		return new Loadout(chosen, chosen.isEmpty() ? 0 : Math.floorMod(selected, chosen.size()));
	}

	// ---------- Recharges ----------

	/** Une rafale de ce sort est-elle commencée ? */
	boolean bursting(Spell spell) {
		return spell.id().equals(burst);
	}

	int left(Identifier id, int now) {
		return Math.max(0, readyAt.getOrDefault(id, 0) - now);
	}

	/** Le lancement est fini. {@code more} : la rafale peut continuer. Retourne la recharge qui démarre, ou 0. */
	int ended(Spell spell, boolean more, int now) {
		if (more) {
			burst = spell.id();
			burstUntil = now + ArenaRules.BURST_TICKS;
			readyAt.put(spell.id(), now + ArenaRules.SHOT_GAP_TICKS);
			return 0;
		}
		if (spell.id().equals(burst)) {
			burst = null;
		}
		return start(spell, now);
	}

	/** Rafale abandonnée en route : le sort dont la recharge démarre maintenant, ou null. */
	Spell expiredBurst(int now) {
		if (burst == null || now < burstUntil) {
			return null;
		}
		Spell spell = SpellRegistry.get(burst);
		burst = null;
		start(spell, now);
		return spell;
	}

	void shorten(Identifier id, int at) {
		readyAt.merge(id, at, Math::min);
	}

	private int start(Spell spell, int now) {
		int ticks = ArenaRules.cooldown(spell);
		readyAt.put(spell.id(), now + ticks);
		return ticks;
	}

	/** Réapparition : tout est prêt, sauf les sorts ultimes. */
	void respawned() {
		burst = null;
		readyAt.keySet().removeIf(id -> SpellTiers.of(SpellRegistry.get(id)) < SpellTiers.MAX);
	}
}
