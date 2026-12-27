package com.tsukanix.arcanum.progress;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import com.tsukanix.arcanum.city.Ruin;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.SpellTiers;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;

/**
 * D'où viennent les sorts des tiers 3 et 4 (docs/histoire/regles.md) : des gardiens, des ruines, et de la graine plantée. En aventure,
 * ni les sanctuaires ni l'établi ne les donnent plus.
 */
public final class SpellSources {
	/** Les sorts que rendent les douze ruines. */
	public static final Set<String> RUINS = Set.of("falcon_shell", "blade_dome", "stone_cohort", "void_maw", "thunder_dragon", "slow_hour",
		"tidal_bore", "sunpiercer", "rift", "sealed_court", "tempest_organ", "zenith_column");
	/** Celui de la Graine patiente. */
	public static final String SEED = "world_tree";

	private SpellSources() {
	}

	/** Une partie d'aventure qui a toutes ses ruines : un monde commencé avant elles garde ses anciennes sources, rien n'y devient introuvable. */
	public static boolean sealed(MinecraftServer server) {
		return Adventure.on(server) && ruins();
	}

	/** Ce monde a-t-il les douze ruines ? */
	public static boolean ruins() {
		return Ruin.values().length >= RUINS.size() && Arrays.stream(Ruin.values()).allMatch(Ruin::exists);
	}

	/** Ce bâton se cherche dans le monde : il ne se fabrique pas. */
	public static boolean sought(Item item) {
		return item instanceof SpellStaffItem s && SpellTiers.of(s.spell()) >= 3;
	}

	/** Tous les sorts que l'histoire donne : gardiens, ruines, graine. */
	public static Set<String> told() {
		Set<String> all = new HashSet<>(RUINS);
		all.add(SEED);
		for (String raid : Raids.ids()) {
			all.addAll(Arrays.asList(Raids.def(raid).ultimate().split(",")));
		}
		all.remove("");
		return all;
	}
}
