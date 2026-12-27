package com.tsukanix.arcanum.item;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;

/**
 * Vague 11 (demande de Tsukanix) : nombre de lancements d'un bâton de sort. Chaque lancement réussi en retire un ; à 0,
 * le bâton ne lance plus (il reste dans l'inventaire, pour la future table de rechargement).
 *
 * <p>Le nombre vient du tier du sort ({@link #maxFor}), jamais de ce que le bâton a gardé en mémoire : quand un sort change de
 * tier, les bâtons déjà en jeu suivent. Seules les améliorations ({@link #RESERVE}) sont propres à chaque bâton.
 */
public final class StaffCharges {
	/** Lancements supposés d'un bâton sans composant {@link #MAX} (le vrai nombre vient du tier : {@link #maxFor}). */
	public static final int DEFAULT = 10;

	/** Lancements restants. */
	public static final DataComponentType<Integer> LEFT = register("charges");
	/** Lancements d'un bâton plein ; pour un bâton de sort, {@link #max} fait foi. */
	public static final DataComponentType<Integer> MAX = register("max_charges");

	/** Améliorations faites avec des éclats de serment : lancements en plus, et recharges raccourcies. */
	public static final DataComponentType<Integer> RESERVE = register("reserve");
	public static final DataComponentType<Integer> HASTE = register("haste");
	/** Améliorations au plus par bâton, éclats pour chacune, part de recharge gagnée. */
	public static final int UPGRADES = 2;
	public static final int SHARDS = 3;
	private static final double HASTE_CUT = 0.1;

	private StaffCharges() {
	}

	/** Charge la classe (enregistrement des composants) ; avant ModItems.init(). */
	public static void init() {
	}

	/** Lancements d'un bâton neuf de ce sort (selon son tier, {@link SpellTiers#charges}). */
	public static int maxFor(Spell spell) {
		return SpellTiers.charges(SpellTiers.of(spell)); // vague 13 : 20 / 14 / 8 / 3
	}

	/**
	 * Vague 12 : temps de recharge (ticks) d'un bâton de ce sort après chaque lancement : celui des statistiques du sort.
	 * Le bâton maître n'en a pas.
	 */
	public static int cooldownFor(Spell spell) {
		return Math.max(0, spell.stats().cooldownTicks());
	}

	/** Temps de recharge de ce bâton-ci, avec ses améliorations. */
	public static int cooldownFor(ItemStack stack, Spell spell) {
		return (int) Math.round(cooldownFor(spell) * (1 - HASTE_CUT * stack.getOrDefault(HASTE, 0)));
	}

	/** Nombre d'améliorations déjà faites sur ce bâton ({@link #UPGRADES} au plus). */
	public static int upgrades(ItemStack stack) {
		return stack.getOrDefault(RESERVE, 0) + stack.getOrDefault(HASTE, 0);
	}

	/** Améliore ce bâton d'un cran ; faux si c'est impossible (déjà au plus, ou rien à gagner). */
	public static boolean upgrade(ItemStack stack, boolean haste) {
		Spell spell = StaffItem.spellOf(stack);
		if (spell == null || upgrades(stack) >= UPGRADES || (haste ? cooldownFor(spell) <= 0 : unlimited(stack))) {
			return false;
		}
		DataComponentType<Integer> kind = haste ? HASTE : RESERVE;
		stack.set(kind, stack.getOrDefault(kind, 0) + 1);
		if (!haste) {
			stack.set(LEFT, left(stack) + 1); // après la réserve : le plafond vient de monter
		}
		return true;
	}

	/** Vague 14 : bâton d'un sort de tier 1, lancements illimités. */
	public static boolean unlimited(ItemStack stack) {
		Spell spell = StaffItem.spellOf(stack);
		return spell != null && SpellTiers.unlimited(SpellTiers.of(spell));
	}

	/** Lancements restants, jamais plus qu'un bâton plein. */
	public static int left(ItemStack stack) {
		return Math.min(max(stack), stack.getOrDefault(LEFT, 0));
	}

	/** Lancements de ce bâton une fois plein (jamais 0 : on divise par lui). */
	public static int max(ItemStack stack) {
		Spell spell = StaffItem.spellOf(stack);
		if (spell != null) {
			return Math.max(1, maxFor(spell) + stack.getOrDefault(RESERVE, 0));
		}
		return Math.max(1, stack.getOrDefault(MAX, DEFAULT));
	}

	/** Retire un lancement ; retourne false si le bâton était déjà vide. */
	public static boolean consume(ItemStack stack) {
		if (unlimited(stack)) {
			return true;
		}
		int left = left(stack);
		if (left <= 0) {
			return false;
		}
		stack.set(LEFT, left - 1);
		return true;
	}

	/** Remet le bâton à plein (future table de rechargement, commande de test). */
	public static void refill(ItemStack stack) {
		stack.set(LEFT, max(stack));
	}

	private static DataComponentType<Integer> register(String name) {
		return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Arcanum.id(name),
			DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 100000)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
	}
}
