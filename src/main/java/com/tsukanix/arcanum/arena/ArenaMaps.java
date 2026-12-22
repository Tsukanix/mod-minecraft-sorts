package com.tsukanix.arcanum.arena;

import java.util.LinkedHashMap;
import java.util.List;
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
	/** Le soir tombe : la lave éclaire autant que le ciel. */
	public static final ArenaMap FORGE = add(new ArenaMap("forge", new ForgePlan(), 12000));
	/** Le matin : des rayons entre les troncs. */
	public static final ArenaMap WORLD_TREES = add(new ArenaMap("world_trees", new WorldTreesPlan(), 2200));
	/** Un jour gris, très haut au-dessus des voûtes. */
	public static final ArenaMap CATHEDRAL = add(new ArenaMap("cathedral", new CathedralPlan(), 6000));
	/** Plein jour, au-dessus des nuages. */
	public static final ArenaMap SKY_ISLES = add(new ArenaMap("sky_isles", new SkyIslesPlan(), 4500));
	/** Un soir d'hiver qui ne finit pas. */
	public static final ArenaMap NECROPOLIS = add(new ArenaMap("necropolis", new NecropolisPlan(), 13200));
	/** Le couchant, dont le temple attendait la fin. */
	public static final ArenaMap SAND_TEMPLE = add(new ArenaMap("sand_temple", new SandTemplePlan(), 12150));
	/** Fin de journée, au-dessus du vide. */
	public static final ArenaMap BRIDGE = add(new ArenaMap("bridge", new BridgePlan(), 11200));
	/** Toujours le soir, sous les lampes. */
	public static final ArenaMap LIBRARY = add(new ArenaMap("library", new LibraryPlan(), 14000));
	/** Une fin de journée dorée, de la cendre au loin. */
	public static final ArenaMap BATTLEFIELD = add(new ArenaMap("battlefield", new BattlefieldPlan(), 11900));

	static {
		// Chaque raid a deux copies du décor : la sienne, et celle de l'équipe adverse pour la course.
		for (ArenaMap map : List.copyOf(BY_ID.values())) {
			if (!map.plan.spawns().isEmpty()) {
				add(new ArenaMap(map.id + "_raid", map.id, map.plan.forRaid(), map.hour));
				add(new ArenaMap(map.id + "_raid_2", map.id, map.plan.forRaid(), map.hour));
			}
		}
	}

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
	public static List<ArenaMap> pvp() {
		return BY_ID.values().stream().filter(m -> m.id.equals(m.name) && !m.plan.spawns().isEmpty() && !m.plan.draft()).toList();
	}

	static Iterable<ArenaMap> all() {
		return BY_ID.values();
	}
}
