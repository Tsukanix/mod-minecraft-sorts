package com.tsukanix.arcanum.arena;

import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Toutes les cartes d'Arcanum. Une carte demande : son plan ({@link ArenaPlan}), une ligne ici, et ses fichiers dans
 * {@code data/arcanum} (dimension, dimension_type, world_clock, timeline), écrits par {@code tools/maps/dimensions.py}.
 */
public final class ArenaMaps {
	private static final Map<ResourceKey<Level>, ArenaMap> BY_KEY = new LinkedHashMap<>();
	private static final Map<String, ArenaMap> BY_ID = new LinkedHashMap<>();

	public static final ArenaMap COLOSSEUM = add(new ArenaMap("colosseum", ColosseumPlan.PLAN, ArenaMap.DAY));
	public static final ArenaMap TRAINING = add(new ArenaMap("training", new TrainingPlan(), ArenaMap.DAY));
	/** Fin d'après-midi : le soleil descend derrière le camp des assiégeants. */
	public static final ArenaMap CITADEL = add(new ArenaMap("citadel", new CitadelPlan(), 11650));

	private ArenaMaps() {
	}

	private static ArenaMap add(ArenaMap map) {
		BY_KEY.put(map.key, map);
		BY_ID.put(map.id, map);
		return map;
	}

	/** La carte de ce monde, ou null ailleurs. */
	public static @Nullable ArenaMap of(@Nullable Level level) {
		return level == null ? null : BY_KEY.get(level.dimension());
	}

	public static @Nullable ArenaMap byId(String id) {
		return BY_ID.get(id);
	}

	/** Ce monde est-il une carte d'Arcanum (il se répare tout seul) ? */
	public static boolean is(@Nullable Level level) {
		return of(level) != null;
	}

	/** Les cartes où l'on peut faire une partie PVP. */
	public static java.util.List<ArenaMap> pvp() {
		return BY_ID.values().stream().filter(m -> !m.plan.spawns().isEmpty()).toList();
	}

	static Iterable<ArenaMap> all() {
		return BY_ID.values();
	}
}
